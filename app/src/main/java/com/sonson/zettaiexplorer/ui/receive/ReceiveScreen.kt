package com.sonson.zettaiexplorer.ui.receive

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.settings.FolderPickerDialog
import com.sonson.zettaiexplorer.ui.settings.PickerTexts
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.io.File

private val ReceivePickerTexts = PickerTexts(R.string.receive_picker_title, R.string.tidy_chosen, R.string.receive_here, R.string.receive_here, named = true)

/**
 * Files shared to the app by another one: they are read first, then the user picks a folder (the explorer's own move takes them there,
 * asking about name clashes) or the vault.
 */
@Composable
fun ReceiveScreen(
    viewModel: ReceiveViewModel,
    onBack: () -> Unit,
    /** The files go to this folder: the explorer moves them. */
    onChoose: (paths: List<String>, destination: File) -> Unit,
    onVault: (paths: List<String>) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker by viewModel.picker.collectAsStateWithLifecycle()
    ReceiveContent(
        state = state,
        onBack = onBack,
        onChooseFolder = viewModel::openPicker,
        onVault = {
            viewModel.handOver()
            onVault(viewModel.paths)
        },
    )
    picker?.let { shown ->
        FolderPickerDialog(
            state = shown,
            marked = emptySet(),
            onOpen = viewModel::browse,
            onToggle = { viewModel.choose()?.let { onChoose(viewModel.paths, it) } },
            onClose = viewModel::closePicker,
            texts = ReceivePickerTexts,
            onStorages = viewModel::pickerStorages,
            onCreateFolder = viewModel::createFolder,
            onCreateEdited = viewModel::clearCreateProblem,
        )
    }
}

@Composable
internal fun ReceiveContent(state: ReceiveState, onBack: () -> Unit, onChooseFolder: () -> Unit, onVault: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val count = (state as? ReceiveState.Ready)?.files?.size
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
            }
            Text(
                if (count != null) pluralStringResource(R.plurals.receive_title, count, count) else stringResource(R.string.receive_title_waiting),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
        when (state) {
            is ReceiveState.Copying -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.receive_copying, state.done, state.total), style = MaterialTheme.typography.bodyMedium)
                }
            }
            ReceiveState.Nothing -> Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.receive_nothing), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
            is ReceiveState.Ready -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(state.files, key = { it.path }) { file -> FileRow(file) }
                    if (state.skipped > 0) {
                        item(key = "skipped") {
                            Text(
                                pluralStringResource(R.plurals.receive_skipped, state.skipped, state.skipped),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrimaryButton(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.receive_choose))
                    }
                    SecondaryButton(onClick = onVault, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.receive_vault))
                    }
                }
            }
        }
    }
}

@Composable
private fun FileRow(file: ReceivedFile) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
        Text(
            Formatter.formatFileSize(context, file.sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val previewFiles = listOf(
    ReceivedFile("/c/1/holiday.cbz", "holiday.cbz", 48_000_000),
    ReceivedFile("/c/2/scan.pdf", "scan.pdf", 1_200_000),
)

@Preview(showBackground = true, heightDp = 600)
@Composable
private fun ReceivePreview() {
    ZettaiExplorerTheme(darkTheme = false) { ReceiveContent(ReceiveState.Ready(previewFiles, skipped = 1), {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 600)
@Composable
private fun ReceiveDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { ReceiveContent(ReceiveState.Ready(previewFiles, skipped = 0), {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun ReceiveCopyingPreview() {
    ZettaiExplorerTheme(darkTheme = false) { ReceiveContent(ReceiveState.Copying(1, 3), {}, {}, {}) }
}
