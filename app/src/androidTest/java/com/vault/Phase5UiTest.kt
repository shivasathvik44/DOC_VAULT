package com.vault

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.vault.core.auth.AuthPhase
import com.vault.core.model.*
import com.vault.core.navigation.VaultApp
import com.vault.core.navigation.VaultViewModel
import com.vault.data.mock.InMemoryVaultRepository
import com.vault.data.mock.SampleData
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase5UiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun demo(reduced: Boolean = false) {
        val repo =
            InMemoryVaultRepository(
                SampleData.snapshot()
                    .copy(
                        preferences =
                            AppPreferences(
                                theme = ThemePreference.Light,
                                animation =
                                    if (reduced) AnimationPreference.Reduced
                                    else AnimationPreference.System,
                            )
                    )
            )
        compose.activityRule.scenario.onActivity { activity ->
            val model =
                ViewModelProvider(
                    activity,
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            VaultViewModel(repo) as T
                    },
                )["phase5-demo", VaultViewModel::class.java]
            activity.setContent {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1f)) {
                    VaultApp(model)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun compactSearchFocusesFindsUnpinnedAndClosesCleanly() {
        demo()
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .assertDoesNotExist()
        compose.openVaultSearch().assertIsFocused().performTextInput("PAN")
        compose.onNodeWithText("PAN Card").assertExists()
        compose.onNodeWithText("Search results").assertExists()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .assertDoesNotExist()
        compose.onNodeWithText("Your wallet").assertExists()
        compose
            .openVaultSearch()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.EditableText,
                    androidx.compose.ui.text.AnnotatedString(""),
                )
            )
    }

    @Test
    fun nativeBackCollapsesSearchAndRestoresUnderlyingScrollPosition() {
        demo()
        compose
            .onNodeWithTag("wallet-stack")
            .performScrollToNode(hasText("Just what you need, when you need it."))
        val before =
            compose
                .onNodeWithText("Just what you need, when you need it.")
                .fetchSemanticsNode()
                .boundsInRoot
        compose.onNodeWithContentDescription("Open search").assertIsDisplayed()
        compose.openVaultSearch().performTextInput("PAN")
        compose.onNodeWithText("PAN Card").assertExists()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("Close search").fetchSemanticsNodes().isEmpty()
        }
        // Native IME insets and Compose's test clock settle independently. Require the original
        // position to be restored after both, rather than sampling an intermediate inset frame.
        compose.waitUntil(10_000) {
            val nodes =
                compose
                    .onAllNodesWithText("Just what you need, when you need it.")
                    .fetchSemanticsNodes()
            nodes.size == 1 && kotlin.math.abs(nodes.single().boundsInRoot.top - before.top) <= 3f
        }
        val after =
            compose
                .onNodeWithText("Just what you need, when you need it.")
                .fetchSemanticsNode()
                .boundsInRoot
        assertEquals(before.top, after.top, 3f)
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .assertDoesNotExist()
    }

    @Test
    fun searchMorphIsInterruptibleWithOneEditorAndOneSurface() {
        demo()
        val closed =
            compose
                .onNodeWithTag("expanding-search-surface")
                .fetchSemanticsNode()
                .boundsInRoot
                .width
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Open search").performClick()
        compose.mainClock.advanceTimeBy(112)
        val middle =
            compose
                .onNodeWithTag("expanding-search-surface")
                .fetchSemanticsNode()
                .boundsInRoot
                .width
        assertTrue(
            "Search width must travel continuously",
            middle > closed &&
                middle <
                    compose.onNodeWithTag("vault-header").fetchSemanticsNode().boundsInRoot.width,
        )
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.onAllNodesWithTag("expanding-search-surface").assertCountEquals(1)
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        repeat(4) {
            compose.openVaultSearch()
            compose
                .onAllNodesWithContentDescription("Search all documents and collections")
                .assertCountEquals(1)
            compose.onNodeWithContentDescription("Close search").performClick()
        }
    }

    @Test
    fun expansionKeepsNeighborsOverlappedAndSwitchesOneCardAtATime() {
        demo()
        val initial = compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("wallet-card-aadhaar").performClick()
        val expanded =
            compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        assertTrue(expanded.height > initial.height)
        val degree = compose.onNodeWithTag("wallet-card-degree").fetchSemanticsNode().boundsInRoot
        val insurance =
            compose.onNodeWithTag("wallet-card-insurance").fetchSemanticsNode().boundsInRoot
        assertTrue("Unselected neighbors retain wallet overlap", degree.bottom > insurance.top)
        compose.onNodeWithTag("wallet-card-degree").performClick()
        compose
            .onNodeWithTag("wallet-card-aadhaar")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
        compose
            .onNodeWithTag("wallet-card-degree")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        compose.onAllNodesWithText("Show document").assertCountEquals(1)
        compose.onAllNodesWithText("Details").assertCountEquals(1)
        compose.onNodeWithTag("wallet-card-degree").performClick()
        compose.onNodeWithText("Show document").assertDoesNotExist()
        compose
            .onNodeWithTag("wallet-card-aadhaar")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
    }

    @Test
    fun expansionAndCollapseDoNotJumpAtTheFirstAnimationFrame() {
        demo()
        val card = compose.onNodeWithTag("wallet-card-aadhaar")
        val collapsed = card.fetchSemanticsNode().boundsInRoot.height
        compose.mainClock.autoAdvance = false
        card.performClick()
        repeat(26) {
            compose.mainClock.advanceTimeBy(16)
            // Up to 2% tactile press compression is intentional; a layout-height drop is not.
            assertTrue(
                "Expansion must retain its collapsed surface",
                card.fetchSemanticsNode().boundsInRoot.height >= collapsed * .98f,
            )
        }
        val expanded = card.fetchSemanticsNode().boundsInRoot.height
        assertTrue(expanded > collapsed)
        card.performClick()
        repeat(24) {
            compose.mainClock.advanceTimeBy(16)
            val height = card.fetchSemanticsNode().boundsInRoot.height
            assertTrue("Collapse must not insert a spacer jump", height <= expanded * 1.02f)
            assertTrue(height >= collapsed * .98f)
        }
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun reducedMotionSearchAndCardSettleWithoutIntermediateTravel() {
        demo(reduced = true)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Open search").performClick()
        compose.mainClock.advanceTimeByFrame()
        val header = compose.onNodeWithTag("vault-header").fetchSemanticsNode().boundsInRoot
        val field =
            compose.onNodeWithTag("expanding-search-surface").fetchSemanticsNode().boundsInRoot
        assertEquals(header.width, field.width, 2f)
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .assertDoesNotExist()
        compose.onNodeWithTag("wallet-card-aadhaar").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Show document").assertExists()
        compose.onAllNodesWithTag("nav-active-indicator").assertCountEquals(1)
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun initialLoadingNavigationHasARealGraphAndContextualSkeletons() {
        val readyRepo = InMemoryVaultRepository(SampleData.snapshot())
        val held =
            kotlinx.coroutines.flow.MutableStateFlow(
                VaultSnapshot(runtimeStatus = RuntimeStatus.Loading)
            )
        val staged =
            object : com.vault.domain.repository.VaultRepository by readyRepo {
                override val state: kotlinx.coroutines.flow.StateFlow<VaultSnapshot> = held
            }
        compose.activityRule.scenario.onActivity { activity ->
            val model =
                ViewModelProvider(
                    activity,
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            VaultViewModel(staged) as T
                    },
                )["loading-navigation", VaultViewModel::class.java]
            activity.setContent { VaultApp(model) }
        }
        compose.onNodeWithText("Aadhaar Card").assertDoesNotExist()
        compose.onNodeWithTag("nav-add-button").assertDoesNotExist()
        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithTag("nav-library").assertIsSelected()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("library-skeleton").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("nav-settings").performClick()
        compose.onNodeWithTag("nav-settings").assertIsSelected()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("settings-skeleton").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { held.value = readyRepo.state.value }
        compose.onNodeWithText("Appearance").assertExists()
        compose.onNodeWithTag("nav-settings").assertIsSelected()
        compose.onNodeWithTag("nav-wallet").performClick()
        compose.onNodeWithText("Aadhaar Card").assertExists()
    }

    @Test
    fun libraryAndNestedSearchUseActualCollectionPaths() {
        demo()
        compose.onNodeWithTag("nav-library").performClick()
        compose.openVaultSearch().performTextInput("B.Tech")
        compose.onNodeWithText("Degree Certificate").assertExists()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.onNodeWithText("Education").performClick()
        compose.onNodeWithText("B.Tech").performClick()
        compose.onNodeWithContentDescription("Back to parent collection").assertExists()
        compose.openVaultSearch().performTextInput("PAN")
        compose.onNodeWithText("PAN Card").assertExists()
        compose.onNodeWithContentDescription("Close search").performClick()
        compose.onNodeWithContentDescription("Back to parent collection").performClick()
        compose.onNodeWithText("12th / Intermediate").assertExists()
    }

    @Test
    fun lockingDuringSearchTransitionCannotRestorePrivateUi() {
        val app = compose.activity.application as VaultApplication
        compose.waitUntil(15_000) {
            compose
                .onAllNodesWithContentDescription("Open search")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Open search").performClick()
        compose.mainClock.advanceTimeBy(64)
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput("PHASE5_PRIVATE_QUERY")
        compose.activityRule.scenario.onActivity { it.lockVault() }
        compose.mainClock.advanceTimeBy(1000)
        assertEquals(AuthPhase.Locked, app.sessions.state.value.phase)
        compose.onNodeWithTag("auth-gate").assertExists()
        compose.onNodeWithTag("wallet-stack").assertDoesNotExist()
        compose.onNodeWithText("PHASE5_PRIVATE_QUERY").assertDoesNotExist()
        compose.onNodeWithContentDescription("Open search").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .assertDoesNotExist()
        assertTrue(
            compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        )
        compose.mainClock.autoAdvance = true
    }
}
