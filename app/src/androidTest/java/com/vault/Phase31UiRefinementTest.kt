package com.vault

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vault.core.designsystem.components.ContentRevealTransition
import com.vault.core.designsystem.components.DocumentPageSkeleton
import com.vault.core.designsystem.components.WalletSkeleton
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.theme.VaultTheme
import com.vault.core.model.*
import com.vault.core.navigation.VaultApp
import com.vault.core.navigation.VaultViewModel
import com.vault.data.mock.InMemoryVaultRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase31UiRefinementTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun launchDemo(
        key: String,
        initial: VaultSnapshot = com.vault.data.mock.SampleData.snapshot(),
        fontScale: Float? = null,
    ): InMemoryVaultRepository {
        val repo = InMemoryVaultRepository(initial)
        compose.activityRule.scenario.onActivity { activity ->
            val model =
                ViewModelProvider(
                    activity,
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            VaultViewModel(repo) as T
                    },
                )[key, VaultViewModel::class.java]
            activity.setContent {
                if (fontScale != null) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(base.density, fontScale)
                    ) {
                        VaultApp(model)
                    }
                } else {
                    VaultApp(model)
                }
            }
        }
        compose.waitForIdle()
        return repo
    }

    @Test
    fun navigationIndicatorMatchesPhysicalBoundsInRtl() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                var selected by androidx.compose.runtime.remember { mutableStateOf("wallet") }
                CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides
                        androidx.compose.ui.unit.LayoutDirection.Rtl,
                    LocalReducedMotion provides true,
                ) {
                    VaultTheme {
                        com.vault.core.designsystem.components.FloatingNavigationIsland(
                            selected,
                            { selected = it },
                        )
                    }
                }
            }
        }
        for (route in listOf("wallet", "library", "settings")) {
            compose.onNodeWithTag("nav-$route").performClick()
            compose.waitForIdle()
            val tab = compose.onNodeWithTag("nav-$route").fetchSemanticsNode().boundsInRoot
            val indicator =
                compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot
            assertEquals("RTL $route center", tab.center.x, indicator.center.x, 2f)
        }
    }

    @Test
    fun floatingNavigationIsTrueOverlayAndLastItemsScrollAboveIt() {
        launchDemo("nav-overlay")
        val stackBounds = compose.onNodeWithTag("wallet-stack").fetchSemanticsNode().boundsInRoot
        val overlayBounds =
            compose.onNodeWithTag("floating-navigation-overlay").fetchSemanticsNode().boundsInRoot
        // Content viewport extends behind the floating overlay down to the bottom of the screen.
        assertTrue(
            "Wallet stack bottom (${stackBounds.bottom}) must extend behind floating nav (${overlayBounds.top})",
            stackBounds.bottom >= overlayBounds.bottom - 2f,
        )
        // Detached add button sits to the right of the floating island.
        val navSettings = compose.onNodeWithTag("nav-settings").fetchSemanticsNode().boundsInRoot
        val addBounds = compose.onNodeWithTag("nav-add-button").fetchSemanticsNode().boundsInRoot
        assertTrue(addBounds.left > navSettings.right)

        // Scrolling to bottom moves the final item completely above the floating navigation
        // overlay.
        compose
            .onNodeWithTag("wallet-stack")
            .performScrollToNode(hasText("Just what you need, when you need it."))
        compose.waitForIdle()
        val footerBounds =
            compose
                .onNodeWithText("Just what you need, when you need it.")
                .fetchSemanticsNode()
                .boundsInRoot
        val overlayAfter =
            compose.onNodeWithTag("floating-navigation-overlay").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Final Wallet item (${footerBounds.bottom}) must scroll clear above floating overlay (${overlayAfter.top})",
            footerBounds.bottom <= overlayAfter.top + 2f,
        )

        // Library and Settings also extend behind the floating overlay and scroll clear at bottom.
        compose.onNodeWithTag("nav-library").performClick()
        val libBounds = compose.onNodeWithTag("library-browser").fetchSemanticsNode().boundsInRoot
        assertTrue(libBounds.bottom >= overlayBounds.bottom - 2f)

        compose.onNodeWithTag("nav-settings").performClick()
        compose.onNodeWithTag("nav-add-button").assertDoesNotExist()
        val settingsBounds =
            compose.onNodeWithTag("settings-list").fetchSemanticsNode().boundsInRoot
        assertTrue(settingsBounds.bottom >= overlayBounds.bottom - 2f)
    }

    @Test
    fun floatingNavigationHidesOnViewerAndImportRoutes() {
        launchDemo("nav-hidden")
        compose.onNodeWithTag("wallet-card-aadhaar").performClick()
        compose.onNodeWithText("Show document").performClick()
        compose.onNodeWithTag("floating-navigation-overlay").assertDoesNotExist()
        compose.onNodeWithTag("nav-add-button").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close document preview").performClick()
        compose.onNodeWithTag("floating-navigation-overlay").assertExists()

        compose.onNodeWithTag("nav-add-button").performClick()
        compose.onNodeWithText("Import PDF").performClick()
        compose.onNodeWithTag("floating-navigation-overlay").assertDoesNotExist()
        compose.onNodeWithTag("nav-add-button").assertDoesNotExist()
    }

    @Test
    fun singleContinuousNavigationIndicatorMovesAndHandlesRapidTaps() {
        launchDemo("nav-indicator")
        compose.onAllNodesWithTag("nav-active-indicator").assertCountEquals(1)
        val walletX =
            compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot.left

        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithTag("nav-library").assertIsSelected()
        compose.onNodeWithTag("nav-wallet").assertIsNotSelected()
        compose.onAllNodesWithTag("nav-active-indicator").assertCountEquals(1)
        val libraryX =
            compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot.left
        assertTrue(
            "Indicator must move right from Wallet ($walletX) to Library ($libraryX)",
            libraryX > walletX,
        )

        compose.onNodeWithTag("nav-settings").performClick()
        compose.onNodeWithTag("nav-settings").assertIsSelected()
        compose.onAllNodesWithTag("nav-active-indicator").assertCountEquals(1)
        val settingsX =
            compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot.left
        assertTrue(
            "Indicator must move right from Library ($libraryX) to Settings ($settingsX)",
            settingsX > libraryX,
        )

        // Rapid switching settles cleanly with one active indicator at the final tab.
        compose.onNodeWithTag("nav-wallet").performClick()
        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithTag("nav-wallet").performClick()
        compose.onNodeWithTag("nav-settings").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("nav-active-indicator").assertCountEquals(1)
        compose.onNodeWithTag("nav-settings").assertIsSelected()
        val finalIndicator =
            compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot
        val settingsTab = compose.onNodeWithTag("nav-settings").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(finalIndicator.left - settingsTab.left) < 12f)
    }

    @Test
    fun navigationIndicatorWorksInReducedMotion() {
        val base = com.vault.data.mock.SampleData.snapshot()
        launchDemo(
            "nav-reduced",
            base.copy(preferences = base.preferences.copy(animation = AnimationPreference.Reduced)),
        )
        compose.onAllNodesWithTag("nav-active-indicator").assertCountEquals(1)
        val wX =
            compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot.left
        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithTag("nav-library").assertIsSelected()
        val lX =
            compose.onNodeWithTag("nav-active-indicator").fetchSemanticsNode().boundsInRoot.left
        assertTrue(lX > wX)
    }

    @Test
    fun layeredStackShowsProgressiveWidthsCappedDepthOverlapAndHitTesting() {
        val repo = launchDemo("stack-geometry", fontScale = 1f)
        // SampleData has 4 pinned docs: aadhaar, degree, insurance, itinerary
        val b0 = compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        val b1 = compose.onNodeWithTag("wallet-card-degree").fetchSemanticsNode().boundsInRoot
        val b2 = compose.onNodeWithTag("wallet-card-insurance").fetchSemanticsNode().boundsInRoot
        val b3 = compose.onNodeWithTag("wallet-card-itinerary").fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Rear card 0 (${b0.width}) must be narrower than card 1 (${b1.width})",
            b0.width < b1.width,
        )
        assertTrue(
            "Card 1 (${b1.width}) must be narrower than card 2 (${b2.width})",
            b1.width < b2.width,
        )
        assertTrue(
            "Card 2 (${b2.width}) must be narrower than front card 3 (${b3.width})",
            b2.width < b3.width,
        )

        // Overlap: card 0's bottom edge extends beneath card 1's top edge.
        assertTrue(
            "Card 0 bottom (${b0.bottom}) must overlap behind card 1 top (${b1.top})",
            b0.bottom > b1.top,
        )

        // Tapping rear card 0 expands Aadhaar Card, widening it to full width and revealing
        // controls.
        compose.onNodeWithTag("wallet-card-aadhaar").performClick()
        compose.onNodeWithText("Show document").assertExists()
        val expanded =
            compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expanded card width (${expanded.width}) must match front card width (${b3.width})",
            expanded.width >= b3.width - 2f,
        )

        // Collapsing restores original narrower rear width.
        compose.onNodeWithTag("wallet-card-aadhaar").performClick()
        val collapsed =
            compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(collapsed.width - b0.width) < 2f)

        // Pin two more docs -> 6 total pinned cards; depth caps at 4 levels so card 0 and 1 match
        // max inset.
        runBlocking {
            repo.setPinned("pan", true)
            repo.setPinned("voter", true)
        }
        compose.waitForIdle()
        val c0 = compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        val c1 = compose.onNodeWithTag("wallet-card-degree").fetchSemanticsNode().boundsInRoot
        val c2 = compose.onNodeWithTag("wallet-card-insurance").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Depth capping keeps far-rear widths bounded",
            kotlin.math.abs(c0.width - c1.width) < 2f,
        )
        assertTrue(c0.width > 100f && c2.width >= c0.width)
    }

    @Test
    fun longTitleAndLargeFontStackRemainsReadableWithoutOverlapClipping() {
        val base = com.vault.data.mock.SampleData.snapshot()
        val longTitle =
            "Comprehensive Long Title Verification Document For Multi-Line Wallet Stack Rendering"
        val customDocs =
            base.documents.map { if (it.id == "aadhaar") it.copy(title = longTitle) else it }
        launchDemo("large-font-stack", base.copy(documents = customDocs), fontScale = 1.6f)
        compose.onNodeWithText(longTitle).assertExists()
        // At fontScale 1.6f (>1.25f), cards separate cleanly so titles never overlap/clip.
        val b0 = compose.onNodeWithTag("wallet-card-aadhaar").fetchSemanticsNode().boundsInRoot
        val b1 = compose.onNodeWithTag("wallet-card-degree").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Large font mode separates cards cleanly (${b0.bottom} <= ${b1.top})",
            b0.bottom <= b1.top + 2f,
        )
    }

    @Test
    fun recentlyAddedDisplaysThreeUnpinnedDocumentsAndOpensViewer() {
        launchDemo("recently-added")
        compose.onNodeWithTag("wallet-stack").performScrollToNode(hasText("Recently added"))
        compose.onNodeWithText("Recently added").assertExists()
        compose.onNodeWithText("View all").assertExists()
        // SampleData unpinned newest three: welcome, ssc-marks, inter-transfer (or latest by
        // createdAt)
        val expectedRecent =
            com.vault.data.mock.SampleData.snapshot()
                .warmIndex()
                .recentDocuments(3, excludePinned = true)
        assertEquals(3, expectedRecent.size)
        val recent = compose.onNodeWithText(expectedRecent.first().title)
        recent.performScrollTo()
        val bounds = recent.fetchSemanticsNode().boundsInRoot
        val overlayTop =
            compose
                .onNodeWithTag("floating-navigation-overlay")
                .fetchSemanticsNode()
                .boundsInRoot
                .top
        if (bounds.bottom >= overlayTop) {
            compose.onNodeWithTag("wallet-stack").performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.ScrollBy
            ) {
                it(0f, bounds.bottom - overlayTop + 64f)
            }
        }
        assertTrue(
            "Recent document tap must clear the floating controls",
            recent.fetchSemanticsNode().boundsInRoot.bottom < overlayTop,
        )
        recent.performClick()
        compose.onNodeWithContentDescription("Close document preview").assertExists()
    }

    @Test
    fun skeletonsRespectThresholdRevealWithoutDelayAndCachedTabsNeverFlashSkeletons() {
        var loading by mutableStateOf(true)
        var reduced by mutableStateOf(false)
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalReducedMotion provides reduced) {
                    VaultTheme {
                        ContentRevealTransition(
                            loading = loading,
                            antiFlickerMs = 120L,
                            skeleton = { WalletSkeleton(PaddingValues(16.dp)) },
                        ) {
                            Text("Ready destination content")
                        }
                    }
                }
            }
        }
        // Before threshold: skeleton is not flashed.
        compose.onNodeWithTag("wallet-skeleton").assertDoesNotExist()
        // Advance past anti-flicker threshold -> skeleton appears.
        compose.mainClock.advanceTimeBy(180L)
        compose.waitForIdle()
        compose.onNodeWithTag("wallet-skeleton").assertExists()

        // Ready state immediately reveals real content without waiting for artificial min duration.
        loading = false
        compose.waitForIdle()
        compose.onNodeWithText("Ready destination content").assertExists()
        compose.onNodeWithTag("wallet-skeleton").assertDoesNotExist()

        // Reduced motion renders DocumentPageSkeleton safely.
        reduced = true
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    VaultTheme { DocumentPageSkeleton("Verifying document integrity…", {}) }
                }
            }
        }
        compose.onNodeWithTag("document-page-skeleton").assertExists()
        compose.onNodeWithText("Verifying document integrity…").assertExists()

        // Normal cached tab switches never flash skeletons.
        launchDemo("no-tab-skeletons")
        compose.onNodeWithTag("wallet-skeleton").assertDoesNotExist()
        compose.onNodeWithTag("nav-library").performClick()
        compose.onNodeWithTag("library-skeleton").assertDoesNotExist()
        compose.onNodeWithTag("nav-settings").performClick()
        compose.onNodeWithTag("settings-skeleton").assertDoesNotExist()
        compose.onNodeWithTag("nav-wallet").performClick()
        compose.onNodeWithTag("wallet-skeleton").assertDoesNotExist()
    }

    @Test
    fun unavailableRuntimeShowsRecoveryWithoutHidingTruth() {
        val unavailable =
            VaultSnapshot(
                runtimeStatus = RuntimeStatus.Unavailable,
                problem = "Encryption keys unavailable.",
            )
        launchDemo("unavailable-state", unavailable)
        compose.onNodeWithText("Vault is unavailable").assertExists()
        compose.onNodeWithText("Encryption keys unavailable.").assertExists()
        compose.onNodeWithText("Try opening again").assertExists()
    }
}
