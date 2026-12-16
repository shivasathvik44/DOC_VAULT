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
import com.vault.core.designsystem.tokens.VaultRadius

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionSheet(
    onDismiss: () -> Unit,
    onImport: (Boolean) -> Unit,
    onCreate: (Boolean) -> Unit,
) {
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader(
                "Make room for what matters",
                if (LocalDemoMode.current) "Try the flow with fictional sample PDFs."
                else "Choose PDFs with the system document picker.",
            )
            Spacer(Modifier.height(4.dp))
            QuickAction(
                Symbol.Document,
                "Import PDF",
                if (LocalDemoMode.current) "Choose one fictional sample" else "Select one PDF",
                { onImport(false) },
            )
            QuickAction(
                Symbol.Library,
                "Import multiple PDFs",
                if (LocalDemoMode.current) "Organize a sample batch together"
                else "Select and organize multiple PDFs",
                { onImport(true) },
            )
            QuickAction(
                Symbol.Folder,
                "Create collection",
                "Start a new top-level collection",
                { onCreate(false) },
            )
            QuickAction(
                Symbol.Plus,
                "Create subcategory",
                "Choose a parent collection",
                { onCreate(true) },
            )
            PrototypeNotice(Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun QuickAction(symbol: Symbol, title: String, description: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(VaultRadius.search))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp)
                .clip(RoundedCornerShape(VaultRadius.small))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            VaultSymbol(
                symbol,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        VaultSymbol(
            Symbol.Chevron,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
    }
}
