package com.vault.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vault.core.designsystem.tokens.VaultSize
import com.vault.core.model.VaultIcon

/** Small original outline icon family. No network fonts or icon dependency. */
enum class Symbol {
    Wallet,
    Library,
    Settings,
    Plus,
    Search,
    Back,
    Close,
    More,
    Grid,
    List,
    Sort,
    Pin,
    Check,
    Chevron,
    Info,
    Device,
    Expand,
    ZoomIn,
    ZoomOut,
    Up,
    Down,
    Shield,
    Identity,
    Education,
    Vehicle,
    Travel,
    Finance,
    Medical,
    Work,
    Property,
    Folder,
    Document,
    Letter,
}

fun VaultIcon.symbol() = Symbol.valueOf(name)

private val SymbolStroke = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val SymbolPaths: Map<Symbol, List<Path>> = run {
    fun poly(vararg points: Float): Path =
        Path().apply {
            moveTo(points[0], points[1])
            var i = 2
            while (i < points.size) {
                lineTo(points[i], points[i + 1])
                i += 2
            }
        }
    mapOf(
        Symbol.Back to listOf(poly(13f, 5f, 6f, 12f, 13f, 19f)),
        Symbol.Chevron to listOf(poly(9f, 5f, 16f, 12f, 9f, 19f)),
        Symbol.Up to listOf(poly(5f, 15f, 12f, 8f, 19f, 15f)),
        Symbol.Down to listOf(poly(5f, 9f, 12f, 16f, 19f, 9f)),
        Symbol.Check to listOf(poly(5f, 12f, 10f, 17f, 20f, 6f)),
        Symbol.Wallet to listOf(poly(4f, 6f, 16f, 3f, 18f, 6f)),
        Symbol.Shield to
            listOf(
                poly(12f, 2f, 20f, 6f, 19f, 15f, 16f, 19f, 12f, 22f, 8f, 19f, 5f, 15f, 4f, 6f, 12f, 2f),
                poly(8f, 11f, 11f, 14f, 16f, 9f),
            ),
        Symbol.Pin to listOf(poly(8f, 3f, 16f, 3f, 15f, 10f, 19f, 14f, 5f, 14f, 9f, 10f, 8f, 3f)),
        Symbol.Expand to
            listOf(
                poly(3f, 9f, 3f, 3f, 9f, 3f),
                poly(15f, 3f, 21f, 3f, 21f, 9f),
                poly(21f, 15f, 21f, 21f, 15f, 21f),
                poly(9f, 21f, 3f, 21f, 3f, 15f),
            ),
        Symbol.Identity to listOf(poly(4f, 17f, 5f, 14f, 11f, 14f, 12f, 17f)),
        Symbol.Education to
            listOf(
                poly(2f, 8f, 12f, 3f, 22f, 8f, 12f, 13f, 2f, 8f),
                poly(6f, 11f, 6f, 17f, 12f, 20f, 18f, 17f, 18f, 11f),
            ),
        Symbol.Vehicle to listOf(poly(3f, 10f, 6f, 4f, 18f, 4f, 21f, 10f)),
        Symbol.Travel to
            listOf(
                poly(
                    2f, 10f, 10f, 10f, 10f, 3f, 13f, 2f, 15f, 10f, 21f, 12f, 21f, 14f, 15f, 14f,
                    13f, 22f, 10f, 21f, 10f, 14f, 2f, 14f, 2f, 10f,
                )
            ),
        Symbol.Finance to listOf(poly(3f, 8f, 12f, 3f, 21f, 8f, 3f, 8f)),
        Symbol.Property to
            listOf(
                poly(2f, 11f, 12f, 2f, 22f, 11f),
                poly(5f, 9f, 5f, 22f, 19f, 22f, 19f, 9f),
            ),
        Symbol.Folder to listOf(poly(3f, 7f, 3f, 4f, 10f, 4f, 13f, 7f, 21f, 7f, 21f, 21f, 3f, 21f, 3f, 7f)),
        Symbol.Document to
            listOf(
                poly(5f, 2f, 14f, 2f, 20f, 8f, 20f, 22f, 5f, 22f, 5f, 2f),
                poly(14f, 2f, 14f, 8f, 20f, 8f),
            ),
        Symbol.Letter to listOf(poly(3f, 6f, 12f, 13f, 21f, 6f)),
    )
}

@Composable
fun VaultSymbol(
    symbol: Symbol,
    modifier: Modifier = Modifier,
    description: String? = null,
    tint: Color = LocalContentColor.current,
) {
    Canvas(
        modifier
            .size(VaultSize.icon)
            .then(
                if (description != null) Modifier.semantics { contentDescription = description }
                else Modifier
            )
    ) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(tint, Offset(x1, y1), Offset(x2, y2), 1.65f, StrokeCap.Round)
            fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 3f) =
                drawRoundRect(tint, Offset(x, y), Size(w, h), CornerRadius(r), style = SymbolStroke)
            SymbolPaths[symbol]?.forEach { drawPath(it, tint, style = SymbolStroke) }
            when (symbol) {
                Symbol.Plus -> {
                    line(5f, 12f, 19f, 12f)
                    line(12f, 5f, 12f, 19f)
                }
                Symbol.Close -> {
                    line(6f, 6f, 18f, 18f)
                    line(18f, 6f, 6f, 18f)
                }
                Symbol.Back -> line(6f, 12f, 20f, 12f)
                Symbol.Search -> {
                    drawCircle(tint, 7f, Offset(10.5f, 10.5f), style = SymbolStroke)
                    line(16f, 16f, 21f, 21f)
                }
                Symbol.More -> {
                    drawCircle(tint, 1.5f, Offset(5f, 12f))
                    drawCircle(tint, 1.5f, Offset(12f, 12f))
                    drawCircle(tint, 1.5f, Offset(19f, 12f))
                }
                Symbol.Grid,
                Symbol.Library -> {
                    box(3f, 3f, 7f, 7f, 1.8f)
                    box(14f, 3f, 7f, 7f, 1.8f)
                    box(3f, 14f, 7f, 7f, 1.8f)
                    box(14f, 14f, 7f, 7f, 1.8f)
                }
                Symbol.List -> {
                    box(3f, 4f, 3f, 3f, 0.5f)
                    line(10f, 5.5f, 21f, 5.5f)
                    box(3f, 11f, 3f, 3f, 0.5f)
                    line(10f, 12.5f, 21f, 12.5f)
                    box(3f, 18f, 3f, 3f, 0.5f)
                    line(10f, 19.5f, 21f, 19.5f)
                }
                Symbol.Sort -> {
                    line(4f, 6f, 20f, 6f)
                    line(7f, 12f, 17f, 12f)
                    line(10f, 18f, 14f, 18f)
                }
                Symbol.Wallet -> {
                    box(3f, 6f, 18f, 15f)
                    box(15f, 11f, 6f, 5f, 1f)
                }
                Symbol.Settings -> {
                    // Clean horizontal sliders matching the reference navigation bar
                    line(4f, 6f, 9f, 6f)
                    line(13f, 6f, 20f, 6f)
                    line(11f, 4f, 11f, 8f)
                    line(4f, 12f, 14f, 12f)
                    line(18f, 12f, 20f, 12f)
                    line(16f, 10f, 16f, 14f)
                    line(4f, 18f, 6f, 18f)
                    line(10f, 18f, 20f, 18f)
                    line(8f, 16f, 8f, 20f)
                }
                Symbol.Info -> {
                    drawCircle(tint, 9f, Offset(12f, 12f), style = SymbolStroke)
                    line(12f, 11f, 12f, 17f)
                    drawCircle(tint, 1f, Offset(12f, 7f))
                }
                Symbol.Device -> {
                    // Honest local-device indicator icon without implying lock/authentication
                    box(6f, 2.5f, 12f, 19f, 2.5f)
                    line(10f, 18f, 14f, 18f)
                    line(10.5f, 5.5f, 13.5f, 5.5f)
                }
                Symbol.Pin -> line(12f, 14f, 12f, 22f)
                Symbol.ZoomIn,
                Symbol.ZoomOut -> {
                    drawCircle(tint, 8f, Offset(10f, 10f), style = SymbolStroke)
                    line(16f, 16f, 22f, 22f)
                    line(6f, 10f, 14f, 10f)
                    if (symbol == Symbol.ZoomIn) line(10f, 6f, 10f, 14f)
                }
                Symbol.Identity -> {
                    box(2f, 4f, 20f, 16f)
                    drawCircle(tint, 2f, Offset(8f, 10f), style = SymbolStroke)
                    line(15f, 9f, 19f, 9f)
                    line(15f, 13f, 19f, 13f)
                }
                Symbol.Education -> line(22f, 8f, 22f, 16f)
                Symbol.Vehicle -> {
                    box(2f, 10f, 20f, 9f, 2f)
                    line(5f, 19f, 5f, 22f)
                    line(19f, 19f, 19f, 22f)
                    line(5f, 14f, 7f, 14f)
                    line(17f, 14f, 19f, 14f)
                }
                Symbol.Finance -> {
                    line(2f, 21f, 22f, 21f)
                    line(3f, 18f, 21f, 18f)
                    line(6f, 11f, 6f, 18f)
                    line(12f, 11f, 12f, 18f)
                    line(18f, 11f, 18f, 18f)
                }
                Symbol.Medical -> {
                    box(3f, 3f, 18f, 18f)
                    line(7f, 12f, 17f, 12f)
                    line(12f, 7f, 12f, 17f)
                }
                Symbol.Work -> {
                    box(3f, 7f, 18f, 14f)
                    box(8f, 3f, 8f, 4f, 1f)
                    line(3f, 13f, 21f, 13f)
                    line(11f, 12f, 13f, 12f)
                }
                Symbol.Property -> box(10f, 15f, 4f, 7f, 0f)
                Symbol.Folder -> line(3f, 10f, 21f, 10f)
                Symbol.Document -> {
                    line(8f, 13f, 16f, 13f)
                    line(8f, 17f, 14f, 17f)
                }
                Symbol.Letter -> box(2f, 5f, 20f, 15f)
                else -> {}
            }
        }
    }
}
