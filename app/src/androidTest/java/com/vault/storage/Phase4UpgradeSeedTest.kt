package com.vault.storage

import android.security.keystore.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.VaultApplication
import com.vault.core.model.*
import com.vault.feature.adddocument.ImportOptions
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

/** Execute with the standard runner against the saved 4.0 APK before installing Phase5. */
@RunWith(AndroidJUnit4::class)
class Phase4UpgradeSeedTest {
    @Test
    fun seedSyntheticUpgradeFixture() = runBlocking {
        val app =
            InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
                as VaultApplication
        org.junit.Assume.assumeTrue(
            app.packageManager.getPackageInfo(app.packageName, 0).versionName == "0.4.0"
        )
        val scenario =
            androidx.test.core.app.ActivityScenario.launch(com.vault.MainActivity::class.java)
        try {
            val repo = app.repository.await()
            val parent =
                repo.createCollection(
                    "UPGRADE_SYNTHETIC_PARENT",
                    "other",
                    VaultIcon.Folder,
                    CardColor.Sage,
                )
            val child =
                repo.createCollection(
                    "UPGRADE_SYNTHETIC_CHILD",
                    parent,
                    VaultIcon.Education,
                    CardColor.Terracotta,
                )
            val bytes =
                InstrumentationRegistry.getInstrumentation()
                    .context
                    .assets
                    .open("synthetic-viewer.pdf")
                    .use { it.readBytes() }
            val prepared =
                repo.prepareImport(
                    listOf(BytesPdf(bytes, filename = "upgrade-synthetic.pdf")),
                    ImportOptions("UPGRADE_SYNTHETIC_PDF", parentId = child, pin = true),
                ) { _, _, _ ->
                }
            val id =
                repo
                    .commitImport(prepared, prepared.duplicates.map { it.documentId }.toSet())
                    .single()
            val order = repo.state.value.pinned().map { it.id }.reversed()
            repo.reorderWallet(order)
            repo.updatePreferences(
                repo.state.value.preferences.copy(
                    theme = ThemePreference.Dark,
                    libraryLayout = LibraryLayout.List,
                    animation = AnimationPreference.Reduced,
                )
            )
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val aliases = keyStore.aliases().toList().filter { it.startsWith("vault.v1.") }.sorted()
            val manifest =
                JSONObject()
                    .put("fromVersion", "0.4.0")
                    .put("id", id)
                    .put("parent", parent)
                    .put("child", child)
                    .put("order", org.json.JSONArray(order))
                    .put("aliases", org.json.JSONArray(aliases))
                    .put("original", hex(bytes))
                    .put(
                        "ciphertext",
                        JSONObject().also { hashes ->
                            repo.storage.documents
                                .listFiles()
                                .orEmpty()
                                .filter { it.isFile }
                                .forEach { hashes.put(it.name, hex(it.readBytes())) }
                        },
                    )
            File(app.noBackupFilesDir, "phase4-upgrade-fixture.json").writeText(manifest.toString())
            println(
                "PHASE5_UPGRADE_SEED documents=${repo.state.value.documents.size} aliases=${aliases.size} schema=2"
            )
        } finally {
            scenario.close()
        }
    }

    private fun hex(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
