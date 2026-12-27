package com.vault

import android.app.Application
import android.os.SystemClock
import androidx.core.content.edit
import com.vault.core.auth.*
import com.vault.core.security.KeyManager
import com.vault.data.local.VaultDatabase
import com.vault.data.repository.PersistentVaultRepository
import com.vault.data.storage.DocumentStorage
import com.vault.feature.document.viewer.PdfMemoryPressure
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

open class VaultApplication : Application() {
    val sessions = SessionCoordinator(SystemClock::elapsedRealtime)
    val securityPreferences by lazy { getSharedPreferences("vault.security", MODE_PRIVATE) }
    private val housekeeping = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val storageLifetime = Mutex()
    private var slot: RepositorySlot? = null
    private var retiring: Job? = null
    private var expiry: Job? = null

    class PrivateUiState(val permit: SessionPermit) : androidx.lifecycle.ViewModelStoreOwner {
        override val viewModelStore = androidx.lifecycle.ViewModelStore()
        var saved: Map<String, List<Any?>>? = null
        var registry: androidx.compose.runtime.saveable.SaveableStateRegistry? = null
        var rootModel: com.vault.core.navigation.VaultViewModel? = null
    }

    private var privateUiState: PrivateUiState? = null

    fun privateUi(): PrivateUiState {
        val permit = sessions.current()
        return synchronized(this) {
            permit.check()
            privateUiState?.takeIf { it.permit === permit }
                ?: PrivateUiState(permit).also { privateUiState = it }
        }
    }

    fun capturePrivateUiState() {
        val ui = synchronized(this) { privateUiState }
        if (ui?.permit?.isValid() == true) {
            ui.registry?.let { ui.saved = it.performSave() }
            ui.rootModel?.suspendImportAccess()
        }
    }

    private class RepositorySlot(val permit: SessionPermit, val scope: CoroutineScope) {
        lateinit var result: Deferred<PersistentVaultRepository>
        @Volatile var instance: PersistentVaultRepository? = null
    }

    override fun onCreate() {
        super.onCreate()
        sessions.timeout =
            runCatching {
                    LockTimeout.valueOf(
                        securityPreferences.getString("timeout", null) ?: "Immediately"
                    )
                }
                .getOrDefault(LockTimeout.Immediately)
        sessions.onRevoke = {
            PdfMemoryPressure.clear()
            synchronized(this) {
                val oldUi = privateUiState
                privateUiState = null
                oldUi?.saved = null
                oldUi?.registry = null
                oldUi?.rootModel = null
                if (oldUi != null) {
                    val main = android.os.Handler(android.os.Looper.getMainLooper())
                    if (android.os.Looper.myLooper() == main.looper) oldUi.viewModelStore.clear()
                    else main.post { oldUi.viewModelStore.clear() }
                }
                val previous = slot
                slot = null
                previous?.instance?.revoke()
                previous?.scope?.cancel()
                if (previous != null)
                    retiring =
                        housekeeping.launch {
                            previous.result.join()
                            storageLifetime.withLock { previous.instance?.close() }
                        }
            }
        }
    }

    val repository: Deferred<PersistentVaultRepository>
        get() {
            val permit = sessions.current()
            return synchronized(this) {
                permit.check()
                slot
                    ?.takeIf { it.permit === permit && !it.result.isCancelled }
                    ?.let {
                        return it.result
                    }
                val retirement = retiring
                val next = RepositorySlot(permit, CoroutineScope(SupervisorJob() + Dispatchers.IO))
                next.result =
                    next.scope.async(start = CoroutineStart.LAZY) {
                        retirement?.join()
                        storageLifetime.withLock {
                            permit.check()
                            val root = File(noBackupFilesDir, "vault").apply { mkdirs() }
                            val repo =
                                PersistentVaultRepository(
                                    VaultDatabase.open(this@VaultApplication, root),
                                    DocumentStorage(root),
                                    KeyManager(),
                                    next.scope,
                                    permit,
                                )
                            next.instance = repo
                            try {
                                repo.initialize()
                                permit.check()
                                repo
                            } catch (e: Throwable) {
                                withContext(NonCancellable) {
                                    repo.revoke()
                                    repo.close()
                                }
                                throw e
                            }
                        }
                    }
                slot = next
                next.result.start()
                next.result
            }
        }

    open fun createAuthenticator(
        host: MainActivity,
        launcher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>,
    ): DeviceAuthenticator = AndroidAuthenticator(host, sessions, launcher)

    /** Tests override only in androidTest's replacement Application, never the normal APK. */
    open fun onAuthenticationHostReady(host: MainActivity) {}

    fun setTimeout(value: LockTimeout): Boolean {
        val permit = sessions.current()
        if (SystemClock.elapsedRealtime() - permit.authenticatedAt > 30_000) return false
        return permit.deliver {
            securityPreferences.edit { putString("timeout", value.name) }
            sessions.timeout = value
            true
        }
    }

    fun scheduleExpiration(millis: Long) {
        expiry?.cancel()
        expiry =
            housekeeping.launch {
                delay(millis)
                sessions.expireBackground()
            }
    }

    fun background() {
        sessions.background()
        scheduleExpiration(
            if (sessions.activeRequest() != null) 120_001 else sessions.timeout.millis + 20
        )
    }

    fun foreground() {
        expiry?.cancel()
        sessions.foreground()
        val existing =
            synchronized(this) {
                if (slot?.result?.isCancelled == true) {
                    privateUiState?.viewModelStore?.clear()
                    privateUiState = null
                }
                slot?.instance
            }
        if (existing?.permit?.isAuthorized() == true)
            housekeeping.launch { runCatching { existing.resumeSnapshot() } }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            PdfMemoryPressure.clear()
    }
}
