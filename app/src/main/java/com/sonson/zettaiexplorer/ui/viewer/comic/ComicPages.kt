package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.runtime.getValue
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.domain.screenIndexOf
import com.sonson.zettaiexplorer.ui.viewer.ZoomableStrip
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableBox
import kotlinx.coroutines.flow.filterNotNull

// The pages of the comic reader: one page per screen, facing pages, the strip, and what loads a page.

@Composable
internal fun PagedPages(
    viewModel: ComicViewModel,
    state: ComicState.Ready,
    page: Int,
    rightToLeft: Boolean,
    turn: ComicTurn,
    jump: Int?,
    onPage: (Int) -> Unit,
    onJumped: () -> Unit,
    onTap: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = page) { state.pageCount }
    val grab = remember { mutableFloatStateOf(0.5f) }
    // A curl needs the shape of the page, to fold the picture and not the black around it.
    LaunchedEffect(turn) { if (turn == ComicTurn.Curl) viewModel.loadAspects() }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect(onPage) }
    LaunchedEffect(jump) {
        if (jump != null) {
            pager.scrollToPage(jump)
            onJumped()
        }
    }
    HorizontalPager(state = pager, reverseLayout = rightToLeft, modifier = Modifier.fillMaxSize().trackGrab(grab), key = { it }) { index ->
        Box(Modifier.fillMaxSize().pageTurn(turn, pager, index, rightToLeft, grab) { viewModel.aspects.value[index] }) { Page(viewModel, index, onTap) }
    }
}

/** Facing pages: each screen holds one or two pages ([screens]), zoomed together, the first of a pair on the side the book opens. */
@Composable
internal fun DoublePages(
    viewModel: ComicViewModel,
    screens: List<List<Int>>,
    page: Int,
    rightToLeft: Boolean,
    turn: ComicTurn,
    jump: Int?,
    onPage: (Int) -> Unit,
    onJumped: () -> Unit,
    onTap: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = screenIndexOf(screens, page)) { screens.size }
    val grab = remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { onPage(screens[it].first()) } }
    LaunchedEffect(jump) {
        if (jump != null) {
            pager.scrollToPage(screenIndexOf(screens, jump))
            onJumped()
        }
    }
    HorizontalPager(state = pager, reverseLayout = rightToLeft, modifier = Modifier.fillMaxSize().trackGrab(grab), key = { it }) { screen ->
        val pages = screens[screen]
        if (turn == ComicTurn.Curl) {
            CurlSpread(viewModel, screens, screen, pager, rightToLeft, grab, onTap)
            return@HorizontalPager
        }
        Box(Modifier.fillMaxSize().pageTurn(turn, pager, screen, rightToLeft, grab) { viewModel.aspects.value[pages.first()] }) {
        ZoomableBox(onTap = onTap, doubleTapMillis = ComicDoubleTapMillis) { zoomed ->
            Row(zoomed.fillMaxSize()) {
                // Facing pages of a right-to-left book sit the other way round, and touch at the spine.
                val ordered = if (rightToLeft) pages.reversed() else pages
                val look = rememberDoubleLook(viewModel, rightToLeft)
                if (isLonePage(pages, look.aspects)) {
                    // A page alone lies on its side with a plain page beside it (nothing beside the cover), as in a book.
                    val half = Modifier.weight(1f).fillMaxHeight()
                    Half(viewModel, pages, rightSide = false, rightToLeft, look, half)
                    Half(viewModel, pages, rightSide = true, rightToLeft, look, half)
                } else {
                    ordered.forEachIndexed { position, index ->
                        val alignment = when {
                            pages.size == 1 -> Alignment.Center
                            position == 0 -> Alignment.CenterEnd
                            else -> Alignment.CenterStart
                        }
                        PageImage(viewModel, index, alignment, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        }
    }
}

/** All the pages one after the other, without a gap, downwards or [sideways]: zoomable as a whole. */
@Composable
internal fun StripPages(
    viewModel: ComicViewModel,
    state: ComicState.Ready,
    page: Int,
    jump: Int?,
    onPage: (Int) -> Unit,
    onJumped: () -> Unit,
    onTap: () -> Unit,
    sideways: Boolean,
    rightToLeft: Boolean,
) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = page)
    val aspects by viewModel.aspects.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.loadAspects() }
    LaunchedEffect(list) {
        snapshotFlow {
            when {
                list.layoutInfo.visibleItemsInfo.isEmpty() -> null
                // The end of the strip is the last page, even when the one above it still fills most of the screen.
                !list.canScrollForward -> state.pageCount - 1
                else -> list.firstVisibleItemIndex
            }
        }.filterNotNull().collect(onPage)
    }
    LaunchedEffect(jump) {
        if (jump != null) {
            list.scrollToItem(jump)
            onJumped()
        }
    }
    ZoomableStrip(
        listState = list,
        orientation = if (sideways) Orientation.Horizontal else Orientation.Vertical,
        modifier = Modifier.fillMaxSize(),
        reverseLayout = sideways && rightToLeft,
        spacing = 0.dp,
        onTap = onTap,
    ) {
        items(count = state.pageCount, key = { it }) { index -> StripPage(viewModel, index, aspects[index], sideways) }
    }
}

@Composable
private fun StripPage(viewModel: ComicViewModel, index: Int, aspect: Float?, sideways: Boolean) {
    // Sideways a page is as tall as the screen; downwards it is as wide.
    fun sized(ratio: Float) =
        if (sideways) Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true) else Modifier.fillMaxWidth().aspectRatio(ratio)
    val load by pageLoad(viewModel, index)
    when (val current = load) {
        is PageLoad.Ready -> Image(
            bitmap = current.bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.pdf_page_description, index + 1),
            contentScale = ContentScale.Fit,
            modifier = sized(current.bitmap.width.toFloat() / current.bitmap.height),
        )
        // A page's own shape once its header is read, a usual page's until then.
        else -> Box(sized(aspect ?: UsualPageAspect), contentAlignment = Alignment.Center) {
            if (current is PageLoad.Failed) {
                Text(stringResource(R.string.error_comic_page, index + 1), style = MaterialTheme.typography.bodyLarge)
            } else {
                CircularProgressIndicator()
            }
        }
    }
}

private const val UsualPageAspect = 0.7f

internal sealed interface PageLoad {
    data object Loading : PageLoad
    data class Ready(val bitmap: Bitmap) : PageLoad
    data object Failed : PageLoad
}

@Composable
internal fun pageLoad(viewModel: ComicViewModel, index: Int) = produceState<PageLoad>(PageLoad.Loading, viewModel, index) {
    value = viewModel.page(index)?.let { PageLoad.Ready(it) } ?: PageLoad.Failed
}

@Composable
internal fun Page(viewModel: ComicViewModel, index: Int, onTap: () -> Unit) {
    val load by pageLoad(viewModel, index)
    when (val current = load) {
        PageLoad.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        PageLoad.Failed -> Box(Modifier.fillMaxSize().clickable(onClick = onTap)) {
            Message(stringResource(R.string.error_comic_page, index + 1))
        }
        is PageLoad.Ready -> ZoomableBox(onTap = onTap, doubleTapMillis = ComicDoubleTapMillis) { zoomed ->
            Image(
                bitmap = current.bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.pdf_page_description, index + 1),
                contentScale = ContentScale.Fit,
                modifier = zoomed.fillMaxSize(),
            )
        }
    }
}

/** A page on its own, without gestures (the screen around it zooms): placed at [alignment] in its room. */
@Composable
internal fun PageImage(viewModel: ComicViewModel, index: Int, alignment: Alignment, modifier: Modifier) {
    val load by pageLoad(viewModel, index)
    Box(modifier, contentAlignment = Alignment.Center) {
        when (val current = load) {
            PageLoad.Loading -> CircularProgressIndicator()
            PageLoad.Failed -> Text(stringResource(R.string.error_comic_page, index + 1), style = MaterialTheme.typography.bodyLarge)
            is PageLoad.Ready -> Image(
                bitmap = current.bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.pdf_page_description, index + 1),
                contentScale = ContentScale.Fit,
                alignment = alignment,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
