package com.sonson.zettaiexplorer.ui.audio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.OutlinedButton
import coil3.compose.AsyncImage
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.audio.SongTagFailure
import com.sonson.zettaiexplorer.domain.SongTagField
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.domain.SongTagsForm
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

/** Stateful side: tells the others once the file holds the new tags ([onSaved]), asks before throwing typed tags away. */
@Composable
fun SongTagEditScreen(viewModel: SongTagEditViewModel, onSaved: (path: String, tags: SongTags) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askDiscard by remember { mutableStateOf(false) }
    val dirty = (state as? SongTagEditState.Editing)?.let { it.changed && !it.saving } == true
    val leave = { if (dirty) askDiscard = true else onBack() }
    (state as? SongTagEditState.Saved)?.let { saved -> LaunchedEffect(saved) { onSaved(saved.path, saved.tags) } }
    BackHandler(enabled = dirty) { askDiscard = true }
    // The system picker: no permission needed, it hands back only the picture the user chose.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        picked?.let { viewModel.pickCover(it.toString()) }
    }
    SongTagEditContent(
        state,
        onEdit = viewModel::edit,
        onSave = viewModel::save,
        onBack = leave,
        onPickCover = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemoveCover = viewModel::removeCover,
    )
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.songtags_discard_body)) },
            confirmButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.editor_discard_confirm), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_discard_keep)) } },
        )
    }
}

/** The widest the form grows on a tablet: fields stretched across 1200 dp are hard to read and to aim at. */
private val FormWidth = 560.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongTagEditContent(
    state: SongTagEditState,
    onEdit: (SongTagsForm) -> Unit = {},
    onSave: () -> Unit = {},
    onBack: () -> Unit = {},
    onPickCover: () -> Unit = {},
    onRemoveCover: () -> Unit = {},
) {
    // The save bar rides above the keyboard, so Save stays under the thumb while typing.
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.songtags_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        (state as? SongTagEditState.Editing)?.let {
                            Text(
                                it.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
        bottomBar = { if (state is SongTagEditState.Editing) SaveBar(state, onSave) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when (state) {
                SongTagEditState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is SongTagEditState.Unavailable -> Unavailable(state.reason)
                is SongTagEditState.Editing -> Form(state, onEdit, onSave, onPickCover, onRemoveCover)
                is SongTagEditState.Saved -> Unit
            }
        }
    }
}

@Composable
private fun Form(
    state: SongTagEditState.Editing,
    onEdit: (SongTagsForm) -> Unit,
    onSave: () -> Unit,
    onPickCover: () -> Unit,
    onRemoveCover: () -> Unit,
) {
    val form = state.form
    val focus = LocalFocusManager.current
    val next = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
    Column(
        Modifier.widthIn(max = FormWidth).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverRow(state, onPickCover, onRemoveCover)
        TextField(R.string.songtags_field_title, form.title, { onEdit(form.copy(title = it)) }, ImeAction.Next, next, enabled = !state.saving)
        TextField(R.string.songtags_field_artist, form.artist, { onEdit(form.copy(artist = it)) }, ImeAction.Next, next, enabled = !state.saving)
        TextField(R.string.songtags_field_album, form.album, { onEdit(form.copy(album = it)) }, ImeAction.Next, next, enabled = !state.saving)
        TextField(R.string.songtags_field_album_artist, form.albumArtist, { onEdit(form.copy(albumArtist = it)) }, ImeAction.Next, next, enabled = !state.saving)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextField(
                R.string.songtags_field_track, form.track, { onEdit(form.copy(track = it)) }, ImeAction.Next, next,
                Modifier.weight(1f), number = true, invalid = SongTagField.Track in state.invalid, enabled = !state.saving,
            )
            TextField(
                R.string.songtags_field_year, form.year, { onEdit(form.copy(year = it)) }, ImeAction.Next, next,
                Modifier.weight(1f), number = true, invalid = SongTagField.Year in state.invalid, enabled = !state.saving,
            )
        }
        TextField(
            R.string.songtags_field_genre, form.genre, { onEdit(form.copy(genre = it)) }, ImeAction.Done,
            KeyboardActions(onDone = { focus.clearFocus(); onSave() }), enabled = !state.saving,
        )
        Text(
            stringResource(R.string.songtags_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The picture now in the song (or the one just chosen) and what can be done with it: choose another, or take it out. */
@Composable
private fun CoverRow(state: SongTagEditState.Editing, onPick: () -> Unit, onRemove: () -> Unit) {
    val busy = state.saving || state.preparingCover
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(96.dp).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            // The icon stays under the picture: it shows while the picture is decoded and when there is none.
            Icon(Glyphs.Audio, contentDescription = stringResource(R.string.songtags_cover_none), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            state.cover?.let { AsyncImage(it, contentDescription = stringResource(R.string.songtags_cover_current), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            if (state.preparingCover) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = onPick, enabled = !busy) {
                Text(stringResource(if (state.cover == null) R.string.songtags_cover_add else R.string.songtags_cover_change))
            }
            if (state.cover != null) TextButton(onClick = onRemove, enabled = !busy) { Text(stringResource(R.string.songtags_cover_remove)) }
            if (state.coverUnreadable) {
                Text(stringResource(R.string.songtags_cover_unreadable), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TextField(
    label: Int,
    value: String,
    onChange: (String) -> Unit,
    ime: ImeAction,
    actions: KeyboardActions,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    invalid: Boolean = false,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        enabled = enabled,
        isError = invalid,
        supportingText = if (invalid) ({ Text(stringResource(R.string.songtags_number_invalid)) }) else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (number) KeyboardType.Number else KeyboardType.Text,
            capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Words,
            imeAction = ime,
        ),
        keyboardActions = actions,
        modifier = modifier.fillMaxWidth(),
    )
}

/** The one primary action, with the reason the last save did not go through just above it. */
@Composable
private fun SaveBar(state: SongTagEditState.Editing, onSave: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            state.saveFailure?.let {
                Text(
                    stringResource(it.message()),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Button(onClick = onSave, enabled = state.changed && !state.saving, modifier = Modifier.widthIn(max = FormWidth).fillMaxWidth()) {
                if (state.saving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Text(stringResource(R.string.songtags_saving), modifier = Modifier.padding(start = 8.dp))
                } else {
                    Text(stringResource(R.string.songtags_save))
                }
            }
        }
    }
}

@Composable
private fun Unavailable(reason: SongTagFailure) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Glyphs.Audio, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(56.dp))
        Text(
            stringResource(reason.message()),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

private fun SongTagFailure.message(): Int = when (this) {
    SongTagFailure.Unsupported -> R.string.songtags_unsupported
    SongTagFailure.Unreadable -> R.string.songtags_unreadable
    SongTagFailure.Missing -> R.string.songtags_missing
    SongTagFailure.CouldNotWrite -> R.string.songtags_fail_write
    SongTagFailure.NotVerified -> R.string.songtags_fail_verify
    SongTagFailure.CouldNotTrash -> R.string.songtags_fail_trash
}

private val previewForm = SongTagsForm(
    title = "Nuit blanche", artist = "Les Amis", album = "Disque un", albumArtist = "Collectif", track = "3", year = "2001", genre = "Jazz",
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun SongTagEditPreview() {
    ZettaiExplorerTheme(darkTheme = false) { SongTagEditContent(SongTagEditState.Editing("01 Nuit blanche.mp3", previewForm, changed = true)) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 800)
@Composable
private fun SongTagEditErrorDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) {
        SongTagEditContent(
            SongTagEditState.Editing(
                "01 Nuit blanche.mp3", previewForm.copy(track = "3/12"), changed = true,
                invalid = setOf(SongTagField.Track), saveFailure = SongTagFailure.CouldNotWrite,
            ),
        )
    }
}

@Preview(showBackground = true, heightDp = 400)
@Composable
private fun SongTagEditUnavailablePreview() {
    ZettaiExplorerTheme(darkTheme = false) { SongTagEditContent(SongTagEditState.Unavailable(SongTagFailure.Unsupported)) }
}
