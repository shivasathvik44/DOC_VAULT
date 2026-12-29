package com.vault.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vault.core.model.*

private val DarkColors =
    darkColorScheme(
        background = Color(0xFF111513),
        surface = Color(0xFF1B211D),
        surfaceContainer = Color(0xFF252D27),
        surfaceContainerLow = Color(0xFF161B18),
        surfaceContainerHigh = Color(0xFF2B342D),
        surfaceContainerLowest = Color(0xFF1E2521),
        primary = Color(0xFFB8D9C5),
        onPrimary = Color(0xFF152D20),
        onBackground = Color(0xFFF1F3EE),
        onSurface = Color(0xFFF1F3EE),
        onSurfaceVariant = Color(0xFFA5ADA6),
        outline = Color(0xFF49534C),
        outlineVariant = Color(0xFF39423C),
        secondaryContainer = Color(0xFF35483D),
        onSecondaryContainer = Color(0xFFE1F0E6),
        error = Color(0xFFFFB4AB),
        scrim = Color.Black,
    )

private val LightColors =
    lightColorScheme(
        background = Color(0xFFF5F5F0),
        surface = Color(0xFFFCFCF8),
        surfaceContainer = Color(0xFFEAECE5),
        surfaceContainerLow = Color(0xFFF7F6F1),
        surfaceContainerHigh = Color(0xFFE5E6DF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primary = Color(0xFF355F4E),
        onPrimary = Color(0xFFFFFFFF),
        onBackground = Color(0xFF202923),
        onSurface = Color(0xFF202923),
        onSurfaceVariant = Color(0xFF636B63),
        outline = Color(0xFFC7CCC3),
        outlineVariant = Color(0xFFE0E3DB),
        secondaryContainer = Color(0xFFD3E3D8),
        onSecondaryContainer = Color(0xFF202923),
        error = Color(0xFFAD302D),
        scrim = Color.Black,
    )

/**
 * Semantic typography roles: display=wordmark, headline=screen, title=section/document,
 * body=description, label=metadata/navigation. System sans supports platform font scaling.
 */
val VaultTypography =
    Typography(
        displaySmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                lineHeight = 44.sp,
                letterSpacing = (-1.1).sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.6).sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.3).sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.2).sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 23.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.1.sp,
            ),
    )

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalVaultDark = staticCompositionLocalOf { true }

@Composable
fun VaultTheme(preferences: AppPreferences = AppPreferences(), content: @Composable () -> Unit) {
    val dark =
        when (preferences.theme) {
            ThemePreference.System -> isSystemInDarkTheme()
            ThemePreference.Light -> false
            ThemePreference.Dark -> true
        }
    CompositionLocalProvider(
        LocalReducedMotion provides (preferences.animation == AnimationPreference.Reduced),
        LocalVaultDark provides dark,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = VaultTypography,
            shapes =
                Shapes(
                    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                ),
            content = {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                    content = content,
                )
            },
        )
    }
}

@Immutable data class CardSurfacePalette(val top: Color, val bottom: Color, val highlight: Color)

fun CardColor.swatch(): Color =
    when (this) {
        CardColor.Sage -> Color(0xFFBFD5CA)
        CardColor.Sand -> Color(0xFFE0D6B8)
        CardColor.Blue -> Color(0xFFB9CCD6)
        CardColor.Rose -> Color(0xFFDCC5CD)
        CardColor.Lavender -> Color(0xFFCDC6DE)
        CardColor.Slate -> Color(0xFFC4CDD0)
        CardColor.Terracotta -> Color(0xFFDFC0B0)
    }

fun CardColor.palette(dark: Boolean): CardSurfacePalette {
    val base = swatch()
    return if (dark) {
        val muted = lerp(base, Color(0xFF1B211D), 0.14f)
        CardSurfacePalette(
            top = lerp(muted, Color.White, 0.04f),
            bottom = lerp(muted, Color.Black, 0.07f),
            highlight = Color.White.copy(alpha = 0.24f),
        )
    } else {
        CardSurfacePalette(
            top = lerp(base, Color.White, 0.04f),
            bottom = lerp(base, Color(0xFF202923), 0.06f),
            highlight = Color.White.copy(alpha = 0.56f),
        )
    }
}

val CardInk = Color(0xFF202923)
val CardMutedInk = Color(0xCC202923)
