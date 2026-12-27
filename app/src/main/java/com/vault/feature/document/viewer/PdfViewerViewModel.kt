package com.vault.feature.document.viewer

import android.graphics.Bitmap
import androidx.lifecycle.*
import com.vault.VaultApplication
import com.vault.core.common.*
import com.vault.feature.document.renderer.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Passwords and pixels are intentionally absent from SavedStateHandle and persistent state. */
data class PdfViewerState(
    val phase: String = "paused",
    val problem: String? = null,
    val pages: Int = 0,
    val page: Int = 0,
    val generation: Int = 0,
    val passwordProtected: Boolean = false,
)

class PdfViewerViewModel(private val app: VaultApplication) : ViewModel() {
    private val mutable = MutableStateFlow(PdfViewerState())
    val state = mutable.asStateFlow()
    val cache = PdfPageCache()
    private val renders = Mutex()
    @Volatile private var session: PdfRenderSession? = null
    private var opening: Job? = null
    private var saving: Job? = null
    private var id = ""
    private var generation = 0
    private var page = 0

    fun open(documentId: String, restorePage: Int, password: CharArray? = null) {
        if (mutable.value.phase in listOf("verifying", "opening", "first") && password == null)
            return
        val resumePage =
            if (id == documentId && mutable.value.phase == "paused") page else restorePage
        release()
        id = documentId
        page = resumePage.coerceAtLeast(0)
        val epoch = ++generation
        mutable.value = PdfViewerState("verifying", page = page, generation = epoch)
        opening =
            viewModelScope.launch {
                var acquired: PdfRenderSession? = null
                try {
                    val repo = app.repository.await()
                    val source = repo.authenticatedSource(documentId)
                    mutable.value = mutable.value.copy(phase = "opening")
                    acquired = PdfRenderSession.open(app, source, password?.concatToString())
                    password?.fill('\u0000')
                    if (generation != epoch) {
                        acquired.close()
                        return@launch
                    }
                    session = acquired
                    page = page.coerceIn(0, acquired.pages - 1)
                    mutable.value =
                        mutable.value.copy(
                            phase = "first",
                            pages = acquired.pages,
                            page = page,
                            passwordProtected = acquired.passwordUsed,
                        )
                    val size = acquired.pageSize(page)
                    val width = minOf(768, (768 * size.aspect).toInt().coerceAtLeast(1))
                    val height = (width / size.aspect).toInt().coerceIn(1, 2048)
                    val image = acquired.render(page, width, height)
                    ensureActive()
                    if (generation != epoch) {
                        image.recycle()
                        return@launch
                    }
                    cache.put("$page:$width:$height:full", image)
                    repo.viewerProgress(id, page, acquired.pages)
                    mutable.value = mutable.value.copy(phase = "ready")
                    val running = acquired
                    launch {
                        while (isActive && generation == epoch) {
                            delay(150)
                            if (running.disconnected) {
                                running.close()
                                session = null
                                cache.clear()
                                mutable.value =
                                    mutable.value.copy(phase = "error", problem = "disconnected")
                                break
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    acquired?.close()
                    throw e
                } catch (e: Throwable) {
                    acquired?.close()
                    session = null
                    cache.clear()
                    if (generation == epoch)
                        mutable.value =
                            mutable.value.copy(
                                phase =
                                    if (e is PdfProblem && e.reason == "password") "password"
                                    else "error",
                                problem =
                                    when (e) {
                                        is PdfProblem ->
                                            if (e.reason == "password" && password != null)
                                                "password_rejected"
                                            else e.reason
                                        is VaultFailure -> e.code.name
                                        is OutOfMemoryError -> "memory"
                                        else -> "unavailable"
                                    },
                            )
                } finally {
                    password?.fill('\u0000')
                }
            }
    }

    suspend fun pageImage(index: Int, width: Int, crop: FloatArray): Pair<PageSize, Bitmap> =
        renders.withLock {
            val renderer = session ?: throw PdfProblem("disconnected")
            val epoch = generation
            val size = renderer.pageSize(index)
            var w = width.coerceIn(128, 2048)
            var h = (w / size.aspect).toInt().coerceAtLeast(1)
            if (h > 4096 || w.toLong() * h > 4_000_000) {
                val scale = minOf(4096f / h, kotlin.math.sqrt(4_000_000f / (w.toLong() * h)))
                w = (w * scale).toInt().coerceAtLeast(1)
                h = (h * scale).toInt().coerceAtLeast(1)
            }
            val key = "$index:$w:$h:${crop.joinToString() }"
            val image =
                cache.get(key)
                    ?: renderer.render(index, w, h, crop).also {
                        currentCoroutineContext().ensureActive()
                        if (epoch != generation) {
                            it.recycle()
                            throw CancellationException()
                        }
                        cache.put(key, it)
                    }
            size to image
        }

    fun visiblePage(index: Int) {
        if (mutable.value.phase != "ready" || index !in 0 until mutable.value.pages) return
        page = index
        mutable.value = mutable.value.copy(page = index)
        saving?.cancel()
        saving =
            viewModelScope.launch {
                delay(350)
                runCatching { app.repository.await().viewerProgress(id, index) }
            }
    }

    fun cover(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { app.repository.await().viewerProgress(id, cover = enabled) }
        }
    }

    fun pause() {
        if (id.isNotEmpty() && mutable.value.pages > 0)
            viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { app.repository.await().viewerProgress(id, page) }
                }
            }
        release()
        mutable.value = PdfViewerState("paused", page = page, generation = generation)
    }

    private fun release() {
        generation++
        opening?.cancel()
        opening = null
        saving?.cancel()
        val old = session
        session = null
        cache.clear()
        old?.close()
    }

    override fun onCleared() {
        release()
    }

    companion object {
        fun factory(app: VaultApplication) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PdfViewerViewModel(app) as T
            }
    }
}

fun pdfProblem(reason: String?): String =
    when (reason) {
        "password" -> "A PDF password is required, or this security scheme is unsupported."
        "protected_unsupported" ->
            "This Android PDF engine cannot open this document's password protection. The encrypted original is preserved."
        "invalid" ->
            "The PDF could not be parsed. It may be malformed or unsupported. The stored original is preserved."
        "limits",
        "dimensions" -> "This document exceeds the supported page count or page dimensions."
        "memory" -> "This page needs more rendering memory than Vault can safely allocate."
        "disconnected" -> "The isolated PDF renderer disconnected. Retry opens a fresh session."
        "authentication",
        "Integrity",
        "InvalidFormat" ->
            "Document authentication failed. No document bytes were passed to the renderer."
        "MissingKey",
        "KeyInvalidated",
        "KeyUnavailable" ->
            "A required encryption key is unavailable. Existing documents are preserved."
        else -> "The document renderer is unavailable. Retry or view document information."
    }
