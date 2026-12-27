package com.vault.feature.adddocument

import android.content.ContentResolver
import android.net.Uri
import com.vault.core.common.*
import com.vault.core.model.OTHER_COLLECTION_ID
import com.vault.data.repository.PersistentVaultRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class PdfImportCoordinator(
    private val repository: PersistentVaultRepository,
    private val resolver: ContentResolver,
    private val scope: CoroutineScope,
) {
    private val mutable = MutableStateFlow(ImportState())
    val state = mutable.asStateFlow()
    private var sources: List<PdfSource> = emptyList()
    private var job: Job? = null

    private var revoked = false

    fun revoke() {
        revoked = true
        job?.cancel()
        sources = emptyList()
        mutable.value = ImportState()
    }

    fun suspendAccess() {
        if (
            revoked ||
                state.value.phase !in
                    setOf(
                        ImportPhase.Selecting,
                        ImportPhase.Organize,
                        ImportPhase.Preparing,
                        ImportPhase.Reading,
                        ImportPhase.Saving,
                        ImportPhase.Duplicates,
                        ImportPhase.Finalizing,
                    )
        )
            return
        val active = job
        val prepared = state.value.prepared
        active?.cancel()
        sources = emptyList()
        mutable.value =
            ImportState(
                ImportPhase.Failed,
                error =
                    "Access was paused. Check Library for completed documents, then choose the PDF again.",
            )
        scope.launch {
            active?.join()
            if (prepared != null) runCatching { repository.cancelImport(prepared.batchId) }
        }
    }

    private fun authorize() {
        check(!revoked)
        repository.permit.check()
    }

    fun select(uris: List<Uri>, parent: String = OTHER_COLLECTION_ID) {
        authorize()
        if (state.value.busy || state.value.phase == ImportPhase.Duplicates) return
        mutable.value = ImportState(ImportPhase.Selecting, suggestedParent = parent)
        job =
            scope.launch {
                try {
                    if (uris.size > ImportLimits.MAX_FILES) throw VaultFailure(FailureCode.TooLarge)
                    sources =
                        withContext(Dispatchers.IO) {
                            uris.distinct().map { ContentUriSource.inspect(resolver, it) }
                        }
                    authorize()
                    mutable.value =
                        ImportState(
                            ImportPhase.Organize,
                            sources.map {
                                SelectedPdf(it.selectionId, it.filename, it.reportedSize)
                            },
                            parent,
                        )
                } catch (e: Exception) {
                    fail(e)
                }
            }
    }

    fun submit(options: ImportOptions) {
        authorize()
        if (state.value.phase !in listOf(ImportPhase.Organize, ImportPhase.Failed)) return
        val initial = state.value
        mutable.value = initial.copy(phase = ImportPhase.Preparing, error = null)
        job =
            scope.launch {
                try {
                    val prepared =
                        repository.prepareImport(sources, options) { index, bytes, total ->
                            authorize()
                            mutable.value =
                                initial.copy(
                                    phase = ImportPhase.Saving,
                                    fileIndex = index,
                                    bytesRead = bytes,
                                    totalBytes = total,
                                )
                        }
                    authorize()
                    if (prepared.duplicates.isNotEmpty())
                        mutable.value =
                            initial.copy(phase = ImportPhase.Duplicates, prepared = prepared)
                    else finalize(prepared, emptySet())
                } catch (e: Exception) {
                    fail(e)
                }
            }
    }

    fun resolve(keepIds: Set<String>) {
        authorize()
        val prepared = state.value.prepared ?: return
        if (state.value.phase != ImportPhase.Duplicates) return
        mutable.value = state.value.copy(phase = ImportPhase.Finalizing)
        job =
            scope.launch {
                try {
                    finalize(prepared, keepIds)
                } catch (e: Exception) {
                    fail(e)
                }
            }
    }

    private suspend fun finalize(prepared: PreparedImport, keepIds: Set<String>) {
        mutable.value = state.value.copy(phase = ImportPhase.Finalizing)
        val ids = repository.commitImport(prepared, keepIds)
        authorize()
        mutable.value =
            state.value.copy(phase = ImportPhase.Complete, completedIds = ids, prepared = null)
        sources = emptyList()
    }

    fun cancel(): Boolean {
        if (state.value.phase == ImportPhase.Finalizing) return false
        if (state.value.phase == ImportPhase.Complete) {
            reset()
            return true
        }
        if (state.value.phase == ImportPhase.Cancelling) return true
        val active = job
        val prepared = state.value.prepared
        mutable.value = state.value.copy(phase = ImportPhase.Cancelling)
        active?.cancel()
        scope.launch {
            active?.join()
            if (prepared != null) repository.cancelImport(prepared.batchId)
            if (job === active) {
                sources = emptyList()
                mutable.value = ImportState(ImportPhase.Cancelled)
            }
        }
        return true
    }

    fun reset() {
        if (!state.value.busy && state.value.phase != ImportPhase.Duplicates) {
            sources = emptyList()
            mutable.value = ImportState()
        }
    }

    private fun fail(error: Exception) {
        if (revoked || !repository.permit.isAuthorized()) return
        if (error is CancellationException && state.value.phase == ImportPhase.Cancelling) return
        mutable.value =
            state.value.copy(
                phase =
                    if (error is CancellationException) ImportPhase.Cancelled
                    else ImportPhase.Failed,
                error =
                    when (error) {
                        is VaultFailure -> error.code.description
                        is CancellationException -> FailureCode.Cancelled.description
                        else -> FailureCode.StorageUnavailable.description
                    },
            )
    }
}
