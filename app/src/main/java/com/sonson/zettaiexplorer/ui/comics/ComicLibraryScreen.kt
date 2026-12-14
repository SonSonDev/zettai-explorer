package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.clickable
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.browser.TagDialog
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.InputChip
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.combinedClickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.comic.ComicCover
import com.sonson.zettaiexplorer.domain.ComicProgress
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

/** A usual comic page, the shape of every cell. */
private const val CoverAspect = 0.7f

@Composable
fun ComicLibraryScreen(viewModel: ComicLibraryViewModel, onOpen: (String) -> Unit, onOpenSettings: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    var sheet by rememberSaveable { mutableStateOf(Sheet.None) }
    val content = state as? ComicLibraryState.Content
    BackHandler(enabled = content?.selecting == true) { viewModel.clearSelection() }
    ComicLibraryContent(
        state = state,
        onOpen = onOpen,
        onOpenSettings = onOpenSettings,
        onSort = viewModel::setSort,
        onRetry = viewModel::refresh,
        onBack = onBack,
        onToggleSelect = viewModel::toggleSelection,
        onSelectAll = viewModel::selectAll,
        onClearSelection = viewModel::clearSelection,
        onTag = {
            viewModel.loadFileTags()
            sheet = Sheet.Tag
        },
        onFilter = { sheet = Sheet.Filter },
        onToggleFilter = viewModel::toggleFilter,
    )
    if (content != null && sheet == Sheet.Tag && content.selecting) {
        TagDialog(
            allTags = content.allTags,
            checkOf = { tag ->
                when (content.carrying(tag)) {
                    0 -> ToggleableState.Off
                    content.selection.size -> ToggleableState.On
                    else -> ToggleableState.Indeterminate
                }
            },
            onToggle = viewModel::toggleTag,
            onCreate = viewModel::createTag,
            onDone = {
                sheet = Sheet.None
                viewModel.clearSelection()
            },
            selectedCount = content.selection.size,
            carrying = content::carrying,
            header = { fileTags(content, viewModel::takeFileTags, viewModel::createTag) },
        )
    }
    if (content != null && sheet == Sheet.Filter) {
        val counts = content.libraryTags
        TagDialog(
            allTags = counts.keys.sortedBy { it.lowercase() },
            checkOf = { if (it in content.filter) ToggleableState.On else ToggleableState.Off },
            onToggle = viewModel::toggleFilter,
            onCreate = {},
            onDone = { sheet = Sheet.None },
            title = R.string.comic_filter_title,
            canMake = false,
            note = { counts[it]?.toString() },
        )
    }
}

private enum class Sheet { None, Tag, Filter }

/** What the picked comics' files write about themselves and they do not carry yet: all at once, or one by one for a single comic. */
private fun LazyListScope.fileTags(content: ComicLibraryState.Content, onTakeAll: () -> Unit, onTake: (String) -> Unit) {
    val offered = content.offered
    if (offered.isEmpty()) return
    item(key = "file-tags") {
        val count = offered.values.sumOf { it.size }
        TextButton(onClick = onTakeAll, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(pluralStringResource(R.plurals.comic_take_file_tags, count, count))
        }
    }
    if (content.selection.size == 1) {
        rowItems(offered.values.single(), key = { "file:$it" }) { tag ->
            Text(
                stringResource(R.string.comic_file_tag, tag),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onTake(tag) }.padding(horizontal = 32.dp, vertical = 14.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComicLibraryContent(
    state: ComicLibraryState,
    onOpen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSort: (ComicSort) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onToggleSelect: (String) -> Unit = {},
    onSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onTag: () -> Unit = {},
    onFilter: () -> Unit = {},
    onToggleFilter: (String) -> Unit = {},
) {
    val content = state as? ComicLibraryState.Content
    Scaffold(
        bottomBar = {
            if (content?.selecting == true) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                    PrimaryButton(onClick = onTag) { Text(stringResource(R.string.tags_title)) }
                }
            }
        },
        topBar = {
            if (content?.selecting == true) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, content.selection.size, content.selection.size), maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                    actions = { TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) } },
                )
            } else TopAppBar(
                title = { Text(stringResource(R.string.comic_library_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    if (content != null && (content.filter.isNotEmpty() || content.libraryTags.isNotEmpty())) {
                        TextButton(onClick = onFilter) { Text(stringResource(R.string.comic_filter)) }
                    }
                    if (state is ComicLibraryState.Content) {
                        // One button that says the order in use and switches to the other.
                        val byName = state.sort == ComicSort.Name
                        TextButton(onClick = { onSort(if (byName) ComicSort.Date else ComicSort.Name) }) {
                            Text(stringResource(if (byName) R.string.sort_name else R.string.sort_modified))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (content != null && content.filter.isNotEmpty()) FilterRow(content.filter, onToggleFilter)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    ComicLibraryState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    ComicLibraryState.Failed -> Message(R.string.comic_library_error, R.string.audio_retry, onRetry)
                    is ComicLibraryState.Content ->
                        if (state.all.isEmpty()) {
                            Message(R.string.comic_library_empty, R.string.audio_open_settings, onOpenSettings)
                        } else {
                            Wall(state, onOpen, onToggleSelect)
                        }
                }
            }
        }
    }
}

/** The tags the wall is narrowed by; a tap on one lets it go. */
@Composable
private fun FilterRow(filter: Set<String>, onRemove: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filter.forEach { tag ->
            InputChip(
                selected = true,
                onClick = { onRemove(tag) },
                label = { Text(tag) },
                trailingIcon = { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.comic_filter_remove), modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun Wall(state: ComicLibraryState.Content, onOpen: (String) -> Unit, onToggleSelect: (String) -> Unit) {
    // While selecting, a tap picks or drops; a long press starts.
    val onClick: (String) -> Unit = { if (state.selecting) onToggleSelect(it) else onOpen(it) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 108.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (state.toContinue.isNotEmpty()) {
            item(key = "continue", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading(R.string.comic_continue)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowItems(state.toContinue, key = { it.path }) { comic ->
                            Cell(comic, state.progress[comic.path], comic.path in state.selection, Modifier.width(108.dp), onClick, onToggleSelect)
                        }
                    }
                }
            }
            item(key = "all", span = { GridItemSpan(maxLineSpan) }) { Heading(R.string.comic_all) }
        }
        items(state.comics, key = { it.path }) { comic -> Cell(comic, state.progress[comic.path], comic.path in state.selection, Modifier, onClick, onToggleSelect) }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

/** A cover and its title; a line under the cover says how far an open comic was read, a mark that it is finished. */
@Composable
private fun Cell(
    comic: IndexedComic,
    progress: ComicProgress?,
    picked: Boolean,
    modifier: Modifier,
    onClick: (String) -> Unit,
    onLongClick: (String) -> Unit,
) {
    val readState = when {
        progress == null -> stringResource(R.string.comic_unread)
        progress.finished -> stringResource(R.string.comic_read)
        else -> stringResource(R.string.comic_in_progress, progress.page + 1, progress.pageCount)
    }
    Column(
        modifier
            .combinedClickable(role = Role.Button, onLongClick = { onLongClick(comic.path) }) { onClick(comic.path) }
            .semantics {
                stateDescription = readState
                selected = picked
            },
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(CoverAspect).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            // The icon stays under the cover while it loads, and alone when there is none.
            Icon(Glyphs.Book, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            AsyncImage(
                model = ComicCover(comic.path, comic.modifiedMillis, comic.sizeBytes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (picked) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)))
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).background(MaterialTheme.colorScheme.surface, CircleShape).size(24.dp),
                )
            }
            if (progress?.finished == true) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(MaterialTheme.colorScheme.primary).padding(2.dp).size(16.dp),
                )
            } else if (progress != null) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.surface)) {
                    Box(Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        Text(
            comic.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Message(text: Int, action: Int, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Glyphs.Book, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        TextButton(onClick = onAction) { Text(stringResource(action)) }
    }
}

@Preview
@Composable
private fun ComicLibraryPreview() {
    ZettaiExplorerTheme {
        ComicLibraryContent(
            ComicLibraryState.Content(listOf(IndexedComic("/s/Saga 1.cbz", 1, 0), IndexedComic("/s/Saga 2.cbz", 1, 0)), ComicSort.Name),
            {}, {}, {}, {}, {},
        )
    }
}
