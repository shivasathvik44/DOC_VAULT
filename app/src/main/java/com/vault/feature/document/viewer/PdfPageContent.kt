package com.vault.feature.document.viewer

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.theme.LocalReducedMotion
import kotlinx.coroutines.*

@Composable
fun PdfPageContent(
    index: Int,
    model: PdfViewerViewModel,
    active: Boolean,
    zoom: Float,
    center: Offset,
    fitHeight: Dp?,
    onTransform: (Float, Offset, Offset) -> Unit,
    onDouble: () -> Unit,
) {
    var aspect by remember(index) { mutableFloatStateOf(.707f) }
    var image by remember(index) { mutableStateOf<Bitmap?>(null) }
    var error by remember(index) { mutableStateOf<String?>(null) }
    var width by remember { mutableIntStateOf(768) }
    var canvasWidth by remember { mutableIntStateOf(1) }
    var canvasHeight by remember { mutableIntStateOf(1) }
    var retry by remember { mutableIntStateOf(0) }
    val currentTransform by rememberUpdatedState(onTransform)
    val currentZoom by rememberUpdatedState(zoom)
    val currentDouble by rememberUpdatedState(onDouble)
    val pageAlpha by
        animateFloatAsState(
            if (image != null) 1f else 0f,
            tween(if (LocalReducedMotion.current) 0 else 180),
            label = "authenticated page reveal",
        )
    val crop =
        remember(zoom, center) {
            val half = .5f / zoom
            val x = center.x.coerceIn(half, 1 - half)
            val y = center.y.coerceIn(half, 1 - half)
            floatArrayOf(x - half, y - half, x + half, y + half)
        }
    LaunchedEffect(active, index, width, crop.toList(), retry) {
        if (!active) {
            image = null
            return@LaunchedEffect
        }
        try {
            if (zoom > 1) delay(60)
            val (size, bitmap) = model.pageImage(index, width, crop)
            aspect = size.aspect
            image = bitmap
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) {
            image = null
            error = pdfProblem("memory")
        } catch (_: Exception) {
            image = null
            error = "This page could not be rendered. Retry or reopen the document."
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pageWidth = if (fitHeight != null) minOf(maxWidth, fitHeight * aspect) else maxWidth
        Box(
            Modifier.align(Alignment.Center)
                .width(pageWidth)
                .aspectRatio(aspect)
                .background(Color.White)
                .onSizeChanged {
                    width = it.width.coerceAtLeast(128)
                    canvasWidth = it.width.coerceAtLeast(1)
                    canvasHeight = it.height.coerceAtLeast(1)
                }
                .semantics {
                    contentDescription = "PDF page ${index+1}"
                    stateDescription =
                        if (image != null) "Rendered"
                        else if (error != null) "Unavailable" else "Loading"
                }
                .pointerInput(index) { detectTapGestures(onDoubleTap = { currentDouble() }) }
                .pointerInput(index) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val multi = event.changes.count { it.pressed } > 1
                            if (multi || currentZoom > 1f) {
                                val pan = event.calculatePan()
                                val focal = event.calculateCentroid(useCurrent = true)
                                currentTransform(
                                    event.calculateZoom(),
                                    Offset(pan.x / canvasWidth, pan.y / canvasHeight),
                                    Offset(
                                        (focal.x / canvasWidth).coerceIn(0f, 1f),
                                        (focal.y / canvasHeight).coerceIn(0f, 1f),
                                    ),
                                )
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = image
            if (bitmap != null && active)
                Image(
                    bitmap.asImageBitmap(),
                    "Rendered PDF page ${index+1}",
                    Modifier.fillMaxSize().alpha(pageAlpha),
                )
            else if (error != null && active)
                Column(
                    Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        error!!,
                        color = Color(0xFF23372E),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton({ retry++ }) { Text("Retry page") }
                }
            else if (active) CircularProgressIndicator(Modifier.size(24.dp))
        }
    }
}
