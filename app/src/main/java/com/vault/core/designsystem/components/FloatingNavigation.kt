package com.vault.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.theme.LocalVaultDark
import com.vault.core.designsystem.tokens.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private data class NavTabSpec(val route: String, val label: String, val symbol: Symbol)

private val PrimaryDestinations =
    listOf(
        NavTabSpec("wallet", "Wallet", Symbol.Wallet),
        NavTabSpec("library", "Library", Symbol.Library),
        NavTabSpec("settings", "Settings", Symbol.Settings),
    )

@Composable
fun FloatingNavigationIsland(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = LocalReducedMotion.current
    val dark = LocalVaultDark.current
    val density = LocalDensity.current
    val pillShape = RoundedCornerShape(VaultRadius.pill)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (dark) 0.55f else 0.45f)

    val tabLefts = remember { FloatArray(PrimaryDestinations.size) }
    val tabWidths = remember { FloatArray(PrimaryDestinations.size) }
    var measuredVersion by remember { mutableIntStateOf(0) }
    var snappedInitial by remember { mutableStateOf(false) }
    val indicatorX = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }

    val selectedIndex = PrimaryDestinations.indexOfFirst { it.route == selected }.coerceAtLeast(0)

    LaunchedEffect(selectedIndex, measuredVersion, reduced) {
        val targetWidth = tabWidths[selectedIndex]
        if (targetWidth <= 0f) return@LaunchedEffect
        val targetLeft = tabLefts[selectedIndex]
        if (!snappedInitial || reduced) {
            indicatorX.snapTo(targetLeft)
            indicatorWidth.snapTo(targetWidth)
            snappedInitial = true
        } else {
            launch { indicatorX.animateTo(targetLeft, VaultMotionTokens.indicatorSpring()) }
            launch { indicatorWidth.animateTo(targetWidth, VaultMotionTokens.indicatorSpring()) }
        }
    }

    Box(
        modifier
            .heightIn(min = VaultSize.navigation)
            .shadow(
                elevation = if (dark) 12.dp else 10.dp,
                shape = pillShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.24f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.65f else 0.28f),
            )
            .clip(pillShape)
            .background(surfaceColor, pillShape)
            .border(BorderStroke(VaultSize.border, borderColor), pillShape)
    ) {
        Box(
            Modifier.fillMaxWidth()
                .padding(VaultSize.navigationInnerPadding)
                .height(IntrinsicSize.Min)
        ) {
            // Single shared sliding selection highlight beneath all destinations.
            if (indicatorWidth.value > 0f) {
                Box(
                    Modifier.align(androidx.compose.ui.AbsoluteAlignment.TopLeft)
                        .absoluteOffset { IntOffset(indicatorX.value.roundToInt(), 0) }
                        .testTag("nav-active-indicator")
                        .width(with(density) { indicatorWidth.value.coerceAtLeast(0f).toDp() })
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                )
            }
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrimaryDestinations.forEachIndexed { index, item ->
                    val active = selected == item.route
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val pressScale by
                        animateFloatAsState(
                            if (pressed) 0.96f else 1f,
                            VaultMotionTokens.tweenSpec(VaultMotionTokens.press, reduced),
                            label = "nav tab press",
                        )
                    val foreground by
                        animateColorAsState(
                            if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            tween(if (reduced) 0 else VaultMotionTokens.itemFeedback),
                            label = "nav tab foreground",
                        )
                    Column(
                        Modifier.weight(1f)
                            .testTag("nav-${item.route}")
                            .onGloballyPositioned { coords ->
                                val x = coords.positionInParent().x
                                val w = coords.size.width.toFloat()
                                if (
                                    abs(tabLefts[index] - x) > 0.5f ||
                                        abs(tabWidths[index] - w) > 0.5f
                                ) {
                                    tabLefts[index] = x
                                    tabWidths[index] = w
                                    measuredVersion++
                                }
                            }
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .clip(pillShape)
                            .selectable(
                                selected = active,
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(item.route) },
                            )
                            .sizeIn(minHeight = 58.dp, minWidth = VaultSize.touch)
                            .padding(horizontal = 2.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        VaultSymbol(item.symbol, tint = foreground, modifier = Modifier.size(21.dp))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingAddButton(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val dark = LocalVaultDark.current
    val scale by
        animateFloatAsState(
            if (pressed) VaultMotionTokens.buttonPressScale else 1f,
            VaultMotionTokens.tweenSpec(VaultMotionTokens.press, reduced),
            label = "add press",
        )
    val rotation by
        animateFloatAsState(
            if (expanded) 45f else 0f,
            if (reduced) tween(0) else VaultMotionTokens.indicatorSpring(),
            label = "add rotation",
        )
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier =
            modifier
                .testTag("nav-add-button")
                .size(VaultSize.add)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (dark) 12.dp else 10.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.6f else 0.28f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.7f else 0.34f),
                ),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = source,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier.semantics {
                    contentDescription =
                        if (expanded) "Close add actions" else "Add document or collection"
                },
        ) {
            VaultSymbol(
                Symbol.Plus,
                modifier = Modifier.rotate(rotation).size(26.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
fun IndependentAddButton(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    FloatingAddButton(expanded = expanded, onClick = onClick, modifier = modifier)

/**
 * Edge-to-edge root overlay container. Destination content fills the full viewport and scrolls
 * genuinely behind the detached floating navigation island and add button.
 */
@Composable
fun FloatingNavigationHost(
    selected: String,
    showNavigation: Boolean,
    showAdd: Boolean,
    quickActionsOpen: Boolean,
    onNavigate: (String) -> Unit,
    onAdd: () -> Unit,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val safeInsets = WindowInsets.safeDrawing.asPaddingValues()
    val imeVisible =
        WindowInsets.ime.getBottom(density) > WindowInsets.navigationBars.getBottom(density)
    val navOverlayInsets =
        WindowInsets.navigationBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    val topInset = safeInsets.calculateTopPadding()
    val bottomInset = safeInsets.calculateBottomPadding()
    val startInset = safeInsets.calculateStartPadding(layoutDirection)
    val endInset = safeInsets.calculateEndPadding(layoutDirection)
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val estimatedNavHeight = maxOf(VaultSize.navigation, (48 + 18 * fontScale).dp)
    val reduced = LocalReducedMotion.current
    val shellDuration = if (reduced) 0 else VaultMotionTokens.destination

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val narrow = maxWidth < 350.dp
        val gutter = if (narrow) 14.dp else VaultSpacing.screen
        val contentPadding =
            PaddingValues(
                start = maxOf(startInset, gutter),
                end = maxOf(endInset, gutter),
                top = topInset + 16.dp,
                bottom =
                    bottomInset +
                        if (showNavigation && !imeVisible) {
                            estimatedNavHeight + VaultSize.navigationBottomMargin + 22.dp
                        } else 20.dp,
            )

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = VaultSize.maxContent).fillMaxSize()) {
                content(contentPadding)
            }
        }

        if (showNavigation) {
            Row(
                Modifier.testTag("floating-navigation-overlay")
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(navOverlayInsets)
                    .widthIn(max = VaultSize.maxNavigation)
                    .fillMaxWidth()
                    .padding(
                        horizontal =
                            if (narrow) VaultSize.navigationHorizontalMarginNarrow
                            else VaultSize.navigationHorizontalMargin
                    )
                    .padding(bottom = VaultSize.navigationBottomMargin),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                FloatingNavigationIsland(selected, onNavigate, Modifier.weight(1f))
                AnimatedVisibility(
                    visible = showAdd,
                    enter =
                        fadeIn(tween(shellDuration)) +
                            expandHorizontally(
                                tween(shellDuration, easing = VaultMotionTokens.easing),
                                expandFrom = Alignment.End,
                                clip = false,
                            ),
                    exit =
                        fadeOut(tween(if (reduced) 0 else VaultMotionTokens.destinationExit)) +
                            shrinkHorizontally(
                                tween(shellDuration, easing = VaultMotionTokens.easing),
                                shrinkTowards = Alignment.End,
                                clip = false,
                            ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(
                            Modifier.width(
                                if (narrow) VaultSize.navigationGapNarrow
                                else VaultSize.navigationGap
                            )
                        )
                        FloatingAddButton(
                            quickActionsOpen,
                            onAdd,
                            Modifier.size(if (narrow) VaultSize.addNarrow else VaultSize.add),
                        )
                    }
                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
                .padding(
                    horizontal = VaultSpacing.screen,
                    vertical =
                        if (showNavigation && !imeVisible) {
                            estimatedNavHeight + VaultSize.navigationBottomMargin + 12.dp
                        } else 16.dp,
                )
        ) {
            snackbarHost()
        }
    }
}

@Composable
fun VaultScaffold(
    selected: String,
    showNavigation: Boolean,
    showAdd: Boolean,
    quickActionsOpen: Boolean,
    onNavigate: (String) -> Unit,
    onAdd: () -> Unit,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) =
    FloatingNavigationHost(
        selected = selected,
        showNavigation = showNavigation,
        showAdd = showAdd,
        quickActionsOpen = quickActionsOpen,
        onNavigate = onNavigate,
        onAdd = onAdd,
        snackbarHost = snackbarHost,
        content = content,
    )
