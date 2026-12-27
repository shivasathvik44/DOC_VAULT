package com.vault.feature.document.renderer

import android.content.*
import android.graphics.Bitmap
import android.os.*
import androidx.core.graphics.createBitmap
import com.vault.core.security.AuthenticatedDocumentSource
import java.io.Closeable
import java.io.DataInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*

class PdfProblem(val reason: String) : Exception(reason)

data class PageSize(val width: Int, val height: Int) {
    val aspect
        get() = width.toFloat() / height
}

/** Owns one isolated parser, one authenticated source and all outstanding IPC pipes. */
class PdfRenderSession
private constructor(private val context: Context, private val source: AuthenticatedDocumentSource) :
    Closeable {
    private val closed = AtomicBoolean()
    private val pipes = ConcurrentHashMap.newKeySet<ParcelFileDescriptor>()
    private val bindingLock = Any()
    private var bindingContinuation: CancellableContinuation<IPdfRenderer>? = null
    private var bound = false
    private var connection: ServiceConnection? = null
    private var remote: IPdfRenderer? = null
    @Volatile
    var disconnected = false
        private set

    var pages: Int = 0
        private set

    var passwordUsed = false
        private set

    var authenticationMs: Long = 0
    val serviceIdentity: Bundle
        get() = remote?.isolation() ?: Bundle()

    private suspend fun bind(): IPdfRenderer =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val conn =
                    object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                            if (closed.get() || !source.permit.isAuthorized()) {
                                continuation.cancel()
                                return
                            }
                            bindingContinuation = null
                            val api = IPdfRenderer.Stub.asInterface(binder)
                            remote = api
                            if (continuation.isActive) continuation.resume(api)
                        }

                        override fun onServiceDisconnected(name: ComponentName) {
                            disconnected = true
                            source.close()
                            pipes.forEach {
                                try {
                                    it.close()
                                } catch (_: Exception) {}
                            }
                        }

                        override fun onNullBinding(name: ComponentName) {
                            if (continuation.isActive)
                                continuation.resumeWithException(PdfProblem("unavailable"))
                        }

                        override fun onBindingDied(name: ComponentName) {
                            onServiceDisconnected(name)
                            if (continuation.isActive)
                                continuation.resumeWithException(PdfProblem("disconnected"))
                        }
                    }
                synchronized(bindingLock) {
                    checkOpen()
                    bindingContinuation = continuation
                    connection = conn
                    val intent = Intent(context, IsolatedPdfRenderService::class.java)
                    bound =
                        if (Build.VERSION.SDK_INT >= 29)
                            context.bindIsolatedService(
                                intent,
                                Context.BIND_AUTO_CREATE,
                                java.util.UUID.randomUUID().toString().replace("-", ""),
                                context.mainExecutor,
                                conn,
                            )
                        else context.bindService(intent, conn, Context.BIND_AUTO_CREATE)
                    if (!bound && continuation.isActive)
                        continuation.resumeWithException(PdfProblem("unavailable"))
                }
                continuation.invokeOnCancellation { close() }
            }
        }

    suspend fun pageSize(page: Int): PageSize =
        withContext(Dispatchers.IO) {
            checkOpen()
            val size = remote!!.pageSize(page)
            if (size.size != 2 || size.any { it !in 1..14400 }) throw PdfProblem("dimensions")
            checkOpen()
            PageSize(size[0], size[1])
        }

    suspend fun render(
        page: Int,
        width: Int,
        height: Int,
        crop: FloatArray = floatArrayOf(0f, 0f, 1f, 1f),
    ): Bitmap =
        withContext(Dispatchers.IO) {
            checkOpen()
            if (width !in 1..4096 || height !in 1..4096 || width.toLong() * height > 4_000_000)
                throw PdfProblem("memory")
            val pipe =
                remote!!.render(page, width, height, crop[0], crop[1], crop[2], crop[3])
                    ?: throw PdfProblem("render")
            pipes += pipe
            var bitmap: Bitmap? = null
            try {
                DataInputStream(ParcelFileDescriptor.AutoCloseInputStream(pipe)).use { input ->
                    if (input.readInt() != width || input.readInt() != height)
                        throw PdfProblem("render")
                    bitmap = createBitmap(width, height)
                    val row = ByteArray(width * 4)
                    val pixels = IntArray(width)
                    for (y in 0 until height) {
                        currentCoroutineContext().ensureActive()
                        input.readFully(row)
                        java.nio.ByteBuffer.wrap(row).asIntBuffer().get(pixels)
                        bitmap!!.setPixels(pixels, 0, width, 0, y, width, 1)
                    }
                    pipe.checkError()
                    row.fill(0)
                    pixels.fill(0)
                }
                checkOpen()
                bitmap!!
            } catch (e: Throwable) {
                bitmap?.recycle()
                if (source.failed) throw PdfProblem("authentication")
                throw e
            } finally {
                pipes -= pipe
                try {
                    pipe.close()
                } catch (_: Exception) {}
            }
        }

    private fun checkOpen() {
        source.permit.check()
        if (source.failed) throw PdfProblem("authentication")
        if (closed.get() || disconnected) throw PdfProblem("disconnected")
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        source.permit.forget(this)
        pipes.forEach {
            try {
                it.close()
            } catch (_: Exception) {}
        }
        pipes.clear()
        source.close()
        synchronized(bindingLock) {
            bindingContinuation?.cancel()
            bindingContinuation = null
            if (bound) {
                bound = false
                connection?.let { runCatching { context.unbindService(it) } }
            }
            connection = null
        }
        remote = null
    }

    companion object {
        suspend fun open(
            context: Context,
            source: AuthenticatedDocumentSource,
            password: String? = null,
        ): PdfRenderSession {
            val session = PdfRenderSession(context.applicationContext, source)
            try {
                source.permit.track(session)
                val api = withTimeout(10000) { session.bind() }
                val result =
                    withContext(Dispatchers.IO) {
                        source.descriptor(context).use { api.open(it, password) }
                    }
                if (source.failed) throw PdfProblem("authentication")
                val status = result.getString("status")
                if (status != "ready") throw PdfProblem(status ?: "unavailable")
                session.pages =
                    result.getInt("pages").also { if (it !in 1..10000) throw PdfProblem("limits") }
                session.passwordUsed = password != null
                session.checkOpen()
                return session
            } catch (e: Throwable) {
                session.close()
                throw e
            }
        }
    }
}
