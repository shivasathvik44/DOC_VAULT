package com.vault

import com.vault.core.model.*
import com.vault.data.mock.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class InMemoryVaultRepositoryTest {
    private var tick = 10_000L
    private var nextId = 0

    private fun repository() =
        InMemoryVaultRepository(clock = { ++tick }, newId = { "test-${++nextId}" })

    private suspend fun create(
        repo: InMemoryVaultRepository,
        parent: String? = null,
        name: String = "A collection",
    ) = repo.createCollection(name, parent, VaultIcon.Folder, CardColor.Sage)

    private suspend fun expectInvalid(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {
            /* expected */
        }
    }

    private fun assertInvariants(state: VaultSnapshot) {
        assertEquals(state.collections.size, state.collections.map { it.id }.toSet().size)
        state.collections.forEach { collection ->
            collection.parentCollectionId?.let { assertNotNull(state.collection(it)) }
            val ancestors = state.ancestors(collection.id)
            assertEquals(ancestors.size, ancestors.map { it.id }.toSet().size)
            assertEquals(collection.id, ancestors.last().id)
        }
        state.documents.forEach { assertNotNull(state.collection(it.parentCollectionId)) }
        assertEquals(state.pinned().indices.toList(), state.pinned().map { it.walletPosition })
    }

    @Test
    fun `defaults contain nine categories and flexible education tree`() = runBlocking {
        val state = repository().state.value
        assertEquals(9, state.children(null).size)
        assertEquals(
            listOf("B.Tech", "12th / Intermediate", "10th / SSC", "Other Education"),
            state.children("education").map { it.name },
        )
        assertNull(state.collection(OTHER_COLLECTION_ID)!!.parentCollectionId)
        assertEquals("Other Documents", state.collection(OTHER_COLLECTION_ID)!!.name)
        assertEquals(8, state.documentsIn("semesters").size)
        assertInvariants(state)
    }

    @Test
    fun `new sample defaults to other documents and remains unpinned`() = runBlocking {
        val repo = repository()
        val id = repo.importSamples(listOf(DocumentDraft("A letter"))).single()
        val document = repo.state.value.document(id)!!
        assertEquals(OTHER_COLLECTION_ID, document.parentCollectionId)
        assertFalse(document.isPinned)
        assertEquals("application/pdf", document.mimeType)
    }

    @Test
    fun `batch import is atomic when a parent is invalid`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        expectInvalid {
            repo.importSamples(listOf(DocumentDraft("Valid"), DocumentDraft("Bad", "missing")))
        }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `batch uses distinct ids and contiguous wallet positions`() = runBlocking {
        val repo = repository()
        val ids = repo.importSamples((1..3).map { DocumentDraft("Sample $it", pin = true) })
        assertEquals(3, ids.toSet().size)
        assertEquals(ids, repo.state.value.pinned().takeLast(3).map { it.id })
        assertInvariants(repo.state.value)
    }

    @Test
    fun `rename trims and modifies timestamp without changing identity`() = runBlocking {
        val repo = repository()
        val before = repo.state.value.document("degree")!!
        repo.renameDocument("degree", "  My degree  ")
        val after = repo.state.value.document("degree")!!
        assertEquals("My degree", after.title)
        assertEquals(before.id, after.id)
        assertNotEquals(before.modifiedAt, after.modifiedAt)
    }

    @Test
    fun `empty and oversized document names are rejected atomically`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        expectInvalid { repo.renameDocument("degree", "   ") }
        expectInvalid { repo.renameDocument("degree", "x".repeat(121)) }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `moving document preserves pin and updates hierarchy counts`() = runBlocking {
        val repo = repository()
        val before = repo.state.value.documentCount("education")
        repo.moveDocument("degree", OTHER_COLLECTION_ID)
        assertEquals(before - 1, repo.state.value.documentCount("education"))
        assertTrue(repo.state.value.document("degree")!!.isPinned)
        assertEquals(OTHER_COLLECTION_ID, repo.state.value.document("degree")!!.parentCollectionId)
    }

    @Test
    fun `moving document to missing collection is rejected`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        expectInvalid { repo.moveDocument("degree", "missing") }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `pin is idempotent and unpin normalizes order`() = runBlocking {
        val repo = repository()
        val count = repo.state.value.pinned().size
        repo.setPinned("pan", true)
        repo.setPinned("pan", true)
        assertEquals(count + 1, repo.state.value.pinned().size)
        repo.setPinned("aadhaar", false)
        assertEquals(count, repo.state.value.pinned().size)
        assertInvariants(repo.state.value)
    }

    @Test
    fun `wallet reorder changes only the pinned order`() = runBlocking {
        val repo = repository()
        val ids = repo.state.value.pinned().map { it.id }.reversed()
        val unpinned = repo.state.value.documents.filterNot { it.isPinned }
        repo.reorderWallet(ids)
        assertEquals(ids, repo.state.value.pinned().map { it.id })
        assertEquals(unpinned, repo.state.value.documents.filterNot { it.isPinned })
    }

    @Test
    fun `wallet rejects missing duplicate and foreign ids`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        val ids = before.pinned().map { it.id }
        expectInvalid { repo.reorderWallet(ids.drop(1)) }
        expectInvalid { repo.reorderWallet(ids + ids.first()) }
        expectInvalid { repo.reorderWallet(ids.dropLast(1) + "missing") }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `delete document removes it from wallet and search`() = runBlocking {
        val repo = repository()
        repo.deleteDocument("aadhaar")
        assertNull(repo.state.value.document("aadhaar"))
        assertTrue(repo.state.value.searchDocuments("Aadhaar").isEmpty())
        assertInvariants(repo.state.value)
    }

    @Test
    fun `access timestamp does not alter document content`() = runBlocking {
        val repo = repository()
        val before = repo.state.value.document("degree")!!
        repo.markAccessed("degree")
        val after = repo.state.value.document("degree")!!
        assertNotNull(after.lastAccessedAt)
        assertEquals(before, after.copy(lastAccessedAt = null))
    }

    @Test
    fun `collection cannot parent itself or move into descendant`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        expectInvalid { repo.moveCollection("education", "education") }
        expectInvalid { repo.moveCollection("education", "semesters") }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `collection cannot move to missing parent`() = runBlocking {
        val repo = repository()
        expectInvalid { repo.moveCollection("btech", "missing") }
    }

    @Test
    fun `arbitrary deep collections have ordered breadcrumbs and inherited counts`() = runBlocking {
        val repo = repository()
        var parent = "other-education"
        repeat(100) { parent = create(repo, parent, "Level $it") }
        repo.importSamples(listOf(DocumentDraft("Deep sample", parent)))
        assertEquals(102, repo.state.value.ancestors(parent).size)
        assertTrue(repo.state.value.documentCount("education") > 0)
        assertInvariants(repo.state.value)
    }

    @Test
    fun `empty collection can be deleted`() = runBlocking {
        val repo = repository()
        val id = create(repo)
        repo.deleteEmptyCollection(id)
        assertNull(repo.state.value.collection(id))
    }

    @Test
    fun `nonempty deletion refuses direct documents or children`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        expectInvalid { repo.deleteEmptyCollection("identity") }
        expectInvalid { repo.deleteEmptyCollection("education") }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `safe deletion relocates contents with nested structure intact`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        repo.relocateContentsAndDelete("btech", OTHER_COLLECTION_ID)
        val state = repo.state.value
        assertNull(state.collection("btech"))
        assertEquals(before.documents.size, state.documents.size)
        assertEquals(OTHER_COLLECTION_ID, state.collection("semesters")!!.parentCollectionId)
        assertEquals(8, state.documentsIn("semesters").size)
        assertEquals(OTHER_COLLECTION_ID, state.document("degree")!!.parentCollectionId)
        assertInvariants(state)
    }

    @Test
    fun `safe deletion rejects descendant destination`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        expectInvalid { repo.relocateContentsAndDelete("education", "semesters") }
        assertEquals(before, repo.state.value)
    }

    @Test
    fun `other documents remains a valid fixed fallback`() = runBlocking {
        val repo = repository()
        expectInvalid { repo.deleteEmptyCollection(OTHER_COLLECTION_ID) }
        expectInvalid { repo.relocateContentsAndDelete(OTHER_COLLECTION_ID, "identity") }
        expectInvalid { repo.moveCollection(OTHER_COLLECTION_ID, "identity") }
        expectInvalid {
            repo.updateCollection(OTHER_COLLECTION_ID, "Renamed", VaultIcon.Folder, CardColor.Blue)
        }
        repo.importSamples(listOf(DocumentDraft("A sample")))
        assertInvariants(repo.state.value)
    }

    @Test
    fun `collection customization preserves contents and stable identity`() = runBlocking {
        val repo = repository()
        val docs = repo.state.value.documentsIn("identity")
        repo.updateCollection("identity", "Personal", VaultIcon.Work, CardColor.Blue)
        assertEquals("Personal", repo.state.value.collection("identity")!!.name)
        assertEquals(CardColor.Blue, repo.state.value.collection("identity")!!.color)
        assertEquals(docs, repo.state.value.documentsIn("identity"))
    }

    @Test
    fun `search is case insensitive and includes tags and ancestor collection names`() =
        runBlocking {
            val state = repository().state.value
            assertTrue(state.searchDocuments("  DEGREE  ").any { it.id == "degree" })
            assertEquals(8, state.searchDocuments("Semester Marks Memos").size)
            assertEquals(state.documents.size, state.searchDocuments("fictional").size)
            assertTrue(state.searchCollections("b.TECH").any { it.id == "btech" })
        }

    @Test
    fun `preferences update does not change sample data`() = runBlocking {
        val repo = repository()
        val before = repo.state.value
        repo.updatePreferences(
            AppPreferences(ThemePreference.Dark, LibraryLayout.List, AnimationPreference.Reduced)
        )
        assertEquals(before.documents, repo.state.value.documents)
        assertEquals(before.collections, repo.state.value.collections)
        assertEquals(LibraryLayout.List, repo.state.value.preferences.libraryLayout)
    }
}
