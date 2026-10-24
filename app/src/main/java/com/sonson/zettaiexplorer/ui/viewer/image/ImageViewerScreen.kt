package com.sonson.zettaiexplorer.ui.viewer.image

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import java.io.File

/**
 * Full-screen viewer: swipe between [entries] (the images/GIFs of the folder, in list order), pinch or double-tap to zoom,
 * single tap shows or hides the top bar. Stateless: the list comes from the explorer.
 */
@Composable
fun ImageViewerScreen(entries: List<FileEntry>, startPath: String, onBack: () -> Unit) {
    // The folder may be reloaded under us (e.g. refresh): leave if there is nothing left to show.
    LaunchedEffect(entries.isEmpty()) { if (entries.isEmpty()) onBack() }
    if (entries.isEmpty()) return

    val startIndex = entries.indexOfFirst { it.path == startPath }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = startIndex) { entries.size }
    var chromeVisible by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { entries[it].path },
            beyondViewportPageCount = 1,
        ) { page ->
            val entry = entries[page]
            ZoomableImage(
                file = File(entry.path),
                contentDescription = entry.name,
                onTap = { chromeVisible = !chromeVisible },
            )
        }
        if (chromeVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_up),
                        tint = Color.White,
                    )
                }
                Text(
                    text = entries[pagerState.currentPage].name,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.viewer_position, pagerState.currentPage + 1, entries.size),
                    color = Color.White,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        }
    }
}
