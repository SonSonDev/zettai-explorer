package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    ComicLibraryContent(state, onOpen, onOpenSettings, viewModel::setSort, viewModel::refresh, onBack)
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
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.comic_library_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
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
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                ComicLibraryState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                ComicLibraryState.Failed -> Message(R.string.comic_library_error, R.string.audio_retry, onRetry)
                is ComicLibraryState.Content ->
                    if (state.comics.isEmpty()) {
                        Message(R.string.comic_library_empty, R.string.audio_open_settings, onOpenSettings)
                    } else {
                        Wall(state, onOpen)
                    }
            }
        }
    }
}

@Composable
private fun Wall(state: ComicLibraryState.Content, onOpen: (String) -> Unit) {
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
                            Cell(comic, state.progress[comic.path], Modifier.width(108.dp), onOpen)
                        }
                    }
                }
            }
            item(key = "all", span = { GridItemSpan(maxLineSpan) }) { Heading(R.string.comic_all) }
        }
        items(state.comics, key = { it.path }) { comic -> Cell(comic, state.progress[comic.path], Modifier, onOpen) }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

/** A cover and its title; a line under the cover says how far an open comic was read, a mark that it is finished. */
@Composable
private fun Cell(comic: IndexedComic, progress: ComicProgress?, modifier: Modifier, onOpen: (String) -> Unit) {
    val readState = when {
        progress == null -> stringResource(R.string.comic_unread)
        progress.finished -> stringResource(R.string.comic_read)
        else -> stringResource(R.string.comic_in_progress, progress.page + 1, progress.pageCount)
    }
    Column(modifier.clickable(role = Role.Button) { onOpen(comic.path) }.semantics { stateDescription = readState }) {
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
