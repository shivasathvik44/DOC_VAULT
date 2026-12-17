package com.vault

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vault.core.navigation.VaultApp
import com.vault.core.navigation.VaultViewModel
import com.vault.data.mock.InMemoryVaultRepository
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real Compose journeys: shared state, nested navigation and fictional import. */
@RunWith(AndroidJUnit4::class)
class VaultJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun isolatedDemo() {
        compose.activityRule.scenario.onActivity { activity ->
            val demo =
                androidx.lifecycle
                    .ViewModelProvider(
                        activity,
                        object : androidx.lifecycle.ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : androidx.lifecycle.ViewModel> create(
                                modelClass: Class<T>
                            ): T = VaultViewModel(InMemoryVaultRepository()) as T
                        },
                    )["isolated-demo", VaultViewModel::class.java]
            activity.setContent { VaultApp(demo) }
        }
    }

    @Test
    fun walletCardExpandsAndReturnsFromPreview() {
        compose.onNodeWithText("Aadhaar Card").performClick()
        compose.onNodeWithText("Open preview").performClick()
        compose.onNodeWithContentDescription("Close document preview").assertExists()
        compose.onNodeWithTag("nav-wallet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close document preview").performClick()
        compose.onNodeWithText("Collapse").assertExists()
        compose.onNodeWithTag("nav-wallet").assertIsSelected()
    }

    @Test
    fun nestedEducationAndTabStateArePreserved() {
        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithText("Education").performClick()
        compose.onNodeWithText("B.Tech").performClick()
        compose.onNodeWithText("Semester Marks Memos").performScrollTo().performClick()
        compose.onNodeWithText("Semester 1").assertExists()
        compose.onNodeWithTag("nav-wallet").performClick()
        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithText("Semester 1").assertExists()
    }

    @Test
    fun searchFindsUnpinnedDocumentsOutsideWallet() {
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput("PAN")
        compose.onNodeWithText("PAN Card").assertExists()
        compose.onNodeWithContentDescription("Actions for PAN Card").performClick()
        compose.onNodeWithText("Pin to Wallet").performClick()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("5 pinned documents").assertExists()
    }

    @Test
    fun mockImportCreatesUnpinnedDocumentInDefaultCollection() {
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Import PDF").performClick()
        compose.onNodeWithText("Select sample PDF").performClick()
        compose.onNodeWithText("Document title").performTextReplacement("Journey sample")
        compose.onNodeWithText("Add sample document").performScrollTo().performSemanticsAction(
            SemanticsActions.OnClick
        ) {
            it()
        }
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput("Journey sample")
        compose
            .onNode(hasText("Journey sample") and hasClickAction() and !hasSetTextAction())
            .assertExists()
        compose.onNodeWithText("Other Documents").assertExists()
    }

    @Test
    fun plannedSecurityIsHonestAndThemeCanChange() {
        compose.onNodeWithTag("nav-settings").performClick()
        compose.onNodeWithText("Dark", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Light", useUnmergedTree = true).performClick()
        compose
            .onNodeWithTag("settings-list")
            .performScrollToNode(hasText("App lock"))
            .assertExists()
        compose.onAllNodesWithText("Planned").onFirst().assertExists()
        compose.onNodeWithContentDescription("Add document or collection").assertDoesNotExist()
    }

    @Test
    fun renameMoveAndPinStaySynchronizedAcrossScreens() {
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput("PAN")
        compose.onNodeWithContentDescription("Actions for PAN Card").performClick()
        compose.onNodeWithText("Rename").performClick()
        compose.onNodeWithText("Title").performTextReplacement("PAN Card archived")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithContentDescription("Actions for PAN Card archived").performClick()
        compose.onNodeWithText("Move to collection").performClick()
        compose.onNodeWithContentDescription("Parent collection").performClick()
        compose
            .onNodeWithTag("collection-picker-items")
            .performScrollToNode(hasText("Other Documents"))
        compose.onNodeWithText("Other Documents").performClick()
        compose.onNodeWithText("Use Other Documents").performClick()
        compose.onNodeWithText("Other Documents").assertExists()
        compose.onNodeWithContentDescription("Actions for PAN Card archived").performClick()
        compose.onNodeWithText("Pin to Wallet").performClick()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("5 pinned documents").assertExists()
    }

    @Test
    fun userCreatedCollectionCanContainAnotherCollection() {
        compose.onNodeWithContentDescription("Add document or collection").performClick()
        compose.onNodeWithText("Create collection").performClick()
        compose.onNodeWithText("Collection name").performTextInput("My archive")
        compose.onNodeWithText("Create collection").performClick()
        compose.onNodeWithText("Dismiss").performClick()
        compose.onNodeWithTag("nav-library").performClick()
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput("My archive")
        compose
            .onNode(hasText("My archive") and hasClickAction() and !hasSetTextAction())
            .performClick()
        compose.onNodeWithTag("library-browser").performScrollToNode(hasText("Create collection"))
        compose.onNodeWithText("Create collection").performClick()
        compose.onNodeWithText("Parent: My archive").assertExists()
        compose.onNodeWithText("Collection name").performTextInput("Deep shelf")
        compose.onAllNodesWithText("Create collection").onLast().performClick()
        compose.onNodeWithText("Deep shelf").assertExists()
    }
}
