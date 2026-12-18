package com.vault.data.storage

import android.os.StatFs
import android.system.Os
import android.system.OsConstants
import com.vault.core.common.*
import com.vault.feature.adddocument.ImportLimits
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

class DocumentStorage(
    val root: File,
    private val space: () -> Long = { StatFs(root.absolutePath).availableBytes },
) {
    val documents = File(root, "documents").apply { mkdirs() }
    val staging = File(root, "staging").apply { mkdirs() }
    val quarantine = File(root, "quarantine").apply { mkdirs() }

    private fun valid(id: String): String {
        require(UUID.fromString(id).toString() == id)
        return id
    }

    fun staged(id: String) = File(staging, "${valid(id)}.part")

    fun final(id: String) = File(documents, "${valid(id)}.vault")

    fun available(): Long? =
        try {
            space().takeIf { it >= 0 }
        } catch (_: Exception) {
            null
        }

    fun ensureSpace(required: Long = 0) {
        val free = available() ?: throw VaultFailure(FailureCode.StorageUnavailable)
        if (free < required + ImportLimits.STORAGE_RESERVE) throw VaultFailure(FailureCode.NoSpace)
    }

    fun promote(id: String) {
        val target = final(id)
        if (target.exists()) throw VaultFailure(FailureCode.StorageUnavailable)
        Files.move(staged(id).toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
        syncDirectory(documents)
        syncDirectory(staging)
    }

    fun removeUncommitted(id: String) {
        Files.deleteIfExists(staged(id).toPath())
        Files.deleteIfExists(final(id).toPath())
        syncDirectory(documents)
        syncDirectory(staging)
    }

    fun delete(id: String) {
        Files.deleteIfExists(final(id).toPath())
        syncDirectory(documents)
    }

    fun retainOrphan(file: File) {
        Files.move(
            file.toPath(),
            File(quarantine, UUID.randomUUID().toString() + ".retained").toPath(),
            StandardCopyOption.ATOMIC_MOVE,
        )
        syncDirectory(quarantine)
    }

    fun actualBytes(): Long? {
        return try {
            listOf(documents, staging, quarantine).sumOf { dir ->
                (dir.listFiles() ?: return null).sumOf { if (it.isFile) it.length() else 0L }
            }
        } catch (_: SecurityException) {
            null
        }
    }

    fun containsProtectedData() =
        listOf(documents, staging, quarantine).any { it.listFiles()?.isNotEmpty() ?: true }

    private fun syncDirectory(directory: File) {
        val fd = Os.open(directory.absolutePath, OsConstants.O_RDONLY, 0)
        try {
            Os.fsync(fd)
        } finally {
            Os.close(fd)
        }
    }
}
