package com.vault.feature.collection

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.model.*
import com.vault.feature.adddocument.ColorSelector
import com.vault.feature.adddocument.IconSelector
import kotlinx.coroutines.launch

@Composable
fun CollectionEditor(
    snapshot: VaultSnapshot,
    editingId: String?,
    initialParent: String?,
    onDismiss: () -> Unit,
    onSave: suspend (String, String?, VaultIcon, CardColor) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    val existing = snapshot.collection(editingId)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var parent by rememberSaveable { mutableStateOf(existing?.parentCollectionId ?: initialParent) }
    var icon by rememberSaveable { mutableStateOf(existing?.icon ?: VaultIcon.Folder) }
    var color by rememberSaveable { mutableStateOf(existing?.color ?: CardColor.Sage) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val valid = name.trim().isNotEmpty() && name.trim().length <= 120
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(VaultRadius.sheet),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (existing == null) "New collection" else "Edit collection",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    VaultIconButton(Symbol.Close, "Close collection editor", onDismiss)
                }
                MemoryTextField(
                    name,
                    { name = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                    isError = attempted && !valid,
                    supportingText = { if (attempted && !valid) Text("Use 1–120 characters.") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = editingId != OTHER_COLLECTION_ID,
                )
                if (existing == null) {
                    OutlinedButton(
                        { picker = true },
                        shape = RoundedCornerShape(VaultRadius.search),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Parent: ${snapshot.collection(parent)?.name ?: "Top level"}")
                    }
                }
                ColorSelector(color, { color = it })
                IconSelector(icon, { icon = it })
                Button(
                    {
                        attempted = true
                        if (valid && !saving) {
                            scope.launch {
                                saving = true
                                try {
                                    if (onSave(name.trim(), parent, icon, color)) onDismiss()
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(VaultRadius.pill),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !saving,
                ) {
                    Text(if (existing == null) "Create collection" else "Save changes")
                }
            }
        }
    }
    if (picker) {
        CategoryPicker(
            snapshot,
            parent,
            {
                parent = it
                picker = false
            },
            { picker = false },
            allowRoot = true,
        )
    }
}
