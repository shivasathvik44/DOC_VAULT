package com.vault.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.tokens.*
import kotlinx.coroutines.flow.distinctUntilChanged

/** Fixed page header. Query and editor state remain RAM-only within the authorized UI owner. */
@Composable
fun VaultHeader(
    modifier: Modifier = Modifier,
    title: String = "Vault.",
    subtitle: String = "Your essentials. Close at hand.",
    query: String = "",
    onQuery: (String) -> Unit = {},
    searchExpanded: Boolean = false,
    onSearchExpanded: ((Boolean) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val reduced = LocalReducedMotion.current
    val colors = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val requester = remember { FocusRequester() }
    val field = remember { TextFieldState(query) }
    val changed by rememberUpdatedState(onQuery)
    val expansion =
        if (reduced) {
            if (searchExpanded) 1f else 0f
        } else {
            animateFloatAsState(
                    if (searchExpanded) 1f else 0f,
                    VaultMotionTokens.tweenSpec(VaultMotionTokens.searchFocus, false),
                    label = "search expansion",
                )
                .value
        }
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    var sawKeyboard by remember { mutableStateOf(false) }
    var fieldFocused by remember { mutableStateOf(false) }
    fun closeSearch() {
        focus.clearFocus()
        keyboard?.hide()
        onQuery("")
        onSearchExpanded?.invoke(false)
    }
    BackHandler(searchExpanded) { closeSearch() }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            requester.requestFocus()
            keyboard?.show()
        } else sawKeyboard = false
    }
    LaunchedEffect(imeVisible, searchExpanded, fieldFocused) {
        when {
            !searchExpanded || !fieldFocused -> sawKeyboard = false
            imeVisible -> sawKeyboard = true
            sawKeyboard -> closeSearch()
        }
    }
    LaunchedEffect(query) {
        if (field.text.toString() != query) field.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.distinctUntilChanged().collect { changed(it) }
    }

    BoxWithConstraints(
        modifier.fillMaxWidth().heightIn(min = VaultSize.header).testTag("vault-header"),
        contentAlignment = Alignment.CenterStart,
    ) {
        val availableWidth = maxWidth
        Row(
            Modifier.fillMaxWidth()
                .graphicsLayer { alpha = 1f - expansion }
                .then(if (searchExpanded) Modifier.clearAndSetSemantics {} else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) VaultIconButton(Symbol.Back, "Back to parent collection", onBack)
            Column(
                Modifier.weight(1f).padding(end = if (onSearchExpanded != null) 54.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    title,
                    style =
                        if (title == "Vault.") MaterialTheme.typography.displaySmall
                        else MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank())
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
            }
            if (onSearchExpanded == null) trailing?.invoke()
        }
        if (onSearchExpanded != null) {
            val shape = RoundedCornerShape(VaultSize.search / 2)
            Row(
                Modifier.align(Alignment.CenterEnd)
                    .width(VaultSize.search + (availableWidth - VaultSize.search) * expansion)
                    .heightIn(min = VaultSize.search)
                    .testTag("expanding-search-surface")
                    .clip(shape)
                    .background(colors.surfaceContainerLowest)
                    .border(
                        VaultSize.border,
                        colors.outline.copy(alpha = if (searchExpanded) .8f else .2f),
                        shape,
                    )
                    .then(
                        if (!searchExpanded)
                            Modifier.clickable(
                                    onClickLabel = "Search documents and collections",
                                    onClick = { onSearchExpanded(true) },
                                )
                                .semantics { contentDescription = "Open search" }
                        else Modifier
                    )
                    .padding(
                        start = 16.dp,
                        end = if (searchExpanded || expansion > .05f) 0.dp else 16.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VaultSymbol(
                    Symbol.Search,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                if (searchExpanded || expansion > .05f) {
                    BasicTextField(
                        state = field,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle =
                            MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        modifier =
                            Modifier.weight(1f)
                                .padding(start = 10.dp)
                                .focusRequester(requester)
                                .onFocusChanged { fieldFocused = it.isFocused }
                                .graphicsLayer { alpha = expansion }
                                .semantics {
                                    contentDescription = "Search all documents and collections"
                                },
                        decorator = { inner ->
                            Box {
                                if (field.text.isEmpty())
                                    Text(
                                        "Search your documents",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                inner()
                            }
                        },
                    )
                    Box(Modifier.graphicsLayer { alpha = expansion }) {
                        VaultIconButton(Symbol.Close, "Close search", { closeSearch() })
                    }
                }
            }
        }
    }
}

/**
 * Insets for the fixed header; scroll clearance remains inside the full-height content viewport.
 */
@Composable
fun Modifier.pageHeaderPadding(padding: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return this.padding(
        start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction),
        top = padding.calculateTopPadding(),
        bottom = 10.dp,
    )
}

@Composable
fun pageBodyPadding(padding: PaddingValues): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction),
        top = 6.dp,
        bottom = padding.calculateBottomPadding(),
    )
}
