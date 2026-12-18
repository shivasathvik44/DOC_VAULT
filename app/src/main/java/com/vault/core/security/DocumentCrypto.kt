package com.vault.core.security

import com.google.crypto.tink.*
import com.google.crypto.tink.config.TinkConfig2026
import com.google.crypto.tink.streamingaead.PredefinedStreamingAeadParameters
import com.vault.core.common.*
import com.vault.feature.adddocument.*
import java.io.*
import java.security.MessageDigest

/** Tink owns segment construction, key derivation, nonces and authentication tags. */
class DocumentCrypto(private val keys: KeyManager) {
    private val configuration = TinkConfig2026.get()
    private val magic = "VLT2DOC!".toByteArray(Charsets.US_ASCII)

    private fun identity(id: String, storageId: String) =
        "vault.document.v1/$id/$storageId/key-v1".toByteArray()

    private fun primitive(handle: KeysetHandle) =
        handle.getPrimitive(configuration, StreamingAead::class.java)

    fun encrypt(
        source: PdfSource,
        output: File,
        id: String,
        storageId: String,
        progress: (Long) -> Unit,
    ): StreamResult {
        ImportValidation.metadata(source)
        val aad = identity(id, storageId)
        val handle =
            KeysetHandle.generateNew(
                PredefinedStreamingAeadParameters.AES256_GCM_HKDF_1MB,
                configuration,
            )
        val wrapped =
            TinkProtoKeysetFormat.serializeEncryptedKeyset(
                handle,
                keys.aead("documents"),
                aad,
                configuration,
            )
        if (wrapped.size > 8192) throw VaultFailure(FailureCode.InvalidFormat)
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        ImportValidation.open(source).buffered(ImportLimits.BUFFER_BYTES).use { input ->
            val head = ByteArray(1024)
            var used = 0
            while (used < head.size) {
                val n = ImportValidation.read(input, head, used, head.size - used)
                if (n < 0) break
                if (n == 0) throw VaultFailure(FailureCode.ReadFailed)
                used += n
            }
            ImportValidation.prefix(head, used)
            FileOutputStream(output).use { file ->
                val header = DataOutputStream(file)
                header.write(magic)
                header.writeInt(1)
                header.writeInt(wrapped.size)
                header.write(wrapped)
                header.flush()
                val nonClosing =
                    object : OutputStream() {
                        override fun write(value: Int) {
                            file.write(value)
                        }

                        override fun write(bytes: ByteArray, offset: Int, length: Int) {
                            file.write(bytes, offset, length)
                        }

                        override fun flush() {
                            file.flush()
                        }

                        override fun close() {
                            flush()
                        }
                    }
                primitive(handle).newEncryptingStream(nonClosing, aad + wrapped).use { encrypted ->
                    fun consume(bytes: ByteArray, length: Int) {
                        count += length
                        if (count > ImportLimits.MAX_FILE_BYTES)
                            throw VaultFailure(FailureCode.TooLarge)
                        progress(
                            count
                        ) // Also enforces cancellation, batch limit and available storage.
                        digest.update(bytes, 0, length)
                        encrypted.write(bytes, 0, length)
                    }
                    consume(head, used)
                    val buffer = ByteArray(ImportLimits.BUFFER_BYTES)
                    while (true) {
                        val n = ImportValidation.read(input, buffer)
                        if (n < 0) break
                        if (n == 0) throw VaultFailure(FailureCode.ReadFailed)
                        consume(buffer, n)
                    }
                    if (source.reportedSize != null && count != source.reportedSize)
                        throw VaultFailure(FailureCode.LengthMismatch)
                }
                file.fd.sync()
            }
        }
        return StreamResult(count, digest.digest())
    }

    /** Authenticate every original byte before granting seekable access to any parser. */
    fun authenticate(
        lease: SecureReadLease,
        checkCancellation: () -> Unit = {},
    ): AuthenticatedDocumentSource {
        try {
            val raw = lease.input.channel
            fun bytes(count: Int): ByteArray {
                val out = java.nio.ByteBuffer.allocate(count)
                while (out.hasRemaining()) if (raw.read(out) <= 0)
                    throw VaultFailure(FailureCode.InvalidFormat)
                return out.array()
            }
            if (!bytes(8).contentEquals(magic) || java.nio.ByteBuffer.wrap(bytes(4)).int != 1)
                throw VaultFailure(FailureCode.InvalidFormat)
            val size = java.nio.ByteBuffer.wrap(bytes(4)).int
            if (size !in 1..8192) throw VaultFailure(FailureCode.InvalidFormat)
            val wrapped = bytes(size)
            val aad = identity(lease.documentId, lease.storageId)
            val handle =
                TinkProtoKeysetFormat.parseEncryptedKeyset(
                    wrapped,
                    keys.aead("documents"),
                    aad,
                    configuration,
                )
            val start = raw.position()
            // An ordinary bounded file view, not an application cryptographic random-access scheme.
            val ciphertext =
                object : java.nio.channels.SeekableByteChannel {
                    private var cursor = 0L

                    override fun position() = cursor

                    override fun position(
                        newPosition: Long
                    ): java.nio.channels.SeekableByteChannel {
                        require(newPosition >= 0)
                        cursor = newPosition
                        return this
                    }

                    override fun size() = raw.size() - start

                    override fun isOpen() = raw.isOpen

                    override fun close() {
                        raw.close()
                    }

                    override fun truncate(size: Long): java.nio.channels.SeekableByteChannel =
                        throw java.nio.channels.NonWritableChannelException()

                    override fun write(src: java.nio.ByteBuffer): Int =
                        throw java.nio.channels.NonWritableChannelException()

                    override fun read(dst: java.nio.ByteBuffer): Int {
                        val n = raw.read(dst, start + cursor)
                        if (n > 0) cursor += n
                        return n
                    }
                }
            val plaintext =
                primitive(handle).newSeekableDecryptingChannel(ciphertext, aad + wrapped)
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = java.nio.ByteBuffer.allocate(ImportLimits.BUFFER_BYTES)
                var count = 0L
                while (true) {
                    checkCancellation()
                    buffer.clear()
                    val n = plaintext.read(buffer)
                    if (n < 0) break
                    if (n == 0) throw VaultFailure(FailureCode.Integrity)
                    count += n
                    if (count > ImportLimits.MAX_FILE_BYTES)
                        throw VaultFailure(FailureCode.TooLarge)
                    digest.update(buffer.array(), 0, n)
                }
                buffer.array().fill(0)
                val hash = digest.digest()
                val matches =
                    count == lease.originalSize &&
                        MessageDigest.isEqual(keys.fingerprint(hash), lease.fingerprint)
                hash.fill(0)
                if (!matches) throw VaultFailure(FailureCode.Integrity)
                plaintext.position(0)
                return AuthenticatedDocumentSource(plaintext, count, lease)
            } catch (e: Throwable) {
                plaintext.close()
                throw e
            }
        } catch (e: Throwable) {
            lease.close()
            if (e is kotlinx.coroutines.CancellationException || e is VaultFailure) throw e
            throw VaultFailure(FailureCode.Integrity)
        }
    }

    /**
     * No plaintext stream escapes. The digest is returned only after every segment and EOF
     * authenticate.
     */
    fun verify(
        file: File,
        id: String,
        storageId: String,
        checkCancellation: () -> Unit = {},
    ): StreamResult {
        try {
            FileInputStream(file).use { raw ->
                val input = DataInputStream(raw)
                val found = ByteArray(magic.size)
                input.readFully(found)
                if (!found.contentEquals(magic) || input.readInt() != 1)
                    throw VaultFailure(FailureCode.InvalidFormat)
                val length = input.readInt()
                if (length !in 1..8192) throw VaultFailure(FailureCode.InvalidFormat)
                val wrapped = ByteArray(length)
                input.readFully(wrapped)
                val aad = identity(id, storageId)
                val handle =
                    TinkProtoKeysetFormat.parseEncryptedKeyset(
                        wrapped,
                        keys.aead("documents"),
                        aad,
                        configuration,
                    )
                val digest = MessageDigest.getInstance("SHA-256")
                var count = 0L
                primitive(handle).newDecryptingStream(input, aad + wrapped).use { plaintext ->
                    val buffer = ByteArray(ImportLimits.BUFFER_BYTES)
                    while (true) {
                        checkCancellation()
                        val n = plaintext.read(buffer)
                        if (n < 0) break
                        count += n
                        if (count > ImportLimits.MAX_FILE_BYTES)
                            throw VaultFailure(FailureCode.TooLarge)
                        digest.update(buffer, 0, n)
                    }
                }
                return StreamResult(count, digest.digest())
            }
        } catch (e: VaultFailure) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            throw VaultFailure(FailureCode.Integrity)
        }
    }
}

data class StreamResult(val bytes: Long, val digest: ByteArray)
