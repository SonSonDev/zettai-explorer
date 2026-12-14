package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableBox

/** Comic reader: one page per screen, swiped, each zoomable like a picture. */
@Composable
fun ComicScreen(name: String, viewModel: ComicViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ready = state as? ComicState.Ready
    val pager = rememberPagerState { ready?.pageCount ?: 0 }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        TopBar(
            name = name,
            position = ready?.let { stringResource(R.string.pdf_position, pager.currentPage + 1, it.pageCount) },
            onBack = onBack,
        )
        Box(Modifier.fillMaxSize()) {
            when (state) {
                ComicState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                ComicState.Empty -> Message(stringResource(R.string.comic_empty))
                ComicState.Failed -> Message(stringResource(R.string.error_comic))
                is ComicState.Ready -> Pages(viewModel, pager)
            }
        }
    }
}

@Composable
private fun Pages(viewModel: ComicViewModel, pager: PagerState) {
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { it }) { index -> Page(viewModel, index) }
}

private sealed interface PageLoad {
    data object Loading : PageLoad
    data class Ready(val bitmap: Bitmap) : PageLoad
    data object Failed : PageLoad
}

@Composable
private fun Page(viewModel: ComicViewModel, index: Int) {
    val load by produceState<PageLoad>(PageLoad.Loading, viewModel, index) {
        value = viewModel.page(index)?.let { PageLoad.Ready(it) } ?: PageLoad.Failed
    }
    when (val current = load) {
        PageLoad.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        PageLoad.Failed -> Message(stringResource(R.string.error_comic_page, index + 1))
        is PageLoad.Ready -> ZoomableBox(onTap = {}) { zoomed ->
            Image(
                bitmap = current.bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.pdf_page_description, index + 1),
                contentScale = ContentScale.Fit,
                modifier = zoomed.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun TopBar(name: String, position: String?, onBack: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
        }
        Text(
            text = name,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        if (position != null) {
            Text(position, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp))
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
