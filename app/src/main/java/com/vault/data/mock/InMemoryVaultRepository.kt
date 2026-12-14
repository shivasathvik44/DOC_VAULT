package com.vault.data.mock

import com.vault.core.model.*
import com.vault.domain.repository.VaultRepository
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory only. No PDF bytes, persistence, security or network operations. */
class InMemoryVaultRepository(
    initial: VaultSnapshot = SampleData.snapshot(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : VaultRepository {
    private val mutableState = MutableStateFlow(initial.warmIndex())
    override val state = mutableState.asStateFlow()
    private val lock = Any()

    private inline fun <T> mutate(block: (VaultSnapshot) -> Pair<VaultSnapshot, T>): T =
        synchronized(lock) {
            val (next, result) = block(mutableState.value)
            mutableState.value = next.warmIndex()
            result
        }

    private fun name(value: String): String {
        val trimmed = value.trim()
        require(trimmed.isNotEmpty()) { "Enter a name." }
        require(trimmed.length <= 120) { "Use 120 characters or fewer." }
        return trimmed
    }

    private fun VaultSnapshot.requireCollection(id: String) =
        requireNotNull(collection(id)) { "Collection no longer exists." }

    private fun VaultSnapshot.requireDocument(id: String) =
        requireNotNull(document(id)) { "Document no longer exists." }

    private fun VaultSnapshot.normalized(): VaultSnapshot {
        val positions = pinned().mapIndexed { index, doc -> doc.id to index }.toMap()
        return copy(
            documents = documents.map { doc -> doc.copy(walletPosition = positions[doc.id] ?: 0) }
        )
    }

    override suspend fun importSamples(drafts: List<DocumentDraft>): List<String> =
        mutate { snapshot ->
            require(drafts.isNotEmpty() && drafts.size <= 20) {
                "Choose between 1 and 20 sample PDFs."
            }
            drafts.forEach {
                snapshot.requireCollection(it.parentCollectionId)
                name(it.title)
                require(it.pageCount > 0)
            }
            val now = clock()
            var position = snapshot.pinned().size
            val added =
                drafts.map { draft ->
                    Document(
                        newId(),
                        name(draft.title),
                        draft.parentCollectionId,
                        originalFilename = "fictional-sample.pdf",
                        fileSize = draft.pageCount * 148_000L,
                        pageCount = draft.pageCount,
                        cardColor = draft.color,
                        cardIcon = draft.icon,
                        isPinned = draft.pin,
                        walletPosition = if (draft.pin) position++ else 0,
                        createdAt = now,
                        modifiedAt = now,
                        tags = listOf("fictional", "prototype"),
                    )
                }
            snapshot.copy(documents = snapshot.documents + added) to added.map { it.id }
        }

    private fun editDocument(id: String, transform: (Document) -> Document) = mutate { snapshot ->
        snapshot.requireDocument(id)
        snapshot
            .copy(documents = snapshot.documents.map { if (it.id == id) transform(it) else it })
            .normalized() to Unit
    }

    override suspend fun renameDocument(id: String, title: String) {
        val value = name(title)
        editDocument(id) { it.copy(title = value, modifiedAt = clock()) }
    }

    override suspend fun moveDocument(id: String, parentId: String) = mutate { snapshot ->
        snapshot.requireDocument(id)
        snapshot.requireCollection(parentId)
        snapshot.copy(
            documents =
                snapshot.documents.map {
                    if (it.id == id) it.copy(parentCollectionId = parentId, modifiedAt = clock())
                    else it
                }
        ) to Unit
    }

    override suspend fun setPinned(id: String, pinned: Boolean) = mutate { snapshot ->
        val doc = snapshot.requireDocument(id)
        val position = if (doc.isPinned) doc.walletPosition else snapshot.pinned().size
        snapshot
            .copy(
                documents =
                    snapshot.documents.map {
                        if (it.id == id)
                            it.copy(
                                isPinned = pinned,
                                walletPosition = position,
                                modifiedAt = clock(),
                            )
                        else it
                    }
            )
            .normalized() to Unit
    }

    override suspend fun reorderWallet(orderedIds: List<String>) = mutate { snapshot ->
        require(
            orderedIds.size == orderedIds.toSet().size &&
                orderedIds.toSet() == snapshot.pinned().map { it.id }.toSet()
        ) {
            "Wallet order must contain each pinned document once."
        }
        snapshot.copy(
            documents =
                snapshot.documents.map {
                    if (it.isPinned)
                        it.copy(walletPosition = orderedIds.indexOf(it.id), modifiedAt = clock())
                    else it
                }
        ) to Unit
    }

    override suspend fun markAccessed(id: String) =
        editDocument(id) { it.copy(lastAccessedAt = clock()) }

    override suspend fun deleteDocument(id: String) = mutate { snapshot ->
        snapshot.requireDocument(id)
        snapshot.copy(documents = snapshot.documents.filterNot { it.id == id }).normalized() to Unit
    }

    override suspend fun createCollection(
        name: String,
        parentId: String?,
        icon: VaultIcon,
        color: CardColor,
    ): String = mutate { snapshot ->
        if (parentId != null) snapshot.requireCollection(parentId)
        val id = newId()
        val now = clock()
        snapshot.copy(
            collections =
                snapshot.collections +
                    Collection(
                        id,
                        name(name),
                        parentId,
                        icon,
                        color,
                        snapshot.children(parentId).size,
                        now,
                        now,
                    )
        ) to id
    }

    override suspend fun updateCollection(
        id: String,
        name: String,
        icon: VaultIcon,
        color: CardColor,
    ) = mutate { snapshot ->
        snapshot.requireCollection(id)
        require(id != OTHER_COLLECTION_ID || name.trim() == "Other Documents") {
            "Keep Other Documents as the default collection."
        }
        val value = name(name)
        snapshot.copy(
            collections =
                snapshot.collections.map {
                    if (it.id == id)
                        it.copy(name = value, icon = icon, color = color, modifiedAt = clock())
                    else it
                }
        ) to Unit
    }

    override suspend fun moveCollection(id: String, parentId: String?) = mutate { snapshot ->
        snapshot.requireCollection(id)
        require(id != OTHER_COLLECTION_ID) { "Other Documents must remain at the top level." }
        if (parentId != null) snapshot.requireCollection(parentId)
        require(parentId !in snapshot.descendantIds(id)) {
            "A collection cannot be moved inside itself or its children."
        }
        snapshot.copy(
            collections =
                snapshot.collections.map {
                    if (it.id == id)
                        it.copy(
                            parentCollectionId = parentId,
                            sortPosition = snapshot.children(parentId).size,
                            modifiedAt = clock(),
                        )
                    else it
                }
        ) to Unit
    }

    override suspend fun deleteEmptyCollection(id: String) = mutate { snapshot ->
        snapshot.requireCollection(id)
        require(id != OTHER_COLLECTION_ID) { "Other Documents cannot be deleted." }
        require(snapshot.children(id).isEmpty() && snapshot.documentsIn(id).isEmpty()) {
            "Move the contents before deleting this collection."
        }
        snapshot.copy(collections = snapshot.collections.filterNot { it.id == id }) to Unit
    }

    override suspend fun relocateContentsAndDelete(id: String, destinationId: String) =
        mutate { snapshot ->
            snapshot.requireCollection(id)
            snapshot.requireCollection(destinationId)
            require(id != OTHER_COLLECTION_ID) { "Other Documents cannot be deleted." }
            require(destinationId !in snapshot.descendantIds(id)) {
                "Choose a destination outside this collection."
            }
            val now = clock()
            val nextPosition = snapshot.children(destinationId).size
            var offset = 0
            snapshot.copy(
                collections =
                    snapshot.collections
                        .filterNot { it.id == id }
                        .map {
                            if (it.parentCollectionId == id)
                                it.copy(
                                    parentCollectionId = destinationId,
                                    sortPosition = nextPosition + offset++,
                                    modifiedAt = now,
                                )
                            else it
                        },
                documents =
                    snapshot.documents.map {
                        if (it.parentCollectionId == id)
                            it.copy(parentCollectionId = destinationId, modifiedAt = now)
                        else it
                    },
            ) to Unit
        }

    override suspend fun updatePreferences(preferences: AppPreferences) = mutate {
        it.copy(preferences = preferences) to Unit
    }
}
