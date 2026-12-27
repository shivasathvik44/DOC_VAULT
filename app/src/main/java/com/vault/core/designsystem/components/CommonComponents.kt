package com.vault.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.theme.LocalVaultDark
import com.vault.core.designsystem.tokens.*
import com.vault.core.model.Collection
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun VaultIconButton(
    symbol: Symbol,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick,
        modifier.sizeIn(minWidth = VaultSize.touch, minHeight = VaultSize.touch),
        enabled = enabled,
    ) {
        VaultSymbol(symbol, description = label)
    }
}

@Composable
fun VaultSearchField(
    query: String,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search your documents",
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalVaultDark.current
    val reduced = LocalReducedMotion.current
    val field = remember { TextFieldState(query) }
    val onQueryChanged by rememberUpdatedState(onQuery)
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isEmpty() && field.text.isNotEmpty()) field.setTextAndPlaceCursorAtEnd("")
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.distinctUntilChanged().collect { onQueryChanged(it) }
    }

    val focusDuration = if (reduced) 0 else VaultMotionTokens.searchFocus
    val borderColor by
        animateColorAsState(
            targetValue =
                if (focused) colors.primary.copy(alpha = 0.72f)
                else colors.outlineVariant.copy(alpha = if (dark) 0.55f else 0.42f),
            animationSpec = tween(focusDuration),
            label = "search focus border",
        )
    val shadowBlur by
        animateDpAsState(
            targetValue =
                if (focused) VaultShadowTokens.searchFocusedBlur else VaultShadowTokens.searchBlur,
            animationSpec = tween(focusDuration),
            label = "search focus shadow",
        )
    val shape = RoundedCornerShape(VaultRadius.search)

    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .onFocusChanged { focused = it.isFocused }
                .vaultLayeredShadow(
                    cornerRadius = VaultRadius.search,
                    ambientSpread = shadowBlur,
                    ambientOffsetY = if (focused) 4.dp else 2.dp,
                    ambientAlpha =
                        if (dark) VaultShadowTokens.darkAmbientAlpha * 0.65f
                        else VaultShadowTokens.lightAmbientAlpha * (if (focused) 1.25f else 0.85f),
                )
                .clip(shape)
                .background(colors.surfaceContainerLowest, shape)
                .border(BorderStroke(VaultSize.border, borderColor), shape)
                .semantics { contentDescription = "Search all documents and collections" },
        decorator = { inner ->
            Row(
                Modifier.padding(start = 15.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VaultSymbol(
                    Symbol.Search,
                    tint = if (focused) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
                Box(Modifier.weight(1f).padding(horizontal = 11.dp, vertical = 14.dp)) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
                if (query.isNotEmpty()) {
                    VaultIconButton(Symbol.Close, "Clear search", { onQuery("") })
                }
            }
        },
    )
}

@Composable
fun SearchBar(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) =
    VaultSearchField(query = query, onQuery = onQuery, modifier = modifier)

@Composable
fun SectionHeader(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun EmptyState(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    symbol: Symbol = Symbol.Wallet,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(64.dp)
                .background(
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            VaultSymbol(
                symbol,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )
        FilledTonalButton(
            onAction,
            shape = RoundedCornerShape(VaultRadius.pill),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
fun BreadcrumbNavigation(ancestors: List<Collection>, onNavigate: (String?) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(ancestors.size) { scroll.animateScrollTo(scroll.maxValue) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BreadcrumbChip("Library", active = ancestors.isEmpty()) { onNavigate(null) }
        ancestors.forEachIndexed { idx, collection ->
            VaultSymbol(
                Symbol.Chevron,
                modifier = Modifier.size(11.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BreadcrumbChip(collection.name, active = idx == ancestors.lastIndex) {
                onNavigate(collection.id)
            }
        }
    }
}

@Composable
private fun BreadcrumbChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = VaultSize.touch).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(VaultRadius.pill))
                .background(
                    if (active) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color =
                    if (active) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(VaultRadius.sheet),
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            com.vault.core.auth.ProtectDialogTouches()
            Text(message, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            TextButton(
                onConfirm,
                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor =
                            if (destructive) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                    ),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

val LocalDemoMode = staticCompositionLocalOf { true }

@Composable
fun PrototypeNotice(modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        VaultSymbol(
            Symbol.Info,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (LocalDemoMode.current) "Prototype · fictional documents only"
            else "Development build · Use synthetic PDFs only",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
