package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.domain.namespaceOfNone
import androidx.compose.material3.FilterChip
import com.sonson.zettaiexplorer.ui.browser.GroupTitle
import com.sonson.zettaiexplorer.ui.browser.TagChips
import com.sonson.zettaiexplorer.ui.library.SectionMenuButton
import com.sonson.zettaiexplorer.domain.ComicStatus
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListScope
import com.sonson.zettaiexplorer.ui.browser.styledTag
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.ui.browser.DeleteDialog
import com.sonson.zettaiexplorer.ui.browser.RenameDialog
import com.sonson.zettaiexplorer.domain.FileEntry
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalResources
import com.sonson.zettaiexplorer.ui.browser.TagDialog
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.InputChip
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
fun ComicLibraryScreen(
    viewModel: ComicLibraryViewModel,
    onOpen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    /** Several comics to rename: the batch rename page takes them. */
    onBatchRename: (List<FileEntry>) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    var sheet by rememberSaveable { mutableStateOf(Sheet.None) }
    val content = state as? ComicLibraryState.Content
    BackHandler(enabled = content?.selecting == true) { viewModel.clearSelection() }
    val snackbarHost = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            snackbarHost.showSnackbar(
                when (event) {
                    is ComicLibraryEvent.Trashed -> resources.getQuantityString(R.plurals.comic_library_trashed, event.count, event.count)
                    ComicLibraryEvent.RenameFailed -> resources.getString(R.string.rename_failed)
                },
            )
        }
    }
    ComicLibraryContent(
        state = state,
        onOpen = onOpen,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::refresh,
        onToggleSelect = viewModel::toggleSelection,
        onSelectAll = viewModel::selectAll,
        onClearSelection = viewModel::clearSelection,
        onTag = {
            viewModel.loadFileTags()
            sheet = Sheet.Tag
        },
        onToggleFilter = viewModel::toggleFilter,
        onRename = { if ((content?.selection?.size ?: 0) > 1) onBatchRename(viewModel.pickedEntries()) else viewModel.requestRename() },
        onDelete = viewModel::requestDelete,
        snackbarHost = snackbarHost,
    )
    content?.rename?.let { prompt ->
        RenameDialog(prompt, viewModel::setRenameText, viewModel::confirmRename, viewModel::dismissRename)
    }
    if (content?.confirmDelete == true) {
        DeleteDialog(content.selection.size, viewModel::confirmDelete, viewModel::dismissDelete, sizeBytes = viewModel.pickedSize())
    }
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
            tagged = content.tags.values,
            selectedCount = content.selection.size,
            carrying = content::carrying,
            fileTagCount = content.offered.values.flatten().distinct().size,
            fileTags = { fileTags(content, viewModel::takeFileTag) },
        )
    }
}

private enum class Sheet { None, Tag }

/** What the picked comics' files write about themselves and they do not carry yet: one tag at a time. */
private fun LazyListScope.fileTags(content: ComicLibraryState.Content, onTake: (String) -> Unit) {
    val offered = content.offered
    if (offered.isEmpty()) return
    item(key = "file-tags") {
        Column {
            TagChips {
                // With several comics a tag goes to those whose file proposes it, and the count says how many.
                val perTag = offered.values.flatten().groupingBy { it }.eachCount()
                // Tags already in use on other comics first (the most used first), with their number of uses; new ones after, alphabetical.
                val used = perTag.keys.associateWith(content::usedBy)
                val order = compareByDescending<String> { used.getValue(it) > 0 }.thenByDescending { used.getValue(it) }.thenBy { it.lowercase() }
                perTag.keys.sortedWith(order).forEach { tag ->
                    val known = used.getValue(tag) > 0
                    val several = if (content.selection.size > 1) " (${perTag.getValue(tag)})" else ""
                    val accent = MaterialTheme.colorScheme.primary
                    FilterChip(
                        selected = false,
                        onClick = { onTake(tag) },
                        // The number in the accent colour is how many comics carry the tag already; it is only there for a tag in use.
                        label = {
                            Text(
                                buildAnnotatedString {
                                    append(styledTag(tag, before = "+ ", after = several))
                                    if (known) withStyle(SpanStyle(color = accent)) { append(" · ${used.getValue(tag)}") }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComicLibraryContent(
    state: ComicLibraryState,
    onOpen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onToggleSelect: (String) -> Unit = {},
    onSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onTag: () -> Unit = {},
    onToggleFilter: (String) -> Unit = {},
    onRename: () -> Unit = {},
    onDelete: () -> Unit = {},
    snackbarHost: SnackbarHostState = SnackbarHostState(),
) {
    val content = state as? ComicLibraryState.Content
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            if (content?.selecting == true) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The destructive action sits alone on the far side, away from the frequent ones.
                    if (content.changeable) {
                        QuietButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (content.changeable) SecondaryButton(onClick = onRename) { Text(stringResource(R.string.action_rename)) }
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
                title = {
                    val status = content?.status ?: ComicStatus.All
                    Text(
                        stringResource(if (status == ComicStatus.All) R.string.comic_library_title else status.label()),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { SectionMenuButton() },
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
                        } else if (state.comics.isEmpty()) {
                            Text(stringResource(R.string.comic_none_here), Modifier.align(Alignment.Center).padding(32.dp), textAlign = TextAlign.Center)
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
                label = { Text(namespaceOfNone(tag)?.let { stringResource(R.string.tag_none_of, it) } ?: tag) },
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
        items(state.comics, key = { it.path }) { comic -> Cell(comic, state.progress[comic.path], comic.path in state.selection, state.selecting, Modifier, onClick, onToggleSelect) }
    }
}

/** A cover and its title; a line at the bottom of the cover says how far an open comic was read (nothing once it is finished). */
@Composable
private fun Cell(
    comic: IndexedComic,
    progress: ComicProgress?,
    picked: Boolean,
    /** A selection is going on: the covers that are not picked step back, so the picked ones stand out. */
    selecting: Boolean,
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
            Modifier.fillMaxWidth().aspectRatio(CoverAspect).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                // Drawn over the cover: a thick frame says "picked" without relying on colour alone (the others are dimmed too).
                .then(if (picked) Modifier.border(3.dp, MaterialTheme.colorScheme.primary) else Modifier),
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
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)))
            } else if (selecting) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
            }
            if (progress != null && !progress.finished) {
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
            modifier = Modifier.padding(top = 4.dp).alpha(if (selecting && !picked) 0.5f else 1f),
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
            {}, {}, {},
        )
    }
}
