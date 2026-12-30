package com.vault

import android.app.KeyguardManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import com.vault.core.auth.*
import com.vault.feature.document.renderer.PdfRenderSession
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Run separately with the stock runner on a task-owned emulator with synthetic PIN 246810. */
@RunWith(AndroidJUnit4::class)
class Phase4SystemAuthTest {
    private val device
        get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    private val app
        get() =
            InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
                as VaultApplication

    private fun waitFor(predicate: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 30_000
        while (SystemClock.elapsedRealtime() < until) {
            if (predicate()) return
            Thread.sleep(100)
        }
        assertTrue(
            "Expected authentication state was not reached: ${app.sessions.state.value}",
            predicate(),
        )
    }

    private fun credentialButton() {
        device.wait(Until.findObject(By.text("Use device screen lock")), 10_000)!!.click()
        val input =
            device.wait(
                Until.findObject(
                    By.res(
                        java.util.regex.Pattern.compile(
                            "com\\.android\\.systemui:id/(lockPassword|compose_credential_view)"
                        )
                    )
                ),
                15000,
            )
                ?: device.wait(
                    Until.findObject(By.res("com.android.settings", "password_entry")),
                    5000,
                )
        assertNotNull(
            "Real Android credential input must be visible before sending Back or keys",
            input,
        )
        if (input!!.resourceName?.endsWith("compose_credential_view") != true) input.click()
        device.waitForIdle()
    }

    private fun pin(value: String) {
        val enter = device.findObject(By.res("com.android.systemui", "key_enter"))
        if (enter != null && device.hasObject(By.pkg("com.android.systemui").text("1"))) {
            value.forEach { digit ->
                device.findObject(By.pkg("com.android.systemui").text(digit.toString())).click()
            }
            enter.click()
        } else {
            value.forEach { device.pressKeyCode(KeyEvent.KEYCODE_0 + (it - '0')) }
            device.pressEnter()
        }
    }

    private fun cancelCredential() {
        device.pressBack() // Android may first dismiss the credential IME.
        if (device.wait(Until.hasObject(By.res("com.android.systemui", "lockPassword")), 500))
            device.pressBack()
        waitFor { app.sessions.state.value.phase == AuthPhase.Locked }
    }

    @Test
    fun realScreenOffRevokesAndDeviceUnlockDoesNotAuthorizeVault() {
        org.junit.Assume.assumeFalse(app is TestVaultApplication)
        app.sessions.lock()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor { app.sessions.state.value.foreground }
            credentialButton()
            pin("246810")
            waitFor { app.sessions.state.value.phase == AuthPhase.Unlocked }
            val permit = app.sessions.current()
            device.sleep()
            waitFor { app.sessions.state.value.phase == AuthPhase.Locked }
            assertFalse(permit.isValid())
            device.wakeUp()
            device.pressMenu()
            device.swipe(540, 1600, 540, 500, 20)
            Thread.sleep(500)
            pin("246810")
            waitFor { !app.getSystemService(KeyguardManager::class.java).isKeyguardLocked }
            device.executeShellCommand("am start -n com.vault.prototype/com.vault.MainActivity")
            waitFor { app.sessions.state.value.foreground }
            assertEquals(AuthPhase.Locked, app.sessions.state.value.phase)
            assertTrue(device.wait(Until.hasObject(By.text("Your vault is locked")), 10000))
            println("PHASE4 real_screen_off_revocation_and_separate_app_gate=true")
        }
    }

    @Test
    fun genuineEnrolledEmulatorBiometricUnlocksOnlyCurrentRequest() {
        org.junit.Assume.assumeFalse(app is TestVaultApplication)
        org.junit.Assume.assumeTrue(
            androidx.biometric.BiometricManager.from(app)
                .canAuthenticate(
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
                ) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
        )
        app.sessions.lock()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor { app.sessions.state.value.foreground }
            scenario.onActivity { it.authenticate(false) }
            waitFor { app.sessions.state.value.phase == AuthPhase.Authenticating }
            Thread.sleep(1000)
            InstrumentationRegistry.getInstrumentation()
                .sendStatus(
                    2,
                    android.os.Bundle().apply {
                        putString("stream", "PHASE4_READY_FOR_EMULATOR_FINGERPRINT\n")
                    },
                )
            waitFor { app.sessions.state.value.phase == AuthPhase.Unlocked }
            assertTrue(app.sessions.current().isAuthorized())
            println("PHASE4 genuine_android_emulated_enrolled_strong_biometric=true")
            scenario.onActivity { it.lockVault() }
            assertEquals(AuthPhase.Locked, app.sessions.state.value.phase)
        }
    }

    @Test
    fun realCredentialCancellationWrongPinUnlockAndUpgradePreservation() {
        org.junit.Assume.assumeFalse(app is TestVaultApplication)
        app.sessions.lock()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var activityTask = 0
            scenario.onActivity { activityTask = it.taskId }
            waitFor { app.sessions.state.value.foreground }
            assertEquals(AuthPhase.Locked, app.sessions.state.value.phase)
            assertTrue(device.wait(Until.hasObject(By.text("Your vault is locked")), 10_000))
            assertFalse(device.hasObject(By.text("UPGRADE_SYNTHETIC_PDF")))
            scenario.onActivity {
                assertTrue(
                    it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
                )
            }
            try {
                app.repository
                fail("Locked private initialization")
            } catch (_: AuthorizationExpired) {}
            credentialButton()
            cancelCredential()
            credentialButton()
            pin("135790")
            Thread.sleep(800)
            assertNotEquals(AuthPhase.Unlocked, app.sessions.state.value.phase)
            cancelCredential()
            val start = SystemClock.elapsedRealtime()
            credentialButton()
            pin("246810")
            waitFor {
                app.sessions.state.value.phase == AuthPhase.Unlocked &&
                    app.sessions.state.value.foreground
            }
            val authenticatedAt = app.sessions.current().authenticatedAt
            runBlocking { app.repository.await() }
            println(
                "PHASE4 post_auth_repository_ready_ms=${SystemClock.elapsedRealtime()-authenticatedAt}"
            )
            assertTrue(device.wait(Until.hasObject(By.text("Your wallet")), 15000))
            println(
                "PHASE4 post_auth_wallet_visible_ms=${SystemClock.elapsedRealtime()-authenticatedAt}"
            )
            println(
                "PHASE4 actual_credential_to_repository_ms=${SystemClock.elapsedRealtime()-start}"
            )
            val fixture = File(app.noBackupFilesDir, "phase4-upgrade-fixture.json")
            if (fixture.exists()) verifyUpgrade(JSONObject(fixture.readText()))
            val old = app.sessions.current()
            waitFor {
                device.executeShellCommand("dumpsys window displays").lineSequence().any {
                    it.contains("mCurrentFocus=") && it.contains("com.vault.MainActivity")
                }
            }
            assertTrue(
                device.wait(
                    Until.gone(By.res("com.android.systemui", "compose_credential_view")),
                    10000,
                )
            )
            device.executeShellCommand("input keyevent 187")
            waitFor {
                device.executeShellCommand("dumpsys window displays").lineSequence().any {
                    it.contains("mCurrentFocus=") && it.contains("launcher")
                }
            }
            val capture =
                File(
                    InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
                    "phase4-overview.png",
                )
            val captureAllowed = device.takeScreenshot(capture)
            if (!captureAllowed) capture.delete()
            println("PHASE4 instrumented_overview_capture_allowed=$captureAllowed")
            // Instrumentation retains RESUMED during Overview on API37. Normal-app OS
            // Overview is verified separately; explicitly stop this owned Activity here.
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            waitFor { app.sessions.state.value.phase == AuthPhase.Locked }
            assertFalse(old.isAuthorized())
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.adoptShellPermissionIdentity(
                "android.permission.REORDER_TASKS",
                "android.permission.START_ACTIVITIES_FROM_BACKGROUND",
            )
            try {
                app.getSystemService(android.app.ActivityManager::class.java)
                    .moveTaskToFront(activityTask, 0)
            } finally {
                automation.dropShellPermissionIdentity()
            }

            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            waitFor { app.sessions.state.value.foreground }
            assertTrue(device.wait(Until.hasObject(By.text("Your vault is locked")), 10_000))
            assertFalse(device.hasObject(By.text("UPGRADE_SYNTHETIC_PDF")))
        }
    }

    private fun verifyUpgrade(fixture: JSONObject) = runBlocking {
        val repo = app.repository.await()
        val id = fixture.getString("id")
        val doc = repo.state.value.document(id)!!
        assertEquals("UPGRADE_SYNTHETIC_PDF", doc.title)
        assertEquals(fixture.getString("child"), doc.parentCollectionId)
        assertEquals(
            fixture.getString("parent"),
            repo.state.value.collection(doc.parentCollectionId)?.parentCollectionId,
        )
        assertEquals(
            fixture.getJSONArray("order").let { a -> (0 until a.length()).map { a.getString(it) } },
            repo.state.value
                .pinned()
                .map { it.id }
                .filter { id ->
                    fixture.getJSONArray("order").let { a ->
                        (0 until a.length()).any { a.getString(it) == id }
                    }
                },
        )
        assertEquals(com.vault.core.model.ThemePreference.Dark, repo.state.value.preferences.theme)
        assertEquals(
            com.vault.core.model.LibraryLayout.List,
            repo.state.value.preferences.libraryLayout,
        )
        assertEquals(
            com.vault.core.model.AnimationPreference.Reduced,
            repo.state.value.preferences.animation,
        )
        val aliases =
            KeyStore.getInstance("AndroidKeyStore")
                .apply { load(null) }
                .aliases()
                .toList()
                .filter { it.startsWith("vault.v1.") }
                .sorted()
        assertEquals(
            fixture.getJSONArray("aliases").let { a ->
                (0 until a.length()).map { a.getString(it) }
            },
            aliases,
        )
        val hashes = fixture.getJSONObject("ciphertext")
        for (name in hashes.keys()) assertEquals(
            hashes.getString(name),
            hex(File(repo.storage.documents, name).readBytes()),
        )
        val source = repo.authenticatedSource(id)
        val original = ByteArray(source.length.toInt())
        assertEquals(original.size, source.read(0, original.size, original))
        assertEquals(fixture.getString("original"), hex(original))
        original.fill(0)
        val session = PdfRenderSession.open(app, source)
        val bitmap = session.render(0, 300, 400)
        assertFalse(bitmap.isRecycled)
        bitmap.recycle()
        session.close()
        println(
            "PHASE4_UPGRADE verified_keys_ciphertext_original_pdf_hierarchy_order_preferences_and_native_render=true"
        )
    }

    private fun hex(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
