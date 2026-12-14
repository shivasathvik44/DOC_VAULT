package com.vault.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.CardInk
import com.vault.core.designsystem.theme.LocalVaultDark
import com.vault.core.designsystem.theme.palette
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.model.Document
import com.vault.core.model.DocumentStorageStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentActionMenu(document: Document, onDismiss: () -> Unit, onAction: (String) -> Unit) {
    val dark = LocalVaultDark.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(44.dp)
                        .clip(RoundedCornerShape(VaultRadius.small))
                        .background(document.cardColor.palette(dark).top),
                    contentAlignment = Alignment.Center,
                ) {
                    VaultSymbol(document.cardIcon.symbol(), tint = CardInk)
                }
                Column(Modifier.weight(1f)) {
                    Text(document.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (document.storageStatus == DocumentStorageStatus.Sample)
                            "Fictional sample PDF"
                        else "Encrypted PDF · Offline viewing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Spacer(Modifier.height(6.dp))
            listOf(
                    Triple("open", Symbol.Expand, "Open"),
                    Triple(
                        "pin",
                        Symbol.Pin,
                        if (document.isPinned) "Unpin from Wallet" else "Pin to Wallet",
                    ),
                    Triple("rename", Symbol.Letter, "Rename"),
                    Triple("move", Symbol.Folder, "Move to collection"),
                    Triple("info", Symbol.Info, "Document information"),
                    Triple("delete", Symbol.Close, "Delete"),
                )
                .forEach { (action, symbol, label) ->
                    val destructive = action == "delete"
                    val tint =
                        if (destructive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onAction(action) }
                            .heightIn(min = 50.dp)
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        VaultSymbol(
                            symbol,
                            tint =
                                if (destructive) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
                    }
                }
        }
    }
}
