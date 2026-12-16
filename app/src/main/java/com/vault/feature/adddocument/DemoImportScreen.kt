package com.vault.feature.adddocument

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.*
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultSpacing
import com.vault.core.model.*
import com.vault.feature.collection.CollectionEditor
import kotlinx.coroutines.launch

@Composable
fun DemoImportScreen(
    snapshot: VaultSnapshot,
    multiple: Boolean,
    onBack: () -> Unit,
    onSave: suspend (List<DocumentDraft>) -> Boolean,
    onCreate: suspend (String, String?, VaultIcon, CardColor) -> String?,
) {
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf(false) }
    var parent by rememberSaveable { mutableStateOf(OTHER_COLLECTION_ID) }
    var title by remember {
        mutableStateOf(if (multiple) "My sample documents" else "My sample document")
    }
    var color by rememberSaveable { mutableStateOf(CardColor.Sage) }
    var icon by rememberSaveable { mutableStateOf(VaultIcon.Document) }
    var pin by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var create by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val valid = title.trim().isNotBlank() && title.trim().length <= 110
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(VaultSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VaultIconButton(Symbol.Back, "Cancel import", onBack)
            Text(
                if (multiple) "Add a few essentials" else "Add an essential",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Text(
            "A small rehearsal for your real wallet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VaultSurface(
            cornerRadius = VaultRadius.card,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VaultSymbol(
                    if (selected) Symbol.Check else Symbol.Document,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    if (selected)
                        if (multiple) "3 fictional PDFs selected" else "1 fictional PDF selected"
                    else "Choose sample ${if (multiple) "PDFs" else "PDF"}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Simulation only. No device files are opened.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    { selected = !selected },
                    shape = RoundedCornerShape(VaultRadius.pill),
                ) {
                    Text(
                        if (selected) "Clear selection"
                        else "Select ${if (multiple) "3 samples" else "sample PDF"}"
                    )
                }
                if (selected && multiple) {
                    Text(
                        "sample-letter.pdf · sample-notes.pdf\nsample-receipt.pdf",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (selected) {
            MemoryTextField(
                title,
                { title = it },
                label = { Text(if (multiple) "Batch title" else "Document title") },
                singleLine = true,
                isError = attempted && !valid,
                supportingText = {
                    Text(
                        if (attempted && !valid) "Use 1–110 characters."
                        else if (multiple) "A number is added to each document title."
                        else "You can rename it later."
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            SectionHeader("Give it a home")
            OutlinedButton(
                { picker = true },
                shape = RoundedCornerShape(VaultRadius.search),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                VaultSymbol(Symbol.Folder, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(snapshot.path(parent), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            TextButton({ create = true }) {
                VaultSymbol(Symbol.Plus, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create collection here")
            }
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
                                "Keep this close at hand",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(pin, onCheckedChange = null)
                    }
                }
            }
            Button(
                {
                    scope.launch {
                        attempted = true
                        if (valid) {
                            val count = if (multiple) 3 else 1
                            if (
                                onSave(
                                    (1..count).map { index ->
                                        DocumentDraft(
                                            title.trim() + if (multiple) " $index" else "",
                                            parent,
                                            color,
                                            icon,
                                            pin,
                                            index + 1,
                                        )
                                    }
                                )
                            )
                                onBack()
                        }
                    }
                },
                shape = RoundedCornerShape(VaultRadius.pill),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(if (multiple) "Add 3 sample documents" else "Add sample document")
            }
        }
        PrototypeNotice()
        Spacer(Modifier.height(16.dp))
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
            collectionIcon,
            collectionColor ->
            val id = onCreate(name, parentId, collectionIcon, collectionColor)
            if (id != null) parent = id
            id != null
        }
    }
}

@Composable
fun ColorSelector(selected: CardColor, onSelect: (CardColor) -> Unit) {
    val dark = LocalVaultDark.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Card colour", style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CardColor.entries.forEach { color ->
                val palette = color.palette(dark)
                val isSelected = selected == color
                Box(
                    Modifier.size(48.dp)
                        .clip(CircleShape)
                        .selectable(
                            isSelected,
                            onClick = { onSelect(color) },
                            role = Role.RadioButton,
                        )
                        .semantics { contentDescription = "${color.name} card colour" }
                        .then(
                            if (isSelected)
                                Modifier.border(
                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                    CircleShape,
                                )
                            else Modifier
                        )
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(palette.top, palette.bottom))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        VaultSymbol(Symbol.Check, tint = CardInk, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun IconSelector(selected: VaultIcon, onSelect: (VaultIcon) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Card icon", style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VaultIcon.entries.forEach { icon ->
                val isSelected = selected == icon
                Box(
                    Modifier.size(48.dp)
                        .clip(RoundedCornerShape(VaultRadius.small))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        .selectable(
                            isSelected,
                            onClick = { onSelect(icon) },
                            role = Role.RadioButton,
                        )
                        .semantics { contentDescription = "${icon.name} icon" },
                    contentAlignment = Alignment.Center,
                ) {
                    VaultSymbol(
                        icon.symbol(),
                        tint =
                            if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
