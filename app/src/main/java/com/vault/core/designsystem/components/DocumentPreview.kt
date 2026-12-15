package com.vault.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.*
import com.vault.core.model.Document
import com.vault.core.model.DocumentStorageStatus

/** Renderer integration seam: replace the fictional page body with a local PDF renderer. */
@Composable
fun DocumentPreview(
    document: Document,
    page: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (document.storageStatus != DocumentStorageStatus.Sample) {
        if (document.previewEnabled && compact) {
            com.vault.feature.document.viewer.PrivateDocumentCover(document, modifier)
            return
        }
        val innerShape = RoundedCornerShape(14.dp)
        Column(
            modifier
                .clip(innerShape)
                .background(CardInk.copy(alpha = 0.07f))
                .border(BorderStroke(0.75.dp, CardInk.copy(alpha = 0.14f)), innerShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            VaultSymbol(Symbol.Document, tint = CardInk, modifier = Modifier.size(22.dp))
            Text("Encrypted PDF", style = MaterialTheme.typography.titleSmall, color = CardInk)
            Text(
                "Abstract cover · Contents hidden",
                style = MaterialTheme.typography.bodySmall,
                color = CardMutedInk,
            )
        }
        return
    }
    Column(
        modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 6.dp))
            .background(Color(0xFFFBFAF5))
            .padding(if (compact) 16.dp else 28.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VaultSymbol(
                document.cardIcon.symbol(),
                tint = CardInk,
                modifier = Modifier.size(if (compact) 20.dp else 28.dp),
            )
            Spacer(Modifier.weight(1f))
            Text("VAULT / SAMPLE", style = MaterialTheme.typography.labelSmall, color = CardMutedInk)
        }
        Text(
            if (compact) "Fictional preview" else document.title,
            style =
                if (compact) MaterialTheme.typography.titleSmall
                else MaterialTheme.typography.titleLarge,
            color = CardInk,
        )
        HorizontalDivider(color = document.cardColor.swatch(), thickness = 3.dp)
        if (!compact) {
            Text(
                "A space for what matters.",
                style = MaterialTheme.typography.titleMedium,
                color = CardInk,
            )
            Text(
                "This is a fictional document created for the Vault prototype. It contains no personal information and is not an official certificate or identity document.",
                style = MaterialTheme.typography.bodyMedium,
                color = CardInk,
            )
            repeat(3) { index ->
                Box(
                    Modifier.fillMaxWidth(if (index == 2) .65f else 1f)
                        .height(6.dp)
                        .background(Color(0xFFDEDED5), RoundedCornerShape(4.dp))
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "SAMPLE · NOT VALID FOR ANY PURPOSE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = CardInk,
            )
            Text(
                "Page $page of ${document.pageCount}",
                style = MaterialTheme.typography.bodySmall,
                color = CardInk,
            )
        }
    }
}
