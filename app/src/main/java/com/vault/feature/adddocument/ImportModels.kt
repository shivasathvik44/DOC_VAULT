package com.vault.feature.adddocument

import com.vault.core.model.*
import java.io.InputStream

object ImportLimits {
    const val MAX_FILE_BYTES = 100L * 1024 * 1024
    const val MAX_BATCH_BYTES = 300L * 1024 * 1024
    const val MAX_FILES = 10
    const val BUFFER_BYTES = 64 * 1024
    const val STORAGE_RESERVE = 16L * 1024 * 1024
}

interface PdfSource {
    val selectionId: String
    val filename: String
    val reportedSize: Long?
    val mime: String?

    fun open(): InputStream
}

data class SelectedPdf(val id: String, val filename: String, val reportedSize: Long?)

enum class ImportPhase {
    Idle,
    Selecting,
    Organize,
    Preparing,
    Reading,
    Saving,
    Duplicates,
    Finalizing,
    Complete,
    Failed,
    Cancelled,
    Cancelling,
}

data class Duplicate(
    val documentId: String,
    val filename: String,
    val existingId: String?,
    val earlierInBatch: Boolean,
)

data class PreparedImport(
    val batchId: String,
    val documentIds: List<String>,
    val duplicates: List<Duplicate>,
)

data class ImportOptions(
    val title: String?,
    val parentId: String = OTHER_COLLECTION_ID,
    val color: CardColor = CardColor.Sage,
    val icon: VaultIcon = VaultIcon.Document,
    val pin: Boolean = false,
)

data class ImportState(
    val phase: ImportPhase = ImportPhase.Idle,
    val files: List<SelectedPdf> = emptyList(),
    val suggestedParent: String = OTHER_COLLECTION_ID,
    val fileIndex: Int = 0,
    val bytesRead: Long = 0,
    val totalBytes: Long? = null,
    val prepared: PreparedImport? = null,
    val completedIds: List<String> = emptyList(),
    val error: String? = null,
) {
    val busy
        get() =
            phase in
                listOf(
                    ImportPhase.Selecting,
                    ImportPhase.Preparing,
                    ImportPhase.Reading,
                    ImportPhase.Saving,
                    ImportPhase.Finalizing,
                    ImportPhase.Cancelling,
                )
}
