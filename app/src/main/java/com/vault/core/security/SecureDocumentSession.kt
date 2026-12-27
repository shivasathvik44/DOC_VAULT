package com.vault.core.security

import android.content.Context
import android.os.*
import android.os.storage.StorageManager
import android.system.ErrnoException
import android.system.OsConstants
import com.vault.core.auth.SessionPermit
import com.vault.core.common.*
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One opened ciphertext inode, pinned against repository deletion until close. No paths leave
 * storage.
 */
class SecureReadLease
internal constructor(
    internal val permit: SessionPermit,
    internal val input: FileInputStream,
    internal val documentId: String,
    internal val storageId: String,
    internal val originalSize: Long,
    internal val fingerprint: ByteArray,
    private val release: () -> Unit,
) : Closeable {
    private val closed = AtomicBoolean()

    init {
        try {
            permit.track(this)
        } catch (e: Throwable) {
            close()
            throw e
        }
    }

    override fun close() {
        if (closed.compareAndSet(false, true))
            try {
                input.close()
            } finally {
                permit.forget(this)
                release()
            }
    }
}

/** The constructor is internal: only complete authentication can produce this capability. */
class AuthenticatedDocumentSource
internal constructor(
    private val channel: SeekableByteChannel,
    val length: Long,
    private val lease: SecureReadLease,
) : Closeable {
    val permit
        get() = lease.permit

    private val closed = AtomicBoolean()
    private val lock = Any()
    private var thread: HandlerThread? = null
    @Volatile
    var failed = false
        private set

    init {
        try {
            permit.track(this)
        } catch (e: Throwable) {
            close()
            throw e
        }
    }

    fun read(offset: Long, size: Int, data: ByteArray): Int =
        synchronized(lock) {
            permit.check()
            if (closed.get() || failed) throw VaultFailure(FailureCode.Integrity)
            require(offset >= 0 && size >= 0 && size <= data.size)
            if (offset >= length) return 0
            try {
                channel.position(offset)
                val buffer = ByteBuffer.wrap(data, 0, minOf(size.toLong(), length - offset).toInt())
                var read = 0
                while (buffer.hasRemaining()) {
                    val n = channel.read(buffer)
                    if (n < 0) break
                    if (n == 0) throw VaultFailure(FailureCode.Integrity)
                    read += n
                }
                permit.check()
                read
            } catch (e: Exception) {
                failed = true
                data.fill(0)
                throw VaultFailure(FailureCode.Integrity)
            }
        }

    /** No writable descriptor, pipe or persistent plaintext file is used as renderer input. */
    fun descriptor(context: Context): ParcelFileDescriptor {
        permit.check()
        check(thread == null)
        val worker = HandlerThread("vault-authenticated-reads").also { it.start() }
        thread = worker
        try {
            return context
                .getSystemService(StorageManager::class.java)
                .openProxyFileDescriptor(
                    ParcelFileDescriptor.MODE_READ_ONLY,
                    object : ProxyFileDescriptorCallback() {
                        override fun onGetSize(): Long {
                            permit.check()
                            return length
                        }

                        override fun onRead(offset: Long, size: Int, data: ByteArray): Int =
                            try {
                                read(offset, size, data)
                            } catch (_: Exception) {
                                throw ErrnoException("authenticated read", OsConstants.EIO)
                            }

                        override fun onRelease() {
                            close()
                        }
                    },
                    Handler(worker.looper),
                )
        } catch (e: Exception) {
            close()
            throw VaultFailure(FailureCode.StorageUnavailable)
        }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            permit.forget(this)
            synchronized(lock) {
                try {
                    channel.close()
                } finally {
                    lease.close()
                }
            }
            thread?.quitSafely()
        }
    }
}
