package com.sonson.zettaiexplorer.ui.tidy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.TidyMove
import com.sonson.zettaiexplorer.domain.splitWaiting
import com.sonson.zettaiexplorer.domain.parseExtensions
import com.sonson.zettaiexplorer.ui.settings.FolderPickerDialog
import com.sonson.zettaiexplorer.ui.settings.PickerTexts
import com.sonson.zettaiexplorer.ui.theme.ModalSheet
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import java.io.File

/** Ready-made groups for the editor; the field stays free for anything else. */
private val groups = listOf(
    R.string.tidy_group_comics to listOf("cbz", "cbr"),
    R.string.tidy_group_pdf to listOf("pdf"),
    R.string.tidy_group_music to listOf("mp3", "flac", "m4a", "ogg", "opus", "wav"),
    R.string.tidy_group_videos to listOf("mp4", "mkv", "webm", "mov", "avi"),
    R.string.tidy_group_images to listOf("jpg", "jpeg", "png", "webp", "gif", "heic"),
    R.string.tidy_group_archives to listOf("zip", "7z", "rar", "tar", "gz"),
    R.string.tidy_group_apk to listOf("apk"),
)

private val DestinationTexts = PickerTexts(R.string.picker_title, R.string.tidy_chosen, R.string.tidy_choose, R.string.tidy_choose)

/**
 * "Tidy up": lines saying which files of a folder belong where, what each would move now, and one button that moves them all
 * after a confirmation. [onMove] gets each file with its destination; the move itself is the explorer's background paste.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TidyScreen(
    viewModel: TidyViewModel,
    busy: Boolean,
    /** Gets each file with its destination, and whether the vault has to be unlocked first (a line goes into it while it is locked). */
    onMove: (Map<String, File>, Boolean) -> Unit,
    onBack: () -> Unit,
    /** The name a folder is shown under: a vault folder is only named while the vault is open. */
    folderName: (String) -> String = { File(it).name },
    onPickVault: () -> Unit = {},
    /** Whether a destination is in the vault while the vault is locked: its lines wait, the others run. */
    waiting: (String) -> Boolean = { false },
) {
    val moves by viewModel.moves.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val picker by viewModel.picker.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.refresh() }
    val (runnable, held) = moves.orEmpty().splitWaiting(waiting)
    val count = runnable.sumOf { it.paths.size }
    val heldCount = held.sumOf { it.paths.size }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tidy_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                QuietButton(onClick = viewModel::add) { Text(stringResource(R.string.tidy_add)) }
                Spacer(Modifier.weight(1f))
                PrimaryButton(onClick = { confirm = true }, enabled = count + heldCount > 0 && !busy) {
                    // With only vault lines left, the button says what it will do: unlock first.
                    if (count > 0 || heldCount == 0) Text(pluralStringResource(R.plurals.tidy_move, count, count))
                    else Text(pluralStringResource(R.plurals.tidy_unlock_move, heldCount, heldCount))
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val list = moves
            when {
                list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                list.isEmpty() -> Text(
                    stringResource(R.string.tidy_empty),
                    Modifier.align(Alignment.Center).padding(32.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.rule.id }) { move -> RuleRow(move, folderName, waiting(move.rule.destination)) { viewModel.edit(move.rule) } }
                }
            }
        }
    }
    // The picker replaces the editor while it is open: two panels would stack.
    val editing = draft
    val browsing = picker
    if (browsing != null) {
        FolderPickerDialog(
            state = browsing,
            marked = emptySet(),
            onOpen = viewModel::browse,
            onToggle = viewModel::choose,
            onClose = viewModel::closePicker,
            texts = DestinationTexts,
            onStorages = viewModel::pickerStorages,
            onCreateFolder = viewModel::createFolder,
            onCreateEdited = viewModel::clearCreateProblem,
        )
    } else if (editing != null) {
        val rule = moves.orEmpty().firstOrNull { it.rule.id == editing.id }?.rule
        Editor(editing, viewModel, folderName, onPickVault, onDelete = rule?.let { { viewModel.delete(it) } })
    }
    if (confirm) {
        fun filesOf(lines: List<TidyMove>) = lines.flatMap { move -> move.paths.map { it to File(move.rule.destination) } }.toMap()
        Confirm(
            moves = runnable.filter { it.paths.isNotEmpty() },
            heldCount = heldCount,
            folderName = folderName,
            onConfirm = {
                confirm = false
                onMove(filesOf(runnable), false)
            },
            onUnlockAll = {
                confirm = false
                onMove(filesOf(runnable + held), true)
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun RuleRow(move: TidyMove, folderName: (String) -> String, waiting: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    move.rule.extensions.joinToString(", ") { it.uppercase() },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.tidy_route, File(move.rule.source).name, folderName(move.rule.destination)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (waiting && move.paths.isNotEmpty()) Text(
                    stringResource(R.string.tidy_waiting),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                pluralStringResource(R.plurals.tidy_count, move.paths.size, move.paths.size),
                style = MaterialTheme.typography.labelLarge,
                color = if (move.paths.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(draft: TidyDraft, viewModel: TidyViewModel, folderName: (String) -> String, onPickVault: () -> Unit, onDelete: (() -> Unit)?) {
    ModalSheet(onDismiss = viewModel::dismiss) {
        Column(Modifier.imePadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Text(
                stringResource(if (draft.id == 0L) R.string.tidy_add else R.string.tidy_edit),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val typed = parseExtensions(draft.extensions)
                groups.forEach { (label, group) ->
                    FilterChip(selected = typed.containsAll(group), onClick = { viewModel.toggleGroup(group) }, label = { Text(stringResource(label)) })
                }
            }
            OutlinedTextField(
                value = draft.extensions,
                onValueChange = viewModel::setExtensions,
                label = { Text(stringResource(R.string.tidy_extensions)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            FolderRow(R.string.tidy_from, draft.source) { viewModel.pick(TidyFolder.Source) }
            FolderRow(R.string.tidy_to, draft.destination?.let(folderName)?.let { name -> if (name == File(draft.destination).name) draft.destination else name }) {
                viewModel.pick(TidyFolder.Destination)
            }
            QuietButton(onClick = onPickVault, modifier = Modifier.padding(horizontal = 16.dp)) { Text(stringResource(R.string.tidy_into_vault)) }
            draft.problem?.let { problem ->
                Text(
                    when (problem) {
                        DraftProblem.NoType -> stringResource(R.string.tidy_no_type)
                        DraftProblem.NoDestination -> stringResource(R.string.tidy_no_destination)
                        DraftProblem.SameFolder -> stringResource(R.string.tidy_same_folder)
                        is DraftProblem.Taken -> stringResource(R.string.tidy_taken, problem.extensions.joinToString(", "))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                // The line only: no file is touched.
                if (onDelete != null) QuietButton(onClick = onDelete) { Text(stringResource(R.string.tidy_delete), color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                PrimaryButton(onClick = viewModel::save) { Text(stringResource(R.string.tidy_save)) }
            }
        }
    }
}

@Composable
private fun FolderRow(label: Int, path: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            path ?: stringResource(R.string.tidy_choose_folder),
            style = MaterialTheme.typography.bodyLarge,
            color = if (path == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
        )
    }
}

@Composable
private fun Confirm(
    moves: List<TidyMove>,
    heldCount: Int,
    folderName: (String) -> String,
    onConfirm: () -> Unit,
    onUnlockAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = moves.sumOf { it.paths.size }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.tidy_confirm_title, count + heldCount, count + heldCount)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                moves.groupBy { it.rule.destination }.forEach { (destination, lines) ->
                    Text("${folderName(destination)} : ${lines.sumOf { it.paths.size }}")
                }
                if (heldCount > 0) Text(
                    pluralStringResource(R.plurals.tidy_held, heldCount, heldCount),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.tidy_confirm_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                // What can run now comes first; with the vault locked, the rest is one more tap, after the unlock.
                if (count > 0) PrimaryButton(onClick = onConfirm) { Text(pluralStringResource(R.plurals.tidy_move, count, count)) }
                if (heldCount > 0) {
                    val button: @Composable () -> Unit = { Text(pluralStringResource(R.plurals.tidy_unlock_move, count + heldCount, count + heldCount)) }
                    if (count > 0) QuietButton(onClick = onUnlockAll, content = { button() }) else PrimaryButton(onClick = onUnlockAll, content = { button() })
                }
            }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
