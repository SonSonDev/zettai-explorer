package com.sonson.zettaiexplorer.ui.text

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.text.TextSaveFailure
import java.io.File

/** Edits a plain text file: one monospace field, Save in the bar, a question before leaving with unsaved changes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditScreen(path: String, viewModel: TextEditViewModel, onSaved: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editing = state as? TextEditState.Editing
    var askDiscard by remember { mutableStateOf(false) }
    val leave = { if (editing?.changed == true) askDiscard = true else onBack() }
    BackHandler(onBack = leave)
    LaunchedEffect(editing?.saved) { if (editing?.saved == true) onSaved() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(File(path).name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = editing != null && editing.changed && !editing.saving) {
                        Text(stringResource(R.string.text_edit_save))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when (val s = state) {
                TextEditState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                TextEditState.TooBig -> Notice(R.string.text_edit_too_big)
                TextEditState.Binary -> Notice(R.string.text_viewer_binary)
                TextEditState.Unreadable -> Notice(R.string.text_viewer_unreadable)
                is TextEditState.Editing -> Column(Modifier.fillMaxSize()) {
                    s.failure?.let {
                        Text(
                            stringResource(failureMessage(it)),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    EditorField(s.text, s.saving, viewModel::onTextChange)
                }
            }
        }
    }
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.text_edit_discard_body)) },
            confirmButton = { TextButton(onClick = { askDiscard = false; onBack() }) { Text(stringResource(R.string.editor_discard_confirm)) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_discard_keep)) } },
        )
    }
}

/**
 * The text field. It holds the text itself ([TextFieldState]) and tells the ViewModel at each change; the ViewModel's own copy is what
 * Save writes. It starts from [initial] only: the text is never replaced from outside while the file is being edited.
 */
@Composable
private fun EditorField(initial: String, saving: Boolean, onTextChange: (String) -> Unit) {
    val field = remember { TextFieldState(initial) }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onTextChange) }
    BasicTextField(
        state = field,
        readOnly = saving,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    )
}

private fun failureMessage(reason: TextSaveFailure): Int = when (reason) {
    TextSaveFailure.Missing -> R.string.text_edit_error_missing
    TextSaveFailure.CouldNotWrite -> R.string.text_edit_error_write
    TextSaveFailure.NotEncodable -> R.string.text_edit_error_encoding
    TextSaveFailure.NotVerified -> R.string.text_edit_error_verify
    TextSaveFailure.CouldNotTrash -> R.string.text_edit_error_trash
}

@Composable
private fun Notice(message: Int) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
