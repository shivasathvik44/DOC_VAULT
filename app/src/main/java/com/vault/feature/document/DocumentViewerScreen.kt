package com.vault.feature.document

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.vault.core.designsystem.animation.vaultDocumentBounds
import com.vault.core.designsystem.components.*
import com.vault.core.model.Document

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

@Composable
fun DocumentViewerScreen(
    document: Document?,
    onBack: () -> Unit,
    onActions: () -> Unit,
    onInfo: () -> Unit,
) {
    if (document == null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            EmptyState(
                "Document no longer available",
                "Return to your wallet to find another sample.",
                "Go back",
                onBack,
                Symbol.Document,
            )
        }
        return
    }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    val state = rememberLazyListState()
    val page by remember {
        derivedStateOf { (state.firstVisibleItemIndex + 1).coerceAtMost(document.pageCount ?: 1) }
    }
    val view = LocalView.current
    DisposableEffect(fullscreen, view) {
        val window = view.context.activity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    BackHandler(fullscreen) { fullscreen = false }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            if (!fullscreen) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VaultIconButton(Symbol.Back, "Close document preview", onBack)
                        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(document.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Page $page of ${document.pageCount} · Fictional preview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        VaultIconButton(Symbol.More, "Document actions", onActions)
                    }
                }
            }
            LazyColumn(
                state = state,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(document.pageCount ?: 1, key = { "${document.id}-page-$it" }) { index ->
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val pageWidth = maxWidth * zoom
                        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            DocumentPreview(
                                document,
                                index + 1,
                                Modifier.width(pageWidth)
                                    .height(pageWidth * 1.414f)
                                    .vaultDocumentBounds(if (index == 0) document.id else null),
                            )
                        }
                    }
                }
            }
            if (!fullscreen) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        VaultIconButton(
                            Symbol.ZoomOut,
                            "Zoom out",
                            { zoom = (zoom - .25f).coerceAtLeast(1f) },
                            enabled = zoom > 1f,
                        )
                        Text(
                            "${(zoom * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        VaultIconButton(
                            Symbol.ZoomIn,
                            "Zoom in",
                            { zoom = (zoom + .25f).coerceAtMost(2.5f) },
                            enabled = zoom < 2.5f,
                        )
                        VaultIconButton(Symbol.Info, "Document information", onInfo)
                        VaultIconButton(Symbol.Expand, "Enter full screen", { fullscreen = true })
                    }
                }
            }
        }
        if (fullscreen) {
            FilledTonalIconButton(
                { fullscreen = false },
                Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp),
            ) {
                VaultSymbol(Symbol.Close, description = "Exit full screen")
            }
        }
    }
}
