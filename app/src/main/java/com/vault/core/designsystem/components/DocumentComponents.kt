package com.vault.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.core.common.formatBytes
import com.vault.core.designsystem.animation.vaultDocumentBounds
import com.vault.core.designsystem.theme.*
import com.vault.core.designsystem.tokens.*
import com.vault.core.model.*
import com.vault.core.model.Collection

@Composable
fun WalletDocumentCard(
    document: Document,
    collectionName: String,
    expanded: Boolean,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
    reorder: (@Composable () -> Unit)? = null,
    stacked: Boolean = false,
    isFront: Boolean = true,
    hasCardBehind: Boolean = false,
    dragging: Boolean = false,
    onDetails: () -> Unit = onActions,
    onExpandedSettled: () -> Unit = {},
) {
    val visibility = remember { MutableTransitionState(expanded) }
    visibility.targetState = expanded
    val settled by rememberUpdatedState(onExpandedSettled)
    LaunchedEffect(visibility.isIdle, visibility.currentState, expanded) {
        if (visibility.isIdle && visibility.currentState && expanded) settled()
    }
    val dark = LocalVaultDark.current
    val reduced = LocalReducedMotion.current
    val palette = document.cardColor.palette(dark)
    val shape = RoundedCornerShape(VaultRadius.card)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressScale by
        animateFloatAsState(
            targetValue =
                when {
                    dragging -> 1.02f
                    reorder == null && pressed -> VaultMotionTokens.pressScale
                    else -> 1f
                },
            animationSpec = VaultMotionTokens.tweenSpec(VaultMotionTokens.press, reduced),
            label = "wallet card scale",
        )

    val ambientBlur by
        animateDpAsState(
            targetValue =
                when {
                    dragging -> VaultShadowTokens.draggedBlur
                    expanded -> VaultShadowTokens.expandedBlur
                    else -> VaultShadowTokens.ambientBlur
                },
            animationSpec = VaultMotionTokens.tweenSpec(VaultMotionTokens.cardExpand, reduced),
            label = "wallet card shadow blur",
        )
    val ambientOffsetY by
        animateDpAsState(
            targetValue =
                when {
                    dragging -> VaultShadowTokens.draggedOffsetY
                    expanded -> VaultShadowTokens.expandedOffsetY
                    isFront || !stacked -> VaultShadowTokens.ambientOffsetY
                    else -> 3.dp
                },
            animationSpec = VaultMotionTokens.tweenSpec(VaultMotionTokens.cardExpand, reduced),
            label = "wallet card shadow offset",
        )

    val ambientAlpha =
        when {
            dragging ->
                if (dark) VaultShadowTokens.darkElevatedAlpha
                else VaultShadowTokens.lightElevatedAlpha
            expanded ->
                if (dark) VaultShadowTokens.darkAmbientAlpha * 0.8f
                else VaultShadowTokens.lightAmbientAlpha
            isFront || !stacked ->
                if (dark) VaultShadowTokens.darkAmbientAlpha
                else VaultShadowTokens.lightAmbientAlpha * 1.15f
            else ->
                if (dark) VaultShadowTokens.darkAmbientAlpha * 0.55f
                else VaultShadowTokens.lightAmbientAlpha * 0.65f
        }
    val contactAlpha =
        when {
            dragging || !hasCardBehind -> 0f
            stacked ->
                if (dark) VaultShadowTokens.darkContactAlpha
                else VaultShadowTokens.lightContactAlpha * 1.2f
            else ->
                if (dark) VaultShadowTokens.darkContactAlpha * 0.35f
                else VaultShadowTokens.lightContactAlpha * 0.35f
        }

    val expandMs =
        if (reduced) 0
        else if (expanded) VaultMotionTokens.cardExpand else VaultMotionTokens.cardCollapse

    Box(
        modifier
            .fillMaxWidth()
            .testTag("wallet-card-${document.id}")
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .vaultLayeredShadow(
                cornerRadius = VaultRadius.card,
                ambientSpread = ambientBlur.coerceAtLeast(0.dp),
                ambientOffsetY = ambientOffsetY,
                ambientAlpha = ambientAlpha,
                contactSpread = VaultShadowTokens.contactBlur,
                contactOffsetY = VaultShadowTokens.contactOffsetY,
                contactAlpha = contactAlpha,
            )
            .vaultDocumentBounds(document.id)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(palette.top, palette.bottom)))
            .vaultTopEdgeHighlight(VaultRadius.card, palette.highlight)
            .then(
                if (reorder == null)
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onActions,
                        onLongClickLabel = "Document actions",
                    )
                else Modifier
            )
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = if (reorder == null) VaultStackTokens.collapsedMinHeight else 0.dp)
                .padding(horizontal = 22.dp, vertical = 20.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (reorder != null) {
                    VaultSymbol(
                        document.cardIcon.symbol(),
                        tint = CardMutedInk,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    collectionName.ifBlank { "Vault" },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = CardMutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (reorder != null) {
                    VaultSymbol(
                        Symbol.Pin,
                        description = "Pinned to Wallet",
                        tint = CardMutedInk,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(
                document.title,
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.titleLarge,
                color = CardInk,
                maxLines = if (expanded) 3 else if (stacked) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (reorder != null) {
                Spacer(Modifier.height(10.dp))
                CompositionLocalProvider(LocalContentColor provides CardInk) { reorder() }
            } else {
                AnimatedVisibility(
                    visibleState = visibility,
                    enter =
                        fadeIn(tween(if (reduced) 0 else VaultMotionTokens.skeletonReveal)) +
                            expandVertically(
                                tween(expandMs, easing = VaultMotionTokens.easing),
                                expandFrom = Alignment.Top,
                            ),
                    exit =
                        fadeOut(tween(if (reduced) 0 else 120)) +
                            shrinkVertically(
                                tween(expandMs, easing = VaultMotionTokens.easing),
                                shrinkTowards = Alignment.Top,
                            ),
                ) {
                    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                        Text(
                            "${document.storageLabel()} · ${document.pageDescription()} · ${formatBytes(document.fileSize)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CardMutedInk,
                        )
                        if (
                            document.previewEnabled &&
                                document.storageStatus != DocumentStorageStatus.Sample
                        ) {
                            DocumentPreview(
                                document,
                                page = 1,
                                compact = true,
                                modifier =
                                    Modifier.padding(top = 12.dp).fillMaxWidth().height(116.dp),
                            )
                        } else {
                            Text(
                                "Abstract cover · Contents hidden",
                                style = MaterialTheme.typography.labelSmall,
                                color = CardMutedInk,
                                modifier = Modifier.padding(top = 5.dp),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onOpen,
                                modifier = Modifier.weight(1f).heightIn(min = VaultSize.touch),
                                shape = RoundedCornerShape(VaultRadius.pill),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text("Show document")
                            }
                            FilledTonalButton(
                                onDetails,
                                modifier = Modifier.weight(1f).heightIn(min = VaultSize.touch),
                                shape = RoundedCornerShape(VaultRadius.pill),
                                contentPadding =
                                    PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor =
                                            Color.White.copy(alpha = if (dark) .28f else .60f),
                                        contentColor = CardInk,
                                    ),
                            ) {
                                Text("Details")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecentlyAddedRow(
    document: Document,
    collectionName: String,
    onOpen: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalVaultDark.current
    val palette = document.cardColor.palette(dark)
    VaultSurface(
        modifier = modifier.fillMaxWidth().vaultDocumentBounds(document.id),
        cornerRadius = VaultRadius.search,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowBlur = 8.dp,
        shadowOffsetY = 2.dp,
        showBorder = false,
        onClick = onOpen,
        onLongClick = onActions,
        onLongClickLabel = "Document actions",
    ) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = VaultSize.recentRow)
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(30.dp, 36.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Brush.verticalGradient(listOf(palette.top, palette.bottom))),
                contentAlignment = Alignment.Center,
            ) {
                VaultSymbol(
                    document.cardIcon.symbol(),
                    tint = CardInk,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    document.title,
                    style =
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        if (collectionName.isNotBlank()) {
                            append(collectionName)
                            append(" · ")
                        }
                        append(document.pageDescription())
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            VaultIconButton(Symbol.More, "Actions for ${document.title}", onActions)
        }
    }
}

@Composable
fun CollectionCard(
    collection: Collection,
    documents: Int,
    children: Int,
    list: Boolean,
    onClick: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VaultSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = VaultRadius.medium,
        color =
            if (list) MaterialTheme.colorScheme.surface
            else collection.color.palette(LocalVaultDark.current).top,
        shadowBlur = 7.dp,
        shadowOffsetY = 2.dp,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        onClick = onClick,
        onLongClick = onActions,
        onLongClickLabel = "Collection actions",
    ) {
        if (list) {
            Row(
                Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CollectionEmblem(collection)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        collection.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CollectionCount(documents, children)
                }
                VaultIconButton(Symbol.More, "Actions for ${collection.name}", onActions)
            }
        } else {
            CompositionLocalProvider(LocalContentColor provides CardInk) {
                Column(
                    Modifier.heightIn(min = 124.dp).padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CollectionEmblem(collection)
                        Spacer(Modifier.weight(1f))
                        VaultIconButton(Symbol.More, "Actions for ${collection.name}", onActions)
                    }
                    Text(
                        collection.name,
                        Modifier.padding(top = 12.dp, bottom = 3.dp),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CollectionCount(documents, children, CardMutedInk, compact = true)
                }
            }
        }
    }
}

@Composable
fun CollectionEmblem(collection: Collection, modifier: Modifier = Modifier) {
    val dark = LocalVaultDark.current
    val palette = collection.color.palette(dark)
    Box(
        modifier
            .size(40.dp)
            .clip(RoundedCornerShape(VaultRadius.small))
            .background(Brush.verticalGradient(listOf(palette.top, palette.bottom))),
        contentAlignment = Alignment.Center,
    ) {
        VaultSymbol(collection.icon.symbol(), tint = CardInk, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CollectionCount(
    documents: Int,
    children: Int,
    ink: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    compact: Boolean = false,
) {
    Text(
        (if (compact) "$documents ${if (documents == 1) "doc" else "docs"}"
        else "$documents ${if (documents == 1) "document" else "documents"}") +
            if (children > 0) " · $children ${if (children == 1) "collection" else "collections"}"
            else "",
        style =
            if (compact) MaterialTheme.typography.labelMedium
            else MaterialTheme.typography.bodySmall,
        color = ink,
        maxLines = if (compact) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun DocumentListItem(
    document: Document,
    collectionName: String,
    onOpen: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalVaultDark.current
    val palette = document.cardColor.palette(dark)
    VaultSurface(
        modifier = modifier.fillMaxWidth().vaultDocumentBounds(document.id),
        cornerRadius = VaultRadius.search,
        color = MaterialTheme.colorScheme.surface,
        shadowBlur = 7.dp,
        shadowOffsetY = 2.dp,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        onClick = onOpen,
        onLongClick = onActions,
        onLongClickLabel = "Document actions",
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp)
                    .clip(RoundedCornerShape(VaultRadius.small))
                    .background(Brush.verticalGradient(listOf(palette.top, palette.bottom))),
                contentAlignment = Alignment.Center,
            ) {
                VaultSymbol(
                    document.cardIcon.symbol(),
                    tint = CardInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    document.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (
                        document.storageStatus in
                            setOf(
                                DocumentStorageStatus.Missing,
                                DocumentStorageStatus.IntegrityFailed,
                            )
                    )
                        document.storageLabel() +
                            if (collectionName.isNotBlank()) " · $collectionName" else ""
                    else collectionName.ifBlank { document.pageDescription() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (document.isPinned) {
                VaultSymbol(
                    Symbol.Pin,
                    description = "Pinned to Wallet",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            VaultIconButton(Symbol.More, "Actions for ${document.title}", onActions)
        }
    }
}

@Composable
fun DocumentGridItem(
    document: Document,
    collectionName: String,
    onOpen: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalVaultDark.current
    val palette = document.cardColor.palette(dark)
    VaultSurface(
        modifier = modifier.fillMaxWidth().vaultDocumentBounds(document.id),
        cornerRadius = VaultRadius.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowBlur = 9.dp,
        shadowOffsetY = 2.dp,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        onClick = onOpen,
        onLongClick = onActions,
        onLongClickLabel = "Document actions",
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(VaultRadius.small))
                    .background(Brush.verticalGradient(listOf(palette.top, palette.bottom)))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VaultSymbol(document.cardIcon.symbol(), tint = CardInk)
                Spacer(Modifier.weight(1f))
                CompositionLocalProvider(LocalContentColor provides CardInk) {
                    VaultIconButton(Symbol.More, "Actions for ${document.title}", onActions)
                }
            }
            Text(
                document.title,
                Modifier.padding(top = 12.dp, bottom = 3.dp),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                document.pageDescription() + if (document.isPinned) " · Pinned" else " · PDF",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (collectionName.isNotBlank()) {
                Text(
                    collectionName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
