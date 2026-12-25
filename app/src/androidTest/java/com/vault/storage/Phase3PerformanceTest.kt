package com.vault.storage

import android.os.*
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.feature.adddocument.PdfSource
import com.vault.feature.document.renderer.PdfRenderSession
import com.vault.feature.document.viewer.PdfPageCache
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class AssetPdf(private val name: String) : PdfSource {
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets
    override val selectionId = UUID.randomUUID().toString()
    override val filename = name
    override val mime = "application/pdf"
    override val reportedSize = assets.open(name).use { it.available().toLong() }

    override fun open() = assets.open(name)
}

class Phase3PerformanceTest {
    private fun fds() = File("/proc/self/fd").list()?.size ?: -1

    @Test
    fun representativeAuthenticationRenderingMemoryAndRepeatedSessionMeasurements() = runBlocking {
        val h = Harness().start()
        try {
            val sources: List<PdfSource> =
                listOf(
                    SyntheticPdf(),
                    AssetPdf("synthetic-viewer.pdf"),
                    SyntheticPdf(contentBytes = 10L * 1024 * 1024),
                    SyntheticPdf(contentBytes = 50L * 1024 * 1024),
                    SyntheticPdf(contentBytes = 100L * 1024 * 1024 - 1024),
                    AssetPdf("synthetic-scanned.pdf"),
                )
            for (source in sources) {
                val id = h.add(source).single()
                val pulse = CompletableDeferred<Long>()
                val started = System.nanoTime()
                Handler(Looper.getMainLooper()).post {
                    pulse.complete((System.nanoTime() - started) / 1_000_000)
                }
                val authenticated = h.repo.authenticatedSource(id)
                val authMs = (System.nanoTime() - started) / 1_000_000
                PdfRenderSession.open(h.context, authenticated).use { r ->
                    val size = r.pageSize(0)
                    val renderStart = System.nanoTime()
                    val image = r.render(0, 600, (600 / size.aspect).toInt().coerceIn(1, 2000))
                    val firstMs = (System.nanoTime() - started) / 1_000_000
                    val renderMs = (System.nanoTime() - renderStart) / 1_000_000
                    val cache = PdfPageCache()
                    cache.put("first", image)
                    val info = Debug.MemoryInfo()
                    Debug.getMemoryInfo(info)
                    Log.i(
                        "VaultRenderBenchmark",
                        "bytes=${source.reportedSize},pages=${r.pages},auth_ms=$authMs,first_page_ms=$firstMs,render_ms=$renderMs,main_pss_kib=${info.totalPss},renderer_pss_kib=${r.serviceIdentity.getLong("pssKb")},renderer_peak_rss_kib=${r.serviceIdentity.getLong("peakRssKb")},cache_bytes=${cache.bytes},main_fds=${fds()},main_handler_ms=${pulse.await()}",
                    )
                    for (page in 0 until minOf(r.pages, 6)) {
                        r.render(page, 400, 400).recycle()
                    }
                    for (step in 0..3) {
                        val margin = step * .05f
                        r.render(0, 400, 400, floatArrayOf(margin, margin, 1 - margin, 1 - margin))
                            .recycle()
                    }
                    cache.clear()
                    image.recycle()
                }
            }
            val id = h.repo.state.value.documents.first().id
            delay(400)
            val before = fds()
            repeat(12) {
                PdfRenderSession.open(h.context, h.repo.authenticatedSource(id)).use {
                    it.render(0, 200, 200).recycle()
                }
            }
            delay(800)
            val after = fds()
            Log.i(
                "VaultRenderBenchmark",
                "repeated_sessions=12,fd_before=$before,fd_after=$after,main_pss_kib=${Debug.getPss()}",
            )
            assertTrue("Unbounded descriptor growth", after <= before + 8)
            assertTrue(h.storage.staging.listFiles()!!.isEmpty())
        } finally {
            h.dispose()
        }
    }
}
