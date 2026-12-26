package com.vault

import com.vault.core.model.*
import com.vault.data.mock.InMemoryVaultRepository
import com.vault.data.mock.SampleData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModelsIndexTest {
    @Test
    fun indexInvalidatesAcrossEveryHierarchyAndDocumentMutation() = runBlocking {
        val repo = InMemoryVaultRepository()
        fun checkIndex() {
            val snapshot = repo.state.value
            for (c in snapshot.collections) {
                val descendants = snapshot.descendantIds(c.id)
                assertEquals(
                    snapshot.documents.count { it.parentCollectionId in descendants },
                    snapshot.documentCount(c.id),
                )
                assertEquals(
                    snapshot.collections
                        .filter { it.parentCollectionId == c.id }
                        .sortedBy { it.sortPosition },
                    snapshot.children(c.id),
                )
            }
            assertEquals(
                snapshot.documents.filter { it.isPinned }.sortedBy { it.walletPosition },
                snapshot.pinned(),
            )
        }
        val a = repo.createCollection("Audit parent", "other", VaultIcon.Folder, CardColor.Sage)
        val b = repo.createCollection("Audit child", a, VaultIcon.Folder, CardColor.Sage)
        checkIndex()
        val d = repo.importSamples(listOf(DocumentDraft("Audit PDF", b))).single()
        checkIndex()
        repo.renameDocument(d, "Renamed audit")
        checkIndex()
        assertEquals(d, repo.state.value.searchDocuments("Renamed audit").single().id)
        repo.setPinned(d, true)
        checkIndex()
        repo.reorderWallet(repo.state.value.pinned().map { it.id }.reversed())
        checkIndex()
        repo.setPinned(d, false)
        checkIndex()
        repo.updateCollection(a, "Renamed parent", VaultIcon.Folder, CardColor.Sage)
        checkIndex()
        assertTrue(repo.state.value.path(b).contains("Renamed parent"))
        repo.moveCollection(b, "education")
        checkIndex()
        assertFalse(repo.state.value.path(b).contains("Renamed parent"))
        repo.moveDocument(d, a)
        checkIndex()
        repo.deleteEmptyCollection(b)
        checkIndex()
        repo.deleteDocument(d)
        checkIndex()
        repo.deleteEmptyCollection(a)
        checkIndex()
        val restarted = repo.state.value.copy().warmIndex()
        assertEquals(
            repo.state.value.documentCount("education"),
            restarted.documentCount("education"),
        )
    }

    @Test
    fun deepIndexConstructionMeasurement() {
        for (depth in listOf(1000, 3000, 10000)) {
            val collections =
                (0 until depth).map { i ->
                    com.vault.core.model.Collection(
                        "c$i",
                        "Level $i",
                        if (i == 0) null else "c${i-1}",
                        createdAt = 0,
                        modifiedAt = 0,
                    )
                }
            val start = System.nanoTime()
            val snapshot = VaultSnapshot(collections = collections).warmIndex()
            println(
                "AUDIT_INDEX depth=$depth warmMs=${(System.nanoTime()-start)/1_000_000} ancestry=${snapshot.ancestors("c${depth-1}").size}"
            )
            assertEquals(depth, snapshot.ancestors("c${depth-1}").size)
        }
    }

    @Test
    fun precomputedSnapshotIndexMatchesHierarchyAndCountsAtDeepNesting() = runBlocking {
        val repo = InMemoryVaultRepository()
        var parent = "other-education"
        repeat(100) { level ->
            parent =
                repo.createCollection(
                    "Level $level",
                    parent,
                    VaultIcon.Folder,
                    CardColor.Terracotta,
                )
        }
        val docId =
            repo
                .importSamples(listOf(DocumentDraft("Deep record", parent, CardColor.Terracotta)))
                .single()
        val snap = repo.state.value

        assertEquals(102, snap.ancestors(parent).size)
        assertTrue(snap.path(parent).endsWith("Level 99"))
        assertEquals(
            snap.documentsIn("semesters").size + 4 + 2 + 1 + 1,
            snap.documentCount("education"),
        )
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
