package com.sonson.zettaiexplorer.ui.viewer.comic

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableBox
import com.sonson.zettaiexplorer.ui.viewer.media.findActivity
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Comic reader: one page per screen, swiped in the reading direction, each zoomable like a picture. A tap hides the bars and the
 * system's, the screen stays on, and the comic opens where it was left.
 */
@Composable
fun ComicScreen(name: String, viewModel: ComicViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    DisposableEffect(viewModel) {
        // A rotation disposes the screen too, and comes back to the same ViewModel.
        onDispose { if (context.findActivity()?.isChangingConfigurations != true) viewModel.close() }
    }
    when (val current = state) {
        is ComicState.Ready -> Reader(name, viewModel, current, onBack)
        else -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            TopBar(name = name, position = null, onBack = onBack)
            Box(Modifier.fillMaxSize()) {
                when (current) {
                    ComicState.Empty -> Message(stringResource(R.string.comic_empty))
                    ComicState.Failed -> Message(stringResource(R.string.error_comic))
                    else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable
private fun Reader(name: String, viewModel: ComicViewModel, state: ComicState.Ready, onBack: () -> Unit) {
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val rightToLeft = direction == ReadingDirection.RightToLeft
    val pager = rememberPagerState(initialPage = state.startPage) { state.pageCount }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    var draggedPage by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect(viewModel::onPage) }
    ScreenWhileReading(chromeVisible)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        HorizontalPager(state = pager, reverseLayout = rightToLeft, modifier = Modifier.fillMaxSize(), key = { it }) { index ->
            Page(viewModel, index, onTap = { chromeVisible = !chromeVisible })
        }
        AnimatedVisibility(chromeVisible, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            TopBar(
                name = name,
                position = stringResource(R.string.pdf_position, (draggedPage ?: pager.currentPage) + 1, state.pageCount),
                onBack = onBack,
            )
        }
        AnimatedVisibility(chromeVisible, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            val scope = rememberCoroutineScope()
            BottomBar(
                page = draggedPage ?: pager.currentPage,
                pageCount = state.pageCount,
                rightToLeft = rightToLeft,
                onDrag = { draggedPage = it },
                onDragEnd = {
                    val target = draggedPage ?: return@BottomBar
                    scope.launch {
                        pager.scrollToPage(target)
                        draggedPage = null
                    }
                },
                onToggleDirection = viewModel::toggleDirection,
            )
        }
    }
}

/** While a comic is read the screen stays on, and the system bars follow the reader's own; both are given back on leaving. */
@Composable
private fun ScreenWhileReading(chromeVisible: Boolean) {
    val view = LocalView.current
    val insets = remember(view) { view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) } }
    LaunchedEffect(insets, chromeVisible) {
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) insets?.show(WindowInsetsCompat.Type.systemBars()) else insets?.hide(WindowInsetsCompat.Type.systemBars())
    }
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            insets?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** Go to a page with the slider (mirrored for a right-to-left book) and switch the reading direction. */
@Composable
private fun BottomBar(
    page: Int,
    pageCount: Int,
    rightToLeft: Boolean,
    onDrag: (Int) -> Unit,
    onDragEnd: () -> Unit,
    onToggleDirection: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val description = stringResource(R.string.comic_go_to_page)
        CompositionLocalProvider(LocalLayoutDirection provides if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Slider(
                value = page.toFloat(),
                onValueChange = { onDrag(it.roundToInt()) },
                onValueChangeFinished = onDragEnd,
                valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                enabled = pageCount > 1,
                modifier = Modifier.weight(1f).semantics { contentDescription = description },
            )
        }
        TextButton(onClick = onToggleDirection) {
            Text(stringResource(if (rightToLeft) R.string.comic_right_to_left else R.string.comic_left_to_right))
        }
    }
}

private sealed interface PageLoad {
    data object Loading : PageLoad
    data class Ready(val bitmap: Bitmap) : PageLoad
    data object Failed : PageLoad
}

@Composable
private fun Page(viewModel: ComicViewModel, index: Int, onTap: () -> Unit) {
    val load by produceState<PageLoad>(PageLoad.Loading, viewModel, index) {
        value = viewModel.page(index)?.let { PageLoad.Ready(it) } ?: PageLoad.Failed
    }
    when (val current = load) {
        PageLoad.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        PageLoad.Failed -> Box(Modifier.fillMaxSize().clickable(onClick = onTap)) {
            Message(stringResource(R.string.error_comic_page, index + 1))
        }
        is PageLoad.Ready -> ZoomableBox(onTap = onTap) { zoomed ->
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
    Row(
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
