package com.vault.feature.document.viewer

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vault.VaultApplication
import com.vault.core.designsystem.animation.vaultDocumentBounds
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.tokens.VaultMotionTokens
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.model.Document
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Scoped to a navigation entry. Sensitive content never enters saveable state. */
@Composable
fun PdfViewerScreen(
    document: Document?,
    path: String,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    onActions: () -> Unit,
) {
    if (document == null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            EmptyState("Document unavailable", "Return to your Library.", "Back", onBack)
        }
        return
    }
    val app = LocalContextWrapper.app()
    val model: PdfViewerViewModel =
        viewModel(key = "pdf-${document.id}", factory = PdfViewerViewModel.factory(app))
    val state by model.state.collectAsStateWithLifecycle()
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    var visible by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    var tools by remember { mutableStateOf(false) }
    var go by remember { mutableStateOf(false) }
    var fitPage by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var center by remember { mutableStateOf(Offset(.5f, .5f)) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = document.lastViewedPage)
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current

    // Protection is synchronous and precedes any sensitive child composition.
    activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    if (android.os.Build.VERSION.SDK_INT >= 33) activity.setRecentsScreenshotEnabled(false)
    DisposableEffect(owner, document.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                visible = true
                model.open(
                    document.id,
                    model.state.value.page.takeIf { model.state.value.generation > 0 }
                        ?: document.lastViewedPage,
                )
            } else if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                visible = false
                model.pause()
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            visible = true
            model.open(document.id, document.lastViewedPage)
        }
        onDispose {
            visible = false
            owner.lifecycle.removeObserver(observer)
            model.pause()
        }
        // FLAG_SECURE intentionally remains set across the return animation and current Activity.
    }

    BackHandler(full) { full = false }
    LaunchedEffect(state.phase) {
        if (state.phase == "ready") list.scrollToItem(state.page.coerceIn(0, state.pages - 1))
    }
    LaunchedEffect(list, state.pages) {
        if (state.pages > 0) {
            snapshotFlow { list.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect {
                    model.visiblePage(it)
                    zoom = 1f
                    center = Offset(.5f, .5f)
                }
        }
    }
    fun navigate(page: Int) {
        if (page in 0 until state.pages) {
            scope.launch {
                if (reduced) list.scrollToItem(page) else list.animateScrollToItem(page)
            }
        }
    }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        if (!full) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VaultIconButton(Symbol.Back, "Close document viewer", onBack)
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            document.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (path.isNotBlank()) {
                            Text(
                                path,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    VaultIconButton(Symbol.Info, "Document information", onInfo)
                    VaultIconButton(Symbol.More, "Document actions", onActions)
                }
            }
        }
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().vaultDocumentBounds(document.id)
        ) {
            val viewportHeight = maxHeight
            when {
                !visible || state.phase == "paused" ->
                    ViewerMessage(
                        "Document hidden",
                        "Reopen to authenticate and display this document.",
                        "Reopen",
                        { model.open(document.id, state.page) },
                        onBack,
                    )
                state.phase == "ready" -> {
                    LazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxSize().testTagCompat("pdf-pages"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(state.pages, key = { "${document.id}-$it" }) { index ->
                            PdfPageContent(
                                index,
                                model,
                                visible && kotlin.math.abs(index - state.page) <= 1,
                                if (index == state.page) zoom else 1f,
                                if (index == state.page) center else Offset(.5f, .5f),
                                if (fitPage) viewportHeight - 28.dp else null,
                                onTransform = { factor, pan, focal ->
                                    val old = zoom
                                    val next = (old * factor).coerceIn(1f, 6f)
                                    center =
                                        Offset(
                                            (center.x + (focal.x - .5f) * (1f / old - 1f / next) -
                                                    pan.x / next)
                                                .coerceIn(.5f / next, 1 - .5f / next),
                                            (center.y + (focal.y - .5f) * (1f / old - 1f / next) -
                                                    pan.y / next)
                                                .coerceIn(.5f / next, 1 - .5f / next),
                                        )
                                    zoom = next
                                },
                                onDouble = {
                                    zoom = if (zoom > 1) 1f else 2.5f
                                    center = Offset(.5f, .5f)
                                },
                            )
                        }
                    }
                    if (full) {
                        FilledTonalButton(
                            { full = false },
                            shape = RoundedCornerShape(VaultRadius.pill),
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        ) {
                            Text("Exit full screen")
                        }
                    }
                }
                state.phase == "password" ->
                    ViewerMessage(
                        "Protected PDF",
                        pdfProblem(state.problem),
                        "Enter password",
                        { model.open(document.id, state.page, charArrayOf()) },
                        onBack,
                    )
                state.phase == "error" ->
                    ViewerMessage(
                        "Unable to display PDF",
                        pdfProblem(state.problem),
                        "Retry",
                        { model.open(document.id, state.page) },
                        onBack,
                    )
                else ->
                    DocumentPageSkeleton(
                        statusLabel =
                            when (state.phase) {
                                "verifying" -> "Verifying document integrity…"
                                "opening" -> "Opening isolated PDF renderer…"
                                else -> "Rendering first page…"
                            },
                        onCancel = onBack,
                    )
            }
        }
        if (!full && state.phase == "ready") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                shadowElevation = 4.dp,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = tools,
                        enter =
                            fadeIn(tween(if (reduced) 0 else VaultMotionTokens.itemFeedback)) +
                                expandVertically(
                                    tween(
                                        if (reduced) 0 else VaultMotionTokens.destination,
                                        easing = VaultMotionTokens.easing,
                                    )
                                ),
                        exit =
                            fadeOut(tween(if (reduced) 0 else 100)) +
                                shrinkVertically(
                                    tween(
                                        if (reduced) 0 else VaultMotionTokens.destination,
                                        easing = VaultMotionTokens.easing,
                                    )
                                ),
                    ) {
                        Column(
                            Modifier.fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 10.dp)
                        ) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton({ zoom = (zoom - .5f).coerceAtLeast(1f) }) {
                                    Text("Zoom out")
                                }
                                Text(
                                    "${(zoom * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                                TextButton({ zoom = (zoom + .5f).coerceAtMost(6f) }) {
                                    Text("Zoom in")
                                }
                                TextButton({
                                    zoom = 1f
                                    center = Offset(.5f, .5f)
                                }) {
                                    Text("Reset zoom")
                                }
                                TextButton({
                                    fitPage = false
                                    zoom = 1f
                                }) {
                                    Text("Fit width")
                                }
                                TextButton({
                                    fitPage = true
                                    zoom = 1f
                                }) {
                                    Text("Fit page")
                                }
                            }
                            if (zoom > 1) {
                                Row(Modifier.horizontalScroll(rememberScrollState())) {
                                    listOf(
                                            "Pan left" to Offset(-.1f, 0f),
                                            "Pan right" to Offset(.1f, 0f),
                                            "Pan up" to Offset(0f, -.1f),
                                            "Pan down" to Offset(0f, .1f),
                                        )
                                        .forEach { (label, delta) ->
                                            TextButton({
                                                center =
                                                    Offset(
                                                        (center.x + delta.x).coerceIn(
                                                            .5f / zoom,
                                                            1 - .5f / zoom,
                                                        ),
                                                        (center.y + delta.y).coerceIn(
                                                            .5f / zoom,
                                                            1 - .5f / zoom,
                                                        ),
                                                    )
                                            }) {
                                                Text(label)
                                            }
                                        }
                                }
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                TextButton({ navigate(0) }) { Text("First page") }
                                if (!state.passwordProtected) {
                                    TextButton({ model.cover(!document.previewEnabled) }) {
                                        Text(
                                            if (document.previewEnabled) "Use abstract cover"
                                            else "Enable first-page card preview"
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VaultIconButton(
                            Symbol.Up,
                            "Previous page",
                            { navigate(state.page - 1) },
                            enabled = state.page > 0,
                        )
                        TextButton({ go = true }, Modifier.weight(1f)) {
                            Text("Page ${state.page + 1} of ${state.pages}", maxLines = 1)
                        }
                        VaultIconButton(
                            Symbol.Down,
                            "Next page",
                            { navigate(state.page + 1) },
                            enabled = state.page < state.pages - 1,
                        )
                        TextButton({ tools = !tools }) { Text("Tools") }
                        VaultIconButton(Symbol.Expand, "Enter full screen", { full = true })
                    }
                }
            }
        }
    }
    if (visible && state.phase == "password") {
        PdfPasswordDialog(
            rejected = state.problem == "password_rejected",
            onDismiss = onBack,
            onPassword = { model.open(document.id, state.page, it) },
        )
    }
    if (go) {
        var number by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { go = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(VaultRadius.sheet),
            title = { Text("Go to page", style = MaterialTheme.typography.titleMedium) },
            text = {
                MemoryTextField(
                    number,
                    { number = it.filter(Char::isDigit).take(5) },
                    label = { Text("Page · 1–${state.pages}") },
                )
            },
            confirmButton = {
                TextButton(
                    {
                        number
                            .toIntOrNull()
                            ?.takeIf { it in 1..state.pages }
                            ?.let {
                                navigate(it - 1)
                                go = false
                            }
                    },
                    enabled = number.toIntOrNull()?.let { it in 1..state.pages } == true,
                ) {
                    Text("Go")
                }
            },
            dismissButton = { TextButton({ go = false }) { Text("Cancel") } },
        )
    }
}

private object LocalContextWrapper {
    @Composable
    fun app(): VaultApplication =
        androidx.compose.ui.platform.LocalContext.current.applicationContext as VaultApplication
}

private fun Modifier.testTagCompat(tag: String) = this.testTag(tag)

@Composable
private fun ViewerMessage(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onAction, shape = RoundedCornerShape(VaultRadius.pill)) { Text(action) }
        TextButton(onBack) { Text("Back") }
    }
}

@Composable
private fun PdfPasswordDialog(
    rejected: Boolean,
    onDismiss: () -> Unit,
    onPassword: (CharArray) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
        AlertDialog(
            onDismissRequest = {
                password = ""
                onDismiss()
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(VaultRadius.sheet),
            title = { Text("PDF password", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (rejected)
                            "Password not accepted, or unsupported PDF protection. Try again or cancel."
                        else
                            "Password required or security scheme unsupported. Vault never saves this password.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    @Suppress("DEPRECATION")
                    OutlinedTextField(
                        password,
                        { password = it.take(256) },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation =
                            if (show) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    TextButton({ show = !show }) {
                        Text(if (show) "Hide password" else "Show password")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    {
                        val chars = password.toCharArray()
                        password = ""
                        onPassword(chars)
                    },
                    enabled = password.isNotEmpty(),
                ) {
                    Text("Unlock PDF")
                }
            },
            dismissButton = {
                TextButton({
                    password = ""
                    onDismiss()
                }) {
                    Text("Cancel")
                }
            },
        )
    }
}
