package com.vault.storage

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.vault.MainActivity
import com.vault.VaultApplication
import com.vault.feature.adddocument.ImportOptions
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class Phase3LibraryScaleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun hundredRealStoredCardsScrollAndSearchWithStableOrder() {
        val repo = runBlocking {
            (compose.activity.application as VaultApplication).repository.await()
        }
        val prefix = "SCALE_${UUID.randomUUID()}"
        val imported = mutableListOf<String>()
        try {
            val started = System.nanoTime()
            runBlocking {
                repeat(10) { batch ->
                    val sources =
                        (0..9).map {
                            SyntheticPdf(
                                filename = "$prefix-${batch*10+it}.pdf",
                                marker = "$prefix-${batch*10+it}",
                            )
                        }
                    val prepared =
                        repo.prepareImport(sources, ImportOptions(null, pin = true)) { _, _, _ -> }
                    imported += repo.commitImport(prepared)
                }
            }
            val importMs = (System.nanoTime() - started) / 1_000_000
            val order = repo.state.value.pinned().map { it.id }
            compose.waitUntil(10000) {
                compose.onAllNodesWithTag("wallet-stack").fetchSemanticsNodes().isNotEmpty()
            }
            val scrollStart = System.nanoTime()
            val count = repo.state.value.pinned().size
            for (index in listOf(count + 2, 30, 70, 5, count + 2, 1)) compose
                .onNodeWithTag("wallet-stack")
                .performScrollToIndex(index)
            val scrollMs = (System.nanoTime() - scrollStart) / 1_000_000
            compose.onNodeWithText("Library", useUnmergedTree = true).performClick()
            val searchStart = System.nanoTime()
            compose
                .onNodeWithContentDescription("Search all documents and collections")
                .performTextInput("$prefix-99")
            compose
                .onAllNodes(hasText("$prefix-99") and !hasSetTextAction())
                .onLast()
                .assertExists()
            Log.i(
                "VaultRenderBenchmark",
                "stored_library_added=100,all_pinned=true,import_ms=$importMs,six_wallet_scrolls_ms=$scrollMs,library_search_ms=${(System.nanoTime()-searchStart)/1_000_000}",
            )
            assertEquals(order, repo.state.value.pinned().map { it.id })
        } finally {
            runBlocking { imported.forEach { repo.deleteDocument(it) } }
        }
    }
}
