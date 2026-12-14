package com.sonson.zettaiexplorer.ui.viewer.comic

import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalWindowInfo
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
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicLayout
import com.sonson.zettaiexplorer.domain.comicLayout
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.ui.viewer.ZoomableStrip
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableBox
import com.sonson.zettaiexplorer.ui.viewer.media.findActivity
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull

/**
 * Comic reader: one page per screen, swiped in the reading direction, or a vertical strip; both zoom. A tap hides the bars and
 * the system's, the screen stays on, and the comic opens where it was left.
 */
@Composable
fun ComicScreen(name: String, viewModel: ComicViewModel, onBack: () -> Unit, nextTitle: String? = null, onNext: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    DisposableEffect(viewModel) {
        // A rotation disposes the screen too, and comes back to the same ViewModel.
        onDispose { if (context.findActivity()?.isChangingConfigurations != true) viewModel.close() }
    }
    when (val current = state) {
        is ComicState.Ready -> Reader(name, viewModel, current, onBack, nextTitle, onNext)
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
private fun Reader(
    name: String,
    viewModel: ComicViewModel,
    state: ComicState.Ready,
    onBack: () -> Unit,
    nextTitle: String?,
    onNext: () -> Unit,
) {
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val scroll by viewModel.scroll.collectAsStateWithLifecycle()
    val landscapeChoice by viewModel.landscape.collectAsStateWithLifecycle()
    val window = LocalWindowInfo.current.containerSize
    val landscape = window.width > window.height
    val layout = comicLayout(scroll, landscapeChoice, landscape)
    val rightToLeft = direction == ReadingDirection.RightToLeft
    // The page on screen, shared by both layouts: switching from one to the other stays where one was.
    var page by rememberSaveable { mutableIntStateOf(state.startPage) }
    var jump by remember { mutableStateOf<Int?>(null) }
    var draggedPage by remember { mutableStateOf<Int?>(null) }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    val toggleChrome = { chromeVisible = !chromeVisible }

    LaunchedEffect(page) { viewModel.onPage(page) }
    ScreenWhileReading(chromeVisible)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        when (layout) {
            ComicLayout.Paged -> PagedPages(viewModel, state, page, rightToLeft, jump, { page = it }, { jump = null }, toggleChrome)
            ComicLayout.Vertical, ComicLayout.Sideways -> StripPages(
                viewModel, state, page, jump, { page = it }, { jump = null }, toggleChrome,
                sideways = layout == ComicLayout.Sideways,
                rightToLeft = rightToLeft,
            )
        }
        AnimatedVisibility(chromeVisible, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            TopBar(
                name = name,
                position = stringResource(R.string.pdf_position, (draggedPage ?: page) + 1, state.pageCount),
                onBack = onBack,
            )
        }
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
        // Offered on the last page, with or without the bars: reading is usually done with them hidden.
        if (nextTitle != null && page == state.pageCount - 1) {
            PrimaryButton(
                onClick = onNext,
                modifier = Modifier.padding(16.dp).then(if (chromeVisible) Modifier else Modifier.navigationBarsPadding()),
            ) { Text(stringResource(R.string.comic_next, nextTitle), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        AnimatedVisibility(chromeVisible, enter = fadeIn(), exit = fadeOut()) {
            BottomBar(
                page = draggedPage ?: page,
                pageCount = state.pageCount,
                layout = layout,
                landscapeChoice = landscapeChoice,
                rightToLeft = rightToLeft,
                onDrag = { draggedPage = it },
                onDragEnd = {
                    draggedPage?.let {
                        jump = it
                        page = it
                    }
                    draggedPage = null
                },
                onToggleScroll = viewModel::toggleScroll,
                onToggleDirection = viewModel::toggleDirection,
                onToggleLandscape = viewModel::toggleLandscape,
            )
        }
        }
    }
}

@Composable
private fun PagedPages(
    viewModel: ComicViewModel,
    state: ComicState.Ready,
    page: Int,
    rightToLeft: Boolean,
    jump: Int?,
    onPage: (Int) -> Unit,
    onJumped: () -> Unit,
    onTap: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = page) { state.pageCount }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect(onPage) }
    LaunchedEffect(jump) {
        if (jump != null) {
            pager.scrollToPage(jump)
            onJumped()
        }
    }
    HorizontalPager(state = pager, reverseLayout = rightToLeft, modifier = Modifier.fillMaxSize(), key = { it }) { index ->
        Page(viewModel, index, onTap)
    }
}

/** All the pages one after the other, without a gap, downwards or [sideways]: zoomable as a whole. */
@Composable
private fun StripPages(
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

/** Go to a page with the slider (mirrored for a right-to-left book), and switch the scroll and the reading direction. */
@Composable
private fun BottomBar(
    page: Int,
    pageCount: Int,
    layout: ComicLayout,
    landscapeChoice: ComicLandscape,
    rightToLeft: Boolean,
    onDrag: (Int) -> Unit,
    onDragEnd: () -> Unit,
    onToggleScroll: () -> Unit,
    onToggleDirection: () -> Unit,
    onToggleLandscape: () -> Unit,
) {
    // The vertical strip reads downwards: the direction only means something for pages that follow sideways.
    val directed = layout != ComicLayout.Vertical
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp),
    ) {
        val description = stringResource(R.string.comic_go_to_page)
        val sliderDirection = if (directed && rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides sliderDirection) {
            Slider(
                value = page.toFloat(),
                onValueChange = { onDrag(it.roundToInt()) },
                onValueChangeFinished = onDragEnd,
                valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                enabled = pageCount > 1,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            )
        }
        // One line when there is room (landscape), wrapped when there is not.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // The sideways strip replaces the portrait choice: its button would change nothing on screen.
            if (layout != ComicLayout.Sideways) {
                TextButton(onClick = onToggleScroll) {
                    Text(stringResource(if (layout == ComicLayout.Paged) R.string.comic_paged else R.string.comic_vertical))
                }
            }
            if (directed) {
                TextButton(onClick = onToggleDirection) {
                    Text(stringResource(if (rightToLeft) R.string.comic_right_to_left else R.string.comic_left_to_right))
                }
            }
            TextButton(onClick = onToggleLandscape) {
                Text(
                    stringResource(
                        if (landscapeChoice == ComicLandscape.Strip) R.string.comic_landscape_strip else R.string.comic_landscape_same,
                    ),
                )
            }
        }
    }
}

private sealed interface PageLoad {
    data object Loading : PageLoad
    data class Ready(val bitmap: Bitmap) : PageLoad
    data object Failed : PageLoad
}

@Composable
private fun pageLoad(viewModel: ComicViewModel, index: Int) = produceState<PageLoad>(PageLoad.Loading, viewModel, index) {
    value = viewModel.page(index)?.let { PageLoad.Ready(it) } ?: PageLoad.Failed
}

@Composable
private fun Page(viewModel: ComicViewModel, index: Int, onTap: () -> Unit) {
    val load by pageLoad(viewModel, index)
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
