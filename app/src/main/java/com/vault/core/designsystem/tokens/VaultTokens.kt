package com.vault.core.designsystem.tokens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.dp

object VaultSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val screen = 21.dp
    val section = 20.dp
}

object VaultRadius {
    val small = 12.dp
    val search = 16.dp
    val medium = 18.dp
    val card = 24.dp
    val sheet = 26.dp
    val pill = 100.dp
}

object VaultSize {
    val touch = 48.dp
    val icon = 22.dp
    val add = 67.dp
    val addNarrow = 56.dp
    val navigation = 69.dp
    val navigationInnerPadding = 5.dp
    val navigationHorizontalMargin = 21.dp
    val navigationHorizontalMarginNarrow = 12.dp
    val navigationBottomMargin = 14.dp
    val navigationGap = 14.dp
    val navigationGapNarrow = 8.dp
    val header = 68.dp
    val search = 52.dp
    val recentRow = 60.dp
    val maxContent = 720.dp
    val maxNavigation = 520.dp
    val navigationClearance = 104.dp
    val elevation = 3.dp
    val surfaceElevation = 2.dp
    val elevatedElevation = 6.dp
    val border = 0.75.dp
}

object VaultStackTokens {
    const val maxDepthLevels = 4
    val insetStep = 5.5.dp
    val insetStepNarrow = 3.5.dp
    val cardOuterMargin = 14.dp
    val collapsedMinHeight = 124.dp
    val collapsedOverlap = 34.dp
    val exposedMinHeight = 90.dp
    val separatedSpacing = 6.dp
}

object VaultShadowTokens {
    const val lightAmbientAlpha = 0.08f
    const val lightContactAlpha = 0.12f
    const val lightElevatedAlpha = 0.18f
    const val darkAmbientAlpha = 0.34f
    const val darkContactAlpha = 0.34f
    const val darkElevatedAlpha = 0.56f

    val contactBlur = 13.dp
    val contactOffsetY = (-3).dp
    val ambientBlur = 14.dp
    val ambientOffsetY = 5.dp
    val expandedBlur = 16.dp
    val expandedOffsetY = 5.dp
    val draggedBlur = 26.dp
    val draggedOffsetY = 12.dp
    val searchBlur = 10.dp
    val searchFocusedBlur = 16.dp
    val navBlur = 18.dp
}

object VaultSkeletonTokens {
    const val antiFlickerDelayMs = 110L
    const val minPulseAlpha = 0.48f
    const val maxPulseAlpha = 0.86f
    const val pulseDurationMs = 950
}

object VaultMotionTokens {
    const val press = 90
    const val itemFeedback = 150
    const val skeletonReveal = 180
    const val searchFocus = 260
    const val destination = 200
    const val destinationExit = 110
    const val indicator = 280
    const val sheet = 280
    const val cardCollapse = 300
    const val cardExpand = 360

    const val pressScale = 0.985f
    const val buttonPressScale = 0.93f
    const val destinationRevealScale = 0.98f
    const val skeletonRevealScale = 0.98f

    val easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val calmEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> indicatorSpring(): SpringSpec<T> = spring(dampingRatio = 0.88f, stiffness = 430f)

    fun <T> cardSpring(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    fun <T> quickSpring(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)

    fun <T> tweenSpec(durationMs: Int, reduced: Boolean): TweenSpec<T> =
        tween(if (reduced) 0 else durationMs, easing = easing)
}

/** Preserved compatibility facade mapped onto VaultMotionTokens. */
object VaultMotion {
    const val press = VaultMotionTokens.press
    const val short = VaultMotionTokens.destination
    const val transition = VaultMotionTokens.cardExpand
    val easing = VaultMotionTokens.easing
}
