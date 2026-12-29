package com.vault.feature.wallet

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.theme.LocalReducedMotion
import com.vault.core.designsystem.tokens.VaultMotionTokens
import com.vault.core.designsystem.tokens.VaultSize
import com.vault.core.designsystem.tokens.VaultStackTokens
import com.vault.core.model.Document
import com.vault.core.model.VaultSnapshot
import kotlinx.coroutines.delay

@Composable
fun WalletScreen(
    snapshot: VaultSnapshot,
    padding: PaddingValues,
    onOpen: (String) -> Unit,
    onActions: (String) -> Unit,
    onCollection: (String) -> Unit,
    onLibrary: () -> Unit,
    onReorder: (String, Int) -> Unit,
    onPrivacy: () -> Unit = {},
    onOrderCommit: (List<String>) -> Unit = {},
    onDetails: (String) -> Unit = onActions,
) {
    var query by remember { mutableStateOf("") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    val walletListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val listState = if (query.isBlank()) walletListState else searchListState
    var browseIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var browseOffset by rememberSaveable { mutableIntStateOf(0) }
    val keyboardClosed = WindowInsets.ime.getBottom(LocalDensity.current) == 0
    LaunchedEffect(searchExpanded, keyboardClosed, query.isBlank()) {
        val index = browseIndex
        if (!searchExpanded && keyboardClosed && query.isBlank() && index != null) {
            walletListState.scrollToItem(index, browseOffset)
            browseIndex = null
        }
    }
    var settledId by remember { mutableStateOf<String?>(null) }
    val storedPinned = snapshot.pinned()
    var draft by remember { mutableStateOf<List<String>?>(null) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var edge by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current

    val storedById = remember(storedPinned) { storedPinned.associateBy { it.id } }
    val pinned =
        remember(draft, storedPinned) {
            (draft ?: storedPinned.map { it.id }).mapNotNull { id -> storedById[id] }
        }
    LaunchedEffect(storedPinned) {
        val storedIds = storedPinned.map { it.id }
        if (dragging == null && (draft == storedIds || draft?.toSet() != storedIds.toSet())) {
            draft = null
        }
    }

    fun target() {
        val id = dragging ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == id } ?: return
        val pinnedIds = pinned.map { it.id }.toSet()
        val closest =
            visible
                .filter { it.key in pinnedIds }
                .minByOrNull { kotlin.math.abs(it.offset + it.size / 2f - dragY) }
        val order = (draft ?: pinned.map { it.id }).toMutableList()
        val from = order.indexOf(id)
        val to = order.indexOf(closest?.key)
        if (from >= 0 && to >= 0 && from != to) {
            order.add(to, order.removeAt(from))
            draft = order
        }
        dragOffset = dragY - (current.offset + current.size / 2f)
        val viewport = listState.layoutInfo
        edge =
            when {
                dragY < viewport.viewportStartOffset + 100 -> -14f
                dragY > viewport.viewportEndOffset - 100 -> 14f
                else -> 0f
            }
    }

    val latestTarget by rememberUpdatedState({ target() })
    LaunchedEffect(dragging) {
        while (dragging != null) {
            if (edge != 0f) {
                listState.scrollBy(edge)
                latestTarget()
            }
            delay(16)
        }
    }

    val density = LocalDensity.current
    val reduced = LocalReducedMotion.current
    val largeFont = density.fontScale > 1.25f
    val stackedMode = !editing && !largeFont

    LaunchedEffect(settledId, reduced) {
        val id = settledId?.takeIf { it == expandedId } ?: return@LaunchedEffect
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == id } ?: return@LaunchedEffect
        val safeBottom = info.viewportEndOffset - info.afterContentPadding
        val overflow = (item.offset + item.size) - safeBottom
        if (overflow > 0) {
            if (reduced) listState.scrollBy(overflow.toFloat())
            else listState.animateScrollBy(overflow.toFloat(), tween(VaultMotionTokens.searchFocus))
        }
    }

    // Keep progressive card widths adapted to the currently visible stack foreground (capped at 4
    // levels).
    val pinnedIdSet = remember(pinned) { pinned.map { it.id }.toSet() }
    val pinnedPositions =
        remember(pinned) { pinned.mapIndexed { index, document -> document.id to index }.toMap() }
    val frontStackIndex by
        remember(pinnedPositions, stackedMode, listState) {
            derivedStateOf {
                if (pinned.isEmpty()) 0
                else if (pinned.size <= VaultStackTokens.maxDepthLevels) pinned.lastIndex
                else {
                    val visible =
                        listState.layoutInfo.visibleItemsInfo.filter { it.key in pinnedIdSet }
                    val lastVisible = visible.maxOfOrNull { pinnedPositions[it.key] ?: 0 }
                    (lastVisible ?: (VaultStackTokens.maxDepthLevels - 1)).coerceIn(
                        VaultStackTokens.maxDepthLevels - 1,
                        pinned.lastIndex,
                    )
                }
            }
        }

    val searchCollections = remember(snapshot, query) { snapshot.searchCollections(query) }
    val searchDocs = remember(snapshot, query) { snapshot.searchDocuments(query) }
    val recentDocs =
        remember(snapshot) { snapshot.recentDocuments(limit = 3, excludePinned = true) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < 350.dp
        val insetStep = if (narrow) VaultStackTokens.insetStepNarrow else VaultStackTokens.insetStep

        Column(Modifier.fillMaxSize()) {
            VaultHeader(
                modifier = Modifier.pageHeaderPadding(padding),
                query = query,
                onQuery = { query = it },
                searchExpanded = searchExpanded,
                onSearchExpanded = {
                    if (it && !searchExpanded) {
                        browseIndex = walletListState.firstVisibleItemIndex
                        browseOffset = walletListState.firstVisibleItemScrollOffset
                    }
                    searchExpanded = it
                },
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("wallet-stack"),
                state = listState,
                contentPadding = pageBodyPadding(padding),
                verticalArrangement = Arrangement.Top,
            ) {
                if (query.isNotBlank()) {
                    item("results") {
                        SectionHeader(
                            "Search results",
                            "Across all documents and collections",
                            Modifier.padding(bottom = 12.dp),
                        )
                    }
                    items(searchCollections, key = { "collection-${it.id}" }) { collection ->
                        Box(Modifier.padding(bottom = 10.dp)) {
                            CollectionCard(
                                collection,
                                snapshot.documentCount(collection.id),
                                snapshot.children(collection.id).size,
                                true,
                                { onCollection(collection.id) },
                                { onCollection(collection.id) },
                            )
                        }
                    }
                    items(searchDocs, key = { "result-${it.id}" }) { doc ->
                        Box(Modifier.padding(bottom = 10.dp)) {
                            DocumentListItem(
                                doc,
                                snapshot.path(doc.parentCollectionId),
                                { onOpen(doc.id) },
                                { onActions(doc.id) },
                            )
                        }
                    }
                    if (searchCollections.isEmpty() && searchDocs.isEmpty()) {
                        item("no-results") {
                            EmptyState(
                                "Nothing here yet",
                                "Try a document title, tag or collection name.",
                                "Clear search",
                                { query = "" },
                                Symbol.Search,
                            )
                        }
                    }
                } else {
                    item("section") {
                        SectionHeader(
                            "Your wallet",
                            "${pinned.size} pinned ${if (pinned.size == 1) "document" else "documents"}",
                            Modifier.padding(bottom = 12.dp),
                        ) {
                            if (pinned.size > 1) {
                                TextButton({
                                    editing = !editing
                                    if (!editing) draft = null
                                    expandedId = null
                                }) {
                                    Text(
                                        if (editing) "Done" else "Edit order",
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    if (pinned.isEmpty()) {
                        item("empty") {
                            EmptyState(
                                "Keep the important ones close",
                                "Pin a document from your Library to make it part of your everyday wallet.",
                                "Explore Library",
                                onLibrary,
                            )
                        }
                    } else {
                        itemsIndexed(pinned, key = { _, doc -> doc.id }) { index, doc ->
                            val depthFromFront =
                                if (!stackedMode) 0
                                else
                                    (frontStackIndex - index).coerceIn(
                                        0,
                                        VaultStackTokens.maxDepthLevels - 1,
                                    )
                            val targetInset = insetStep * depthFromFront
                            val isExpanded = expandedId == doc.id
                            val isDragging = dragging == doc.id
                            val cardZ =
                                when {
                                    isDragging -> pinned.size + 2f
                                    isExpanded -> pinned.size + 1f
                                    else -> index.toFloat()
                                }

                            WalletCardStack(
                                document = doc,
                                collectionName =
                                    snapshot.collection(doc.parentCollectionId)?.name.orEmpty(),
                                expanded = isExpanded,
                                dimmed = expandedId != null && !isExpanded,
                                stacked = stackedMode,
                                first = index == 0,
                                last = index == pinned.lastIndex,
                                widthInset = targetInset,
                                dragging = isDragging,
                                onClick = {
                                    if (!editing) {
                                        settledId = null
                                        expandedId = if (isExpanded) null else doc.id
                                    }
                                },
                                onOpen = { onOpen(doc.id) },
                                onActions = { onActions(doc.id) },
                                onDetails = { onDetails(doc.id) },
                                onExpandedSettled = {
                                    if (expandedId == doc.id) settledId = doc.id
                                },
                                modifier =
                                    Modifier.then(if (editing) Modifier.animateItem() else Modifier)
                                        .zIndex(cardZ)
                                        .graphicsLayer {
                                            translationY = if (isDragging) dragOffset else 0f
                                        },
                                reorder =
                                    if (editing)
                                        ({
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.End,
                                            ) {
                                                Text(
                                                    if (isDragging) "Reordering"
                                                    else "Hold to reorder",
                                                    Modifier.weight(1f)
                                                        .heightIn(min = VaultSize.touch)
                                                        .semantics {
                                                            contentDescription =
                                                                "Drag to reorder ${doc.title}"
                                                        }
                                                        .pointerInput(doc.id, editing) {
                                                            detectDragGesturesAfterLongPress(
                                                                onDragStart = {
                                                                    dragging = doc.id
                                                                    draft = pinned.map { it.id }
                                                                    val item =
                                                                        listState.layoutInfo
                                                                            .visibleItemsInfo
                                                                            .firstOrNull {
                                                                                it.key == doc.id
                                                                            }
                                                                    dragY =
                                                                        (item?.offset ?: 0) +
                                                                            (item?.size ?: 0) / 2f
                                                                    dragOffset = 0f
                                                                    haptic.performHapticFeedback(
                                                                        HapticFeedbackType.LongPress
                                                                    )
                                                                },
                                                                onDrag = { change, amount ->
                                                                    change.consume()
                                                                    dragY += amount.y
                                                                    target()
                                                                },
                                                                onDragEnd = {
                                                                    draft?.let {
                                                                        if (
                                                                            it !=
                                                                                storedPinned.map { d
                                                                                    ->
                                                                                    d.id
                                                                                }
                                                                        )
                                                                            onOrderCommit(it)
                                                                    }
                                                                    dragging = null
                                                                    dragOffset = 0f
                                                                    edge = 0f
                                                                },
                                                                onDragCancel = {
                                                                    dragging = null
                                                                    draft = null
                                                                    dragOffset = 0f
                                                                    edge = 0f
                                                                },
                                                            )
                                                        }
                                                        .padding(vertical = 12.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                                VaultIconButton(
                                                    Symbol.Up,
                                                    "Move ${doc.title} earlier",
                                                    { onReorder(doc.id, -1) },
                                                    enabled = index > 0,
                                                )
                                                VaultIconButton(
                                                    Symbol.Down,
                                                    "Move ${doc.title} later",
                                                    { onReorder(doc.id, 1) },
                                                    enabled = index < pinned.lastIndex,
                                                )
                                            }
                                        })
                                    else null,
                            )
                        }
                    }

                    if (recentDocs.isNotEmpty()) {
                        item("recent-header") {
                            SectionHeader(
                                "Recently added",
                                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
                            ) {
                                TextButton(onLibrary) {
                                    Text("View all", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        items(recentDocs, key = { "recent-${it.id}" }) { doc ->
                            RecentlyAddedRow(
                                document = doc,
                                collectionName =
                                    snapshot.collection(doc.parentCollectionId)?.name.orEmpty(),
                                onOpen = { onOpen(doc.id) },
                                onActions = { onActions(doc.id) },
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }

                    item("footnote") {
                        Column(
                            Modifier.padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "Just what you need, when you need it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PrototypeNotice()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Layered card stack item: each rear card exposes its readable header strip while progressive
 * horizontal insets and upward/ambient shadows establish physical card separation.
 */
@Composable
fun WalletCardStack(
    document: Document,
    collectionName: String,
    expanded: Boolean,
    dimmed: Boolean,
    stacked: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
    onDetails: () -> Unit = onActions,
    onExpandedSettled: () -> Unit = {},
    widthInset: Dp = 0.dp,
    dragging: Boolean = false,
    reorder: (@Composable () -> Unit)? = null,
) {
    val reduced = LocalReducedMotion.current
    val duration =
        if (reduced) 0
        else if (expanded) VaultMotionTokens.cardExpand else VaultMotionTokens.cardCollapse

    val animatedInset by
        animateDpAsState(
            targetValue = if (expanded || !stacked) 0.dp else widthInset,
            animationSpec = VaultMotionTokens.tweenSpec(duration, reduced),
            label = "progressive card width",
        )
    val overlap by
        animateDpAsState(
            targetValue =
                if (stacked && !expanded && !last) VaultStackTokens.collapsedOverlap else 0.dp,
            animationSpec = VaultMotionTokens.tweenSpec(duration, reduced),
            label = "wallet stack overlap",
        )
    val separatedGap by
        animateDpAsState(
            targetValue =
                if ((!stacked || expanded) && !last) VaultStackTokens.separatedSpacing else 0.dp,
            animationSpec = VaultMotionTokens.tweenSpec(duration, reduced),
            label = "wallet separated gap",
        )

    WalletDocumentCard(
        document = document,
        collectionName = collectionName,
        expanded = expanded,
        onClick = onClick,
        onOpen = onOpen,
        onActions = onActions,
        onDetails = onDetails,
        onExpandedSettled = onExpandedSettled,
        stacked = stacked,
        isFront = last || !stacked,
        hasCardBehind = !first,
        dragging = dragging,
        modifier =
            modifier
                .padding(horizontal = animatedInset.coerceAtLeast(0.dp))
                .padding(bottom = separatedGap.coerceAtLeast(0.dp))
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val exposed =
                        if (stacked && !last) {
                            (placeable.height - overlap.coerceAtLeast(0.dp).roundToPx())
                                .coerceAtLeast(VaultStackTokens.exposedMinHeight.roundToPx())
                        } else {
                            placeable.height
                        }
                    layout(placeable.width, exposed) { placeable.placeRelative(0, 0) }
                },
        reorder = reorder,
    )
}
