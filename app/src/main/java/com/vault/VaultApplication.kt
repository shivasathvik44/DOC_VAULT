package com.vault

import android.app.Application
import com.vault.core.security.KeyManager
import com.vault.data.local.VaultDatabase
import com.vault.data.repository.PersistentVaultRepository
import com.vault.data.storage.DocumentStorage
import java.io.File
import kotlinx.coroutines.*

class VaultApplication : Application() {
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            com.vault.feature.document.viewer.PdfMemoryPressure.clear()
    }

    private val storageScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy {
        storageScope.async {
            val root = File(noBackupFilesDir, "vault").apply { mkdirs() }
            PersistentVaultRepository(
                    VaultDatabase.open(this@VaultApplication, root),
                    DocumentStorage(root),
                    KeyManager(),
                    storageScope,
                )
                .also { it.initialize() }
        }
    }
}
