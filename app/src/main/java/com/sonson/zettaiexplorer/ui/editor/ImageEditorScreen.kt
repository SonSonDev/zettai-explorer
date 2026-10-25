package com.sonson.zettaiexplorer.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.images.SaveFailure
import com.sonson.zettaiexplorer.domain.CropAspect
import com.sonson.zettaiexplorer.domain.CropHandle
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import kotlin.math.max
import kotlin.math.min

/** What the editor's screen can ask for; a bundle so the stateless content stays previewable. */
data class EditorActions(
    val onClose: () -> Unit = {},
    val onTool: (EditorTool) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onRedo: () -> Unit = {},
    val onCompare: (Boolean) -> Unit = {},
    val onAspect: (CropAspect) -> Unit = {},
    val onRotateLeft: () -> Unit = {},
    val onRotateRight: () -> Unit = {},
    val onFlipHorizontal: () -> Unit = {},
    val onFlipVertical: () -> Unit = {},
    val onResize: (ResizeSpec) -> Unit = {},
    val onDragCrop: (CropHandle, Float, Float) -> Unit = { _, _, _ -> },
    val onEndCrop: () -> Unit = {},
    val onSaveCopy: () -> Unit = {},
    val onReplace: () -> Unit = {},
)

/** The image editor: the picture with its crop frame, the options of the tool in use, the tools, and the two ways to save. */
@Composable
fun ImageEditorScreen(viewModel: ImageEditorViewModel, onClose: () -> Unit, onDone: (EditOutcome) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var askDiscard by remember { mutableStateOf(false) }
    val activity = LocalActivity.current

    // Closing the editor frees its pictures; a rotation (the screen is built again) must not.
    DisposableEffect(viewModel) { onDispose { if (activity?.isChangingConfigurations != true) viewModel.release() } }

    // Leaving with steps taken asks first: they would be lost.
    BackHandler(enabled = state.history.canUndo) { askDiscard = true }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Done -> onDone(event.outcome)
                is EditorEvent.Failed -> snackbar.showSnackbar(
                    resources.getString(
                        when (event.reason) {
                            SaveFailure.Unreadable -> R.string.editor_save_failed_unreadable
                            SaveFailure.TooBig -> R.string.editor_save_failed_big
                            SaveFailure.CouldNotWrite -> R.string.editor_save_failed_write
                        },
                    ),
                )
            }
        }
    }

    ImageEditorContent(
        state = state,
        snackbar = snackbar,
        actions = EditorActions(
            onClose = { if (state.history.canUndo) askDiscard = true else onClose() },
            onTool = viewModel::setTool,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onCompare = viewModel::setComparing,
            onAspect = viewModel::setAspect,
            onRotateLeft = viewModel::rotateLeft,
            onRotateRight = viewModel::rotateRight,
            onFlipHorizontal = viewModel::flipHorizontally,
            onFlipVertical = viewModel::flipVertically,
            onResize = viewModel::setResize,
            onDragCrop = viewModel::dragCrop,
            onEndCrop = viewModel::endCrop,
            onSaveCopy = viewModel::saveCopy,
            onReplace = viewModel::replaceOriginal,
        ),
    )
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_body)) },
            confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.editor_discard_confirm), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_discard_keep)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImageEditorContent(state: EditorState, snackbar: SnackbarHostState, actions: EditorActions) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = actions.onClose) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.editor_close))
                    }
                },
                actions = {
                    ToolbarIcon(Glyphs.Undo, R.string.editor_undo, enabled = state.history.canUndo, onClick = actions.onUndo)
                    ToolbarIcon(Glyphs.Redo, R.string.editor_redo, enabled = state.history.canRedo, onClick = actions.onRedo)
                    HoldIcon(Glyphs.Compare, R.string.editor_compare, enabled = state.original != null, onHold = actions.onCompare)
                },
            )
        },
        bottomBar = { EditorBottom(state, actions) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).background(Color.Black), contentAlignment = Alignment.Center) {
            when {
                state.loading -> CircularProgressIndicator(color = Color.White)
                state.failed -> Text(stringResource(R.string.editor_open_failed), color = Color.White, style = MaterialTheme.typography.bodyLarge)
                else -> EditCanvas(state, actions)
            }
        }
    }
}

@Composable
private fun ToolbarIcon(icon: ImageVector, label: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = stringResource(label)) }
}

/** An icon that acts while it is held down (the comparison with the original), 48 dp square. */
@Composable
private fun HoldIcon(icon: ImageVector, label: Int, enabled: Boolean, onHold: (Boolean) -> Unit) {
    val description = stringResource(label)
    Box(
        Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(onPress = {
                        onHold(true)
                        tryAwaitRelease()
                        onHold(false)
                    })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
    }
}

/** The picture, fitted in the room there is, with the crop frame over it while the crop tool is in use. */
@Composable
private fun EditCanvas(state: EditorState, actions: EditorActions) {
    val shown = if (state.comparing) state.original else state.turned
    val bitmap = shown ?: return
    // A margin all round, so the frame's handles never sit against the screen's edge, where the system's Back gesture would take the touch.
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val scale = min(width / bitmap.width, height / bitmap.height)
        val drawn = Rect(
            (width - bitmap.width * scale) / 2f,
            (height - bitmap.height * scale) / 2f,
            (width + bitmap.width * scale) / 2f,
            (height + bitmap.height * scale) / 2f,
        )
        Image(bitmap.asImageBitmap(), contentDescription = state.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        if (state.tool == EditorTool.Crop && !state.comparing) {
            CropOverlay(state.shownEdit.crop, drawn, actions.onDragCrop, actions.onEndCrop)
        }
    }
}

/** The options of the tool in use, the tools, and the two ways to save, over the navigation bar. */
@Composable
private fun EditorBottom(state: EditorState, actions: EditorActions) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.navigationBarsPadding()) {
            when (state.tool) {
                EditorTool.Crop -> CropOptions(state, actions)
                EditorTool.Resize -> ResizeOptions(state, actions)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                ToolTab(Glyphs.Crop, R.string.editor_tool_crop, state.tool == EditorTool.Crop) { actions.onTool(EditorTool.Crop) }
                ToolTab(Glyphs.Resize, R.string.editor_tool_resize, state.tool == EditorTool.Resize) { actions.onTool(EditorTool.Resize) }
            }
            SaveRow(state, actions)
        }
    }
}

@Composable
private fun CropOptions(state: EditorState, actions: EditorActions) {
    val aspects = listOf(
        CropAspect.Free to stringResource(R.string.editor_aspect_free),
        CropAspect.Original to stringResource(R.string.editor_aspect_original),
        CropAspect.Ratio(1, 1) to "1:1",
        CropAspect.Ratio(4, 3) to "4:3",
        CropAspect.Ratio(3, 2) to "3:2",
        CropAspect.Ratio(16, 9) to "16:9",
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        aspects.forEach { (aspect, label) ->
            FilterChip(selected = state.aspect == aspect, onClick = { actions.onAspect(aspect) }, label = { Text(label) })
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ToolbarIcon(Glyphs.RotateLeft, R.string.editor_rotate_left, enabled = true, onClick = actions.onRotateLeft)
        ToolbarIcon(Glyphs.RotateRight, R.string.editor_rotate_right, enabled = true, onClick = actions.onRotateRight)
        ToolbarIcon(Glyphs.FlipHorizontal, R.string.editor_flip_horizontal, enabled = true, onClick = actions.onFlipHorizontal)
        ToolbarIcon(Glyphs.FlipVertical, R.string.editor_flip_vertical, enabled = true, onClick = actions.onFlipVertical)
    }
}

@Composable
private fun ResizeOptions(state: EditorState, actions: EditorActions) {
    val resize = state.edit.resize
    val longest = state.size?.let { max(it.width, it.height) } ?: 0
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = resize == ResizeSpec.Original,
            onClick = { actions.onResize(ResizeSpec.Original) },
            label = { Text(stringResource(R.string.editor_resize_original)) },
        )
        listOf(75, 50, 25).forEach { percent ->
            FilterChip(
                selected = resize == ResizeSpec.Percent(percent),
                onClick = { actions.onResize(ResizeSpec.Percent(percent)) },
                label = { Text(stringResource(R.string.editor_resize_percent, percent)) },
            )
        }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(3840, 1920, 1280, 800).filter { it < longest }.forEach { side ->
            FilterChip(
                selected = resize == ResizeSpec.LongSide(side),
                onClick = { actions.onResize(ResizeSpec.LongSide(side)) },
                label = { Text(stringResource(R.string.editor_resize_long, side)) },
            )
        }
    }
    state.output?.let { size ->
        Text(
            stringResource(R.string.editor_output_size, size.width, size.height),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ToolTab(icon: ImageVector, label: Int, selected: Boolean, onClick: () -> Unit) {
    val colour = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Box(Modifier.semantics { this.selected = selected }) {
        BarAction(icon, label, colour, onClick = onClick)
    }
}

/** The copy is the main action, big and at the thumb; replacing the original is smaller, apart, and undoable. */
@Composable
private fun SaveRow(state: EditorState, actions: EditorActions) {
    val canSave = !state.edit.isUntouched && !state.saving && !state.loading && !state.failed
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = actions.onReplace, enabled = canSave) { Text(stringResource(R.string.editor_replace)) }
        Box(Modifier.weight(1f))
        Button(onClick = actions.onSaveCopy, enabled = canSave, modifier = Modifier.heightIn(min = 48.dp)) {
            if (state.saving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Text(stringResource(R.string.editor_saving), modifier = Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(R.string.editor_save_copy))
            }
        }
    }
}
