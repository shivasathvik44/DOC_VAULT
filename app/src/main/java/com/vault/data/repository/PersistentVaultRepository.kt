package com.vault.data.repository

import androidx.room.withTransaction
import com.vault.core.common.*
import com.vault.core.model.*
import com.vault.core.model.Collection
import com.vault.core.security.*
import com.vault.data.local.*
import com.vault.data.mock.*
import com.vault.data.storage.DocumentStorage
import com.vault.domain.repository.VaultRepository
import com.vault.feature.adddocument.*
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Crash hooks are injected only by tests. Errors model process death and intentionally bypass
 * compensation.
 */
enum class StorageBoundary {
    Reserved,
    StagedFile,
    BeforePromotion,
    PromotedFile,
    BeforeReady,
    Ready,
    DeleteMarked,
    DeleteFile,
}

class PersistentVaultRepository(
    val database: VaultDatabase,
    val storage: DocumentStorage,
    private val keys: KeyManager,
    private val scope: CoroutineScope,
    private val boundary: (StorageBoundary) -> Unit = {},
) : VaultRepository {
    private val dao = database.dao()
    private val metadata = MetadataCrypto(keys)
    private val crypto = DocumentCrypto(keys)
    private val mutex = Mutex()
    private val leases = mutableMapOf<String, Int>()
    private var activeBatch: String? = null
    private var observation: Job? = null
    private val mutable = MutableStateFlow(VaultSnapshot(runtimeStatus = RuntimeStatus.Loading))
    override val state = mutable.asStateFlow()
    private val textCache = mutableMapOf<String, Pair<ByteArray, DocumentText>>()
    private val nameCache = mutableMapOf<String, Pair<ByteArray, String>>()

    suspend fun initialize() =
        withContext(Dispatchers.IO) {
            try {
                val raw = dao.read()
                keys.initialize(
                    allowCreate =
                        raw == null &&
                            dao.collectionCount() == 0 &&
                            dao.documents().isEmpty() &&
                            !storage.containsProtectedData()
                )
                if (raw == null)
                    database.withTransaction {
                        val control =
                            VaultControl(keyCheck = metadata.seal("control", "vault-key-check-v1"))
                        dao.control(control)
                        val defaults = DefaultCollections.create(System.currentTimeMillis())
                        // Defaults have no documents; schema does not constrain future
                        // academic/custom collections.
                        for (c in defaults) dao.collections(listOf(collectionEntity(c)))
                        dao.control(control.copy(initialized = true))
                    }
                else {
                    if (
                        metadata.open("control", raw.control.keyCheck) != "vault-key-check-v1" ||
                            !raw.control.initialized
                    )
                        throw VaultFailure(FailureCode.InvalidKey)
                    if (
                        raw.collections.none { it.id == OTHER_COLLECTION_ID && it.parentId == null }
                    )
                        throw VaultFailure(FailureCode.StorageUnavailable)
                }
                reconcile()
                refresh()
                observation?.cancel()
                observation =
                    scope.launch(Dispatchers.IO) {
                        dao.observe()
                            .catch { error ->
                                currentCoroutineContext().ensureActive()
                                unavailable(
                                    if (error is VaultFailure) error.code
                                    else FailureCode.StorageUnavailable
                                )
                            }
                            .collect { _ ->
                                try {
                                    mutex.withLock { refresh() }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (error: Exception) {
                                    unavailable(
                                        if (error is VaultFailure) error.code
                                        else FailureCode.StorageUnavailable
                                    )
                                }
                            }
                    }
            } catch (e: VaultFailure) {
                unavailable(e.code)
            } catch (_: Exception) {
                unavailable(FailureCode.StorageUnavailable)
            }
        }

    suspend fun retryInitialization() {
        observation?.cancelAndJoin()
        mutex.withLock {
            mutable.value = VaultSnapshot(runtimeStatus = RuntimeStatus.Loading)
            initialize()
        }
    }

    private fun unavailable(code: FailureCode) {
        mutable.value =
            VaultSnapshot(runtimeStatus = RuntimeStatus.Unavailable, problem = code.description)
    }

    private suspend fun refresh() {
        dao.read()?.let { mutable.value = map(it) }
    }

    private fun collectionEntity(c: Collection) =
        CollectionEntity(
            c.id,
            c.parentCollectionId,
            metadata.seal("collection/${c.id}", c.name),
            c.icon.name,
            c.color.name,
            c.sortPosition,
            c.createdAt,
            c.modifiedAt,
        )

    private fun map(raw: DatabaseVault): VaultSnapshot {
        textCache.keys.retainAll(raw.documents.map { it.id }.toSet())
        nameCache.keys.retainAll(raw.collections.map { it.id }.toSet())
        val collections =
            raw.collections.map { row ->
                val cached = nameCache[row.id]
                val name =
                    if (cached != null && cached.first.contentEquals(row.nameCipher)) cached.second
                    else
                        metadata.open("collection/${row.id}", row.nameCipher).also {
                            nameCache[row.id] = row.nameCipher to it
                        }
                Collection(
                    row.id,
                    name,
                    row.parentId,
                    VaultIcon.valueOf(row.icon),
                    CardColor.valueOf(row.color),
                    row.position,
                    row.created,
                    row.modified,
                )
            }
        val docs =
            raw.documents
                .filter { it.state in setOf("Ready", "Missing", "IntegrityFailed") }
                .map { row ->
                    val cached = textCache[row.id]
                    val text =
                        if (cached != null && cached.first.contentEquals(row.metadata))
                            cached.second
                        else
                            metadata.readDocument(row.id, row.metadata).also {
                                textCache[row.id] = row.metadata to it
                            }
                    Document(
                        row.id,
                        text.title,
                        row.parentId,
                        row.mime,
                        text.filename,
                        row.originalSize,
                        row.pages,
                        CardColor.valueOf(row.color),
                        VaultIcon.valueOf(row.icon),
                        row.pinned,
                        row.position,
                        row.created,
                        row.modified,
                        row.accessed,
                        text.tags,
                        when (row.state) {
                            "Missing" -> DocumentStorageStatus.Missing
                            "IntegrityFailed" -> DocumentStorageStatus.IntegrityFailed
                            else -> DocumentStorageStatus.Stored
                        },
                        row.encryptedSize,
                        row.verifiedAt,
                        lastViewedPage = row.lastViewedPage,
                        previewEnabled = row.previewEnabled,
                    )
                }
        val dbPath = database.openHelper.writableDatabase.path
        val dbBytes =
            dbPath?.let { path ->
                val dbFile = File(path)
                listOf(dbFile, File(path + "-wal"), File(path + "-shm")).sumOf { it.length() }
            }
        return VaultSnapshot(
            docs,
            collections,
            AppPreferences(
                ThemePreference.valueOf(raw.control.theme),
                LibraryLayout.valueOf(raw.control.layout),
                AnimationPreference.valueOf(raw.control.motion),
                sort = LibrarySort.valueOf(raw.control.sort),
            ),
            storage =
                StorageMetrics(
                    docs.sumOf { it.fileSize },
                    storage.actualBytes(),
                    dbBytes,
                    storage.available(),
                ),
            recoveryNotices = raw.notices.map { noticeMessage(it.code) }.distinct(),
        ).warmIndex()
    }

    private fun noticeMessage(code: String) =
        when (code) {
            "InterruptedImport" ->
                "An interrupted import was rolled back. Previously imported documents were preserved."
            "RetainedOrphan" -> "An unreferenced encrypted file was retained for recovery review."
            "PendingDeletion" -> "A deletion could not finish. It will be retried when Vault opens."
            else -> "A storage operation needs attention. Existing data has been preserved."
        }

    private suspend fun ready(): DatabaseVault {
        if (state.value.runtimeStatus != RuntimeStatus.Ready)
            throw VaultFailure(FailureCode.StorageUnavailable)
        return dao.read() ?: throw VaultFailure(FailureCode.StorageUnavailable)
    }

    private suspend fun edit(operation: suspend InMemoryVaultRepository.() -> Unit) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val raw = ready()
                val before = map(raw)
                val engine = InMemoryVaultRepository(before)
                try {
                    engine.operation()
                } catch (_: IllegalArgumentException) {
                    throw VaultFailure(FailureCode.InvalidChange)
                }
                val after = engine.state.value
                database.withTransaction {
                    // Move children/documents before deleting collection containers.
                    for (c in after.collections) if (before.collection(c.id) != c)
                        dao.collections(listOf(collectionEntity(c)))
                    for (d in after.documents) {
                        val previous = before.document(d.id)
                        if (previous != d) {
                            val row = raw.documents.first { it.id == d.id }
                            dao.document(
                                row.copy(
                                    parentId = d.parentCollectionId,
                                    metadata =
                                        if (
                                            previous == null ||
                                                previous.title != d.title ||
                                                previous.tags != d.tags
                                        )
                                            metadata.document(d)
                                        else row.metadata,
                                    color = d.cardColor.name,
                                    icon = d.cardIcon.name,
                                    pinned = d.isPinned,
                                    position = d.walletPosition,
                                    modified = d.modifiedAt,
                                    accessed = d.lastAccessedAt,
                                )
                            )
                        }
                    }
                    for (c in before.collections) if (after.collection(c.id) == null)
                        dao.deleteCollection(c.id)
                    val p = after.preferences
                    dao.control(
                        raw.control.copy(
                            theme = p.theme.name,
                            layout = p.libraryLayout.name,
                            motion = p.animation.name,
                            sort = p.sort.name,
                        )
                    )
                }
                refresh()
            }
        }

    override suspend fun importSamples(drafts: List<DocumentDraft>): List<String> =
        throw VaultFailure(FailureCode.Unsupported)

    override suspend fun renameDocument(id: String, title: String) = edit {
        renameDocument(id, title)
    }

    override suspend fun moveDocument(id: String, parentId: String) = edit {
        moveDocument(id, parentId)
    }

    override suspend fun setPinned(id: String, pinned: Boolean) = edit { setPinned(id, pinned) }

    override suspend fun reorderWallet(orderedIds: List<String>) = edit {
        reorderWallet(orderedIds)
    }

    override suspend fun markAccessed(id: String) = edit { markAccessed(id) }

    override suspend fun createCollection(
        name: String,
        parentId: String?,
        icon: VaultIcon,
        color: CardColor,
    ): String {
        var id = ""
        edit { id = createCollection(name, parentId, icon, color) }
        return id
    }

    override suspend fun updateCollection(
        id: String,
        name: String,
        icon: VaultIcon,
        color: CardColor,
    ) = edit { updateCollection(id, name, icon, color) }

    override suspend fun moveCollection(id: String, parentId: String?) = edit {
        moveCollection(id, parentId)
    }

    override suspend fun deleteEmptyCollection(id: String) = edit { deleteEmptyCollection(id) }

    override suspend fun relocateContentsAndDelete(id: String, destinationId: String) = edit {
        relocateContentsAndDelete(id, destinationId)
    }

    override suspend fun updatePreferences(preferences: AppPreferences) = edit {
        updatePreferences(preferences)
    }

    suspend fun prepareImport(
        sources: List<PdfSource>,
        options: ImportOptions,
        progress: (Int, Long, Long?) -> Unit,
    ): PreparedImport =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val raw = ready()
                if (activeBatch != null) throw VaultFailure(FailureCode.Busy)
                ImportValidation.selection(sources)
                if (raw.collections.none { it.id == options.parentId })
                    throw VaultFailure(FailureCode.InvalidChange)
                storage.ensureSpace(sources.mapNotNull { it.reportedSize }.sum())
                val batchId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                val documents =
                    sources.map { source ->
                        val id = UUID.randomUUID().toString()
                        val title =
                            (options.title?.takeIf { sources.size == 1 && it.isNotBlank() }
                                    ?: source.filename.removeSuffix(".pdf"))
                                .trim()
                                .take(120)
                                .ifBlank { "Document" }
                        val doc =
                            Document(
                                id,
                                title,
                                options.parentId,
                                originalFilename = source.filename,
                                fileSize = 0,
                                pageCount = null,
                                cardColor = options.color,
                                cardIcon = options.icon,
                                isPinned = options.pin,
                                createdAt = now,
                                modifiedAt = now,
                                storageStatus = DocumentStorageStatus.Stored,
                            )
                        DocumentEntity(
                            id,
                            options.parentId,
                            metadata.document(doc),
                            originalSize = 0,
                            storageId = UUID.randomUUID().toString(),
                            color = options.color.name,
                            icon = options.icon.name,
                            pinned = options.pin,
                            position = 0,
                            created = now,
                            modified = now,
                            batchId = batchId,
                        )
                    }
                try {
                    activeBatch = batchId
                    database.withTransaction {
                        dao.batch(BatchEntity(batchId, "Importing", now))
                        documents.forEach { dao.document(it) }
                    }
                    boundary(StorageBoundary.Reserved)
                    val duplicates = mutableListOf<Duplicate>()
                    val tokens = mutableMapOf<String, String>()
                    var completedBytes = 0L
                    val total =
                        if (sources.all { it.reportedSize != null })
                            sources.sumOf { it.reportedSize!! }
                        else null
                    for ((index, source) in sources.withIndex()) {
                        val row = documents[index]
                        val context = currentCoroutineContext()
                        val result =
                            runInterruptible(Dispatchers.IO) {
                                crypto.encrypt(
                                    source,
                                    storage.staged(row.storageId),
                                    row.id,
                                    row.storageId,
                                ) { count ->
                                    context.ensureActive()
                                    if (completedBytes + count > ImportLimits.MAX_BATCH_BYTES)
                                        throw VaultFailure(FailureCode.TooLarge)
                                    if (count % (1024 * 1024) < ImportLimits.BUFFER_BYTES)
                                        storage.ensureSpace()
                                    progress(index + 1, completedBytes + count, total)
                                }
                            }
                        val verified =
                            crypto.verify(storage.staged(row.storageId), row.id, row.storageId) {
                                context.ensureActive()
                            }
                        if (
                            result.bytes != verified.bytes ||
                                !MessageDigest.isEqual(result.digest, verified.digest)
                        )
                            throw VaultFailure(FailureCode.Integrity)
                        val token = keys.fingerprint(result.digest)
                        result.digest.fill(0)
                        verified.digest.fill(0)
                        val existing =
                            raw.documents.firstOrNull {
                                it.state in setOf("Ready", "Missing", "IntegrityFailed") &&
                                    it.fingerprint?.contentEquals(token) == true
                            }
                        val tokenKey =
                            android.util.Base64.encodeToString(token, android.util.Base64.NO_WRAP)
                        val earlier = tokens[tokenKey]
                        if (existing != null || earlier != null)
                            duplicates +=
                                Duplicate(
                                    row.id,
                                    source.filename,
                                    existing?.id,
                                    earlier != null && existing == null,
                                )
                        tokens.putIfAbsent(tokenKey, row.id)
                        dao.document(
                            row.copy(
                                originalSize = result.bytes,
                                encryptedSize = storage.staged(row.storageId).length(),
                                fingerprint = token,
                                verifiedAt = System.currentTimeMillis(),
                            )
                        )
                        completedBytes += result.bytes
                        boundary(StorageBoundary.StagedFile)
                    }
                    PreparedImport(batchId, documents.map { it.id }, duplicates)
                } catch (e: CancellationException) {
                    withContext(NonCancellable) { rollback(batchId) }
                    throw e
                } catch (e: Exception) {
                    withContext(NonCancellable) { rollback(batchId) }
                    when (e) {
                        is VaultFailure -> throw e
                        is SecurityException -> throw VaultFailure(FailureCode.AccessLost)
                        is IOException -> {
                            val noSpace =
                                generateSequence<Throwable>(e) { it.cause }
                                    .any {
                                        it is android.system.ErrnoException &&
                                            it.errno == android.system.OsConstants.ENOSPC
                                    }
                            throw VaultFailure(
                                if (noSpace) FailureCode.NoSpace else FailureCode.StorageUnavailable
                            )
                        }
                        else -> throw VaultFailure(FailureCode.StorageUnavailable)
                    }
                }
            }
        }

    suspend fun commitImport(
        prepared: PreparedImport,
        keepDuplicateIds: Set<String> = emptySet(),
    ): List<String> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (activeBatch != prepared.batchId) throw VaultFailure(FailureCode.InvalidChange)
                val skip = prepared.duplicates.map { it.documentId }.toSet() - keepDuplicateIds
                try {
                    currentCoroutineContext().ensureActive()
                    withContext(NonCancellable) {
                        val rows = dao.documents().filter { it.batchId == prepared.batchId }
                        if (rows.size != prepared.documentIds.size)
                            throw VaultFailure(FailureCode.StorageUnavailable)
                        val approved = rows.filterNot { it.id in skip }
                        for (row in rows.filter { it.id in skip }) {
                            storage.removeUncommitted(row.storageId)
                            dao.deleteDocument(row.id)
                        }
                        dao.batch(
                            BatchEntity(prepared.batchId, "Committing", System.currentTimeMillis())
                        )
                        boundary(StorageBoundary.BeforePromotion)
                        for (row in approved) {
                            storage.promote(row.storageId)
                            boundary(StorageBoundary.PromotedFile)
                        }
                        boundary(StorageBoundary.BeforeReady)
                        database.withTransaction {
                            val raw = ready()
                            var position =
                                raw.documents.count {
                                    it.state in setOf("Ready", "Missing", "IntegrityFailed") &&
                                        it.pinned
                                }
                            for (row in approved) dao.document(
                                row.copy(
                                    state = "Ready",
                                    position = if (row.pinned) position++ else 0,
                                )
                            )
                            dao.batch(
                                BatchEntity(prepared.batchId, "Ready", System.currentTimeMillis())
                            )
                        }
                        activeBatch = null
                        refresh()
                        boundary(StorageBoundary.Ready)
                        approved.map { it.id }
                    }
                } catch (e: CancellationException) {
                    withContext(NonCancellable) { rollback(prepared.batchId) }
                    throw e
                } catch (e: Exception) {
                    withContext(NonCancellable) { rollback(prepared.batchId) }
                    throw if (e is VaultFailure) e else VaultFailure(FailureCode.StorageUnavailable)
                }
            }
        }

    suspend fun cancelImport(batchId: String) =
        withContext(Dispatchers.IO + NonCancellable) {
            mutex.withLock {
                rollback(batchId)
                refresh()
            }
        }

    private suspend fun rollback(batchId: String) {
        // A Ready batch is never compensated: its ready transaction is the commit point.
        if (dao.batches().firstOrNull { it.id == batchId }?.state == "Ready") {
            activeBatch = null
            return
        }
        try {
            val rows = dao.documents().filter { it.batchId == batchId }
            if (rows.any { it.state in setOf("Ready", "Missing", "IntegrityFailed") }) {
                dao.notice(RecoveryNotice(batchId, "InconsistentBatch"))
                activeBatch = null
                return
            }
            rows.forEach { storage.removeUncommitted(it.storageId) }
            database.withTransaction {
                rows.forEach { dao.deleteDocument(it.id) }
                dao.deleteBatch(batchId)
            }
        } catch (_: Exception) {
            dao.notice(RecoveryNotice(batchId, "PendingImport"))
        }
        activeBatch = null
    }

    suspend fun authenticatedSource(id: String): AuthenticatedDocumentSource =
        suspendCancellableCoroutine { continuation ->
            val job =
                scope.launch(Dispatchers.IO) {
                    try {
                        val source = authenticateSourceInternal(id)
                        continuation.resume(source) { _, resource, _ -> resource.close() }
                    } catch (error: Throwable) {
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
                }
            continuation.invokeOnCancellation { job.cancel() }
            job.invokeOnCompletion {
                if (it != null && continuation.isActive) continuation.cancel(it)
            }
        }

    private suspend fun authenticateSourceInternal(id: String): AuthenticatedDocumentSource =
        withContext(Dispatchers.IO) {
            val lease =
                mutex.withLock {
                    val row =
                        ready().documents.firstOrNull {
                            it.id == id && it.state in setOf("Ready", "IntegrityFailed")
                        } ?: throw VaultFailure(FailureCode.StorageUnavailable)
                    val input =
                        try {
                            java.io.FileInputStream(storage.final(row.storageId))
                        } catch (_: Exception) {
                            throw VaultFailure(FailureCode.StorageUnavailable)
                        }
                    synchronized(leases) { leases[id] = (leases[id] ?: 0) + 1 }
                    SecureReadLease(
                        input,
                        row.id,
                        row.storageId,
                        row.originalSize,
                        row.fingerprint ?: byteArrayOf(),
                    ) {
                        synchronized(leases) {
                            val remaining = (leases[id] ?: 1) - 1
                            if (remaining == 0) leases.remove(id) else leases[id] = remaining
                        }
                    }
                }
            val context = currentCoroutineContext()
            val source = crypto.authenticate(lease) { context.ensureActive() }
            try {
                mutex.withLock {
                    val row = ready().documents.first { it.id == id }
                    dao.document(row.copy(state = "Ready", verifiedAt = System.currentTimeMillis()))
                    refresh()
                }
                source
            } catch (e: Throwable) {
                source.close()
                throw e
            }
        }

    suspend fun viewerProgress(
        id: String,
        page: Int? = null,
        pages: Int? = null,
        cover: Boolean? = null,
    ) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val row = ready().documents.firstOrNull { it.id == id } ?: return@withLock
                dao.document(
                    row.copy(
                        lastViewedPage = page?.coerceAtLeast(0) ?: row.lastViewedPage,
                        pages = pages?.takeIf { it in 1..10000 } ?: row.pages,
                        previewEnabled = cover ?: row.previewEnabled,
                    )
                )
                refresh()
            }
        }

    override suspend fun deleteDocument(id: String) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (synchronized(leases) { (leases[id] ?: 0) > 0 })
                    throw VaultFailure(FailureCode.InUse)
                val raw = ready()
                val row =
                    raw.documents.firstOrNull { it.id == id }
                        ?: throw VaultFailure(FailureCode.InvalidChange)
                withContext(NonCancellable) {
                    database.withTransaction {
                        dao.document(row.copy(state = "Deleting", pinned = false))
                        raw.documents
                            .filter {
                                it.id != id &&
                                    it.state in setOf("Ready", "Missing", "IntegrityFailed") &&
                                    it.pinned
                            }
                            .sortedBy { it.position }
                            .forEachIndexed { index, d -> dao.document(d.copy(position = index)) }
                    }
                    boundary(StorageBoundary.DeleteMarked)
                    try {
                        storage.delete(row.storageId)
                        boundary(StorageBoundary.DeleteFile)
                        dao.deleteDocument(id)
                    } catch (e: Exception) {
                        dao.notice(RecoveryNotice(id, "PendingDeletion"))
                        refresh()
                        throw VaultFailure(FailureCode.StorageUnavailable)
                    }
                    textCache.remove(id)
                    refresh()
                }
            }
        }

    suspend fun verifyDocument(id: String) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val row =
                    ready().documents.firstOrNull { it.id == id }
                        ?: throw VaultFailure(FailureCode.InvalidChange)
                try {
                    val result = crypto.verify(storage.final(row.storageId), row.id, row.storageId)
                    if (
                        result.bytes != row.originalSize ||
                            !MessageDigest.isEqual(keys.fingerprint(result.digest), row.fingerprint)
                    )
                        throw VaultFailure(FailureCode.Integrity)
                    result.digest.fill(0)
                    dao.document(row.copy(state = "Ready", verifiedAt = System.currentTimeMillis()))
                    refresh()
                } catch (e: Exception) {
                    if (
                        e is VaultFailure &&
                            e.code in
                                setOf(
                                    FailureCode.MissingKey,
                                    FailureCode.KeyInvalidated,
                                    FailureCode.KeyUnavailable,
                                    FailureCode.UnsupportedCrypto,
                                )
                    ) {
                        unavailable(e.code)
                        throw e
                    }
                    dao.document(
                        row.copy(
                            state =
                                if (storage.final(row.storageId).exists()) "IntegrityFailed"
                                else "Missing",
                            verifiedAt = null,
                        )
                    )
                    refresh()
                    throw VaultFailure(FailureCode.Integrity)
                }
            }
        }

    suspend fun reconcile() {
        val batches = dao.batches()
        for (batch in batches.filter { it.state != "Ready" }) {
            rollback(batch.id)
            dao.notice(
                RecoveryNotice(
                    batch.id,
                    if (dao.batches().any { it.id == batch.id }) "PendingImport"
                    else "InterruptedImport",
                )
            )
        }
        for (row in dao.documents()) {
            if (row.state == "Deleting") {
                try {
                    storage.delete(row.storageId)
                    dao.deleteDocument(row.id)
                } catch (_: Exception) {
                    dao.notice(RecoveryNotice(row.id, "PendingDeletion"))
                }
            } else if (
                row.state in setOf("Ready", "Missing", "IntegrityFailed") &&
                    !storage.final(row.storageId).exists()
            )
                dao.document(row.copy(state = "Missing", verifiedAt = null))
        }
        val tracked = dao.documents().map { it.storageId }.toSet()
        for (file in
            storage.staging.listFiles()?.toList().orEmpty() +
                storage.documents.listFiles()?.toList().orEmpty()) {
            if (file.name.substringBeforeLast('.') !in tracked) {
                storage.retainOrphan(file)
                dao.notice(RecoveryNotice(UUID.randomUUID().toString(), "RetainedOrphan"))
            }
        }
    }

    suspend fun close() {
        observation?.cancelAndJoin()
        withContext(Dispatchers.IO) {
            textCache.clear()
            nameCache.clear()
            database.close()
        }
    }
}
