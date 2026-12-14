package com.vault.domain.repository

import com.vault.core.model.*
import kotlinx.coroutines.flow.StateFlow

/** Replace with a Room-backed implementation in a later phase. Mutations are atomic. */
interface VaultRepository {
    val state: StateFlow<VaultSnapshot>

    suspend fun importSamples(drafts: List<DocumentDraft>): List<String>

    suspend fun renameDocument(id: String, title: String)

    suspend fun moveDocument(id: String, parentId: String)

    suspend fun setPinned(id: String, pinned: Boolean)

    suspend fun reorderWallet(orderedIds: List<String>)

    suspend fun markAccessed(id: String)

    suspend fun deleteDocument(id: String)

    suspend fun createCollection(
        name: String,
        parentId: String?,
        icon: VaultIcon,
        color: CardColor,
    ): String

    suspend fun updateCollection(id: String, name: String, icon: VaultIcon, color: CardColor)

    suspend fun moveCollection(id: String, parentId: String?)

    suspend fun deleteEmptyCollection(id: String)

    suspend fun relocateContentsAndDelete(id: String, destinationId: String)

    suspend fun updatePreferences(preferences: AppPreferences)
}
