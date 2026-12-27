package com.vault.core.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.vault.VaultApplication
import com.vault.core.common.*
import com.vault.core.model.*
import com.vault.data.mock.InMemoryVaultRepository
import com.vault.data.repository.PersistentVaultRepository
import com.vault.domain.repository.VaultRepository
import com.vault.feature.adddocument.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

class VaultViewModel(
    private val provided: VaultRepository? = null,
    private val application: VaultApplication? = null,
) : ViewModel() {
    private var repository: VaultRepository? = provided
    val isDemo = provided is InMemoryVaultRepository
    private val mutable =
        MutableStateFlow(
            provided?.state?.value ?: VaultSnapshot(runtimeStatus = RuntimeStatus.Loading)
        )
    val state = mutable.asStateFlow()
    private val feedback = Channel<String>(Channel.BUFFERED)
    val messages = feedback.receiveAsFlow()
    var importer: PdfImportCoordinator? = null
        private set

    private val importMutable = MutableStateFlow(ImportState())
    val importState = importMutable.asStateFlow()
    private val verifyingMutable = MutableStateFlow(false)
    val verifying = verifyingMutable.asStateFlow()

    fun inform(message: String) {
        feedback.trySend(message)
    }

    init {
        viewModelScope.launch {
            val repo =
                try {
                    provided ?: application!!.repository.await()
                } catch (error: Exception) {
                    mutable.value =
                        VaultSnapshot(
                            runtimeStatus = RuntimeStatus.Unavailable,
                            problem =
                                if (error is VaultFailure) error.code.description
                                else FailureCode.StorageUnavailable.description,
                        )
                    return@launch
                }
            repository = repo
            if (repo is PersistentVaultRepository && application != null) {
                importer = PdfImportCoordinator(repo, application.contentResolver, viewModelScope)
                launch { importer!!.state.collect { importMutable.value = it } }
            }
            repo.state.collect { mutable.value = it }
        }
    }

    /**
     * Returns acceptance, not a disk-commit result. Repository state/feedback reflect completion.
     */
    fun perform(success: String? = null, operation: suspend VaultRepository.() -> Unit): Boolean {
        if (state.value.runtimeStatus != RuntimeStatus.Ready) return false
        viewModelScope.launch { performAwait(success, operation) }
        return true
    }

    suspend fun performAwait(
        success: String? = null,
        operation: suspend VaultRepository.() -> Unit,
    ): Boolean {
        return try {
            val repo = repository ?: throw VaultFailure(FailureCode.StorageUnavailable)
            repo.operation()
            currentCoroutineContext().ensureActive()
            if (success != null) feedback.send(success)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            feedback.send(
                if (e is VaultFailure) e.code.description else FailureCode.InvalidChange.description
            )
            false
        }
    }

    fun reorder(id: String, offset: Int) {
        val ids = state.value.pinned().map { it.id }.toMutableList()
        val index = ids.indexOf(id)
        if (index < 0 || index + offset !in ids.indices) return
        ids.add(index + offset, ids.removeAt(index))
        perform { reorderWallet(ids) }
    }

    fun preference(transform: (AppPreferences) -> AppPreferences) {
        perform { updatePreferences(transform(state.value.preferences)) }
    }

    private var retrying = false

    fun retryOpen() {
        if (retrying) return
        retrying = true
        viewModelScope.launch {
            try {
                (repository as? PersistentVaultRepository)?.retryInitialization()
            } catch (_: com.vault.core.auth.AuthorizationExpired) {
                // Revocation owns navigation and feedback.
            } finally {
                retrying = false
            }
        }
    }

    fun verify(id: String) {
        if (verifyingMutable.value) return
        verifyingMutable.value = true
        viewModelScope.launch {
            try {
                (repository as? PersistentVaultRepository)?.verifyDocument(id)
                feedback.send("Integrity verified against the imported bytes")
            } catch (_: Exception) {
                feedback.send(FailureCode.Integrity.description)
            } finally {
                verifyingMutable.value = false
            }
        }
    }

    fun suspendImportAccess() {
        importer?.suspendAccess()
    }

    override fun onCleared() {
        importer?.revoke()
        importer = null
        repository = null
        mutable.value = VaultSnapshot(runtimeStatus = RuntimeStatus.Loading)
        importMutable.value = ImportState()
        feedback.close()
    }

    companion object {
        val Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                    extras: CreationExtras,
                ): T =
                    VaultViewModel(application = extras[APPLICATION_KEY] as VaultApplication) as T
            }
    }
}
