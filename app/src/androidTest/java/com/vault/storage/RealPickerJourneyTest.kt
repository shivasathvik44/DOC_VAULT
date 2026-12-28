package com.vault.storage

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import com.vault.MainActivity
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/** Opens Android DocumentsUI and selects a synthetic PDF from a test-APK-only provider. */
@RunWith(AndroidJUnit4::class)
class RealPickerJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun systemPickerImportDetailsAndRecreationRemainOfflineAndPersistent() {
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Add document or collection")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Import PDF").performClick()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(
            device.wait(
                Until.hasObject(
                    By.pkg(
                        java.util.regex.Pattern.compile("com\\.(google\\.)?android\\.documentsui")
                    )
                ),
                10000,
            )
        )
        device.wait(Until.findObject(By.desc("Show roots")), 5000)?.click()
        device.wait(Until.hasObject(By.text("Open from")), 5000)
        device.findObjects(By.text("Vault Test PDFs")).lastOrNull()?.click()
        val selected = device.wait(Until.findObject(By.text("sample-a.pdf")), 10000)
        assertNotNull("Synthetic provider document must appear in the real system picker", selected)
        selected!!.click()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Continue import").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Continue import").performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Encrypt & import").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Encrypt & import").performScrollTo().performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnClick
        ) {
            it()
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("1 document imported").fetchSemanticsNodes().isNotEmpty() ||
                compose
                    .onAllNodesWithText("Some files already exist")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
        }
        if (
            compose
                .onAllNodesWithText("Some files already exist")
                .fetchSemanticsNodes()
                .isNotEmpty()
        ) {
            compose.onNodeWithText("Keep an independent copy").performClick()
            compose
                .onNodeWithText("Continue · skip unchecked duplicates")
                .performScrollTo()
                .performClick()
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("1 document imported").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Done").performClick()
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput("sample-a")
        compose
            .onAllNodes(hasText("sample-a") and !hasSetTextAction())
            .onLast()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Document information")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithContentDescription("Document information").performClick()
        compose.onNodeWithText("Stored document").assertExists()
        compose.onNodeWithText("Original filename").assertExists()
        compose.onNodeWithText("sample-a.pdf").assertExists()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Stored document").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("sample-a.pdf").assertExists()
    }

    @Test
    fun multiplePickerCommitsTwoIndependentCopiesAsOneBatch() {
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Add document or collection")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        var repository =
            kotlinx.coroutines.runBlocking {
                (compose.activity.application as com.vault.VaultApplication).repository.await()
            }
        val before = repository.state.value.documents.size
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Import multiple PDFs").performClick()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.findObject(By.desc("Show roots")), 5000)?.click()
        device.wait(Until.hasObject(By.text("Open from")), 5000)
        device.findObjects(By.text("Vault Test PDFs")).lastOrNull()?.click()
        val first = device.wait(Until.findObject(By.text("sample-a.pdf")), 10000)
        assertNotNull(first)
        first!!.longClick()
        device.wait(Until.findObject(By.text("sample-b.pdf")), 5000)!!.click()
        val accept =
            device.wait(
                Until.findObject(
                    By.res(java.util.regex.Pattern.compile(".*:id/action_menu_select"))
                ),
                5000,
            ) ?: device.findObject(By.text("OPEN")) ?: device.findObject(By.text("Open"))
        assertNotNull("System picker must offer the multiple-selection action", accept)
        accept!!.click()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Continue import").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(repository.permit.isAuthorized())
        assertTrue(repository.state.value.documents.isEmpty())
        repository =
            kotlinx.coroutines.runBlocking {
                (compose.activity.application as com.vault.VaultApplication).repository.await()
            }
        compose.onNodeWithText("Continue import").performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Encrypt & import").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Encrypt & import").performScrollTo().performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnClick
        ) {
            it()
            Unit
        }
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithText("Some files already exist")
                .fetchSemanticsNodes()
                .isNotEmpty() ||
                compose
                    .onAllNodesWithText("2 documents imported")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
        }
        if (
            compose
                .onAllNodesWithText("Some files already exist")
                .fetchSemanticsNodes()
                .isNotEmpty()
        ) {
            val copies = compose.onAllNodesWithText("Keep an independent copy")
            repeat(copies.fetchSemanticsNodes().size) { copies[it].performClick() }
            compose
                .onNodeWithText("Continue · skip unchecked duplicates")
                .performScrollTo()
                .performClick()
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("2 documents imported").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(before + 2, repository.state.value.documents.size)
    }

    @Test
    fun cancellingAReadingImportRollsBackAndPreservesExistingDocuments() {
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Add document or collection")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        var repository =
            kotlinx.coroutines.runBlocking {
                (compose.activity.application as com.vault.VaultApplication).repository.await()
            }
        val before = repository.state.value.documents.size
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Import PDF").performClick()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.findObject(By.desc("Show roots")), 5000)?.click()
        device.wait(Until.hasObject(By.text("Open from")), 5000)
        device.findObjects(By.text("Vault Test PDFs")).lastOrNull()?.click()
        val slow = device.wait(Until.findObject(By.text("sample-slow.pdf")), 10000)
        assertNotNull(slow)
        slow!!.click()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Continue import").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(repository.permit.isAuthorized())
        assertTrue(repository.state.value.documents.isEmpty())
        repository =
            kotlinx.coroutines.runBlocking {
                (compose.activity.application as com.vault.VaultApplication).repository.await()
            }
        compose.onNodeWithText("Continue import").performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Encrypt & import").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Encrypt & import").performScrollTo().performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnClick
        ) {
            it()
            Unit
        }
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithText("Reading, encrypting and verifying document 1 of 1")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("Cancel import").performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnClick
        ) {
            it()
            Unit
        }
        compose.waitUntil(15000) {
            kotlinx.coroutines.runBlocking {
                repository.database.dao().documents().none {
                    it.state in setOf("Importing", "Committing")
                }
            }
        }
        assertEquals(before, repository.state.value.documents.size)
        assertTrue(repository.storage.staging.listFiles()!!.isEmpty())
    }

    @Test
    fun cancellingTheSystemPickerDoesNotImportAnything() {
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Add document or collection")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        var repository =
            kotlinx.coroutines.runBlocking {
                (compose.activity.application as com.vault.VaultApplication).repository.await()
            }
        val before = repository.state.value.documents.size
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Import PDF").performClick()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(
            device.wait(
                Until.hasObject(
                    By.pkg(
                        java.util.regex.Pattern.compile("com\\.(google\\.)?android\\.documentsui")
                    )
                ),
                10000,
            )
        )
        repeat(3) {
            if (device.currentPackageName?.endsWith(".documentsui") == true) device.pressBack()
        }
        compose.waitUntil(10000) {
            compose
                .onAllNodesWithContentDescription("Add document or collection")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertFalse(repository.permit.isAuthorized())
        assertTrue(repository.state.value.documents.isEmpty())
        repository =
            kotlinx.coroutines.runBlocking {
                (compose.activity.application as com.vault.VaultApplication).repository.await()
            }
        assertEquals(before, repository.state.value.documents.size)
    }
}
