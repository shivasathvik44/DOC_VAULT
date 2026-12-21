package com.vault.storage

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vault.core.common.*
import com.vault.core.model.*
import com.vault.feature.adddocument.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StreamingBenchmarkTest {
    @Test
    fun representativeSizesAndHundredDocumentLibrary() =
        runBlocking<Unit> {
            val h = Harness().start()
            try {
                val asset =
                    androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                        .context
                        .assets
                        .open("synthetic-multipage.pdf")
                        .use { it.readBytes() }
                val cases: List<PdfSource> =
                    listOf(SyntheticPdf(), BytesPdf(asset, filename = "five-pages.pdf")) +
                        listOf(10L * 1024 * 1024, 50L * 1024 * 1024, 100L * 1024 * 1024 - 1024)
                            .map {
                                SyntheticPdf(contentBytes = it, marker = "SYNTHETIC_BENCHMARK_$it")
                            }
                for (source in cases) {
                    val started = System.nanoTime()
                    val id = h.add(source).single()
                    val importMs = (System.nanoTime() - started) / 1_000_000
                    val verification = System.nanoTime()
                    h.repo.verifyDocument(id)
                    val verifyMs = (System.nanoTime() - verification) / 1_000_000
                    Log.i(
                        "VaultSyntheticBenchmark",
                        "original_bytes=${source.reportedSize},import_and_verify_ms=$importMs,repeat_verify_ms=$verifyMs",
                    )
                    assertEquals(source.reportedSize, h.repo.state.value.document(id)!!.fileSize)
                }
                val started = System.nanoTime()
                while (h.repo.state.value.documents.size < 100) {
                    val count = minOf(10, 100 - h.repo.state.value.documents.size)
                    val base = h.repo.state.value.documents.size
                    h.add(
                        *(0 until count)
                            .map { SyntheticPdf(marker = "LIBRARY_${base+it}") }
                            .toTypedArray()
                    )
                }
                Log.i(
                    "VaultSyntheticBenchmark",
                    "library_documents=100,additional_import_ms=${(System.nanoTime()-started)/1_000_000}",
                )
                h.reopen()
                assertEquals(100, h.repo.state.value.documents.size)
                assertTrue(h.repo.state.value.searchDocuments("synthetic").isNotEmpty())
            } finally {
                h.dispose()
            }
        }

    @Test
    fun unknownLengthStreamCannotExceedMaximumOrBatchLimits() =
        runBlocking<Unit> {
            val h = Harness().start()
            try {
                assertEquals(
                    FailureCode.TooLarge,
                    failure {
                            h.add(
                                SyntheticPdf(
                                    contentBytes = ImportLimits.MAX_FILE_BYTES,
                                    unknown = true,
                                )
                            )
                        }
                        .code,
                )
                assertTrue(h.repo.state.value.documents.isEmpty())
                assertTrue(h.storage.staging.listFiles()!!.isEmpty())
                assertEquals(
                    FailureCode.TooLarge,
                    failure { h.add(*(0..10).map { SyntheticPdf() }.toTypedArray()) }.code,
                )
                assertEquals(
                    FailureCode.TooLarge,
                    failure {
                            h.add(
                                *(0..3)
                                    .map { SyntheticPdf(contentBytes = 90L * 1024 * 1024) }
                                    .toTypedArray()
                            )
                        }
                        .code,
                )
            } finally {
                h.dispose()
            }
        }
}
