package com.vault.core.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.tokens.VaultMotionTokens
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultSize
import com.vault.core.designsystem.tokens.VaultSkeletonTokens
import com.vault.core.designsystem.tokens.VaultSpacing
import com.vault.core.designsystem.tokens.VaultStackTokens
import kotlinx.coroutines.delay

@Composable
fun rememberSkeletonPulseAlpha(): Float {
    if (LocalReducedMotion.current) return 0.72f
    val transition = rememberInfiniteTransition(label = "skeleton pulse")
    val alpha by
        transition.animateFloat(
            initialValue = VaultSkeletonTokens.minPulseAlpha,
            targetValue = VaultSkeletonTokens.maxPulseAlpha,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(VaultSkeletonTokens.pulseDurationMs),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "skeleton alpha",
        )
    return alpha
}

@Composable
fun VaultSkeletonBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = VaultRadius.small,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    pulseAlpha: Float = rememberSkeletonPulseAlpha(),
) {
    Box(modifier.clip(RoundedCornerShape(cornerRadius)).alpha(pulseAlpha).background(color))
}

/**
 * Transitions smoothly between a loading skeleton and ready content using subtle scale + fade,
 * skipping skeleton flicker for near-instant completions and never delaying ready content.
 */
@Composable
fun ContentRevealTransition(
    loading: Boolean,
    modifier: Modifier = Modifier,
    antiFlickerMs: Long = VaultSkeletonTokens.antiFlickerDelayMs,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    var showSkeleton by remember(loading) { mutableStateOf(loading && antiFlickerMs <= 0L) }
    LaunchedEffect(loading, antiFlickerMs) {
        if (!loading) {
            showSkeleton = false
        } else if (antiFlickerMs > 0L) {
            delay(antiFlickerMs)
            showSkeleton = true
        }
    }
    val reduced = LocalReducedMotion.current
    val revealMs = if (reduced) 0 else VaultMotionTokens.skeletonReveal
    val phase =
        when {
            !loading -> "ready"
            showSkeleton -> "skeleton"
            else -> "waiting"
        }
    AnimatedContent(
        targetState = phase,
        modifier = modifier,
        transitionSpec = {
            if (targetState == "ready") {
                (fadeIn(tween(revealMs, easing = VaultMotionTokens.easing)) +
                    scaleIn(
                        tween(revealMs, easing = VaultMotionTokens.easing),
                        initialScale = if (reduced) 1f else VaultMotionTokens.skeletonRevealScale,
                    )) togetherWith fadeOut(tween(revealMs / 2))
            } else {
                fadeIn(tween(if (reduced) 0 else 120)) togetherWith
                    fadeOut(tween(if (reduced) 0 else 100))
            }
        },
        label = "content reveal",
    ) { state ->
        when (state) {
            "ready" -> content()
            "skeleton" -> skeleton()
            else -> Box(Modifier.fillMaxSize())
        }
    }
}

@Composable
fun WalletSkeleton(
    contentPadding: PaddingValues = PaddingValues(VaultSpacing.screen),
    modifier: Modifier = Modifier,
) {
    val pulse = rememberSkeletonPulseAlpha()
    Column(
        modifier =
            modifier.fillMaxSize().padding(contentPadding).testTag("wallet-skeleton").semantics {
                contentDescription = "Loading wallet"
            },
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        VaultHeader(
            trailing = {
                VaultSkeletonBox(
                    Modifier.size(VaultSize.search),
                    VaultRadius.pill,
                    pulseAlpha = pulse,
                )
            }
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VaultSkeletonBox(
                    Modifier.width(112.dp).height(20.dp),
                    VaultRadius.small,
                    pulseAlpha = pulse,
                )
                VaultSkeletonBox(
                    Modifier.width(140.dp).height(14.dp),
                    VaultRadius.small,
                    pulseAlpha = pulse,
                )
            }
            VaultSkeletonBox(
                Modifier.width(72.dp).height(18.dp),
                VaultRadius.small,
                pulseAlpha = pulse,
            )
        }
        Box(Modifier.fillMaxWidth()) {
            Column {
                listOf(
                        VaultStackTokens.insetStep * 3,
                        VaultStackTokens.insetStep * 2,
                        VaultStackTokens.insetStep,
                        0.dp,
                    )
                    .forEachIndexed { idx, inset ->
                        val height =
                            if (idx == 3) VaultStackTokens.collapsedMinHeight
                            else VaultStackTokens.exposedMinHeight
                        val tone =
                            if (idx % 2 == 0) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.surfaceContainer
                        VaultSkeletonBox(
                            modifier =
                                Modifier.fillMaxWidth().padding(horizontal = inset).height(height),
                            cornerRadius = VaultRadius.card,
                            color = tone,
                            pulseAlpha = pulse,
                        )
                        if (idx < 3) Spacer(Modifier.height(4.dp))
                    }
            }
        }
        VaultSkeletonBox(
            Modifier.width(132.dp).height(20.dp),
            VaultRadius.small,
            pulseAlpha = pulse,
        )
        repeat(2) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(VaultRadius.search))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                VaultSkeletonBox(Modifier.size(40.dp), VaultRadius.small, pulseAlpha = pulse)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VaultSkeletonBox(
                        Modifier.fillMaxWidth(0.55f).height(15.dp),
                        VaultRadius.small,
                        pulseAlpha = pulse,
                    )
                    VaultSkeletonBox(
                        Modifier.fillMaxWidth(0.35f).height(12.dp),
                        VaultRadius.small,
                        pulseAlpha = pulse,
                    )
                }
            }
        }
    }
}

@Composable
fun LibrarySkeleton(
    contentPadding: PaddingValues = PaddingValues(VaultSpacing.screen),
    modifier: Modifier = Modifier,
) {
    val pulse = rememberSkeletonPulseAlpha()
    Column(
        modifier =
            modifier.fillMaxSize().padding(contentPadding).testTag("library-skeleton").semantics {
                contentDescription = "Loading library"
            },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        VaultHeader(
            trailing = {
                VaultSkeletonBox(
                    Modifier.size(VaultSize.search),
                    VaultRadius.pill,
                    pulseAlpha = pulse,
                )
            }
        )
        Row(
            Modifier.fillMaxWidth().heightIn(min = VaultSize.touch),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VaultSkeletonBox(
                Modifier.width(150.dp).height(16.dp),
                VaultRadius.small,
                pulseAlpha = pulse,
            )
            VaultSkeletonBox(
                Modifier.width(96.dp).height(28.dp),
                VaultRadius.pill,
                pulseAlpha = pulse,
            )
        }
        VaultSkeletonBox(
            Modifier.width(108.dp).height(20.dp),
            VaultRadius.small,
            pulseAlpha = pulse,
        )
        repeat(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(VaultRadius.medium))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VaultSkeletonBox(
                            Modifier.size(40.dp),
                            VaultRadius.small,
                            pulseAlpha = pulse,
                        )
                        VaultSkeletonBox(
                            Modifier.fillMaxWidth(0.7f).height(15.dp),
                            VaultRadius.small,
                            pulseAlpha = pulse,
                        )
                        VaultSkeletonBox(
                            Modifier.fillMaxWidth(0.5f).height(12.dp),
                            VaultRadius.small,
                            pulseAlpha = pulse,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSkeleton(
    contentPadding: PaddingValues = PaddingValues(VaultSpacing.screen),
    modifier: Modifier = Modifier,
) {
    val pulse = rememberSkeletonPulseAlpha()
    Column(
        modifier =
            modifier.fillMaxSize().padding(contentPadding).testTag("settings-skeleton").semantics {
                contentDescription = "Loading settings"
            },
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        VaultHeader()
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VaultSkeletonBox(
                    Modifier.width(108.dp).height(18.dp),
                    VaultRadius.small,
                    pulseAlpha = pulse,
                )
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(VaultRadius.medium))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    repeat(3) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            VaultSkeletonBox(
                                Modifier.size(22.dp),
                                VaultRadius.pill,
                                pulseAlpha = pulse,
                            )
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                VaultSkeletonBox(
                                    Modifier.fillMaxWidth(0.5f).height(14.dp),
                                    VaultRadius.small,
                                    pulseAlpha = pulse,
                                )
                                VaultSkeletonBox(
                                    Modifier.fillMaxWidth(0.35f).height(12.dp),
                                    VaultRadius.small,
                                    pulseAlpha = pulse,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Neutral page-shaped placeholder used during verified PDF preparation; never exposes plaintext.
 */
@Composable
fun DocumentPageSkeleton(statusLabel: String, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val pulse = rememberSkeletonPulseAlpha()
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("document-page-skeleton"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .fillMaxWidth(0.84f)
                .aspectRatio(0.707f)
                .clip(RoundedCornerShape(VaultRadius.card))
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VaultSkeletonBox(
                Modifier.width(72.dp).height(12.dp),
                VaultRadius.pill,
                pulseAlpha = pulse,
            )
            VaultSkeletonBox(
                Modifier.fillMaxWidth(0.82f).height(20.dp),
                VaultRadius.small,
                pulseAlpha = pulse,
            )
            Spacer(Modifier.height(6.dp))
            repeat(5) { idx ->
                VaultSkeletonBox(
                    Modifier.fillMaxWidth(if (idx == 4) 0.58f else 1f).height(10.dp),
                    VaultRadius.small,
                    pulseAlpha = pulse,
                )
            }
            Spacer(Modifier.weight(1f))
            VaultSkeletonBox(
                Modifier.fillMaxWidth().height(92.dp),
                VaultRadius.medium,
                MaterialTheme.colorScheme.surfaceContainer,
                pulseAlpha = pulse,
            )
        }
        Spacer(Modifier.height(20.dp))
        androidx.compose.material3.Text(
            statusLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.TextButton(onCancel) {
            androidx.compose.material3.Text("Cancel")
        }
    }
}
