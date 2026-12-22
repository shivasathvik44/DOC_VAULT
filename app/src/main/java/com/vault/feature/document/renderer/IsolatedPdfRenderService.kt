package com.vault.feature.document.renderer

import android.app.Service
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.*
import android.os.*
import androidx.core.graphics.createBitmap
import java.io.DataOutputStream
import java.util.concurrent.Executors

/** No repository, Keystore operations, paths or file IO other than the granted descriptor. */
class IsolatedPdfRenderService : Service() {
    private val lock = Any()
    private var renderer: PdfRenderer? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val binder =
        object : IPdfRenderer.Stub() {
            override fun open(source: ParcelFileDescriptor, password: String?): Bundle =
                synchronized(lock) {
                    val result = Bundle()
                    try {
                        renderer?.close()
                        renderer = null
                        val pdf =
                            if (Build.VERSION.SDK_INT >= 35)
                                PdfRenderer(
                                    source,
                                    LoadParams.Builder()
                                        .apply { if (password != null) setPassword(password) }
                                        .build(),
                                )
                            else PdfRenderer(source)
                        val count = pdf.pageCount
                        if (count !in 1..10000) {
                            pdf.close()
                            result.putString("status", "limits")
                        } else {
                            renderer = pdf
                            result.putString("status", "ready")
                            result.putInt("pages", count)
                        }
                    } catch (_: SecurityException) {
                        source.close()
                        result.putString(
                            "status",
                            if (Build.VERSION.SDK_INT >= 35) "password" else "protected_unsupported",
                        )
                    } catch (_: OutOfMemoryError) {
                        source.close()
                        result.putString("status", "memory")
                    } catch (_: Exception) {
                        source.close()
                        result.putString("status", "invalid")
                    }
                    result
                }

            override fun pageSize(page: Int): IntArray =
                synchronized(lock) {
                    val pdf = renderer ?: return intArrayOf()
                    if (page !in 0 until pdf.pageCount) return intArrayOf()
                    try {
                        pdf.openPage(page).use { intArrayOf(it.width, it.height) }
                    } catch (_: Exception) {
                        intArrayOf()
                    }
                }

            override fun render(
                page: Int,
                width: Int,
                height: Int,
                left: Float,
                top: Float,
                right: Float,
                bottom: Float,
            ): ParcelFileDescriptor {
                require(
                    width in 1..4096 && height in 1..4096 && width.toLong() * height <= 4_000_000
                )
                require(
                    listOf(left, top, right, bottom).all { it.isFinite() } &&
                        left >= 0 &&
                        top >= 0 &&
                        right <= 1 &&
                        bottom <= 1 &&
                        right > left &&
                        bottom > top
                )
                val pipe = ParcelFileDescriptor.createReliablePipe()
                worker.execute {
                    var bitmap: Bitmap? = null
                    try {
                        synchronized(lock) {
                            val pdf = renderer ?: error("closed")
                            require(page in 0 until pdf.pageCount)
                            pdf.openPage(page).use { source ->
                                require(source.width in 1..14400 && source.height in 1..14400)
                                bitmap = createBitmap(width, height)
                                bitmap!!.eraseColor(Color.WHITE)
                                val sx = width / (source.width.toFloat() * (right - left))
                                val sy = height / (source.height.toFloat() * (bottom - top))
                                val matrix =
                                    Matrix().apply {
                                        setScale(sx, sy)
                                        postTranslate(
                                            -left * source.width * sx,
                                            -top * source.height * sy,
                                        )
                                    }
                                source.render(
                                    bitmap!!,
                                    null,
                                    matrix,
                                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                                )
                            }
                        }
                        DataOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])).use {
                            out ->
                            out.writeInt(width)
                            out.writeInt(height)
                            val pixels = IntArray(width)
                            val bytes = java.nio.ByteBuffer.allocate(width * 4)
                            for (y in 0 until height) {
                                bitmap!!.getPixels(pixels, 0, width, 0, y, width, 1)
                                bytes.clear()
                                bytes.asIntBuffer().put(pixels)
                                out.write(bytes.array())
                            }
                            pixels.fill(0)
                            bytes.array().fill(0)
                        }
                    } catch (_: Throwable) {
                        try {
                            pipe[1].closeWithError("Page rendering unavailable")
                        } catch (_: Exception) {}
                    } finally {
                        bitmap?.recycle()
                    }
                }
                return pipe[0]
            }

            override fun isolation() =
                Bundle().apply {
                    putInt("uid", Process.myUid())
                    putInt("pid", Process.myPid())
                    putLong("pssKb", Debug.getPss())
                    putLong(
                        "peakRssKb",
                        try {
                            java.io.File("/proc/self/status").useLines { lines ->
                                lines
                                    .firstOrNull { it.startsWith("VmHWM:") }
                                    ?.filter { it.isDigit() }
                                    ?.toLongOrNull() ?: -1
                            }
                        } catch (_: Exception) {
                            -1
                        },
                    )
                    putBoolean(
                        "privateStorageReadable",
                        java.io.File(applicationInfo.dataDir, "no_backup/vault/vault.db").canRead(),
                    )
                }
        }

    override fun onBind(intent: Intent) = binder

    // Dispose the native parser process even if a native operation is stalled.
    override fun onUnbind(intent: Intent): Boolean {
        Process.killProcess(Process.myPid())
        return false
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
