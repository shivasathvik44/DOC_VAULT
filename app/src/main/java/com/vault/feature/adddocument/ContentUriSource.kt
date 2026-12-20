package com.vault.feature.adddocument

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.vault.core.common.*
import java.io.InputStream
import java.util.UUID

/** Temporary grants suffice: the provider is no longer needed after a successful import. */
class ContentUriSource
private constructor(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val filename: String,
    override val reportedSize: Long?,
    override val mime: String?,
) : PdfSource {
    override val selectionId = UUID.randomUUID().toString()

    override fun open(): InputStream =
        try {
            resolver.openInputStream(uri) ?: throw VaultFailure(FailureCode.AccessLost)
        } catch (_: SecurityException) {
            throw VaultFailure(FailureCode.AccessLost)
        }

    companion object {
        fun inspect(resolver: ContentResolver, uri: Uri): ContentUriSource {
            if (uri.scheme != "content") throw VaultFailure(FailureCode.Unsupported)
            try {
                var name = "Document.pdf"
                var size: Long? = null
                resolver
                    .query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null,
                    )
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameColumn >= 0 && !cursor.isNull(nameColumn))
                                name =
                                    cursor
                                        .getString(nameColumn)
                                        .filterNot {
                                            it.isISOControl() || it == '/' || it.code == 92
                                        }
                                        .take(240)
                                        .ifBlank { "Document.pdf" }
                            if (sizeColumn >= 0 && !cursor.isNull(sizeColumn))
                                size = cursor.getLong(sizeColumn).takeIf { it >= 0 }
                        }
                    }
                return ContentUriSource(resolver, uri, name, size, resolver.getType(uri))
            } catch (_: SecurityException) {
                throw VaultFailure(FailureCode.AccessLost)
            } catch (e: VaultFailure) {
                throw e
            } catch (_: Exception) {
                throw VaultFailure(FailureCode.ReadFailed)
            }
        }
    }
}
