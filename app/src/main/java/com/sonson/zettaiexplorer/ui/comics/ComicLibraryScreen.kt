package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.comic.ComicCover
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
                        Wall(state.comics, onOpen)
                    }
            }
        }
    }
}

@Composable
private fun Wall(comics: List<IndexedComic>, onOpen: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 108.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(comics, key = { it.path }) { comic ->
            Column(Modifier.clickable(role = Role.Button) { onOpen(comic.path) }) {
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
