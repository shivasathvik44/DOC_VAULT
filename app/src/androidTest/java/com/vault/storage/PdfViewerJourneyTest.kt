package com.vault.storage

import android.os.*
import android.view.WindowManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.MainActivity
import com.vault.VaultApplication
import com.vault.feature.adddocument.ImportOptions
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfViewerJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val title = "VIEWER_TEST_${UUID.randomUUID()}"

    private fun open(name: String = "synthetic-viewer.pdf", pin: Boolean = false): String {
        val id = runBlocking {
            val repository = (compose.activity.application as VaultApplication).repository.await()
            val bytes =
                InstrumentationRegistry.getInstrumentation().context.assets.open(name).use {
                    it.readBytes()
                }
            val prepared =
                repository.prepareImport(
                    listOf(BytesPdf(bytes)),
                    ImportOptions(title, pin = pin),
                ) { _, _, _ ->
                }
            repository
                .commitImport(prepared, prepared.duplicates.map { it.documentId }.toSet())
                .single()
        }
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Search all documents and collections")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput(title)
        compose.onAllNodes(hasText(title) and !hasSetTextAction()).onLast().performClick()
        return id
    }

    private fun ready(page: Int = 1) {
        compose.waitUntil(20000) {
            compose.onAllNodesWithText("Page $page of 5").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun actualPagesNavigationZoomPresentationAndReturnWork() {
        open()
        ready()
        compose.onNodeWithTag("nav-wallet").assertDoesNotExist()
        compose.onNodeWithContentDescription("PDF page 1").assertExists()
        compose.onNodeWithContentDescription("Next page").performClick()
        ready(2)
        compose.onNodeWithText("Page 2 of 5").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("4")
        compose.onNodeWithText("Go", useUnmergedTree = true).performClick()
        ready(4)
        compose.onNodeWithText("Tools").performClick()
        compose.onNodeWithText("Zoom in").performClick()
        compose.onNodeWithText("150%").assertExists()
        compose.onNodeWithText("Pan right").performClick()
        compose.onNodeWithText("Reset zoom").performClick()
        compose.onNodeWithText("100%").assertExists()
        compose.onNodeWithContentDescription("PDF page 4").performTouchInput { doubleClick() }
        compose.onNodeWithText("250%").assertExists()
        compose.onNodeWithContentDescription("PDF page 4").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Reset zoom").performClick()
        compose.onNodeWithContentDescription("Enter full screen").performClick()
        compose.onNodeWithText("Exit full screen").assertExists()
        compose.onNodeWithContentDescription("Close document viewer").assertDoesNotExist()
        androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            .pressBack()
        compose.onNodeWithContentDescription("Close document viewer").performClick()
        compose.onNodeWithTag("nav-wallet").assertExists()
    }

    @Test
    fun pagePositionAndPageCountPersistAcrossActivityRecreation() {
        val id = open()
        ready()
        compose.onNodeWithContentDescription("Next page").performClick()
        ready(2)
        val app = compose.activity.application as VaultApplication
        val epoch = app.sessions.current().generation
        compose.activityRule.scenario.recreate()
        println(
            "PHASE4_CONFIG before=$epoch after=${app.sessions.state.value.generation} phase=${app.sessions.state.value.phase}"
        )
        ready(2)
        val repository = runBlocking {
            (compose.activity.application as VaultApplication).repository.await()
        }
        compose.waitUntil(10000) {
            repository.state.value.document(id)?.pageCount == 5 &&
                repository.state.value.document(id)?.lastViewedPage == 1
        }
    }

    @Test
    fun passwordIsTransientAndWrongPasswordCanRetry() {
        open("synthetic-viewer-password.pdf")
        compose.waitUntil(20000) {
            compose.onAllNodesWithText("PDF password").fetchSemanticsNodes().isNotEmpty()
        }
        val marker = "WRONG_PRIVATE_PASSWORD_MARKER"
        compose.onNode(hasSetTextAction()).performTextInput(marker)
        compose.onNodeWithText("Unlock PDF").performClick()
        compose.waitUntil(20000) {
            compose
                .onAllNodesWithText(
                    "Password not accepted, or unsupported PDF protection. Try again or cancel."
                )
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNode(hasSetTextAction()).performTextInput("VaultSynthetic-Only-123")
        compose.onNodeWithText("Unlock PDF").performClick()
        ready()
    }

    @Test
    fun passwordDraftDoesNotEnterSavedState() {
        open("synthetic-viewer-password.pdf")
        compose.waitUntil(20000) {
            compose.onAllNodesWithText("PDF password").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasSetTextAction()).performTextInput("VaultSynthetic-Only-123")
        var saved: ByteArray? = null
        compose.activityRule.scenario.onActivity { a ->
            val state = Bundle()
            InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(a, state)
            val parcel = Parcel.obtain()
            parcel.writeBundle(state)
            saved = parcel.marshall()
            parcel.recycle()
        }
        assertFalse(saved!!.containsSequence("VaultSynthetic-Only-123".toByteArray()))
        assertFalse(
            saved!!.containsSequence("VaultSynthetic-Only-123".toByteArray(Charsets.UTF_16LE))
        )
    }

    @Test
    fun backgroundingHidesPixelsAndReopensWithFreshAuthentication() {
        open()
        ready()
        assertTrue(
            compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        )
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        // Full automatic locking discards the private viewer route; test-only auth returns Wallet.
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("nav-wallet").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("PDF page 1").assertDoesNotExist()
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Search all documents and collections")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNodeWithContentDescription("Search all documents and collections")
            .performTextInput(title)
        compose.onAllNodes(hasText(title) and !hasSetTextAction()).onLast().performClick()
        ready()
        compose.onNodeWithContentDescription("PDF page 1").assertExists()
    }

    @Test
    fun pinchAndAccessibleZoomControlsCoexist() {
        open()
        ready()
        compose.onNodeWithText("Tools").performClick()
        compose.onNodeWithContentDescription("PDF page 1").performTouchInput {
            pinch(
                Offset(width * .4f, height * .4f),
                Offset(width * .6f, height * .6f),
                Offset(width * .2f, height * .2f),
                Offset(width * .8f, height * .8f),
                500,
            )
        }
        compose.onNodeWithText("100%").assertDoesNotExist()
        compose.onNodeWithText("Reset zoom").performClick()
        compose.onNodeWithText("Fit page").performClick()
        compose.onNodeWithText("100%").assertExists()
    }

    @Test
    fun pinnedCardReturnsExpandedAndPrivateCoverRemainsOptIn() {
        val id = runBlocking {
            val repo = (compose.activity.application as VaultApplication).repository.await()
            val bytes =
                InstrumentationRegistry.getInstrumentation()
                    .context
                    .assets
                    .open("synthetic-viewer.pdf")
                    .use { it.readBytes() }
            val prepared =
                repo.prepareImport(listOf(BytesPdf(bytes)), ImportOptions(title, pin = true)) {
                    _,
                    _,
                    _ ->
                }
            repo.commitImport(prepared, prepared.duplicates.map { it.documentId }.toSet()).single()
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("wallet-stack").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("wallet-stack").performScrollToNode(hasText(title))
        val titleBounds = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
        val islandTop =
            compose
                .onNodeWithTag("floating-navigation-overlay")
                .fetchSemanticsNode()
                .boundsInRoot
                .top
        println("PHASE4 wallet_title_bottom=${titleBounds.bottom} floating_overlay_top=$islandTop")
        if (titleBounds.bottom >= islandTop) {
            compose.onNodeWithTag("wallet-stack").performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.ScrollBy
            ) {
                it(0f, titleBounds.bottom - islandTop + 64f)
            }
            compose.waitForIdle()
        }
        assertTrue(
            "Physical card tap must clear the floating navigation overlay",
            compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.bottom < islandTop,
        )
        compose.onNodeWithText(title).performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Open document").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Open document").performScrollTo().performClick()
        ready()
        compose.onNodeWithText("Tools").performClick()
        compose.onNodeWithText("Enable first-page card preview").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Close document viewer").performClick()
        compose.onNodeWithText("Collapse").assertExists()
        compose.waitUntil(15000) {
            compose
                .onAllNodesWithContentDescription("Private first-page document preview")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertTrue(
            compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        )
        val repo = runBlocking {
            (compose.activity.application as VaultApplication).repository.await()
        }
        assertTrue(repo.state.value.document(id)!!.previewEnabled)
    }
}
