package com.vault.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.core.designsystem.components.*
import com.vault.core.designsystem.tokens.VaultRadius
import com.vault.core.designsystem.tokens.VaultSize
import com.vault.core.model.*

/** One screen for every hierarchy level, including user-created collections. */
@Composable
fun LibraryScreen(
    snapshot: VaultSnapshot,
    parentId: String?,
    padding: PaddingValues,
    onCollection: (String?) -> Unit,
    onOpen: (String) -> Unit,
    onDocumentActions: (String) -> Unit,
    onCollectionActions: (String) -> Unit,
    onLayout: (LibraryLayout) -> Unit,
    onCreate: () -> Unit,
    onSort: (LibrarySort) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    val sortByName = snapshot.preferences.sort == LibrarySort.Name
    var searchExpanded by remember { mutableStateOf(false) }
    val browseState = rememberLazyGridState()
    val searchState = rememberLazyGridState()
    val gridState = if (query.isBlank()) browseState else searchState
    var browseIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var browseOffset by rememberSaveable { mutableIntStateOf(0) }
    val keyboardClosed = WindowInsets.ime.getBottom(LocalDensity.current) == 0
    LaunchedEffect(searchExpanded, keyboardClosed, query.isBlank()) {
        val index = browseIndex
        if (!searchExpanded && keyboardClosed && query.isBlank() && index != null) {
            browseState.scrollToItem(index, browseOffset)
            browseIndex = null
        }
    }
    val layout = snapshot.preferences.libraryLayout
    val list = layout == LibraryLayout.List || LocalDensity.current.fontScale > 1.3f
    val parent = snapshot.collection(parentId)
    val ancestors = remember(snapshot, parentId) { snapshot.ancestors(parentId) }
    val parentPath =
        remember(snapshot, parent?.parentCollectionId) {
            parent?.let { snapshot.path(it.parentCollectionId).ifBlank { "Top-level collection" } }
        }
    val collections =
        remember(snapshot, parentId, query, sortByName) {
            (if (query.isNotBlank()) snapshot.searchCollections(query)
                else snapshot.children(parentId))
                .let { if (sortByName) it.sortedBy { c -> c.name.lowercase() } else it }
        }
    val docs =
        remember(snapshot, parentId, query, sortByName) {
            (if (query.isNotBlank()) snapshot.searchDocuments(query)
                else if (parentId != null) snapshot.documentsIn(parentId) else emptyList())
                .let { if (sortByName) it.sortedBy { d -> d.title.lowercase() } else it }
        }
    val totalDocCount =
        remember(snapshot, parentId) {
            if (parentId == null) snapshot.documents.size else snapshot.documentCount(parentId)
        }

    Column(Modifier.fillMaxSize()) {
        VaultHeader(
            modifier = Modifier.pageHeaderPadding(padding),
            title = parent?.name ?: "Vault.",
            subtitle =
                if (parent == null) "Your essentials. Close at hand." else parentPath.orEmpty(),
            query = query,
            onQuery = { query = it },
            searchExpanded = searchExpanded,
            onSearchExpanded = {
                if (it && !searchExpanded) {
                    browseIndex = browseState.firstVisibleItemIndex
                    browseOffset = browseState.firstVisibleItemScrollOffset
                }
                searchExpanded = it
            },
            onBack = parent?.let { { onCollection(it.parentCollectionId) } },
        )
        LazyVerticalGrid(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("library-browser"),
            columns = if (list) GridCells.Fixed(1) else GridCells.Adaptive(152.dp),
            state = gridState,
            contentPadding = pageBodyPadding(padding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (parent != null) {
                item("breadcrumbs", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { BreadcrumbNavigation(ancestors, onCollection) }
                        VaultIconButton(
                            Symbol.More,
                            "Collection actions",
                            { onCollectionActions(parent.id) },
                        )
                    }
                }
            }
            item("tools", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        if (parent == null && query.isBlank())
                            Text(
                                "Library",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.semantics { heading() },
                            )
                        Text(
                            if (query.isNotBlank()) "${collections.size + docs.size} results"
                            else
                                "${collections.size} ${if (collections.size == 1) "collection" else "collections"} · $totalDocCount ${if (totalDocCount == 1) "document" else "documents"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        Modifier.heightIn(min = VaultSize.touch)
                            .clip(RoundedCornerShape(VaultRadius.pill))
                            .clickable {
                                onSort(if (sortByName) LibrarySort.Custom else LibrarySort.Name)
                            }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            Modifier.clip(RoundedCornerShape(VaultRadius.pill))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VaultSymbol(
                                Symbol.Sort,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                if (sortByName) "A–Z" else "Custom",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Box(
                        Modifier.sizeIn(minWidth = VaultSize.touch, minHeight = VaultSize.touch)
                            .clip(RoundedCornerShape(VaultRadius.pill))
                            .clickable {
                                onLayout(
                                    if (layout == LibraryLayout.Grid) LibraryLayout.List
                                    else LibraryLayout.Grid
                                )
                            }
                            .semantics {
                                contentDescription =
                                    if (list) "Switch to grid view" else "Switch to list view"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.clip(RoundedCornerShape(VaultRadius.pill))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(9.dp)
                        ) {
                            VaultSymbol(
                                if (list) Symbol.Grid else Symbol.List,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            items(collections, key = { "collection-${it.id}" }) { collection ->
                CollectionCard(
                    collection,
                    snapshot.documentCount(collection.id),
                    snapshot.children(collection.id).size,
                    list,
                    {
                        query = ""
                        onCollection(collection.id)
                    },
                    { onCollectionActions(collection.id) },
                )
            }

            if (docs.isNotEmpty()) {
                item("documents-label", span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader("Documents", modifier = Modifier.padding(top = 6.dp))
                }
            }
            items(docs, key = { "document-${it.id}" }) { doc ->
                if (list) {
                    DocumentListItem(
                        doc,
                        snapshot.path(doc.parentCollectionId),
                        { onOpen(doc.id) },
                        { onDocumentActions(doc.id) },
                    )
                } else {
                    DocumentGridItem(
                        doc,
                        snapshot.collection(doc.parentCollectionId)?.name.orEmpty(),
                        { onOpen(doc.id) },
                        { onDocumentActions(doc.id) },
                    )
                }
            }

            if (collections.isEmpty() && docs.isEmpty()) {
                item("empty", span = { GridItemSpan(maxLineSpan) }) {
                    if (query.isNotBlank()) {
                        EmptyState(
                            "No matches",
                            "Search across every document and collection.",
                            "Clear search",
                            { query = "" },
                            Symbol.Search,
                        )
                    } else {
                        EmptyState(
                            "Room for something new",
                            if (LocalDemoMode.current)
                                "Create a collection here, or use + to add a fictional sample PDF."
                            else "Create a collection here, or use + to import a PDF.",
                            "Create collection",
                            onCreate,
                            Symbol.Folder,
                        )
                    }
                }
            }

            item("notice", span = { GridItemSpan(maxLineSpan) }) {
                PrototypeNotice(Modifier.padding(top = 12.dp))
            }
        }
    }
}
