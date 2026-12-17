package com.vault.feature.document

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.vault.core.common.formatBytes
import com.vault.core.designsystem.animation.vaultDocumentBounds
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.*
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultShadowTokens
import com.vault.core.designsystem.tokens.VaultSpacing
import com.vault.core.model.*
import java.text.DateFormat
import java.util.Date

@Composable
fun DocumentDetailScreen(
    document: Document?,
    path: String,
    onBack: () -> Unit,
    onActions: () -> Unit,
    onVerify: () -> Unit,
    verifying: Boolean,
    onOpen: () -> Unit = {},
) {
    if (document == null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(VaultSpacing.screen)) {
            EmptyState(
                "Document unavailable",
                "Return to the Library to find your documents.",
                "Go back",
                onBack,
                Symbol.Document,
            )
        }
        return
    }
    val dark = LocalVaultDark.current
    val palette = document.cardColor.palette(dark)
    val cardShape = RoundedCornerShape(VaultRadius.card)
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(VaultSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VaultIconButton(Symbol.Back, "Close document details", onBack)
            Text(
                "Document details",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            VaultIconButton(Symbol.More, "Document actions", onActions)
        }
        Box(
            Modifier.fillMaxWidth()
                .vaultLayeredShadow(
                    cornerRadius = VaultRadius.card,
                    ambientSpread = VaultShadowTokens.expandedBlur,
                    ambientOffsetY = 6.dp,
                    ambientAlpha =
                        if (dark) VaultShadowTokens.darkAmbientAlpha
                        else VaultShadowTokens.lightAmbientAlpha * 1.2f,
                )
                .vaultDocumentBounds(document.id)
                .clip(cardShape)
                .background(Brush.verticalGradient(listOf(palette.top, palette.bottom)))
                .vaultTopEdgeHighlight(VaultRadius.card, palette.highlight)
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VaultSymbol(
                    document.cardIcon.symbol(),
                    tint = CardInk,
                    modifier = Modifier.size(30.dp),
                )
                Text(document.title, style = MaterialTheme.typography.titleLarge, color = CardInk)
                Text(
                    "Encrypted PDF · Original bytes preserved",
                    style = MaterialTheme.typography.bodySmall,
                    color = CardMutedInk,
                )
            }
        }
        Text("Stored document", style = MaterialTheme.typography.titleMedium)
        Text(
            "Storage authentication, PDF parsing and rendering are separate checks. Successful viewing does not establish document authenticity.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onOpen,
            shape = RoundedCornerShape(VaultRadius.pill),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("Open document")
        }
        VaultSurface(
            cornerRadius = VaultRadius.medium,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(Modifier.fillMaxWidth().padding(18.dp)) {
                DocumentInformation(document, path)
            }
        }
        OutlinedButton(
            onVerify,
            enabled = !verifying && document.storageStatus != DocumentStorageStatus.Missing,
            shape = RoundedCornerShape(VaultRadius.pill),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            if (verifying) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(if (verifying) "Verifying stored bytes…" else "Verify stored file")
        }
        Text(
            "Verification checks storage authentication and equality with the imported bytes. It does not verify document authenticity or legal validity.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun DocumentInformation(document: Document, path: String) {
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Detail("Collection", path)
        Detail("Original filename", document.originalFilename)
        Detail("Original size", formatBytes(document.fileSize))
        Detail("Encrypted size", formatBytes(document.encryptedSize))
        document.lastAccessedAt?.let { Detail("Last accessed", format.format(Date(it))) }
        if (document.pageCount != null) Detail("Pages", document.pageCount.toString())
        Detail("Imported", format.format(Date(document.createdAt)))
        Detail(
            "Storage",
            when (document.storageStatus) {
                DocumentStorageStatus.Stored -> "Encrypted local copy"
                DocumentStorageStatus.Missing -> "File missing · record preserved"
                DocumentStorageStatus.IntegrityFailed -> "Authentication failed · file preserved"
                else -> "Fictional sample"
            },
        )
        Detail(
            "Integrity",
            document.verifiedAt?.let { "Verified ${format.format(Date(it))}" }
                ?: "Not currently verified",
        )
        Detail("Wallet", if (document.isPinned) "Pinned" else "Not pinned")
        Detail(
            "PDF password / signature status",
            "Unknown · Password and signature status are not retained",
        )
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
