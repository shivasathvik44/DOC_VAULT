package com.vault.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vault.core.auth.AuthorizationExpired
import com.vault.core.model.*
import com.vault.data.repository.StorageBoundary
import com.vault.feature.document.renderer.PdfRenderSession
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase4AuthorizationTest {
    private suspend fun rejects(block: suspend () -> Unit) {
        try {
            block()
            fail("Revoked authorization accepted")
        } catch (_: AuthorizationExpired) {}
    }

    @Test
    fun completedCommitDuringGraceRefreshesOnAuthorizedResume() = runBlocking {
        var current: Harness? = null
        val h =
            Harness(hook = { if (it == StorageBoundary.BeforePromotion) current!!.permit.pause() })
                .start()
        current = h
        try {
            val prepared =
                h.repo.prepareImport(
                    listOf(BytesPdf("%PDF-1.7\ngrace_commit".toByteArray())),
                    com.vault.feature.adddocument.ImportOptions(null),
                ) { _, _, _ ->
                }
            rejects { h.repo.commitImport(prepared) }
            assertTrue(h.repo.state.value.documents.isEmpty())
            h.permit.resume()
            h.repo.resumeSnapshot()
            assertEquals(prepared.documentIds.single(), h.repo.state.value.documents.single().id)
            h.repo.verifyDocument(prepared.documentIds.single())
        } finally {
            h.dispose()
        }
    }

    @Test
    fun revokingDuringVerificationNeverMarksHealthyBytesCorrupt() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf(contentBytes = 20L * 1024 * 1024)).single()
            val work = async(Dispatchers.IO) { runCatching { h.repo.verifyDocument(id) } }
            delay(1)
            h.permit.revoke()
            h.repo.revoke()
            work.await()
            h.reopen()
            assertEquals(
                DocumentStorageStatus.Stored,
                h.repo.state.value.document(id)?.storageStatus,
            )
            h.repo.verifyDocument(id)
        } finally {
            h.dispose()
        }
    }

    @Test
    fun lockedRepositoryAndLeaseRejectAllNewAccess() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(BytesPdf("%PDF-1.7\nsynthetic".toByteArray())).single()
            h.permit.revoke()
            h.repo.revoke()
            assertTrue(h.repo.state.value.documents.isEmpty())
            assertTrue(h.repo.state.value.collections.isEmpty())
            rejects { h.repo.renameDocument(id, "Should never save") }
            rejects {
                h.repo.createCollection("Blocked", "other", VaultIcon.Folder, CardColor.Sage)
            }
            rejects { h.repo.authenticatedSource(id) }
            rejects { h.repo.deleteDocument(id) }
            rejects { h.repo.verifyDocument(id) }
            h.reopen()
            assertNotNull(h.repo.state.value.document(id))
            assertNotEquals("Should never save", h.repo.state.value.document(id)?.title)
        } finally {
            h.dispose()
        }
    }

    @Test
    fun revocationClosesExistingSourceProxyAndRenderer() = runBlocking {
        val h = Harness().start()
        try {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val bytes =
                InstrumentationRegistry.getInstrumentation()
                    .context
                    .assets
                    .open("synthetic-viewer.pdf")
                    .use { it.readBytes() }
            val id = h.add(BytesPdf(bytes)).single()
            val source = h.repo.authenticatedSource(id)
            val session = PdfRenderSession.open(context, source)
            val page = session.pageSize(0)
            assertTrue(page.width > 0)
            val start = android.os.SystemClock.elapsedRealtime()
            h.permit.revoke()
            h.repo.revoke()
            println(
                "PHASE4 renderer_revocation_ms=${android.os.SystemClock.elapsedRealtime()-start}"
            )
            rejects { source.read(0, 4, ByteArray(4)) }
            rejects { session.pageSize(0) }
            rejects { session.render(0, 100, 100) }
            source.close()
            session.close()
        } finally {
            h.dispose()
        }
    }

    @Test
    fun lockBeforeCommitRollsBackStagingOnClose() = runBlocking {
        val h = Harness().start()
        try {
            val prepared =
                h.repo.prepareImport(
                    listOf(BytesPdf("%PDF-1.7\nsynthetic".toByteArray())),
                    com.vault.feature.adddocument.ImportOptions(null),
                ) { _, _, _ ->
                }
            h.permit.revoke()
            h.repo.revoke()
            rejects { h.repo.commitImport(prepared) }
            h.reopen()
            assertTrue(h.repo.state.value.documents.isEmpty())
            assertTrue(h.storage.staging.listFiles().orEmpty().isEmpty())
        } finally {
            h.dispose()
        }
    }

    @Test
    fun lockInsideAtomicCommitPreservesAlreadyFinalizedDocument() = runBlocking {
        var current: Harness? = null
        val h =
            Harness(
                    hook = {
                        if (it == StorageBoundary.BeforePromotion) {
                            current!!.permit.revoke()
                            current!!.repo.revoke()
                        }
                    }
                )
                .start()
        current = h
        try {
            val prepared =
                h.repo.prepareImport(
                    listOf(BytesPdf("%PDF-1.7\nsynthetic".toByteArray())),
                    com.vault.feature.adddocument.ImportOptions(null),
                ) { _, _, _ ->
                }
            rejects { h.repo.commitImport(prepared) }
            assertTrue(h.repo.state.value.documents.isEmpty())
            h.reopen()
            assertEquals(1, h.repo.state.value.documents.size)
            h.repo.verifyDocument(prepared.documentIds.single())
        } finally {
            h.dispose()
        }
    }

    @Test
    fun lockInsideDeletionFinishesDeletionIntent() = runBlocking {
        var revoke = false
        var current: Harness? = null
        val h =
            Harness(
                    hook = {
                        if (revoke && it == StorageBoundary.DeleteMarked) {
                            current!!.permit.revoke()
                            current!!.repo.revoke()
                        }
                    }
                )
                .start()
        current = h
        try {
            val id = h.add(BytesPdf("%PDF-1.7\nsynthetic".toByteArray())).single()
            revoke = true
            rejects { h.repo.deleteDocument(id) }
            h.reopen()
            assertNull(h.repo.state.value.document(id))
        } finally {
            h.dispose()
        }
    }
}
