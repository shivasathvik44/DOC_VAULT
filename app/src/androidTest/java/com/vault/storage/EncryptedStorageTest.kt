package com.vault.storage

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vault.core.common.*
import com.vault.core.model.*
import com.vault.core.security.*
import com.vault.data.local.*
import com.vault.data.repository.*
import com.vault.feature.adddocument.*
import java.io.*
import java.security.*
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/**
 * All crypto tests here use actual Android Keystore keys and the production Tink/storage
 * implementation.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedStorageTest {
    private val harnesses = mutableListOf<Harness>()

    private suspend fun vault(hook: (StorageBoundary) -> Unit = {}, free: (() -> Long)? = null) =
        Harness(hook, free).also {
            harnesses += it
            it.start()
        }

    @After
    fun cleanup() {
        harnesses.forEach { it.dispose() }
    }

    @Test
    fun initializesEmptyAndDoesNotReseedCustomizations() =
        runBlocking<Unit> {
            val h = vault()
            assertTrue(h.repo.state.value.documents.isEmpty())
            assertEquals(14, h.repo.state.value.collections.size)
            h.repo.deleteEmptyCollection("other-education")
            h.repo.updateCollection(
                "identity",
                "Custom identity",
                VaultIcon.Identity,
                CardColor.Blue,
            )
            h.reopen()
            assertNull(h.repo.state.value.collection("other-education"))
            assertEquals("Custom identity", h.repo.state.value.collection("identity")!!.name)
            assertEquals(
                OTHER_COLLECTION_ID,
                h.repo.state.value.collection(OTHER_COLLECTION_ID)!!.id,
            )
        }

    @Test
    fun roundTripDigestAndLengthMatchOriginalBytes() =
        runBlocking<Unit> {
            val h = vault()
            val source = SyntheticPdf(marker = "BYTE_PRESERVATION")
            val expected =
                MessageDigest.getInstance("SHA-256").digest(source.open().use { it.readBytes() })
            val id = h.add(source).single()
            val row = h.database.dao().documents().single()
            val actual =
                DocumentCrypto(h.keys).verify(h.storage.final(row.storageId), id, row.storageId)
            assertArrayEquals(expected, actual.digest)
            assertEquals(source.actualSize, actual.bytes)
            assertNull(h.repo.state.value.document(id)!!.pageCount)
            assertEquals(
                DocumentStorageStatus.Stored,
                h.repo.state.value.document(id)!!.storageStatus,
            )
            assertTrue(h.storage.staging.listFiles()!!.isEmpty())
        }

    @Test
    fun repeatedEncryptionUsesDistinctKeysNoncesAndCiphertext() =
        runBlocking<Unit> {
            val h = vault()
            val source = SyntheticPdf()
            h.add(source)
            val prepared = h.repo.prepareImport(listOf(source), ImportOptions(null)) { _, _, _ -> }
            assertEquals(1, prepared.duplicates.size)
            h.repo.commitImport(prepared, prepared.documentIds.toSet())
            val rows = h.database.dao().documents()
            assertFalse(
                h.storage
                    .final(rows[0].storageId)
                    .readBytes()
                    .contentEquals(h.storage.final(rows[1].storageId).readBytes())
            )
            assertArrayEquals(rows[0].fingerprint, rows[1].fingerprint)
        }

    @Test
    fun duplicateSkipPreservesOriginalAndBatchDetectsDuplicates() =
        runBlocking<Unit> {
            val h = vault()
            val source = SyntheticPdf()
            val original = h.add(source).single()
            val before = h.repo.state.value.document(original)
            val duplicate =
                h.repo.prepareImport(
                    listOf(source, source),
                    ImportOptions(null, parentId = "identity", pin = true),
                ) { _, _, _ ->
                }
            assertEquals(2, duplicate.duplicates.size)
            assertTrue(h.repo.commitImport(duplicate).isEmpty())
            assertEquals(before, h.repo.state.value.document(original))
            assertEquals(1, h.repo.state.value.documents.size)
            val new = SyntheticPdf(marker = "DIFFERENT_BATCH")
            val batch = h.repo.prepareImport(listOf(new, new), ImportOptions(null)) { _, _, _ -> }
            assertEquals(1, batch.duplicates.size)
            assertTrue(batch.duplicates.single().earlierInBatch)
            assertEquals(1, h.repo.commitImport(batch).size)
        }

    @Test
    fun distinctContentWithSameFilenameBothPersist() =
        runBlocking<Unit> {
            val h = vault()
            val ids =
                h.add(
                    SyntheticPdf(filename = "same.pdf", marker = "FIRST"),
                    SyntheticPdf(filename = "same.pdf", marker = "SECOND"),
                )
            assertEquals(2, ids.size)
            h.reopen()
            assertEquals(2, h.repo.state.value.documents.size)
        }

    @Test
    fun metadataOperationsPreferencesWalletAndHierarchyPersistAcrossReopen() =
        runBlocking<Unit> {
            val h = vault()
            val ids =
                h.add(
                    SyntheticPdf(marker = "A"),
                    SyntheticPdf(marker = "B"),
                    options = ImportOptions(null, pin = true),
                )
            val parent =
                h.repo.createCollection(
                    "Private study",
                    "education",
                    VaultIcon.Education,
                    CardColor.Blue,
                )
            var child = parent
            repeat(25) {
                child =
                    h.repo.createCollection("Level $it", child, VaultIcon.Folder, CardColor.Sage)
            }
            h.repo.moveDocument(ids[0], child)
            h.repo.renameDocument(ids[0], "Persistent title")
            h.repo.reorderWallet(ids.reversed())
            h.repo.updatePreferences(
                AppPreferences(
                    ThemePreference.Dark,
                    LibraryLayout.List,
                    AnimationPreference.Reduced,
                    sort = LibrarySort.Name,
                )
            )
            h.reopen()
            val state = h.repo.state.value
            assertEquals("Persistent title", state.document(ids[0])!!.title)
            assertEquals(27, state.ancestors(child).size)
            assertEquals(ids.reversed(), state.pinned().map { it.id })
            assertEquals(LibrarySort.Name, state.preferences.sort)
            assertEquals(ThemePreference.Dark, state.preferences.theme)
            failure { h.repo.moveCollection(parent, child) }
        }

    @Test
    fun foreignKeysAndTransactionRollbackAreEnforced() =
        runBlocking<Unit> {
            val h = vault()
            val batch = UUID.randomUUID().toString()
            try {
                h.database.withTransaction {
                    h.database.dao().batch(BatchEntity(batch, "Importing", 1))
                    h.database
                        .dao()
                        .document(
                            DocumentEntity(
                                UUID.randomUUID().toString(),
                                "missing",
                                byteArrayOf(1),
                                originalSize = 0,
                                storageId = UUID.randomUUID().toString(),
                                color = "Sage",
                                icon = "Document",
                                pinned = false,
                                position = 0,
                                created = 1,
                                modified = 1,
                                batchId = batch,
                            )
                        )
                }
                fail("Foreign key must reject the row")
            } catch (_: android.database.sqlite.SQLiteConstraintException) {}
            assertTrue(h.database.dao().batches().none { it.id == batch })
            assertTrue(h.database.dao().documents().isEmpty())
        }

    @Test
    fun collectionRemovalRelocatesDocumentsAndNestedCollections() =
        runBlocking<Unit> {
            val h = vault()
            val id =
                h.add(SyntheticPdf(), options = ImportOptions(null, parentId = "btech")).single()
            val child =
                h.repo.createCollection("Custom child", "btech", VaultIcon.Folder, CardColor.Rose)
            failure { h.repo.deleteEmptyCollection("btech") }
            h.repo.relocateContentsAndDelete("btech", OTHER_COLLECTION_ID)
            h.reopen()
            assertNull(h.repo.state.value.collection("btech"))
            assertEquals(OTHER_COLLECTION_ID, h.repo.state.value.document(id)!!.parentCollectionId)
            assertEquals(
                OTHER_COLLECTION_ID,
                h.repo.state.value.collection(child)!!.parentCollectionId,
            )
            failure { h.repo.deleteEmptyCollection(OTHER_COLLECTION_ID) }
        }

    @Test
    fun plaintextPrivateStringsNeverReachDatabaseWalPreferencesOrEncryptedFiles() =
        runBlocking<Unit> {
            val h = vault()
            val marker = "SYNTHETIC_PRIVATE_938B18C7"
            val parent =
                h.repo.createCollection(
                    "$marker-collection",
                    null,
                    VaultIcon.Folder,
                    CardColor.Sage,
                )
            h.add(
                SyntheticPdf(filename = "$marker-filename.pdf", marker = marker),
                options = ImportOptions("$marker-title", parent),
            )
            val doc = h.repo.state.value.documents.single()
            val row = h.database.dao().documents().single()
            h.database
                .dao()
                .document(
                    row.copy(
                        metadata =
                            MetadataCrypto(h.keys).document(doc.copy(tags = listOf("$marker-tag")))
                    )
                )
            h.reopen()
            assertEquals(1, h.repo.state.value.searchDocuments("$marker-tag").size)
            h.database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
            for (file in h.root.walkTopDown().filter { it.isFile }) {
                val bytes = file.readBytes()
                assertFalse(
                    "Private UTF-8 marker in ${file.extension}",
                    bytes.containsSequence(marker.toByteArray()),
                )
                val utf16 = marker.toByteArray(Charsets.UTF_16LE)
                assertFalse(
                    "Private UTF-16 marker in ${file.extension}",
                    bytes.containsSequence(utf16),
                )
            }
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            for (role in listOf("documents", "metadata", "fingerprints")) assertNull(
                store.getKey("${h.prefix}.$role", null).encoded
            )
        }

    @Test
    fun tamperingAndInvalidTagsAreRejectedWithoutDeletingFiles() =
        runBlocking<Unit> {
            val h = vault()
            val id = h.add(SyntheticPdf()).single()
            val row = h.database.dao().documents().single()
            val file = h.storage.final(row.storageId)
            val original = file.readBytes()
            for (index in listOf(original.lastIndex, original.size - 20)) {
                val corrupted = original.copyOf()
                corrupted[index] = (corrupted[index].toInt() xor 1).toByte()
                file.writeBytes(corrupted)
                failure { DocumentCrypto(h.keys).verify(file, id, row.storageId) }
                assertTrue(file.exists())
            }
            file.writeBytes(original)
            h.repo.verifyDocument(id)
            assertNotNull(h.repo.state.value.document(id)!!.verifiedAt)
        }

    @Test
    fun wrongKeySwappedIdentityTruncationAndUnsupportedHeaderFailSafely() =
        runBlocking<Unit> {
            val h = vault()
            val other = vault()
            val id = h.add(SyntheticPdf()).single()
            val row = h.database.dao().documents().single()
            val file = h.storage.final(row.storageId)
            val original = file.readBytes()
            failure { DocumentCrypto(other.keys).verify(file, id, row.storageId) }
            failure {
                DocumentCrypto(h.keys)
                    .verify(file, UUID.randomUUID().toString(), UUID.randomUUID().toString())
            }
            file.writeBytes(original.copyOf(original.size - 1))
            failure { DocumentCrypto(h.keys).verify(file, id, row.storageId) }
            file.writeBytes(original)
            RandomAccessFile(file, "rw").use {
                it.seek(8)
                it.writeInt(2)
            }
            assertEquals(
                FailureCode.InvalidFormat,
                failure { DocumentCrypto(h.keys).verify(file, id, row.storageId) }.code,
            )
            file.writeBytes(original)
            RandomAccessFile(file, "rw").use {
                it.seek(12)
                it.writeInt(Int.MAX_VALUE)
            }
            assertEquals(
                FailureCode.InvalidFormat,
                failure { DocumentCrypto(h.keys).verify(file, id, row.storageId) }.code,
            )
        }

    @Test
    fun missingKeysNeverRegenerateOverExistingData() =
        runBlocking<Unit> {
            for (role in listOf("documents", "metadata", "fingerprints")) {
                val h = vault()
                h.add(SyntheticPdf())
                val file = h.storage.documents.listFiles()!!.single()
                val bytes = file.readBytes()
                val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                store.deleteEntry("${h.prefix}.$role")
                h.reopen()
                assertEquals(RuntimeStatus.Unavailable, h.repo.state.value.runtimeStatus)
                assertFalse(store.containsAlias("${h.prefix}.$role"))
                assertArrayEquals(bytes, file.readBytes())
                assertEquals(1, h.database.dao().documents().size)
            }
        }

    @Test
    fun invalidEmptyUnknownLengthAndOversizedSourcesAreHandled() =
        runBlocking<Unit> {
            val h = vault()
            assertEquals(FailureCode.Empty, failure { h.add(BytesPdf(byteArrayOf())) }.code)
            assertEquals(
                FailureCode.InvalidPdf,
                failure { h.add(BytesPdf("not a pdf".toByteArray())) }.code,
            )
            assertEquals(
                FailureCode.Unsupported,
                failure { h.add(BytesPdf("%PDF-1.7".toByteArray(), mime = "image/png")) }.code,
            )
            assertEquals(
                FailureCode.TooLarge,
                failure {
                        h.add(
                            BytesPdf(byteArrayOf(), reportedSize = ImportLimits.MAX_FILE_BYTES + 1)
                        )
                    }
                    .code,
            )
            assertEquals(
                FailureCode.LengthMismatch,
                failure { h.add(BytesPdf("%PDF-1.7\n%%EOF".toByteArray(), reportedSize = 99)) }.code,
            )
            h.add(SyntheticPdf(unknown = true))
            assertEquals(1, h.repo.state.value.documents.size)
        }

    @Test
    fun cancellationRevocationInterruptedReadsAndInsufficientStorageRollbackBatches() =
        runBlocking<Unit> {
            val h = vault()
            val good = SyntheticPdf(marker = "PREVIOUS")
            val original = h.add(good).single()
            val denied =
                object : PdfSource by SyntheticPdf() {
                    override fun open(): InputStream {
                        throw SecurityException("Synthetic denial")
                    }
                }
            assertEquals(
                FailureCode.AccessLost,
                failure { h.add(SyntheticPdf(marker = "NEW"), denied) }.code,
            )
            val broken =
                object : PdfSource by SyntheticPdf(contentBytes = 2L * 1024 * 1024) {
                    override fun open(): InputStream =
                        object :
                            FilterInputStream(
                                SyntheticPdf(contentBytes = 2L * 1024 * 1024).open()
                            ) {
                            var count = 0L

                            override fun read(b: ByteArray, off: Int, len: Int): Int {
                                if (count > 1024 * 1024)
                                    throw IOException("Synthetic interrupted stream")
                                return super.read(b, off, len).also { if (it > 0) count += it }
                            }
                        }
                }
            failure { h.add(broken) }
            try {
                h.repo.prepareImport(
                    listOf(SyntheticPdf(contentBytes = 2L * 1024 * 1024)),
                    ImportOptions(null),
                ) { _, bytes, _ ->
                    if (bytes > 1024 * 1024) throw CancellationException("Synthetic cancellation")
                }
                fail("Cancellation expected")
            } catch (_: CancellationException) {}
            assertEquals(listOf(original), h.repo.state.value.documents.map { it.id })
            assertTrue(h.storage.staging.listFiles()!!.isEmpty())
            val noSpace = vault(free = { ImportLimits.STORAGE_RESERVE })
            assertEquals(FailureCode.NoSpace, failure { noSpace.add(SyntheticPdf()) }.code)
        }

    @Test
    fun sourceCanDisappearAndStoredCopyStillVerifies() =
        runBlocking<Unit> {
            val h = vault()
            var deleted = false
            val source =
                object : PdfSource by SyntheticPdf() {
                    override fun open(): InputStream {
                        if (deleted) throw FileNotFoundException()
                        return SyntheticPdf().open()
                    }
                }
            val id = h.add(source).single()
            deleted = true
            h.reopen()
            h.repo.verifyDocument(id)
            assertNotNull(h.repo.state.value.document(id)!!.verifiedAt)
        }

    @Test
    fun allImportCrashBoundariesRecoverWithoutLosingCommittedDocuments() =
        runBlocking<Unit> {
            for (point in
                listOf(
                    StorageBoundary.Reserved,
                    StorageBoundary.StagedFile,
                    StorageBoundary.BeforePromotion,
                    StorageBoundary.PromotedFile,
                    StorageBoundary.BeforeReady,
                    StorageBoundary.Ready,
                )) {
                var armed = false
                val h = vault(hook = { if (armed && it == point) throw SimulatedProcessDeath() })
                val previous = h.add(SyntheticPdf(marker = "PREVIOUS")).single()
                try {
                    if (point in listOf(StorageBoundary.Reserved, StorageBoundary.StagedFile)) {
                        armed = true
                        h.add(SyntheticPdf(marker = "INTERRUPTED"))
                    } else {
                        val batch =
                            h.repo.prepareImport(
                                listOf(SyntheticPdf(marker = "INTERRUPTED")),
                                ImportOptions(null),
                            ) { _, _, _ ->
                            }
                        armed = true
                        h.repo.commitImport(batch)
                    }
                    fail("Synthetic interruption expected")
                } catch (_: SimulatedProcessDeath) {}
                armed = false
                h.reopen()
                assertNotNull(h.repo.state.value.document(previous))
                assertEquals(
                    if (point == StorageBoundary.Ready) 2 else 1,
                    h.repo.state.value.documents.size,
                )
                h.repo.reconcile()
                h.reopen()
                assertNotNull(h.repo.state.value.document(previous))
            }
        }

    @Test
    fun interruptedDeletionRecoversAndMissingFilesRemainVisible() =
        runBlocking<Unit> {
            for (point in listOf(StorageBoundary.DeleteMarked, StorageBoundary.DeleteFile)) {
                var armed = false
                val h = vault(hook = { if (armed && it == point) throw SimulatedProcessDeath() })
                val ids =
                    h.add(
                        SyntheticPdf(marker = "KEEP"),
                        SyntheticPdf(marker = "REMOVE"),
                        options = ImportOptions(null, pin = true),
                    )
                armed = true
                try {
                    h.repo.deleteDocument(ids[1])
                    fail("Synthetic interruption expected")
                } catch (_: SimulatedProcessDeath) {}
                armed = false
                h.reopen()
                assertEquals(listOf(ids[0]), h.repo.state.value.documents.map { it.id })
                val row = h.database.dao().documents().single()
                h.storage.final(row.storageId).delete()
                h.reopen()
                assertEquals(
                    DocumentStorageStatus.Missing,
                    h.repo.state.value.document(ids[0])!!.storageStatus,
                )
                h.repo.deleteDocument(ids[0])
                assertTrue(h.repo.state.value.documents.isEmpty())
            }
        }

    @Test
    fun orphanEncryptedFilesAreRetainedAndStorageMetricsAreActual() =
        runBlocking<Unit> {
            val h = vault()
            h.add(SyntheticPdf())
            val row = h.database.dao().documents().single()
            val expected = h.storage.final(row.storageId).length()
            assertEquals(expected, h.repo.state.value.storage.encryptedBytes)
            assertTrue(h.repo.state.value.storage.databaseBytes!! > 0)
            assertTrue(h.repo.state.value.storage.availableBytes!! > 0)
            File(h.storage.staging, UUID.randomUUID().toString() + ".part")
                .writeBytes(byteArrayOf(7, 8, 9))
            h.reopen()
            assertTrue(h.storage.staging.listFiles()!!.isEmpty())
            assertEquals(1, h.storage.quarantine.listFiles()!!.size)
            h.repo.reconcile()
            assertEquals(1, h.storage.quarantine.listFiles()!!.size)
        }

    @Test
    fun passwordProtectedAndMultiPagePdfBytesArePreservedWithoutParsing() =
        runBlocking<Unit> {
            val h = vault()
            val context =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context
            for (name in listOf("synthetic-password.pdf", "synthetic-multipage.pdf")) {
                val bytes = context.assets.open(name).use { it.readBytes() }
                val id = h.add(BytesPdf(bytes, filename = name)).single()
                val row = h.database.dao().documents().first { it.id == id }
                val actual =
                    DocumentCrypto(h.keys).verify(h.storage.final(row.storageId), id, row.storageId)
                assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(bytes), actual.digest)
                assertNull(h.repo.state.value.document(id)!!.pageCount)
            }
        }

    @Test
    fun providerGeneratedMetadataIvsAreFreshAndKeyInitializationIsExplicit() =
        runBlocking<Unit> {
            val h = vault()
            assertEquals(KeyInitialization.Existing, h.keys.initialize(allowCreate = false))
            val aead = h.keys.aead("metadata")
            val nonces =
                (1..20).map {
                    aead
                        .encrypt("SYNTHETIC".toByteArray(), "nonce-test".toByteArray())
                        .copyOfRange(1, 13)
                        .toList()
                }
            assertEquals(20, nonces.toSet().size)
        }
}
