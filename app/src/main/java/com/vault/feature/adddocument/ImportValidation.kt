package com.vault.feature.adddocument

import com.vault.core.common.FailureCode
import com.vault.core.common.VaultFailure
import java.io.IOException
import java.io.InputStream

/** Type/size checks only. A PDF header does not establish structural safety or authenticity. */
object ImportValidation {
    fun selection(sources: List<PdfSource>) {
        if (
            sources.isEmpty() ||
                sources.size > ImportLimits.MAX_FILES ||
                sources
                    .mapNotNull { it.reportedSize }
                    .any { it < 0 || it > ImportLimits.MAX_FILE_BYTES } ||
                sources.mapNotNull { it.reportedSize }.sum() > ImportLimits.MAX_BATCH_BYTES
        )
            throw VaultFailure(FailureCode.TooLarge)
    }

    fun metadata(source: PdfSource) {
        if (source.reportedSize != null && source.reportedSize!! > ImportLimits.MAX_FILE_BYTES)
            throw VaultFailure(FailureCode.TooLarge)
        if (
            source.mime?.substringBefore(';')?.lowercase() !in
                listOf(null, "", "application/pdf", "application/octet-stream")
        )
            throw VaultFailure(FailureCode.Unsupported)
    }

    fun prefix(bytes: ByteArray, length: Int) {
        if (length == 0) throw VaultFailure(FailureCode.Empty)
        if (
            !Regex("%PDF-(1[.][0-9]|2[.]0)")
                .containsMatchIn(String(bytes, 0, length, Charsets.ISO_8859_1))
        )
            throw VaultFailure(FailureCode.InvalidPdf)
    }

    fun open(source: PdfSource): InputStream =
        try {
            source.open()
        } catch (e: VaultFailure) {
            throw e
        } catch (_: SecurityException) {
            throw VaultFailure(FailureCode.AccessLost)
        } catch (_: IOException) {
            throw VaultFailure(FailureCode.ReadFailed)
        }

    fun read(input: InputStream, bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): Int =
        try {
            input.read(bytes, offset, length).also {
                if (it == 0) throw VaultFailure(FailureCode.ReadFailed)
            }
        } catch (e: VaultFailure) {
            throw e
        } catch (_: SecurityException) {
            throw VaultFailure(FailureCode.AccessLost)
        } catch (_: IOException) {
            throw VaultFailure(FailureCode.ReadFailed)
        }
}
