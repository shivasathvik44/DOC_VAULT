package com.vault.storage

import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vault.feature.document.renderer.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecureRenderingTest {
    @Test
    fun existingEnvelopeOpensThroughAuthenticatedProxyInIsolatedNativeRenderer() = runBlocking {
        val h = Harness().start()
        try {
            val id = h.add(SyntheticPdf()).single()
            val source = h.repo.authenticatedSource(id)
            PdfRenderSession.open(h.context, source).use { renderer ->
                assertEquals(1, renderer.pages)
                assertNotEquals(Process.myUid(), renderer.serviceIdentity.getInt("uid"))
                assertFalse(renderer.serviceIdentity.getBoolean("privateStorageReadable"))
                val size = renderer.pageSize(0)
                assertEquals(300, size.width)
                val image = renderer.render(0, 300, 300)
                assertEquals(android.graphics.Color.WHITE, image.getPixel(150, 150))
                image.recycle()
                assertEquals(
                    com.vault.core.common.FailureCode.InUse,
                    failure { h.repo.deleteDocument(id) }.code,
                )
            }
            h.repo.deleteDocument(id)
            assertTrue(h.repo.state.value.documents.isEmpty())
        } finally {
            h.dispose()
        }
    }
}
