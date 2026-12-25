package com.vault

import com.vault.core.model.*
import com.vault.data.mock.InMemoryVaultRepository
import com.vault.data.mock.SampleData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModelsIndexTest {
    @Test
    fun precomputedSnapshotIndexMatchesHierarchyAndCountsAtDeepNesting() = runBlocking {
        val repo = InMemoryVaultRepository()
        var parent = "other-education"
        repeat(100) { level ->
            parent = repo.createCollection("Level $level", parent, VaultIcon.Folder, CardColor.Terracotta)
        }
        val docId = repo.importSamples(listOf(DocumentDraft("Deep record", parent, CardColor.Terracotta))).single()
        val snap = repo.state.value

        assertEquals(102, snap.ancestors(parent).size)
        assertTrue(snap.path(parent).endsWith("Level 99"))
        assertEquals(snap.documentsIn("semesters").size + 4 + 2 + 1 + 1, snap.documentCount("education"))
        assertEquals(CardColor.Terracotta, snap.document(docId)!!.cardColor)
    }

    @Test
    fun recentDocumentsRespectCreationOrderAndExcludePinnedByDefault() {
        val snap = SampleData.snapshot().warmIndex()
        val recentUnpinned = snap.recentDocuments(limit = 3, excludePinned = true)
        assertEquals(3, recentUnpinned.size)
        assertTrue(recentUnpinned.none { it.isPinned })
        assertTrue(
            recentUnpinned[0].createdAt >= recentUnpinned[1].createdAt &&
                recentUnpinned[1].createdAt >= recentUnpinned[2].createdAt
        )
        val recentAll = snap.recentDocuments(limit = 5, excludePinned = false)
        assertEquals(5, recentAll.size)
        assertTrue(recentAll.zipWithNext().all { (a, b) -> a.createdAt >= b.createdAt })
    }
}
