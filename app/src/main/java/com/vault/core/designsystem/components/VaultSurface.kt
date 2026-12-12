package com.vault.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.theme.LocalVaultDark
import com.vault.core.designsystem.tokens.VaultMotionTokens
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultShadowTokens
import com.vault.core.designsystem.tokens.VaultSize
import androidx.compose.animation.core.animateFloatAsState

/**
 * Draws hardware-accelerated soft feathered ambient and upward contact shadows behind a rounded
 * rectangular card without clipping parent or sibling bounds.
 */
fun Modifier.vaultLayeredShadow(
    cornerRadius: Dp,
    ambientSpread: Dp = VaultShadowTokens.ambientBlur,
    ambientOffsetY: Dp = VaultShadowTokens.ambientOffsetY,
    ambientAlpha: Float = 0.08f,
    contactSpread: Dp = 0.dp,
    contactOffsetY: Dp = 0.dp,
    contactAlpha: Float = 0f,
): Modifier = drawBehind {
    val baseRadiusPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)

    fun drawSoftBands(
        spread: Dp,
        offsetY: Dp,
        totalAlpha: Float,
        steps: Int,
        contactTopOnly: Boolean,
    ) {
        val spreadPx = spread.toPx()
        if (spreadPx <= 0.5f || totalAlpha <= 0.001f) return
        val dy = offsetY.toPx()
        val rectHeightBase =
            if (contactTopOnly) (baseRadiusPx * 2f + spreadPx).coerceAtMost(size.height)
            else size.height
        for (step in steps downTo 1) {
            val fraction = step / steps.toFloat()
            val expand = spreadPx * fraction * 0.6f
            val falloff = (1f - fraction)
            val weight = (0.22f + 1.45f * falloff * falloff)
            val layerAlpha = (totalAlpha / steps) * weight
            val verticalFactor = if (contactTopOnly) 0.42f else 0.8f
            val topExpand = if (contactTopOnly) expand * 0.42f else expand * 0.32f
            drawRoundRect(
                color = Color.Black.copy(alpha = layerAlpha.coerceIn(0f, 0.14f)),
                topLeft = Offset(-expand * 0.46f, dy * fraction - topExpand),
                size = Size(size.width + expand * 0.92f, rectHeightBase + expand * verticalFactor),
                cornerRadius = CornerRadius(baseRadiusPx + expand * 0.42f),
            )
        }
    }

    if (contactAlpha > 0f && contactSpread > 0.dp) {
        drawSoftBands(contactSpread, contactOffsetY, contactAlpha, steps = 5, contactTopOnly = true)
    }
    if (ambientAlpha > 0f && ambientSpread > 0.dp) {
        drawSoftBands(ambientSpread, ambientOffsetY, ambientAlpha, steps = 6, contactTopOnly = false)
    }
}

/**
 * Subtle matte-paper top-edge inner highlight without glossy plastic sheen.
 */
fun Modifier.vaultTopEdgeHighlight(
    cornerRadius: Dp,
    highlightColor: Color,
    strokeWidth: Dp = 1.dp,
): Modifier = drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    val rPx = (cornerRadius.toPx() - strokePx * 0.5f).coerceAtLeast(0f)
    val fadeBottom = size.height * 0.34f
    drawRoundRect(
        brush =
            Brush.verticalGradient(
                0f to highlightColor,
                0.55f to highlightColor.copy(alpha = highlightColor.alpha * 0.35f),
                1f to Color.Transparent,
                startY = 0f,
                endY = fadeBottom,
            ),
        topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(rPx),
        style = Stroke(width = strokePx),
    )
}

/**
 * Soft elevated paper surface with restrained outline and gentle press response when clickable.
 */
@Composable
fun VaultSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = VaultRadius.medium,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    shadowBlur: Dp = 10.dp,
    shadowOffsetY: Dp = 3.dp,
    showBorder: Boolean = true,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalVaultDark.current
    val reduced = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            targetValue = if (onClick != null && pressed) VaultMotionTokens.pressScale else 1f,
            animationSpec = VaultMotionTokens.tweenSpec(VaultMotionTokens.press, reduced),
            label = "surface press",
        )
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val ambientAlpha =
        if (dark) VaultShadowTokens.darkAmbientAlpha * 0.72f
        else VaultShadowTokens.lightAmbientAlpha * 0.85f

    Box(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .vaultLayeredShadow(
                    cornerRadius = cornerRadius,
                    ambientSpread = shadowBlur,
                    ambientOffsetY = shadowOffsetY,
                    ambientAlpha = ambientAlpha,
                )
                .clip(shape)
                .background(color, shape)
                .then(
                    if (showBorder) Modifier.border(BorderStroke(VaultSize.border, borderColor), shape)
                    else Modifier
                )
                .then(
                    when {
                        onClick != null && onLongClick != null ->
                            Modifier.combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onClick,
                                onLongClick = onLongClick,
                                onLongClickLabel = onLongClickLabel,
                            )
                        onClick != null ->
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onClick,
                            )
                        else -> Modifier
                    }
                )
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}
