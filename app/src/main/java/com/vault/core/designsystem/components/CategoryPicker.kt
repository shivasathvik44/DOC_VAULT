package com.vault.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.model.VaultSnapshot

/** Iterative drill-down keeps arbitrarily deep trees usable without indenting off-screen. */
@Composable
fun CategoryPicker(
    snapshot: VaultSnapshot,
    currentId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    allowRoot: Boolean = false,
    excluded: Set<String> = emptySet(),
) {
    var location by rememberSaveable { mutableStateOf(currentId?.takeUnless { it in excluded }) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(VaultRadius.sheet),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (location != null) {
                        VaultIconButton(
                            Symbol.Back,
                            "Parent collection",
                            { location = snapshot.collection(location)?.parentCollectionId },
                        )
                    }
                    Text(
                        "Choose collection",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    VaultIconButton(Symbol.Close, "Close collection picker", onDismiss)
                }
                Text(
                    if (location == null) "Top level" else snapshot.path(location),
                    Modifier.padding(vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    Modifier.weight(1f, fill = false).testTag("collection-picker-items"),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val children = snapshot.children(location).filterNot { it.id in excluded }
                    items(children, key = { it.id }) { collection ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { location = collection.id }
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CollectionEmblem(collection)
                            Text(
                                collection.name,
                                Modifier.weight(1f).padding(horizontal = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            VaultSymbol(
                                Symbol.Chevron,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (children.isEmpty()) {
                        item {
                            Text(
                                "No subcollections here.",
                                Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Button(
                    { onSelect(location) },
                    enabled = (allowRoot || location != null) && location !in excluded,
                    shape = RoundedCornerShape(VaultRadius.pill),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
                ) {
                    Text(
                        if (location == null) "Use top level"
                        else "Use ${snapshot.collection(location)?.name.orEmpty()}"
                    )
                }
            }
        }
    }
}
