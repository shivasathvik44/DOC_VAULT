package com.vault.storage

import androidx.test.platform.app.InstrumentationRegistry
import com.vault.core.common.VaultFailure
import com.vault.core.model.*
import com.vault.core.security.*
import com.vault.data.local.*
import com.vault.data.repository.*
import com.vault.data.storage.*
import com.vault.feature.adddocument.*
import java.io.*
import java.security.KeyStore
import java.util.*
import kotlinx.coroutines.*
import org.junit.Assert.*

/**
 * Synthetic sources only. Large payloads generate bounded whitespace inside a valid PDF content
 * stream.
 */
class SyntheticPdf(
    override val filename: String = "synthetic.pdf",
    val contentBytes: Long = 32,
    val marker: String = "SYNTHETIC",
    val unknown: Boolean = false,
) : PdfSource {
    override val selectionId = UUID.randomUUID().toString()
    private val objects =
        listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 300] /Contents 4 0 R >>\nendobj\n",
            "4 0 obj\n<< /Length $contentBytes >>\nstream\n",
        )
    private val start = "%PDF-1.7\n% $marker\n"
    private val prefix = (start + objects.joinToString("")).toByteArray()
    private val tail = "\nendstream\nendobj\n"
    private val xrefOffset = prefix.size + contentBytes + tail.toByteArray().size
    private val offsets =
        objects
            .runningFold(start.toByteArray().size.toLong()) { acc, s -> acc + s.toByteArray().size }
            .dropLast(1)
    private val suffix =
        (tail +
                "xref\n0 5\n0000000000 65535 f \n" +
                offsets.joinToString("") { String.format(Locale.ROOT, "%010d 00000 n \n", it) } +
                "trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
            .toByteArray()
    val actualSize = prefix.size + contentBytes + suffix.size
    override val reportedSize: Long? = if (unknown) null else actualSize
    override val mime = "application/pdf"

    override fun open(): InputStream {
        val padding =
            object : InputStream() {
                var remaining = contentBytes

                override fun read(): Int = if (remaining-- > 0) 32 else -1

                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (remaining <= 0) return -1
                    val count = minOf(remaining, len.toLong()).toInt()
                    b.fill(32, off, off + count)
                    remaining -= count
                    return count
                }
            }
        return SequenceInputStream(
            Collections.enumeration(
                listOf(ByteArrayInputStream(prefix), padding, ByteArrayInputStream(suffix))
            )
        )
    }
}

class BytesPdf(
    private val bytes: ByteArray,
    override val filename: String = "same.pdf",
    override val reportedSize: Long? = bytes.size.toLong(),
    override val mime: String? = "application/pdf",
) : PdfSource {
    override val selectionId = UUID.randomUUID().toString()

    override fun open(): InputStream = ByteArrayInputStream(bytes)
}

class Harness(val hook: (StorageBoundary) -> Unit = {}, val free: (() -> Long)? = null) {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val root =
        File(context.noBackupFilesDir, "storage-tests-${UUID.randomUUID()}").apply { mkdirs() }
    val prefix = "vault.test.${UUID.randomUUID()}"
    val keys = KeyManager(prefix)
    var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    var database = VaultDatabase.open(context, root)
    val storage = if (free == null) DocumentStorage(root) else DocumentStorage(root, free)
    var permit = com.vault.TestAuthorization.permit()
    var repo = PersistentVaultRepository(database, storage, keys, scope, permit, hook)

    suspend fun start(): Harness {
        repo.initialize()
        assertEquals(RuntimeStatus.Ready, repo.state.value.runtimeStatus)
        return this
    }

    suspend fun reopen() {
        scope.cancel()
        repo.close()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        database = VaultDatabase.open(context, root)
        permit = com.vault.TestAuthorization.permit()
        repo = PersistentVaultRepository(database, storage, keys, scope, permit, hook)
        repo.initialize()
    }

    suspend fun add(
        vararg sources: PdfSource,
        options: ImportOptions = ImportOptions(null),
    ): List<String> {
        val prepared = repo.prepareImport(sources.toList(), options) { _, _, _ -> }
        return repo.commitImport(prepared)
    }

    fun dispose() {
        scope.cancel()
        runBlocking { repo.close() }
        root.deleteRecursively()
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        for (role in listOf("documents", "metadata", "fingerprints")) store.deleteEntry(
            "$prefix.$role"
        )
    }
}

suspend fun failure(block: suspend () -> Unit): VaultFailure {
    try {
        block()
        fail("Expected a safe failure")
    } catch (e: VaultFailure) {
        return e
    }
    throw AssertionError("Unreachable")
}

class SimulatedProcessDeath : Error("Synthetic process interruption")

fun ByteArray.containsSequence(needle: ByteArray): Boolean {
    if (needle.isEmpty()) return true
    for (start in 0..size - needle.size) {
        var matched = true
        for (index in needle.indices) if (this[start + index] != needle[index]) {
            matched = false
            break
        }
        if (matched) return true
    }
    return false
}
