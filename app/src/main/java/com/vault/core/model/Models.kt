package com.vault.core.model

import androidx.compose.runtime.Immutable

enum class CardColor {
    Sage,
    Sand,
    Blue,
    Rose,
    Lavender,
    Slate,
    Terracotta,
}

enum class VaultIcon {
    Identity,
    Education,
    Vehicle,
    Travel,
    Finance,
    Medical,
    Work,
    Property,
    Folder,
    Document,
    Letter,
}

enum class ThemePreference {
    System,
    Light,
    Dark,
}

enum class LibraryLayout {
    Grid,
    List,
}

enum class AnimationPreference {
    System,
    Reduced,
}

/** No URI or filesystem path crosses this UI/domain boundary. */
@Immutable
data class Document(
    val id: String,
    val title: String,
    val parentCollectionId: String,
    val mimeType: String = "application/pdf",
    val originalFilename: String,
    val fileSize: Long,
    val pageCount: Int?,
    val cardColor: CardColor,
    val cardIcon: VaultIcon,
    val isPinned: Boolean = false,
    val walletPosition: Int = 0,
    val createdAt: Long,
    val modifiedAt: Long,
    val lastAccessedAt: Long? = null,
    val tags: List<String> = emptyList(),
    val storageStatus: DocumentStorageStatus = DocumentStorageStatus.Sample,
    val encryptedSize: Long = 0,
    val verifiedAt: Long? = null,
    val lastViewedPage: Int = 0,
    val previewEnabled: Boolean = false,
)

@Immutable
data class Collection(
    val id: String,
    val name: String,
    val parentCollectionId: String? = null,
    val icon: VaultIcon = VaultIcon.Folder,
    val color: CardColor = CardColor.Sage,
    val sortPosition: Int = 0,
    val createdAt: Long,
    val modifiedAt: Long,
)

/** Planned configuration is metadata only: no simulated security switches. */
@Immutable
data class FutureSecurityConfiguration(val available: Boolean = false)

@Immutable
data class AppPreferences(
    val theme: ThemePreference = ThemePreference.System,
    val libraryLayout: LibraryLayout = LibraryLayout.Grid,
    val animation: AnimationPreference = AnimationPreference.System,
    val security: FutureSecurityConfiguration = FutureSecurityConfiguration(),
    val sort: LibrarySort = LibrarySort.Custom,
)

@Immutable
private class VaultSnapshotIndex(
    documents: List<Document>,
    collections: List<Collection>,
) {
    val collectionsById: Map<String, Collection> = collections.associateBy { it.id }
    val documentsById: Map<String, Document> = documents.associateBy { it.id }
    val childrenByParent: Map<String?, List<Collection>> =
        collections.groupBy { it.parentCollectionId }.mapValues { (_, list) ->
            list.sortedBy { it.sortPosition }
        }
    val documentsByParent: Map<String, List<Document>> = documents.groupBy { it.parentCollectionId }
    val pinnedDocuments: List<Document> =
        documents.filter { it.isPinned }.sortedBy { it.walletPosition }
    val recentUnpinnedDocuments: List<Document> =
        documents
            .filterNot { it.isPinned }
            .sortedWith(
                compareByDescending<Document> { it.createdAt }
                    .thenByDescending { it.modifiedAt }
                    .thenBy { it.id }
            )
    val recentAllDocuments: List<Document> =
        documents.sortedWith(
            compareByDescending<Document> { it.createdAt }
                .thenByDescending { it.modifiedAt }
                .thenBy { it.id }
        )

    val ancestorsByCollection: Map<String, List<Collection>>
    val pathByCollection: Map<String, String>
    val documentCountByCollection: Map<String, Int>

    init {
        val ancestors = HashMap<String, List<Collection>>(collections.size)
        val paths = HashMap<String, String>(collections.size)
        for (collection in collections) {
            val chain = ArrayList<Collection>(4)
            val seen = HashSet<String>(4)
            var cursor: Collection? = collection
            while (cursor != null && seen.add(cursor.id)) {
                chain.add(cursor)
                cursor = collectionsById[cursor.parentCollectionId]
            }
            chain.reverse()
            ancestors[collection.id] = chain
            paths[collection.id] = chain.joinToString(" / ") { it.name }
        }
        ancestorsByCollection = ancestors
        pathByCollection = paths

        // Iterative bottom-up count accumulation (cycle-safe, handles 100+ depth levels).
        val order = ArrayList<String>(collections.size)
        val seenOrder = HashSet<String>(collections.size)
        val stack = ArrayDeque<String>()
        for (root in childrenByParent[null].orEmpty()) stack.addLast(root.id)
        for (c in collections) if (c.parentCollectionId !in collectionsById) stack.addLast(c.id)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (seenOrder.add(current)) {
                order.add(current)
                for (child in childrenByParent[current].orEmpty()) stack.addLast(child.id)
            }
        }
        val counts = HashMap<String, Int>(collections.size)
        for (c in collections) counts[c.id] = documentsByParent[c.id]?.size ?: 0
        for (i in order.indices.reversed()) {
            val id = order[i]
            val parentId = collectionsById[id]?.parentCollectionId
            if (parentId != null && parentId != id && parentId in counts) {
                counts[parentId] = (counts[parentId] ?: 0) + (counts[id] ?: 0)
            }
        }
        documentCountByCollection = counts
    }
}

@Immutable
data class VaultSnapshot(
    val documents: List<Document> = emptyList(),
    val collections: List<Collection> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val runtimeStatus: RuntimeStatus = RuntimeStatus.Ready,
    val problem: String? = null,
    val storage: StorageMetrics = StorageMetrics(),
    val recoveryNotices: List<String> = emptyList(),
) {
    private val index: VaultSnapshotIndex by lazy(LazyThreadSafetyMode.PUBLICATION) {
        VaultSnapshotIndex(documents, collections)
    }

    /** Precompute lookup tables off the main thread before delivering snapshots to Compose. */
    fun warmIndex(): VaultSnapshot {
        index
        return this
    }

    fun children(parent: String?): List<Collection> = index.childrenByParent[parent].orEmpty()

    fun documentsIn(parent: String): List<Document> = index.documentsByParent[parent].orEmpty()

    fun collection(id: String?): Collection? = if (id == null) null else index.collectionsById[id]

    fun document(id: String): Document? = index.documentsById[id]

    fun pinned(): List<Document> = index.pinnedDocuments

    fun recentDocuments(limit: Int = 3, excludePinned: Boolean = true): List<Document> =
        (if (excludePinned) index.recentUnpinnedDocuments else index.recentAllDocuments).take(limit)

    fun ancestors(id: String?): List<Collection> =
        if (id == null) emptyList() else index.ancestorsByCollection[id].orEmpty()

    fun descendantIds(id: String): Set<String> {
        val result = mutableSetOf<String>()
        val pending = ArrayDeque<String>()
        pending.add(id)
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            if (result.add(current)) children(current).forEach { pending.add(it.id) }
        }
        return result
    }

    fun documentCount(id: String): Int = index.documentCountByCollection[id] ?: 0

    fun path(id: String?): String = if (id == null) "" else index.pathByCollection[id].orEmpty()

    fun searchDocuments(query: String): List<Document> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return documents.filter {
            it.title.contains(q, true) ||
                it.tags.any { tag -> tag.contains(q, true) } ||
                path(it.parentCollectionId).contains(q, true)
        }
    }

    fun searchCollections(query: String): List<Collection> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return collections.filter { it.name.contains(q, true) }
    }
}

data class DocumentDraft(
    val title: String,
    val parentCollectionId: String = OTHER_COLLECTION_ID,
    val color: CardColor = CardColor.Sage,
    val icon: VaultIcon = VaultIcon.Document,
    val pin: Boolean = false,
    val pageCount: Int = 2,
)

const val OTHER_COLLECTION_ID = "other"

enum class DocumentStorageStatus {
    Sample,
    Stored,
    Missing,
    IntegrityFailed,
}

enum class RuntimeStatus {
    Loading,
    Ready,
    Unavailable,
}

enum class LibrarySort {
    Custom,
    Name,
}

@Immutable
data class StorageMetrics(
    val originalBytes: Long = 0,
    val encryptedBytes: Long? = null,
    val databaseBytes: Long? = null,
    val availableBytes: Long? = null,
)

fun Document.pageDescription(): String =
    pageCount?.let { "$it ${if (it == 1) "page" else "pages"}" } ?: "PDF · Pages unknown"

fun Document.storageLabel(): String =
    when (storageStatus) {
        DocumentStorageStatus.Stored -> "Encrypted PDF"
        DocumentStorageStatus.Missing -> "File missing"
        DocumentStorageStatus.IntegrityFailed -> "Integrity failed"
        DocumentStorageStatus.Sample -> "Fictional sample"
    }
