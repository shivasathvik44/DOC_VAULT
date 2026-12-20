package com.vault.feature.adddocument

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.vault.core.common.formatBytes
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultSpacing
import com.vault.core.model.*
import com.vault.feature.collection.CollectionEditor

@Composable
fun AddDocumentScreen(
    snapshot: VaultSnapshot,
    state: ImportState,
    coordinator: PdfImportCoordinator,
    onBack: () -> Unit,
    onLocate: (String) -> Unit,
    onCreate: suspend (String, String?, VaultIcon, CardColor) -> String?,
) {
    var parent by remember { mutableStateOf(state.suggestedParent) }
    var color by remember { mutableStateOf(snapshot.collection(parent)?.color ?: CardColor.Sage) }
    var icon by remember { mutableStateOf(VaultIcon.Document) }
    var title by
        remember(state.files.firstOrNull()?.id) {
            mutableStateOf(state.files.singleOrNull()?.filename?.removeSuffix(".pdf").orEmpty())
        }
    var pin by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var create by remember { mutableStateOf(false) }
    var keep by remember { mutableStateOf(setOf<String>()) }
    fun leave() {
        if (coordinator.cancel()) onBack()
    }

    BackHandler { leave() }
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(VaultSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VaultIconButton(
                Symbol.Back,
                "Cancel import",
                { leave() },
                enabled = state.phase != ImportPhase.Finalizing,
            )
            Text("Add your documents", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            "An independent encrypted copy stays in Vault. Original files are never changed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.phase == ImportPhase.Idle) {
            VaultSurface(
                cornerRadius = VaultRadius.medium,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "The file selection was not restored. Return to Vault and choose PDFs again.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onBack) { Text("Return to Vault") }
                }
            }
        }
        if (state.phase == ImportPhase.Selecting) {
            VaultSurface(
                cornerRadius = VaultRadius.medium,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("Preparing selection…", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        if (state.files.isNotEmpty()) {
            VaultSurface(
                cornerRadius = VaultRadius.medium,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(
                        "${state.files.size} ${if (state.files.size == 1) "PDF selected" else "PDFs selected"}"
                    )
                    state.files.forEach { file ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(file.filename, style = MaterialTheme.typography.titleSmall)
                            Text(
                                file.reportedSize?.let { formatBytes(it) }
                                    ?: "Size unknown · checked while reading",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        if (state.phase in listOf(ImportPhase.Organize, ImportPhase.Failed)) {
            if (state.files.size == 1) {
                MemoryTextField(
                    title,
                    { title = it.take(120) },
                    label = { Text("Document title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    "Each document keeps its own filename as its initial title.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionHeader("Give it a home")
            OutlinedButton(
                { picker = true },
                shape = RoundedCornerShape(VaultRadius.search),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                VaultSymbol(Symbol.Folder, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(snapshot.path(parent).ifBlank { "Other Documents" })
            }
            TextButton({ create = true }) { Text("Create collection here") }
            VaultSurface(
                cornerRadius = VaultRadius.medium,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ColorSelector(color, { color = it })
                    IconSelector(icon, { icon = it })
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(pin, onValueChange = { pin = it }, role = Role.Switch)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Pin to Wallet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Keep these close at hand",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(pin, onCheckedChange = null)
                    }
                }
            }
            if (state.error != null) {
                Text(
                    state.error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(
                { coordinator.submit(ImportOptions(title, parent, color, icon, pin)) },
                enabled = state.files.isNotEmpty() && (state.files.size != 1 || title.isNotBlank()),
                shape = RoundedCornerShape(VaultRadius.pill),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(
                    if (state.phase == ImportPhase.Failed) "Try import again"
                    else "Encrypt & import"
                )
            }
        }
        if (state.busy && state.phase != ImportPhase.Selecting) {
            VaultSurface(
                cornerRadius = VaultRadius.medium,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        when (state.phase) {
                            ImportPhase.Preparing -> "Preparing import…"
                            ImportPhase.Finalizing -> "Finalizing…"
                            ImportPhase.Cancelling -> "Cancelling and cleaning up…"
                            else ->
                                "Reading, encrypting and verifying document ${state.fileIndex} of ${state.files.size}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (
                        state.totalBytes != null &&
                            state.totalBytes > 0 &&
                            state.phase == ImportPhase.Saving
                    ) {
                        LinearProgressIndicator(
                            progress = { (state.bytesRead.toFloat() / state.totalBytes).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "${formatBytes(state.bytesRead)} of ${formatBytes(state.totalBytes)} read",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        "100 MiB per PDF · 300 MiB / 10 files per batch",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.phase != ImportPhase.Finalizing) {
                        OutlinedButton(
                            { leave() },
                            shape = RoundedCornerShape(VaultRadius.pill),
                        ) {
                            Text("Cancel import")
                        }
                    } else {
                        Text(
                            "Finishing the atomic batch. This step cannot be cancelled.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        if (state.phase == ImportPhase.Duplicates) {
            SectionHeader(
                "Some files already exist",
                "Duplicates are skipped unless you explicitly keep a copy.",
            )
            state.prepared?.duplicates?.forEach { duplicate ->
                VaultSurface(
                    cornerRadius = VaultRadius.search,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(duplicate.filename, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (duplicate.earlierInBatch) "Matches an earlier file in this batch"
                            else "Matches an existing Vault document",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(
                                    duplicate.documentId in keep,
                                    onValueChange = { checked ->
                                        keep =
                                            if (checked) keep + duplicate.documentId
                                            else keep - duplicate.documentId
                                    },
                                    role = Role.Checkbox,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(duplicate.documentId in keep, onCheckedChange = null)
                            Text(
                                "Keep an independent copy",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (duplicate.existingId != null) {
                            TextButton({
                                if (coordinator.cancel()) onLocate(duplicate.existingId)
                            }) {
                                Text("Locate existing document")
                            }
                        }
                    }
                }
            }
            Button(
                { coordinator.resolve(keep) },
                shape = RoundedCornerShape(VaultRadius.pill),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) {
                Text("Continue · skip unchecked duplicates")
            }
            TextButton({ leave() }) { Text("Cancel whole import") }
        }
        if (state.phase == ImportPhase.Complete) {
            VaultSurface(
                cornerRadius = VaultRadius.medium,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VaultSymbol(
                        Symbol.Check,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        if (state.completedIds.isEmpty()) "Duplicates skipped"
                        else
                            "${state.completedIds.size} ${if (state.completedIds.size == 1) "document imported" else "documents imported"}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        if (state.completedIds.isEmpty())
                            "Existing documents and their organization are unchanged."
                        else
                            "The original bytes were encrypted and verified. Vault no longer needs access to the source.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        {
                            coordinator.reset()
                            onBack()
                        },
                        shape = RoundedCornerShape(VaultRadius.pill),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Done")
                    }
                }
            }
        }
        if (state.phase == ImportPhase.Cancelled) {
            Text("Import cancelled. Nothing from this batch was added.")
            TextButton(onBack) { Text("Return to Vault") }
        }
        PrototypeNotice()
    }
    if (picker) {
        CategoryPicker(
            snapshot,
            parent,
            {
                parent = it ?: OTHER_COLLECTION_ID
                picker = false
            },
            { picker = false },
        )
    }
    if (create) {
        CollectionEditor(snapshot, null, parent, { create = false }) {
            name,
            parentId,
            selectedIcon,
            selectedColor ->
            val id = onCreate(name, parentId, selectedIcon, selectedColor)
            if (id != null) parent = id
            id != null
        }
    }
}
