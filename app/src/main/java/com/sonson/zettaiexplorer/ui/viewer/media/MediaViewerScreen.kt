package com.sonson.zettaiexplorer.ui.viewer.media

import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.res.Configuration
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import com.sonson.zettaiexplorer.domain.ControlsHideMillis
import com.sonson.zettaiexplorer.domain.HoldSpeed
import com.sonson.zettaiexplorer.domain.fitAfterPinch
import com.sonson.zettaiexplorer.domain.levelAfterDrag
import com.sonson.zettaiexplorer.domain.levelPercent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.editor.EditOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.sonson.zettaiexplorer.ui.browser.DeleteDialog
import com.sonson.zettaiexplorer.ui.browser.RenameDialog
import com.sonson.zettaiexplorer.ui.browser.TagDialog
import com.sonson.zettaiexplorer.ui.browser.shareFiles
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.viewer.image.ZoomableImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val OverlayShade = Color.Black.copy(alpha = 0.55f)

/** A light red that reads on the dark overlay (the theme's error colour is meant for a paper or ink ground). */
private val OverlayDelete = Color(0xFFFFB4A2)

private const val SkipFlashMillis = 700L

/** The brightness or volume indicator stays this long after the last change. */
private const val LevelFlashMillis = 900L

/**
 * One full-screen viewer for the images, GIFs and videos of the folder or view it was opened from: swipe to go from one to the next,
 * whatever their kind. A tap shows or hides the bars. Images zoom (pinch, double tap). A video plays when its page settles, with a seek
 * bar, previous, play or pause and next, and a double tap on the right or left half skips ten seconds forward or back. The bottom bar
 * edits the file on screen: favourite, tags, share, rename, delete (with undo).
 */
@Composable
fun MediaViewerScreen(
    viewModel: MediaViewerViewModel,
    startPath: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit = {},
    /** Copy the picture [String] with the batch options: the explorer's background job runs it. */
    onProcessImages: (String, com.sonson.zettaiexplorer.domain.ImageBatchOptions) -> Unit = { _, _ -> },
    edits: Flow<EditOutcome> = emptyFlow(),
    /** A viewer of the vault: nothing is tagged, shared, edited or moved from it. */
    confined: (String) -> Boolean = { false },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entries = state.entries
    // Everything may be deleted from here, or reloaded under us: leave when nothing is left to show.
    LaunchedEffect(state.opened, entries.isEmpty()) { if (state.opened && entries.isEmpty()) onBack() }
    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }

    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val player = rememberMediaPlayer()
    val pagerState = rememberPagerState(initialPage = entries.indexOfFirst { it.path == startPath }.coerceAtLeast(0)) { entries.size }
    var chromeVisible by remember { mutableStateOf(true) }
    var skipFlash by remember { mutableStateOf<SkipFlash?>(null) }
    var flashCount by remember { mutableLongStateOf(0L) }
    var levelFlash by remember { mutableStateOf<LevelFlash?>(null) }
    var dragStartLevel by remember { mutableFloatStateOf(0f) }
    // Anything the user touches in the controls bumps this, so they do not hide under a finger; a menu that is open keeps them too.
    var touchCount by remember { mutableIntStateOf(0) }
    var sheetOpen by remember { mutableStateOf(false) }
    val levels = rememberDeviceLevels()

    // The system bars follow the controls: a tap that hides the controls hides the status and navigation bars too, so nothing lies over
    // the picture; a swipe from the edge shows them for a moment (transient), and they are given back when the viewer closes.
    val view = LocalView.current
    val insets = remember(view) { view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) } }
    LaunchedEffect(insets, chromeVisible) {
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) insets?.show(WindowInsetsCompat.Type.systemBars()) else insets?.hide(WindowInsetsCompat.Type.systemBars())
    }
    // The viewer is black: the icons of the bars must be light on it (the theme's are dark on the paper-coloured pages).
    DisposableEffect(insets) {
        val lightStatus = insets?.isAppearanceLightStatusBars
        val lightNavigation = insets?.isAppearanceLightNavigationBars
        insets?.isAppearanceLightStatusBars = false
        insets?.isAppearanceLightNavigationBars = false
        onDispose {
            insets?.show(WindowInsetsCompat.Type.systemBars())
            if (lightStatus != null) insets.isAppearanceLightStatusBars = lightStatus
            if (lightNavigation != null) insets.isAppearanceLightNavigationBars = lightNavigation
        }
    }

    // The video that was playing survives a rotation: where it was and whether it was playing.
    var resumePath by rememberSaveable { mutableStateOf<String?>(null) }
    var resumeMs by rememberSaveable { mutableLongStateOf(0L) }
    var resumePlaying by rememberSaveable { mutableStateOf(true) }

    val settled = pagerState.settledPage.coerceIn(0, entries.lastIndex)
    val current = entries[settled]
    fun shareCurrent() {
        if (!shareFiles(context, listOf(File(current.path)))) {
            scope.launch { snackbar.showSnackbar(resources.getString(R.string.share_failed)) }
        }
    }

    // The shared player follows the page that has settled: it loads a video, and empties itself in front of an image.
    LaunchedEffect(current.path) {
        if (current.type == FileType.Video) {
            val resuming = resumePath == current.path
            // After a rotation the video is where it was; otherwise a long video restarts where it was left in an earlier visit.
            val start = if (resuming) resumeMs else viewModel.resumeStart(current.path)
            player.play(current.path, start, autoplay = if (resuming) resumePlaying else true)
        } else {
            player.clear()
        }
    }
    // Where a long video is left is remembered when its page goes away, when the screen closes and when the app goes to the background.
    DisposableEffect(current.path) {
        val path = current.path
        val isVideo = current.type == FileType.Video
        onDispose { if (isVideo) viewModel.rememberPosition(path, player.player.currentPosition, player.durationMs) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (current.type == FileType.Video) viewModel.rememberPosition(current.path, player.player.currentPosition, player.durationMs)
    }
    DisposableEffect(player) {
        onDispose {
            resumePath = current.path.takeIf { current.type == FileType.Video }
            resumeMs = player.player.currentPosition
            resumePlaying = player.playingWhenStopped ?: player.player.playWhenReady
        }
    }
    // While a video plays and nothing is touched the controls go away, so the picture is all there is; paused, they stay.
    LaunchedEffect(chromeVisible, player.isPlaying, current.type, touchCount, sheetOpen) {
        if (chromeVisible && player.isPlaying && current.type == FileType.Video && !sheetOpen) {
            delay(ControlsHideMillis)
            chromeVisible = false
        }
    }
    LaunchedEffect(levelFlash) {
        if (levelFlash != null) {
            delay(LevelFlashMillis)
            levelFlash = null
        }
    }
    LaunchedEffect(skipFlash) {
        if (skipFlash != null) {
            delay(SkipFlashMillis)
            skipFlash = null
        }
    }
    // What the editor did, said here because the editor has closed by the time it is done.
    LaunchedEffect(viewModel, edits) {
        edits.collect { outcome ->
            when (outcome) {
                is EditOutcome.Copy -> snackbar.showSnackbar(resources.getString(R.string.editor_saved_copy, outcome.name))
                is EditOutcome.Replaced -> {
                    viewModel.replaced(outcome)
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.editor_saved_replaced, outcome.name),
                        actionLabel = resources.getString(R.string.action_undo),
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoReplace(outcome)
                }
            }
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                MediaEvent.DeleteFailed -> snackbar.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, 1, 1))
                MediaEvent.RenameFailed -> snackbar.showSnackbar(resources.getString(R.string.rename_failed))
                is MediaEvent.FrameSaved -> snackbar.showSnackbar(resources.getString(R.string.frame_saved, event.name))
                MediaEvent.FrameFailed -> snackbar.showSnackbar(resources.getString(R.string.frame_failed))
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { entries[it].path },
            beyondViewportPageCount = 1,
        ) { page ->
            val entry = entries[page]
            if (entry.type == FileType.Video) {
                VideoPage(
                    file = File(entry.path),
                    active = page == settled,
                    player = player,
                    gestures = VideoGestures(
                        onTap = {
                            chromeVisible = !chromeVisible
                            touchCount++
                        },
                        onDoubleTap = { forward ->
                            player.skip(if (forward) SkipMillis else -SkipMillis)
                            flashCount += 1
                            skipFlash = SkipFlash(forward, flashCount)
                        },
                        onHold = player::boost,
                        onDragStart = { left -> dragStartLevel = if (left) levels.brightness() else levels.volume() },
                        onDrag = { left, up ->
                            val level = levelAfterDrag(dragStartLevel, up)
                            if (left) levels.setBrightness(level) else levels.setVolume(level)
                            levelFlash = LevelFlash(brightness = left, percent = levelPercent(level))
                        },
                        onDragEnd = {},
                        onPinch = { ratio -> fitAfterPinch(ratio)?.let { player.fit = it } },
                    ),
                )
            } else {
                // A picture edited in place changes its date: the page is built again and loads the new pixels.
                key(entry.modifiedMillis) {
                    ZoomableImage(file = File(entry.path), contentDescription = entry.name, onTap = { chromeVisible = !chromeVisible })
                }
            }
        }
        SkipFlashOverlay(skipFlash)
        LevelFlashOverlay(levelFlash)
        HoldSpeedOverlay(visible = player.boosting, speed = HoldSpeed)
        val isVideo = current.type == FileType.Video
        val fade = tween<Float>(com.sonson.zettaiexplorer.ui.theme.Motion.ScreenMillis)
        val fadeOutSpec = tween<Float>(com.sonson.zettaiexplorer.ui.theme.Motion.ScreenExitMillis)
        AnimatedVisibility(visible = chromeVisible, enter = fadeIn(fade), exit = fadeOut(fadeOutSpec), modifier = Modifier.align(Alignment.TopCenter)) {
            TopBar(current.name, settled + 1, entries.size, onBack, onDetails = { viewModel.openDetails(current) })
        }
        // While the bar is hidden, a hairline along the bottom edge says how far the video is.
        if (isVideo && !chromeVisible) ProgressHairline(player, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        // One bar at the bottom: a video's play button and seek bar, and the button that opens every action.
        AnimatedVisibility(visible = chromeVisible, enter = fadeIn(fade), exit = fadeOut(fadeOutSpec), modifier = Modifier.align(Alignment.BottomCenter)) {
            // A confined picture has nothing left to offer there.
            if (!confined(current.path) || isVideo) Column(Modifier.fillMaxWidth().background(OverlayShade).navigationBarsPadding()) {
                val canAct = !confined(current.path)
                ViewerBottomBar(
                    player = if (isVideo) player else null,
                    onTouch = { touchCount++ },
                    onMore = { sheetOpen = true },
                    starred = current.path in state.favourites,
                    onFavourite = if (canAct) ({ viewModel.toggleFavourite(current.path) }) else null,
                    onShare = if (canAct) ({ shareCurrent() }) else null,
                )
            }
        }
        SnackbarHost(
            snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (chromeVisible) 72.dp else 16.dp),
        )
    }

    var batchFor by rememberSaveable { mutableStateOf<String?>(null) }
    if (sheetOpen) {
        ViewerActionsSheet(
            actions = !confined(current.path),
            player = if (current.type == FileType.Video) player else null,
            canEdit = current.type == FileType.Image || current.type == FileType.Video,
            starred = current.path in state.favourites,
            onDismiss = { sheetOpen = false },
            onFavourite = { viewModel.toggleFavourite(current.path) },
            onTags = { viewModel.openTags(current.path) },
            onShare = { shareCurrent() },
            onCapture = { viewModel.captureFrame(current.path, player.player.currentPosition) },
            // The player is stopped first: it would keep playing behind the editor, and hold the video decoder the editor's own player needs.
            onEdit = {
                player.clear()
                onEdit(current.path)
            },
            onProcess = if (current.type == FileType.Image) ({ batchFor = current.path }) else null,
            onRename = { viewModel.requestRename(current.path) },
            onDelete = { viewModel.requestDelete(current.path) },
        )
    }
    batchFor?.let { path ->
        val started = stringResource(R.string.imagebatch_started)
        com.sonson.zettaiexplorer.ui.browser.ImageBatchDialog(
            count = 1,
            onConfirm = { options ->
                batchFor = null
                onProcessImages(path, options)
                scope.launch { snackbar.showSnackbar(started) }
            },
            onDismiss = { batchFor = null },
        )
    }
    state.tagging?.let { path ->
        TagDialog(
            allTags = state.allTags,
            checkOf = { name -> if (name in state.tags[path].orEmpty()) ToggleableState.On else ToggleableState.Off },
            onToggle = viewModel::toggleTag,
            onCreate = viewModel::createTag,
            onDone = viewModel::closeTags,
            tagged = state.tags.values,
        )
    }
    state.details?.let { DetailsDialog(it, viewModel::closeDetails) }
    if (state.confirmDelete != null) DeleteDialog(1, viewModel::confirmDelete, viewModel::dismissDelete)
    state.rename?.let { RenameDialog(it, viewModel::setRenameText, viewModel::confirmRename, viewModel::dismissRename) }
}

@Composable
private fun TopBar(name: String, position: Int, total: Int, onBack: () -> Unit, onDetails: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(OverlayShade).statusBarsPadding().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up), tint = Color.White)
        }
        Text(name, color = Color.White, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.viewer_position, position, total), color = Color.White)
        IconButton(onClick = onDetails) {
            Icon(Glyphs.Info, contentDescription = stringResource(R.string.viewer_details), tint = Color.White)
        }
    }
}
