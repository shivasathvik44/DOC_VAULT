package com.vault

import androidx.compose.ui.test.*

/** Drive the real compact header before editing; no production behavior is bypassed. */
fun SemanticsNodeInteractionsProvider.openVaultSearch(): SemanticsNodeInteraction {
    if (onAllNodesWithContentDescription("Open search").fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithContentDescription("Open search").performClick()
    }
    return onNodeWithContentDescription("Search all documents and collections")
}
