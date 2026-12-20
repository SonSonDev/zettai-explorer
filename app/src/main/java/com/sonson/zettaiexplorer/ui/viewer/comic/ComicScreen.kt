package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.sonson.zettaiexplorer.data.comic.PageRemovalFailure
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.sonson.zettaiexplorer.ui.theme.ControlledSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sonson.zettaiexplorer.domain.ComicLayout
import com.sonson.zettaiexplorer.domain.comicLayout
import com.sonson.zettaiexplorer.domain.comicReading
import com.sonson.zettaiexplorer.domain.comicScreens
import com.sonson.zettaiexplorer.domain.isSpread
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.ui.viewer.media.findActivity
import kotlin.math.roundToInt

/**
 * Comic reader: one page per screen, swiped in the reading direction, or a vertical strip; both zoom. A tap hides the bars and
 * the system's, the screen stays on, and the comic opens where it was left.
 */
@Composable
fun ComicScreen(
    name: String,
    viewModel: ComicViewModel,
    onBack: () -> Unit,
    nextTitle: String? = null,
    onNext: () -> Unit = {},
    /** Whether pages can be taken out of the file (not for a comic of the vault: the old file would go to the trash in clear). */
    canRemovePages: Boolean = true,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    DisposableEffect(viewModel) {
        // A rotation disposes the screen too, and comes back to the same ViewModel.
        onDispose { if (context.findActivity()?.isChangingConfigurations != true) viewModel.close() }
    }
    val failure by viewModel.removalFailure.collectAsStateWithLifecycle()
    failure?.let { reason ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRemovalFailure,
            title = { Text(stringResource(R.string.comic_pages_remove_failed)) },
            text = {
                Text(
                    stringResource(
                        if (reason == PageRemovalFailure.NoSpace) R.string.comic_pages_remove_no_space else R.string.comic_pages_remove_failed_body,
                    ),
                )
            },
            confirmButton = { QuietButton(onClick = viewModel::dismissRemovalFailure) { Text(stringResource(R.string.comic_pages_remove_ok)) } },
        )
    }
    when (val current = state) {
        is ComicState.Ready -> Reader(name, viewModel, current, onBack, nextTitle, onNext, canRemovePages)
        else -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            TopBar(name = name, position = null, onBack = onBack)
            Box(Modifier.fillMaxSize()) {
                when (current) {
                    ComicState.Empty -> Message(stringResource(R.string.comic_empty))
                    ComicState.Failed -> Message(stringResource(R.string.error_comic))
                    ComicState.Missing -> Message(stringResource(R.string.error_comic_missing))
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
    canRemovePages: Boolean,
) {
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val scroll by viewModel.scroll.collectAsStateWithLifecycle()
    val landscapeChoice by viewModel.landscape.collectAsStateWithLifecycle()
    val window = LocalWindowInfo.current.containerSize
    val landscape = window.width > window.height
    val pagesChoice by viewModel.pages.collectAsStateWithLifecycle()
    val turn by viewModel.turn.collectAsStateWithLifecycle()
    val firstAlone by viewModel.firstAlone.collectAsStateWithLifecycle()
    val lone by viewModel.lone.collectAsStateWithLifecycle()
    val overrides by viewModel.overrides.collectAsStateWithLifecycle()
    val aspects by viewModel.aspects.collectAsStateWithLifecycle()
    val layout = comicLayout(scroll, landscapeChoice, landscape, pagesChoice)
    // Facing pages depend on the shape of every page: until they are known the pages are shown one by one, where one is.
    val shapesKnown = aspects.size >= state.pageCount
    LaunchedEffect(layout) { if (layout == ComicLayout.Double) viewModel.loadAspects() }
    val screens = remember(state.pageCount, aspects, firstAlone, lone, layout) {
        if (layout == ComicLayout.Double && shapesKnown) comicScreens(state.pageCount, aspects, firstAlone, lone) else emptyList()
    }
    val rightToLeft = direction == ReadingDirection.RightToLeft
    // The page on screen, shared by both layouts: switching from one to the other stays where one was.
    var page by rememberSaveable { mutableIntStateOf(state.startPage) }
    var jump by remember { mutableStateOf<Int?>(null) }
    var draggedPage by remember { mutableStateOf<Int?>(null) }
    // The bars start hidden: a comic opens on its page alone.
    var chromeVisible by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf(false) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var askRemove by rememberSaveable { mutableStateOf(false) }
    // The bars and the panel go together: a tap on the page hides both, and Back closes the panel first.
    val toggleChrome = {
        chromeVisible = !chromeVisible
        panel = false
    }
    BackHandler(enabled = panel) { panel = false }
    BackHandler(enabled = grid) { grid = false }
    // On a wide-and-short screen the panel sits on the side, so that it does not hide the page's height.
    val side = panel && chromeVisible && landscape
    val clear = if (side) Modifier.padding(end = SidePanelWidth) else Modifier
    val reading = comicReading(layout, direction)
    val panelState = ComicPanelState(
        layout = layout,
        reading = reading,
        landscape = landscapeChoice,
        pages = pagesChoice,
        turn = turn,
        firstAlone = firstAlone,
        markable = screens.firstOrNull { page in it }.orEmpty().filter { !isSpread(aspects[it]) },
        alone = lone,
        side = overrides.side,
        fill = overrides.fill,
        hasOwnReading = overrides.hasReadingChoices,
        // Two pages on screen would leave "this page" ambiguous: the grid does that.
        removablePage = if (!canRemovePages || state.pageCount < 2) null else if (layout == ComicLayout.Double) screens.firstOrNull { page in it }?.singleOrNull() else page,
        // The page on screen, when it is alone: it can lie on a side of its own.
        pageAlone = screens.firstOrNull { page in it }?.singleOrNull()?.takeIf { !isSpread(aspects[it]) },
        pageSide = overrides.pageSides,
    )
    val panelActions = ComicPanelActions(
        onReading = viewModel::chooseReading,
        onLandscape = viewModel::setLandscape,
        onPages = viewModel::setPages,
        onTurn = viewModel::setTurn,
        onFirstAlone = viewModel::setFirstAlone,
        onAlone = viewModel::setLone,
        onSide = viewModel::setSide,
        onFill = viewModel::setFill,
        onUseDefaults = viewModel::useDefaultReading,
        onPageSide = viewModel::setPageSide,
        onRemovePage = { askRemove = true },
    )

    LaunchedEffect(page) { viewModel.onPage(page) }
    ScreenWhileReading(chromeVisible)
    val removable = panelState.removablePage
    if (askRemove && removable != null) {
        AlertDialog(
            onDismissRequest = { askRemove = false },
            title = { Text(stringResource(R.string.comic_remove_page_title, removable + 1)) },
            text = { Text(stringResource(if (viewModel.removalIsFinal) R.string.comic_pages_remove_body_vault else R.string.comic_pages_remove_body)) },
            confirmButton = {
                DangerButton(onClick = {
                    askRemove = false
                    panel = false
                    viewModel.removePages(setOf(removable))
                }) { Text(stringResource(R.string.comic_pages_remove_confirm)) }
            },
            dismissButton = { QuietButton(onClick = { askRemove = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        when (layout) {
            ComicLayout.Paged -> PagedPages(viewModel, state, page, rightToLeft, turn, jump, { page = it }, { jump = null }, toggleChrome)
            ComicLayout.Double ->
                if (shapesKnown) {
                    key(firstAlone, lone) {
                        DoublePages(viewModel, screens, page, rightToLeft, turn, jump, { page = it }, { jump = null }, toggleChrome)
                    }
                } else {
                    // Facing pages depend on the shape of every page: showing one page meanwhile made the screen jump.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(32.dp)) }
                }
            ComicLayout.Vertical, ComicLayout.Sideways -> StripPages(
                viewModel, state, page, jump, { page = it }, { jump = null }, toggleChrome,
                sideways = layout == ComicLayout.Sideways,
                rightToLeft = rightToLeft,
            )
        }
        AnimatedVisibility(chromeVisible, Modifier.align(Alignment.TopCenter).then(clear), enter = fadeIn(tween(BarsFadeMillis)), exit = fadeOut(tween(BarsFadeMillis))) {
            TopBar(
                name = name,
                position = stringResource(R.string.pdf_position, (draggedPage ?: page) + 1, state.pageCount),
                onBack = onBack,
                panelOpen = panel,
                onPanel = { panel = !panel },
                onPages = { grid = true; panel = false },
            )
        }
        if (side) {
            ComicSettingsPanel(
                panelState,
                panelActions,
                Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .width(SidePanelWidth)
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState()),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).then(clear), horizontalAlignment = Alignment.CenterHorizontally) {
        // Offered on the last page, with or without the bars: reading is usually done with them hidden.
        if (nextTitle != null && page == state.pageCount - 1) {
            PrimaryButton(
                onClick = onNext,
                modifier = Modifier.padding(16.dp).then(if (chromeVisible) Modifier else Modifier.navigationBarsPadding()),
            ) { Text(stringResource(R.string.comic_next, nextTitle), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        AnimatedVisibility(chromeVisible, enter = fadeIn(tween(BarsFadeMillis)), exit = fadeOut(tween(BarsFadeMillis))) {
            BottomBar(
                page = draggedPage ?: page,
                pageCount = state.pageCount,
                directed = layout != ComicLayout.Vertical,
                rightToLeft = rightToLeft,
                panel = if (panel && !landscape) {
                    {
                        ComicSettingsPanel(panelState, panelActions)
                    }
                } else {
                    null
                },
                onDrag = { draggedPage = it },
                onDragEnd = {
                    draggedPage?.let {
                        jump = it
                        page = it
                    }
                    draggedPage = null
                },
            )
        }
        }
        if (grid) {
            ComicPagesGrid(
                viewModel = viewModel,
                pageCount = state.pageCount,
                current = page,
                onOpen = {
                    jump = it
                    page = it
                    grid = false
                },
                onClose = { grid = false },
                onRemove = if (canRemovePages) viewModel::removePages else null,
            )
        }
    }
}

private val SidePanelWidth = 340.dp

/** A tap on a page waits this long for a second one before it shows the bars: shorter than the system's, so they come sooner. */
internal const val ComicDoubleTapMillis = 180L

/** The bars fade quickly: the page is what is read, the bars only a moment. */
private const val BarsFadeMillis = 100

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

/** Go to a page with the slider (mirrored for a right-to-left book), under the reading panel when it is open. */
@Composable
private fun BottomBar(
    page: Int,
    pageCount: Int,
    directed: Boolean,
    rightToLeft: Boolean,
    panel: (@Composable () -> Unit)?,
    onDrag: (Int) -> Unit,
    onDragEnd: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp),
    ) {
        panel?.invoke()
        val description = stringResource(R.string.comic_go_to_page)
        // The vertical strip reads downwards: the direction only means something for pages that follow sideways.
        val sliderDirection = if (directed && rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides sliderDirection) {
            ControlledSlider(
                value = page.toFloat(),
                onValueChange = { onDrag(it.roundToInt()) },
                onValueChangeFinished = onDragEnd,
                valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                enabled = pageCount > 1,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            )
        }
    }
}


@Composable
private fun TopBar(
    name: String,
    position: String?,
    onBack: () -> Unit,
    panelOpen: Boolean = false,
    onPanel: (() -> Unit)? = null,
    onPages: (() -> Unit)? = null,
) {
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
            Text(position, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = if (onPanel == null) 12.dp else 0.dp))
        }
        if (onPages != null) {
            IconButton(onClick = onPages) {
                Icon(Glyphs.Thumbnails, contentDescription = stringResource(R.string.comic_pages_open))
            }
        }
        if (onPanel != null) {
            IconButton(onClick = onPanel) {
                Icon(
                    Glyphs.Layout,
                    contentDescription = stringResource(R.string.comic_settings),
                    tint = if (panelOpen) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
        }
    }
}

@Composable
internal fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
