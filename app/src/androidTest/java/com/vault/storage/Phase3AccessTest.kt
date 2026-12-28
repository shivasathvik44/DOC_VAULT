package com.vault.storage

import android.system.Os
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.vault.core.common.*
import com.vault.core.security.*
import com.vault.feature.document.renderer.*
import java.io.*
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase3AccessTest {
    private fun asset(name: String) =
        InstrumentationRegistry.getInstrumentation().context.assets.open(name).use {
            it.readBytes()
        }

    @Test
    fun authenticatedRandomReadsMatchBytesAndDescriptorRejectsWrites() = runBlocking {
        val h = Harness().start()
        try {
            val original = asset("synthetic-viewer.pdf")
            val id = h.add(BytesPdf(original)).single()
            h.repo.authenticatedSource(id).use { source ->
                val buffer = ByteArray(377)
                for (offset in listOf(0L, 192L, 4096L, original.size - 100L)) {
                    val count = source.read(offset, buffer.size, buffer)
                    assertArrayEquals(
                        original.copyOfRange(offset.toInt(), offset.toInt() + count),
                        buffer.copyOf(count),
                    )
                }
                source.descriptor(h.context).use { fd ->
                    val head = ByteArray(8)
                    assertEquals(8, Os.pread(fd.fileDescriptor, head, 0, 8, 0))
                    assertArrayEquals(original.copyOf(8), head)
                    try {
                        Os.pwrite(fd.fileDescriptor, head, 0, 8, 0)
                        fail("Proxy must be read-only")
                    } catch (_: android.system.ErrnoException) {}
                }
            }
        } finally {
            h.dispose()
        }
    }

    @Test
    fun fullAuthenticationRejectsTamperedTailBeforeParserGetsAnyDescriptor() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf(contentBytes = 3L * 1024 * 1024)).single()
            val row = h.database.dao().documents().single()
            RandomAccessFile(h.storage.final(row.storageId), "rw").use {
                it.seek(it.length() - 5)
                it.write(41)
            }
            assertEquals(FailureCode.Integrity, failure { h.repo.authenticatedSource(id) }.code)
            assertTrue(h.storage.final(row.storageId).exists())
        } finally {
            h.dispose()
        }
    }

    @Test
    fun randomReadsContinueAuthenticationAfterVerification() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf(contentBytes = 3L * 1024 * 1024)).single()
            val row = h.database.dao().documents().single()
            h.repo.authenticatedSource(id).use { source ->
                RandomAccessFile(h.storage.final(row.storageId), "rw").use {
                    it.seek(900)
                    val value = it.read()
                    it.seek(900)
                    it.write(value xor 0x40)
                }
                assertEquals(
                    FailureCode.Integrity,
                    failure { source.read(0, 1024, ByteArray(1024)) }.code,
                )
                assertTrue(source.failed)
            }
        } finally {
            h.dispose()
        }
    }

    @Test
    fun wrongImmutableIdentityAndTruncatedEnvelopeAreRejected() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf()).single()
            val row = h.database.dao().documents().single()
            val wrong =
                SecureReadLease(
                    com.vault.TestAuthorization.permit(),
                    FileInputStream(h.storage.final(row.storageId)),
                    UUID.randomUUID().toString(),
                    row.storageId,
                    row.originalSize,
                    row.fingerprint!!,
                ) {}
            assertEquals(
                FailureCode.Integrity,
                failure { DocumentCrypto(h.keys).authenticate(wrong) }.code,
            )
            RandomAccessFile(h.storage.final(row.storageId), "rw").use { it.setLength(11) }
            assertEquals(FailureCode.InvalidFormat, failure { h.repo.authenticatedSource(id) }.code)
        } finally {
            h.dispose()
        }
    }

    @Test
    fun cancellingAuthenticationReleasesItsLease() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf(contentBytes = 20L * 1024 * 1024)).single()
            val job = launch(Dispatchers.IO) { h.repo.authenticatedSource(id).close() }
            delay(1)
            job.cancelAndJoin()
            h.repo.deleteDocument(id)
            assertTrue(h.repo.state.value.documents.isEmpty())
        } finally {
            h.dispose()
        }
    }

    @Test
    fun mixedPagesCroppedZoomAndScannedImagesRenderWithoutChangingOriginal() = runBlocking {
        val h = Harness().start()
        try {
            for (name in
                listOf("synthetic-viewer.pdf", "synthetic-scanned.pdf", "synthetic-signed.pdf")) {
                val bytes = asset(name)
                val id = h.add(BytesPdf(bytes, filename = name)).single()
                val row = h.database.dao().documents().last { it.id == id }
                val before =
                    MessageDigest.getInstance("SHA-256")
                        .digest(h.storage.final(row.storageId).readBytes())
                PdfRenderSession.open(h.context, h.repo.authenticatedSource(id)).use { r ->
                    assertEquals(
                        if (name == "synthetic-viewer.pdf") 5
                        else if (name == "synthetic-scanned.pdf") 6 else 1,
                        r.pages,
                    )
                    val first = r.pageSize(0)
                    assertTrue(first.width > 0)
                    if (r.pages == 5) {
                        assertTrue(r.pageSize(1).aspect > 1)
                        assertTrue(first.aspect < 1)
                    }
                    r.render(0, 400, (400 / first.aspect).toInt()).useBitmap { bitmap ->
                        assertTrue(bitmap.allocationByteCount < 4_000_000)
                    }
                    r.render(
                            0,
                            400,
                            (400 / first.aspect).toInt(),
                            floatArrayOf(.25f, .25f, .75f, .75f),
                        )
                        .recycle()
                }
                assertArrayEquals(
                    before,
                    MessageDigest.getInstance("SHA-256")
                        .digest(h.storage.final(row.storageId).readBytes()),
                )
                h.repo.authenticatedSource(id).use { source ->
                    val recovered = ByteArray(bytes.size)
                    assertEquals(bytes.size, source.read(0, recovered.size, recovered))
                    assertArrayEquals(bytes, recovered)
                }
            }
        } finally {
            h.dispose()
        }
    }

    @Test
    fun passwordFailureAndRetryNeverRewriteTheProtectedOriginal() = runBlocking {
        val h = Harness().start()
        try {
            val bytes = asset("synthetic-viewer-password.pdf")
            val id = h.add(BytesPdf(bytes)).single()
            for (password in listOf(null, "definitely-wrong")) {
                try {
                    PdfRenderSession.open(h.context, h.repo.authenticatedSource(id), password)
                        .close()
                    fail("Password expected")
                } catch (e: PdfProblem) {
                    assertEquals(
                        if (android.os.Build.VERSION.SDK_INT >= 35) "password"
                        else "protected_unsupported",
                        e.reason,
                    )
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                PdfRenderSession.open(
                        h.context,
                        h.repo.authenticatedSource(id),
                        "VaultSynthetic-Only-123",
                    )
                    .use { r ->
                        assertEquals(5, r.pages)
                        r.render(0, 200, 282).recycle()
                    }
            }
            h.repo.authenticatedSource(id).use { source ->
                val out = ByteArray(bytes.size)
                source.read(0, out.size, out)
                assertArrayEquals(bytes, out)
            }
        } finally {
            h.dispose()
        }
    }

    @Test
    fun malformedAndOversizedPagesFailWithoutDeletingCommittedData() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(BytesPdf("%PDF-1.7\nNOT_A_VALID_PDF\n%%EOF".toByteArray())).single()
            try {
                PdfRenderSession.open(h.context, h.repo.authenticatedSource(id)).close()
                fail("Parser should reject malformed input")
            } catch (e: PdfProblem) {
                assertEquals("invalid", e.reason)
            }
            val huge = h.add(BytesPdf(asset("synthetic-unusual.pdf"))).single()
            PdfRenderSession.open(h.context, h.repo.authenticatedSource(huge)).use { r ->
                try {
                    r.pageSize(0)
                    fail("Oversized page must be rejected")
                } catch (e: PdfProblem) {
                    assertEquals("dimensions", e.reason)
                }
                try {
                    r.render(0, 4096, 4096)
                    fail("Allocation must be bounded")
                } catch (e: PdfProblem) {
                    assertEquals("memory", e.reason)
                }
            }
            assertEquals(2, h.repo.state.value.documents.size)
        } finally {
            h.dispose()
        }
    }

    @Test
    fun rendererDeathRevokesAccessAndAllowsFreshSession() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf()).single()
            val r = PdfRenderSession.open(h.context, h.repo.authenticatedSource(id))
            val pid = r.serviceIdentity.getInt("pid")
            UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                .executeShellCommand("am crash $pid")
            withTimeout(10000) { while (!r.disconnected) delay(30) }
            try {
                r.render(0, 100, 100)
                fail("Dead parser cannot render")
            } catch (_: PdfProblem) {}
            r.close()
            PdfRenderSession.open(h.context, h.repo.authenticatedSource(id)).use {
                it.render(0, 100, 100).recycle()
            }
            h.repo.deleteDocument(id)
        } finally {
            h.dispose()
        }
    }

    @Test
    fun viewingCreatesNoPersistentPlaintextPdfOrPreviewCache() = runBlocking {
        val h = Harness().start()
        try {
            val original = asset("synthetic-viewer.pdf")
            val id = h.add(BytesPdf(original, filename = "PRIVATE_VIEWER_FILENAME.pdf")).single()
            PdfRenderSession.open(h.context, h.repo.authenticatedSource(id)).use {
                it.render(0, 300, 425).recycle()
            }
            h.database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
            val marker = "PRIVATE_VIEWER_FILENAME".toByteArray()
            for (f in h.root.walkTopDown().filter { it.isFile }) {
                val bytes = f.readBytes()
                assertFalse(bytes.containsSequence(original.copyOf(32)))
                assertFalse(bytes.containsSequence(marker))
                assertFalse(f.extension in listOf("pdf", "png", "jpg"))
            }
        } finally {
            h.dispose()
        }
    }

    @Test
    fun missingWrapKeyPreservesCiphertextAndReleasesFailedLease() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf()).single()
            val row = h.database.dao().documents().single()
            val before = h.storage.final(row.storageId).readBytes()
            java.security.KeyStore.getInstance("AndroidKeyStore")
                .apply { load(null) }
                .deleteEntry("${h.prefix}.documents")
            assertEquals(FailureCode.MissingKey, failure { h.repo.authenticatedSource(id) }.code)
            assertArrayEquals(before, h.storage.final(row.storageId).readBytes())
            assertEquals(1, h.repo.state.value.documents.size)
        } finally {
            h.dispose()
        }
    }

    @Test
    fun bitmapCacheBudgetAndMemoryPressureEvictReferences() {
        val cache = com.vault.feature.document.viewer.PdfPageCache()
        val images =
            (0..2).map {
                android.graphics.Bitmap.createBitmap(
                    1024,
                    2048,
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
            }
        try {
            images.forEachIndexed { i, b -> cache.put("page-$i", b) }
            assertTrue(cache.bytes <= 16 * 1024 * 1024)
            assertNull(cache.get("page-0"))
            com.vault.feature.document.viewer.PdfMemoryPressure.clear()
            assertEquals(0, cache.bytes)
        } finally {
            cache.clear()
            images.forEach { it.recycle() }
        }
    }
}

private inline fun android.graphics.Bitmap.useBitmap(action: (android.graphics.Bitmap) -> Unit) {
    try {
        action(this)
    } finally {
        recycle()
    }
}
