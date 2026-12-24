package com.vault.feature.document.viewer

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vault.VaultApplication
import com.vault.core.designsystem.components.VaultSkeletonBox
import com.vault.core.designsystem.components.rememberSkeletonPulseAlpha
import com.vault.core.designsystem.theme.CardInk
import com.vault.core.designsystem.theme.CardMutedInk
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.model.Document
import com.vault.feature.document.renderer.PdfRenderSession
import kotlinx.coroutines.*

/** Opt-in first-page cover, revealed only in an expanded card; no password is reused or cached. */
@Composable
fun PrivateDocumentCover(document: Document, modifier: Modifier) {
    val activity = androidx.activity.compose.LocalActivity.current
    val app = LocalContext.current.applicationContext as VaultApplication
    val owner = LocalLifecycleOwner.current
    var visible by remember {
        mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var image by remember(document.id) { mutableStateOf<Bitmap?>(null) }
    var session by remember { mutableStateOf<PdfRenderSession?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    if (android.os.Build.VERSION.SDK_INT >= 33) activity?.setRecentsScreenshotEnabled(false)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) visible = true
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                visible = false
                image = null
                session?.close()
                session = null
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            image = null
            session?.close()
            session = null
            owner.lifecycle.removeObserver(observer)
        }
    }
    LaunchedEffect(document.id, visible) {
        if (!visible) {
            image = null
            return@LaunchedEffect
        }
        var opened: PdfRenderSession? = null
        try {
            val repo = app.repository.await()
            opened = PdfRenderSession.open(app, repo.authenticatedSource(document.id))
            session = opened
            val size = opened.pageSize(0)
            val width = minOf(512, (512 * size.aspect).toInt().coerceAtLeast(1))
            val bitmap = opened.render(0, width, (width / size.aspect).toInt().coerceIn(1, 1024))
            ensureActive()
            image = bitmap
            unavailable = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            unavailable = true
            image = null
        } finally {
            opened?.close()
            session = null
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(shape).background(CardInk.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        if (visible && bitmap != null) {
            Image(
                bitmap.asImageBitmap(),
                "Private first-page document preview",
                Modifier.fillMaxSize(),
            )
        } else if (unavailable) {
            Text(
                "Open document to unlock or inspect this PDF",
                style = MaterialTheme.typography.bodySmall,
                color = CardMutedInk,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            val pulse = rememberSkeletonPulseAlpha()
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                VaultSkeletonBox(
                    Modifier.fillMaxWidth(0.55f).height(12.dp),
                    VaultRadius.small,
                    CardInk.copy(alpha = 0.14f),
                    pulse,
                )
                VaultSkeletonBox(
                    Modifier.fillMaxWidth(0.85f).height(10.dp),
                    VaultRadius.small,
                    CardInk.copy(alpha = 0.10f),
                    pulse,
                )
                Text(
                    "Preparing private preview…",
                    style = MaterialTheme.typography.bodySmall,
                    color = CardMutedInk,
                )
            }
        }
    }
}
