package com.vault.core.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.vault.core.designsystem.animation.*
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.*
import com.vault.core.designsystem.tokens.VaultMotion
import com.vault.core.designsystem.tokens.VaultMotionTokens
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.model.*
import com.vault.feature.adddocument.AddDocumentScreen
import com.vault.feature.adddocument.DemoImportScreen
import com.vault.feature.collection.CollectionEditor
import com.vault.feature.document.DocumentDetailScreen
import com.vault.feature.document.DocumentInformation
import com.vault.feature.document.DocumentViewerScreen
import com.vault.feature.library.LibraryScreen
import com.vault.feature.settings.SettingsScreen
import com.vault.feature.wallet.WalletScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultApp(model: VaultViewModel = viewModel(factory = VaultViewModel.Factory)) {
    val securityHost = com.vault.core.auth.LocalSecurityHost.current
    val snapshot by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(snapshot.runtimeStatus, snapshot.preferences.theme) {
        if (snapshot.runtimeStatus == RuntimeStatus.Ready)
            securityHost?.vault?.securityPreferences?.edit {
                putString("theme", snapshot.preferences.theme.name)
            }
    }
    val importing by model.importState.collectAsStateWithLifecycle()
    val verifying by model.verifying.collectAsStateWithLifecycle()

    if (snapshot.runtimeStatus == RuntimeStatus.Unavailable) {
        VaultTheme(snapshot.preferences) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Text("Vault is unavailable", style = MaterialTheme.typography.titleLarge)
                    Text(
                        snapshot.problem
                            ?: "Existing data is preserved. Close and reopen Vault to retry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Do not clear application data or uninstall: no portable backup exists.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button({ model.retryOpen() }, shape = RoundedCornerShape(VaultRadius.pill)) {
                        Text("Try opening again")
                    }
                }
            }
        }
        return
    }

    CompositionLocalProvider(LocalDemoMode provides model.isDemo) {
        VaultTheme(snapshot.preferences) {
            val nav = rememberNavController()
            val entry by nav.currentBackStackEntryAsState()
            val route = entry?.destination?.route ?: "wallet"
            val selectedTab =
                if (route == "library/root" || route == "collection/{id}") "library" else route
            val currentParent =
                if (route == "collection/{id}") entry?.arguments?.getString("id") else null
            var quick by remember { mutableStateOf(false) }
            val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
            var pendingPickerRunnable by remember { mutableStateOf<Runnable?>(null) }
            DisposableEffect(Unit) {
                onDispose { pendingPickerRunnable?.let(mainHandler::removeCallbacks) }
            }
            val view = LocalView.current
            val dark = LocalVaultDark.current
            LaunchedEffect(dark, view) {
                val activity = view.context as? android.app.Activity
                activity?.window?.let { window ->
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !dark
                    controller.isAppearanceLightNavigationBars = !dark
                }
            }

            var pendingCollection by rememberSaveable { mutableStateOf<String?>(null) }
            var documentId by rememberSaveable { mutableStateOf<String?>(null) }
            var collectionId by rememberSaveable { mutableStateOf<String?>(null) }
            var panel by rememberSaveable { mutableStateOf<String?>(null) }
            var createParent by rememberSaveable { mutableStateOf<String?>(null) }
            var collectionEditId by rememberSaveable { mutableStateOf<String?>(null) }
            val snackbar = remember { SnackbarHostState() }
            val focus = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            val density = LocalDensity.current
            val imeBottomPx = WindowInsets.ime.getBottom(density)
            val currentImeBottom by rememberUpdatedState(imeBottomPx)

            LaunchedEffect(model) {
                model.messages.collect {
                    snackbar.showSnackbar(
                        message = it,
                        actionLabel = "Dismiss",
                        duration = SnackbarDuration.Short,
                    )
                }
            }

            val reduced = LocalReducedMotion.current
            val destDuration = if (reduced) 0 else VaultMotionTokens.destination
            val destExitDuration = if (reduced) 0 else VaultMotionTokens.destinationExit
            val sharedDuration = if (reduced) 0 else VaultMotion.transition

            val switchTab: (String) -> Unit =
                remember(nav, focus, keyboard) {
                    { destination ->
                        focus.clearFocus()
                        if (currentImeBottom > 0) keyboard?.hide()
                        nav.navigate(destination) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            val openDocument: (String) -> Unit =
                remember(model, nav, focus, keyboard) {
                    { id ->
                        focus.clearFocus()
                        if (currentImeBottom > 0) keyboard?.hide()
                        if (model.perform { markAccessed(id) })
                            nav.navigate("document/$id") { launchSingleTop = true }
                    }
                }
            val navigateCollection: (String?) -> Unit =
                remember(nav, focus, keyboard) {
                    { id ->
                        focus.clearFocus()
                        if (currentImeBottom > 0) keyboard?.hide()
                        if (id == null) nav.popBackStack("library/root", false)
                        else {
                            val existing = nav.popBackStack("collection/$id", false)
                            if (!existing) nav.navigate("collection/$id") { launchSingleTop = true }
                        }
                    }
                }
            val onDocumentActions: (String) -> Unit =
                remember(focus, keyboard) {
                    { id ->
                        focus.clearFocus()
                        if (currentImeBottom > 0) keyboard?.hide()
                        documentId = id
                        panel = "document-actions"
                    }
                }
            val onCollectionActions: (String) -> Unit =
                remember(focus, keyboard) {
                    { id ->
                        focus.clearFocus()
                        if (currentImeBottom > 0) keyboard?.hide()
                        collectionId = id
                        panel = "collection-actions"
                    }
                }
            val onWalletCollection: (String) -> Unit =
                remember(switchTab) {
                    { id ->
                        pendingCollection = id
                        switchTab("library")
                    }
                }
            val onOpenPrivacy: () -> Unit = remember { { panel = "privacy" } }
            val onOrderCommit: (List<String>) -> Unit =
                remember(model) { { ids -> model.perform { reorderWallet(ids) } } }

            LaunchedEffect(route, pendingCollection) {
                if (selectedTab == "library" && pendingCollection != null) {
                    navigateCollection(pendingCollection)
                    pendingCollection = null
                }
            }

            val document = snapshot.document(documentId.orEmpty())
            val collection = snapshot.collection(collectionId)
            val main = selectedTab in listOf("wallet", "library", "settings")
            val ready = snapshot.runtimeStatus == RuntimeStatus.Ready

            FloatingNavigationHost(
                selected = selectedTab,
                showNavigation = main,
                showAdd = main && selectedTab != "settings",
                quickActionsOpen = quick,
                onNavigate = switchTab,
                onAdd = { quick = !quick },
                snackbarHost = {
                    SnackbarHost(snackbar) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(16.dp),
                        )
                    }
                },
            ) { padding ->
                ContentRevealTransition(
                    loading = !ready,
                    modifier = Modifier.fillMaxSize(),
                    skeleton = { WalletSkeleton(padding) },
                ) {
                    SharedTransitionLayout(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalVaultSharedScope provides this) {
                            NavHost(
                                nav,
                                startDestination = "wallet",
                                enterTransition = {
                                    val nestedForward =
                                        targetState.destination.route == "collection/{id}" &&
                                            initialState.destination.route in
                                                listOf("library/root", "collection/{id}")
                                    val modalRoute =
                                        targetState.destination.route in
                                            listOf(
                                                "document/{id}",
                                                "details/{id}",
                                                "import/{multiple}",
                                            )
                                    when {
                                        nestedForward && !reduced ->
                                            fadeIn(
                                                tween(
                                                    destDuration,
                                                    easing = VaultMotionTokens.easing,
                                                )
                                            ) +
                                                slideInHorizontally(
                                                    tween(
                                                        destDuration,
                                                        easing = VaultMotionTokens.easing,
                                                    )
                                                ) {
                                                    it / 14
                                                }
                                        modalRoute && !reduced ->
                                            fadeIn(tween(sharedDuration)) +
                                                scaleIn(
                                                    tween(sharedDuration),
                                                    initialScale = 0.975f,
                                                )
                                        else ->
                                            fadeIn(
                                                tween(
                                                    destDuration,
                                                    easing = VaultMotionTokens.easing,
                                                )
                                            ) +
                                                scaleIn(
                                                    tween(
                                                        destDuration,
                                                        easing = VaultMotionTokens.easing,
                                                    ),
                                                    initialScale =
                                                        if (reduced) 1f
                                                        else
                                                            VaultMotionTokens.destinationRevealScale,
                                                )
                                    }
                                },
                                exitTransition = {
                                    fadeOut(
                                        tween(destExitDuration, easing = VaultMotionTokens.easing)
                                    )
                                },
                                popEnterTransition = {
                                    fadeIn(tween(destDuration, easing = VaultMotionTokens.easing))
                                },
                                popExitTransition = {
                                    val nestedPop =
                                        initialState.destination.route == "collection/{id}" &&
                                            targetState.destination.route in
                                                listOf("library/root", "collection/{id}")
                                    val modalPop =
                                        initialState.destination.route in
                                            listOf(
                                                "document/{id}",
                                                "details/{id}",
                                                "import/{multiple}",
                                            )
                                    when {
                                        nestedPop && !reduced ->
                                            fadeOut(tween(destExitDuration)) +
                                                slideOutHorizontally(
                                                    tween(
                                                        destDuration,
                                                        easing = VaultMotionTokens.easing,
                                                    )
                                                ) {
                                                    it / 14
                                                }
                                        modalPop && !reduced ->
                                            fadeOut(tween(sharedDuration / 2)) +
                                                scaleOut(
                                                    tween(sharedDuration),
                                                    targetScale = 0.975f,
                                                )
                                        else ->
                                            fadeOut(
                                                tween(
                                                    destExitDuration,
                                                    easing = VaultMotionTokens.easing,
                                                )
                                            )
                                    }
                                },
                            ) {
                                composable("wallet") {
                                    CompositionLocalProvider(
                                        LocalVaultAnimatedScope provides this
                                    ) {
                                        WalletScreen(
                                            snapshot = snapshot,
                                            padding = padding,
                                            onOpen = openDocument,
                                            onActions = onDocumentActions,
                                            onCollection = onWalletCollection,
                                            onLibrary = { switchTab("library") },
                                            onReorder = model::reorder,
                                            onPrivacy = onOpenPrivacy,
                                            onOrderCommit = onOrderCommit,
                                        )
                                    }
                                }
                                navigation(startDestination = "library/root", route = "library") {
                                    composable("library/root") {
                                        CompositionLocalProvider(
                                            LocalVaultAnimatedScope provides this
                                        ) {
                                            LibraryScreen(
                                                snapshot = snapshot,
                                                parentId = null,
                                                padding = padding,
                                                onCollection = navigateCollection,
                                                onOpen = openDocument,
                                                onDocumentActions = onDocumentActions,
                                                onCollectionActions = onCollectionActions,
                                                onLayout = { layout ->
                                                    model.preference {
                                                        it.copy(libraryLayout = layout)
                                                    }
                                                },
                                                onCreate = {
                                                    createParent = null
                                                    collectionEditId = null
                                                    panel = "collection-editor"
                                                },
                                                onSort = { sort ->
                                                    model.preference { it.copy(sort = sort) }
                                                },
                                            )
                                        }
                                    }
                                    composable("collection/{id}") { nested ->
                                        val id = nested.arguments?.getString("id")
                                        CompositionLocalProvider(
                                            LocalVaultAnimatedScope provides this
                                        ) {
                                            if (snapshot.collection(id) == null) {
                                                Box(Modifier.fillMaxSize().padding(padding)) {
                                                    EmptyState(
                                                        "Collection removed",
                                                        "Its documents are still available in the Library.",
                                                        "Return to Library",
                                                        { navigateCollection(null) },
                                                        Symbol.Folder,
                                                    )
                                                }
                                            } else {
                                                LibraryScreen(
                                                    snapshot = snapshot,
                                                    parentId = id,
                                                    padding = padding,
                                                    onCollection = navigateCollection,
                                                    onOpen = openDocument,
                                                    onDocumentActions = onDocumentActions,
                                                    onCollectionActions = onCollectionActions,
                                                    onLayout = { layout ->
                                                        model.preference {
                                                            it.copy(libraryLayout = layout)
                                                        }
                                                    },
                                                    onCreate = {
                                                        createParent = id
                                                        collectionEditId = null
                                                        panel = "collection-editor"
                                                    },
                                                    onSort = { sort ->
                                                        model.preference { it.copy(sort = sort) }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                composable("settings") {
                                    SettingsScreen(
                                        snapshot = snapshot,
                                        padding = padding,
                                        onPreferences = { prefs ->
                                            model.perform { updatePreferences(prefs) }
                                        },
                                        onManage = { switchTab("library") },
                                        onPrivacy = onOpenPrivacy,
                                    )
                                }
                                composable("document/{id}") { viewer ->
                                    val id = viewer.arguments?.getString("id").orEmpty()
                                    CompositionLocalProvider(
                                        LocalVaultAnimatedScope provides this
                                    ) {
                                        if (model.isDemo) {
                                            DocumentViewerScreen(
                                                snapshot.document(id),
                                                { nav.popBackStack() },
                                                {
                                                    documentId = id
                                                    panel = "document-actions"
                                                },
                                                {
                                                    documentId = id
                                                    panel = "document-info"
                                                },
                                            )
                                        } else {
                                            com.vault.feature.document.viewer.PdfViewerScreen(
                                                snapshot.document(id),
                                                snapshot.path(
                                                    snapshot.document(id)?.parentCollectionId
                                                ),
                                                { nav.popBackStack() },
                                                { nav.navigate("details/$id") },
                                                {
                                                    documentId = id
                                                    panel = "document-actions"
                                                },
                                            )
                                        }
                                    }
                                }
                                composable("details/{id}") { details ->
                                    val id = details.arguments?.getString("id").orEmpty()
                                    DocumentDetailScreen(
                                        snapshot.document(id),
                                        snapshot.path(snapshot.document(id)?.parentCollectionId),
                                        { nav.popBackStack() },
                                        {
                                            documentId = id
                                            panel = "document-actions"
                                        },
                                        { model.verify(id) },
                                        verifying,
                                        {
                                            nav.popBackStack()
                                            openDocument(id)
                                        },
                                    )
                                }
                                composable("import/{multiple}") { import ->
                                    if (model.isDemo) {
                                        DemoImportScreen(
                                            snapshot,
                                            import.arguments?.getString("multiple") == "true",
                                            { nav.popBackStack() },
                                            { drafts ->
                                                model.performAwait(
                                                    "${drafts.size} sample ${if (drafts.size == 1) "document" else "documents"} added"
                                                ) {
                                                    importSamples(drafts)
                                                }
                                            },
                                            { name, parent, icon, color ->
                                                var id: String? = null
                                                model.performAwait("Collection created") {
                                                    id = createCollection(name, parent, icon, color)
                                                }
                                                id
                                            },
                                        )
                                    } else {
                                        model.importer?.let { coordinator ->
                                            AddDocumentScreen(
                                                snapshot,
                                                importing,
                                                coordinator,
                                                { nav.popBackStack() },
                                                { existing ->
                                                    nav.popBackStack()
                                                    openDocument(existing)
                                                },
                                                { name, parent, icon, color ->
                                                    var id: String? = null
                                                    model.performAwait("Collection created") {
                                                        id =
                                                            createCollection(
                                                                name,
                                                                parent,
                                                                icon,
                                                                color,
                                                            )
                                                    }
                                                    id
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (quick) {
                QuickActionSheet(
                    { quick = false },
                    { multiple ->
                        quick = false
                        if (model.isDemo) nav.navigate("import/$multiple")
                        else if (
                            importing.busy ||
                                importing.phase ==
                                    com.vault.feature.adddocument.ImportPhase.Duplicates
                        )
                            nav.navigate("import/$multiple")
                        else {
                            pendingPickerRunnable?.let(mainHandler::removeCallbacks)
                            val launch = Runnable {
                                pendingPickerRunnable = null
                                securityHost?.selectPdf(
                                    multiple,
                                    currentParent ?: OTHER_COLLECTION_ID,
                                )
                            }
                            pendingPickerRunnable = launch
                            mainHandler.postDelayed(launch, 64L)
                        }
                    },
                    { subcategory ->
                        quick = false
                        collectionEditId = null
                        createParent =
                            if (subcategory) currentParent ?: OTHER_COLLECTION_ID else null
                        panel = "collection-editor"
                    },
                )
            }
            if (panel == "document-actions" && document != null) {
                DocumentActionMenu(document, { panel = null }) { action ->
                    when (action) {
                        "open" -> {
                            panel = null
                            openDocument(document.id)
                        }
                        "pin" -> {
                            model.perform(
                                if (document.isPinned) "Removed from Wallet" else "Pinned to Wallet"
                            ) {
                                setPinned(document.id, !document.isPinned)
                            }
                            panel = null
                        }
                        else -> panel = "document-$action"
                    }
                }
            }
            if (panel == "document-rename" && document != null) {
                RenameDialog(document.title, { panel = null }) { title ->
                    model
                        .perform("Document renamed") { renameDocument(document.id, title) }
                        .also { if (it) panel = null }
                }
            }
            if (panel == "document-move" && document != null) {
                CategoryPicker(
                    snapshot,
                    document.parentCollectionId,
                    { parent ->
                        if (
                            parent != null &&
                                model.perform("Document moved") {
                                    moveDocument(document.id, parent)
                                }
                        )
                            panel = null
                    },
                    { panel = null },
                )
            }
            if (panel == "document-delete" && document != null) {
                ConfirmationDialog(
                    if (model.isDemo) "Delete sample document?" else "Permanently delete document?",
                    if (model.isDemo)
                        "${document.title} will be removed from the Library and Wallet. This affects fictional in-memory data only."
                    else
                        "The encrypted Vault copy and its record will be permanently removed. Your original source file is not changed. Flash storage secure erasure is not guaranteed.",
                    "Delete",
                    {
                        if (
                            model.perform(
                                if (model.isDemo) "Sample document deleted" else "Document deleted"
                            ) {
                                deleteDocument(document.id)
                            }
                        ) {
                            panel = null
                            if (route == "document/{id}") nav.popBackStack()
                        }
                    },
                    { panel = null },
                    true,
                )
            }
            if (panel == "document-info" && document != null) {
                AlertDialog(
                    onDismissRequest = { panel = null },
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(VaultRadius.sheet),
                    title = {
                        Text("Document information", style = MaterialTheme.typography.titleMedium)
                    },
                    text = {
                        Column(
                            Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())
                        ) {
                            if (model.isDemo) {
                                Text(document.title, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Fictional preview. No PDF file is stored.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                DocumentInformation(
                                    document,
                                    snapshot.path(document.parentCollectionId),
                                )
                            }
                        }
                    },
                    confirmButton = { TextButton({ panel = null }) { Text("Done") } },
                )
            }
            if (panel == "collection-actions" && collection != null) {
                ModalBottomSheet(
                    onDismissRequest = { panel = null },
                    sheetState =
                        rememberBottomSheetState(
                            initialValue = SheetValue.Hidden,
                            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                        ),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        Modifier.padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CollectionEmblem(collection)
                            Text(collection.name, style = MaterialTheme.typography.titleMedium)
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        Spacer(Modifier.height(6.dp))
                        val actions = buildList {
                            add(Triple("open", Symbol.Folder, "Browse collection"))
                            add(Triple("create", Symbol.Plus, "Create subcategory"))
                            add(Triple("edit", Symbol.Letter, "Rename & customize"))
                            if (collection.id != OTHER_COLLECTION_ID) {
                                add(Triple("move", Symbol.Library, "Move collection"))
                                add(Triple("delete", Symbol.Close, "Delete collection"))
                            }
                        }
                        actions.forEach { (action, symbol, label) ->
                            val destructive = action == "delete"
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        when (action) {
                                            "open" -> {
                                                panel = null
                                                navigateCollection(collection.id)
                                            }
                                            "create" -> {
                                                createParent = collection.id
                                                collectionEditId = null
                                                panel = "collection-editor"
                                            }
                                            "edit" -> {
                                                collectionEditId = collection.id
                                                createParent = collection.parentCollectionId
                                                panel = "collection-editor"
                                            }
                                            else -> panel = "collection-$action"
                                        }
                                    }
                                    .heightIn(min = 50.dp)
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                VaultSymbol(
                                    symbol,
                                    tint =
                                        if (destructive) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color =
                                        if (destructive) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
            if (panel == "collection-editor") {
                CollectionEditor(snapshot, collectionEditId, createParent, { panel = null }) {
                    name,
                    parent,
                    icon,
                    color ->
                    model.performAwait(
                        if (collectionEditId == null) "Collection created" else "Collection updated"
                    ) {
                        if (collectionEditId == null) createCollection(name, parent, icon, color)
                        else updateCollection(collectionEditId!!, name, icon, color)
                    }
                }
            }
            if (panel == "collection-move" && collection != null) {
                CategoryPicker(
                    snapshot,
                    collection.parentCollectionId,
                    { parent ->
                        if (
                            model.perform("Collection moved") {
                                moveCollection(collection.id, parent)
                            }
                        ) {
                            panel = null
                            navigateCollection(null)
                        }
                    },
                    { panel = null },
                    true,
                    snapshot.descendantIds(collection.id),
                )
            }
            if (panel == "collection-delete" && collection != null) {
                val nonempty =
                    snapshot.children(collection.id).isNotEmpty() ||
                        snapshot.documentsIn(collection.id).isNotEmpty()
                ConfirmationDialog(
                    if (nonempty) "Keep contents, remove collection?"
                    else "Delete empty collection?",
                    if (nonempty)
                        "All documents and immediate subcollections will move to Other Documents. Nested contents stay together. No documents will be deleted."
                    else "Remove ${collection.name} from your Library?",
                    if (nonempty) "Move contents & remove" else "Delete",
                    {
                        if (
                            model.perform("Collection removed") {
                                if (nonempty)
                                    relocateContentsAndDelete(collection.id, OTHER_COLLECTION_ID)
                                else deleteEmptyCollection(collection.id)
                            }
                        ) {
                            panel = null
                            navigateCollection(null)
                        }
                    },
                    { panel = null },
                    true,
                )
            }
            if (ready && securityHost?.selection?.value != null) {
                AlertDialog(
                    onDismissRequest = { securityHost.selection.value = null },
                    title = { Text("PDF selection ready") },
                    text = {
                        Text(
                            "Continue organizing the selection returned by Android? Nothing is imported until you save."
                        )
                    },
                    confirmButton = {
                        TextButton({
                            val selected = securityHost.consumeSelection()
                            if (selected != null) {
                                model.importer?.select(selected.uris, selected.parent)
                                nav.navigate("import/${selected.multiple}")
                            } else model.inform("Selection expired. Choose the PDF again.")
                        }) {
                            Text("Continue import")
                        }
                    },
                    dismissButton = {
                        TextButton({ securityHost.selection.value = null }) { Text("Discard") }
                    },
                )
            }
            if (panel == "privacy") {
                AlertDialog(
                    onDismissRequest = { panel = null },
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(VaultRadius.sheet),
                    title = {
                        Text("Personal by design", style = MaterialTheme.typography.titleMedium)
                    },
                    text = {
                        Text(
                            if (model.isDemo)
                                "Fictional in-memory demonstration. No PDF files are stored."
                            else
                                "Vault stores independent encrypted PDF copies locally, without accounts, network integration, analytics or cloud sync. Sensitive names, filenames and tags are encrypted fields. Structural metadata remains visible.\n\nAndroid authentication gates access in Vault. Private windows use screenshot protection; locking revokes application sessions and PDF access. Existing data keys are not user-authentication-bound. Portable backup is unavailable. A compromised device or process remains outside this boundary.\n\nDevelopment build: use synthetic PDFs only. Clearing data, uninstalling, losing keys or losing this device may permanently destroy access. Keep your original documents elsewhere.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    confirmButton = { TextButton({ panel = null }) { Text("Got it") } },
                )
            }
        }
    }
}

@Composable
private fun RenameDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val valid = value.trim().isNotEmpty() && value.trim().length <= 120
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(VaultRadius.sheet),
        title = { Text("Rename document", style = MaterialTheme.typography.titleMedium) },
        text = {
            MemoryTextField(
                value,
                { value = it },
                label = { Text("Title") },
                singleLine = true,
                isError = attempted && !valid,
                supportingText = { if (attempted && !valid) Text("Use 1–120 characters.") },
            )
        },
        confirmButton = {
            TextButton({
                attempted = true
                if (valid) onSave(value.trim())
            }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
