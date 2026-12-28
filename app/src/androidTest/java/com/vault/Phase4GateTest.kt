package com.vault

import android.os.Bundle
import android.os.Parcel
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.core.auth.*
import com.vault.feature.adddocument.ImportOptions
import com.vault.storage.BytesPdf
import com.vault.storage.containsSequence
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase4GateTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun repeatedLockUnlockDropsEveryOldCapability() {
        val app = compose.activity.application as VaultApplication
        val fdBefore = java.io.File("/proc/self/fd").list().orEmpty().size
        val started = android.os.SystemClock.elapsedRealtime()
        repeat(8) {
            val old = app.sessions.current()
            runBlocking { app.repository.await() }
            compose.activityRule.scenario.onActivity { host -> host.lockVault() }
            assertFalse(old.isValid())
            compose.activityRule.scenario.onActivity { host -> host.authenticate(false) }
            runBlocking { app.repository.await() }
            assertNotEquals(old.generation, app.sessions.current().generation)
        }
        compose.activityRule.scenario.onActivity { host -> host.lockVault() }
        val fdAfter = java.io.File("/proc/self/fd").list().orEmpty().size
        println(
            "PHASE4 repeated_fake_auth_cycles=8 elapsed_ms=${android.os.SystemClock.elapsedRealtime()-started} fd_before=$fdBefore fd_after=$fdAfter pss_kib=${android.os.Debug.getPss()}"
        )
    }

    @Test
    fun backgroundGraceSuspendsAccessButCannotReuseClosedResources() {
        val app = compose.activity.application as VaultApplication
        app.sessions.timeout = LockTimeout.Seconds30
        val permit = app.sessions.current()
        var closed = false
        permit.track(java.io.Closeable { closed = true })
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        assertTrue(closed)
        assertFalse(permit.isAuthorized())
        assertTrue(permit.isValid())
        try {
            app.repository
            fail("Background repository access accepted")
        } catch (_: AuthorizationExpired) {}
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        assertSame(permit, app.sessions.current())
        compose.activityRule.scenario.onActivity { it.lockVault() }
        assertFalse(permit.isValid())
        app.sessions.timeout = LockTimeout.Immediately
    }

    @Test
    fun manualLockRemovesPrivateTreeAndSavedState() {
        val app = compose.activity.application as VaultApplication
        val title = "SYNTHETIC_PHASE4_PRIVATE_TITLE"
        runBlocking {
            val repo = app.repository.await()
            val p =
                repo.prepareImport(
                    listOf(BytesPdf("%PDF-1.7\nphase4_private".toByteArray())),
                    ImportOptions(title, pin = true),
                ) { _, _, _ ->
                }
            repo.commitImport(p, p.duplicates.map { it.documentId }.toSet())
        }
        compose.waitUntil(15_000) {
            compose
                .onAllNodesWithContentDescription("Search all documents and collections")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput(title)
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        val permit = app.sessions.current()
        val lockStarted = android.os.SystemClock.elapsedRealtime()
        compose.activityRule.scenario.onActivity { it.lockVault() }
        compose.waitForIdle()
        compose.onNodeWithText("Your vault is locked").assertExists()
        compose.onNodeWithText(title).assertDoesNotExist()
        println(
            "PHASE4 manual_lock_to_absent_private_tree_ms=${android.os.SystemClock.elapsedRealtime()-lockStarted}"
        )
        compose.onNodeWithTag("nav-wallet").assertDoesNotExist()
        compose.onNodeWithTag("nav-add-button").assertDoesNotExist()
        assertFalse(permit.isAuthorized())
        assertTrue(
            compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        )
        compose.onNodeWithText("Unlock Vault").performClick() // Test-only Android boundary double.
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("nav-wallet").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(app.sessions.current().generation != permit.generation)
        compose.activityRule.scenario.onActivity { it.lockVault() }
        compose.waitForIdle()
        compose.activityRule.scenario.onActivity { activity ->
            val bundle = Bundle()
            InstrumentationRegistry.getInstrumentation()
                .callActivityOnSaveInstanceState(activity, bundle)
            val parcel = Parcel.obtain()
            try {
                parcel.writeBundle(bundle)
                val bytes = parcel.marshall()
                assertFalse(bytes.containsSequence(title.toByteArray()))
                assertFalse(bytes.containsSequence(title.toByteArray(Charsets.UTF_16LE)))
            } finally {
                parcel.recycle()
            }
        }
    }
}
