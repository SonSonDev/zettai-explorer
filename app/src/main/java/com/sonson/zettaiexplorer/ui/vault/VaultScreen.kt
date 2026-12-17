package com.sonson.zettaiexplorer.ui.vault

import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.comic.ComicCover
import com.sonson.zettaiexplorer.data.files.CreateFolderResult
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.comicsAfter
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.RenameDialog
import com.sonson.zettaiexplorer.ui.settings.FolderPickerDialog
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import com.sonson.zettaiexplorer.ui.settings.PickerTexts
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import java.io.File
import java.io.IOException
import kotlinx.coroutines.launch

private const val MinPasswordLength = 8

private val MoveTexts = PickerTexts(R.string.picker_title, R.string.tidy_chosen, R.string.vault_choose, R.string.vault_choose)

/** What a tap on a file of the vault opens: the app's own viewers only, nothing is handed to another app. */
data class VaultOpeners(
    val media: (String) -> Unit,
    val comic: (String, List<String>) -> Unit,
    val pdf: (String) -> Unit,
)

private enum class Dialogs { None, NewFolder, Erase, Export, Import }

/** The picker of the vault's own folders or of the storages, whichever is open; it sits above any page. */
@Composable
fun VaultPicker(model: FolderPickerModel, onChoose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val browsing = state ?: return
    FolderPickerDialog(
        state = browsing,
        marked = emptySet(),
        onOpen = model::openFolder,
        onToggle = onChoose,
        onClose = model::close,
        texts = MoveTexts,
        onStorages = model::open,
        onCreateFolder = model::createFolder,
        onCreateEdited = model::clearCreateProblem,
    )
}

/**
 * The private vault, once open: its folders, the viewers, taking files out, deleting them, and the password export. [onMove]
 * hands the chosen files and where each goes to the explorer's background paste; [moving] is true while it runs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(viewModel: VaultViewModel, moving: Boolean, openers: VaultOpeners, onMove: (Map<String, File>) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf(Dialogs.None) }
    var menuOpen by remember { mutableStateOf(false) }
    var importPassword by remember { mutableStateOf<CharArray?>(null) }
    val selecting = state.selection.isNotEmpty()

    val view = LocalView.current
    DisposableEffect(state.job) {
        view.keepScreenOn = state.job != VaultJob.None
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(state.message) {
        val text = when (val message = state.message) {
            null -> return@LaunchedEffect
            is VaultMessage.Exported -> resources.getString(R.string.vault_exported, message.name)
            VaultMessage.ExportFailed -> resources.getString(R.string.vault_export_failed)
            is VaultMessage.Imported -> resources.getQuantityString(R.plurals.vault_imported, message.files, message.files)
            VaultMessage.ImportFailed -> resources.getString(R.string.vault_import_failed)
            VaultMessage.RenameFailed -> resources.getString(R.string.vault_rename_failed)
            VaultMessage.IntoItself -> resources.getString(R.string.vault_into_itself)
        }
        viewModel.messageShown()
        scope.launch { snackbar.showSnackbar(text) }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val password = importPassword
        importPassword = null
        if (uri != null && password != null) {
            viewModel.import({
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("cannot open")
                ParcelFileDescriptor.AutoCloseInputStream(descriptor).channel
            }, password)
        }
    }

    BackHandler {
        if (selecting) viewModel.clearSelection() else if (!viewModel.up()) onBack()
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            selecting -> pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size)
                            state.atRoot -> stringResource(R.string.vault_title)
                            else -> state.dir.name
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (selecting) viewModel.clearSelection() else if (!viewModel.up()) onBack() }) {
                        Icon(
                            if (selecting) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(if (selecting) R.string.action_clear_selection else R.string.action_up),
                        )
                    }
                },
                actions = {
                    if (selecting) {
                        TextButton(onClick = viewModel::selectAll) { Text(stringResource(R.string.action_select_all)) }
                    } else {
                        IconButton(onClick = viewModel::lock) { Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.vault_lock)) }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more)) }
                            DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                                listOf(
                                    R.string.new_folder_title to Dialogs.NewFolder,
                                    R.string.vault_export to Dialogs.Export,
                                    R.string.vault_import to Dialogs.Import,
                                ).forEach { (label, target) ->
                                    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { menuOpen = false; dialog = target })
                                }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (selecting) {
                Surface(tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val grey = MaterialTheme.colorScheme.onSurfaceVariant
                        BarAction(Glyphs.Pencil, R.string.action_rename, grey, enabled = state.selection.size == 1 && !moving, onClick = viewModel::askRename)
                        BarAction(Glyphs.Cut, R.string.vault_move, grey, enabled = !moving, onClick = viewModel::askMove)
                        BarAction(Glyphs.Restore, R.string.vault_take_out, grey, enabled = !moving, onClick = viewModel::askTakeOut)
                        Spacer(Modifier.weight(1f))
                        BarAction(Glyphs.Trash, R.string.action_delete, MaterialTheme.colorScheme.error) { dialog = Dialogs.Erase }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when (val job = state.job) {
                VaultJob.None -> Unit
                is VaultJob.Exporting -> Progress(stringResource(R.string.vault_exporting, job.done, job.total))
                VaultJob.Importing -> Progress(stringResource(R.string.vault_importing))
            }
            if (moving) Progress(stringResource(R.string.vault_moving))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val entries = state.entries
                when {
                    entries == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    entries.isEmpty() -> Text(
                        stringResource(if (state.atRoot) R.string.vault_empty else R.string.vault_folder_empty),
                        Modifier.align(Alignment.Center).padding(32.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(entries, key = { it.path }) { entry ->
                            EntryRow(
                                entry = entry,
                                picked = entry.path in state.selection,
                                onClick = {
                                    if (selecting) {
                                        viewModel.toggle(entry.path)
                                    } else {
                                        when (entry.type) {
                                            FileType.Folder -> viewModel.openFolder(entry.path)
                                            FileType.Image, FileType.Gif, FileType.Video -> openers.media(entry.path)
                                            FileType.Comic -> openers.comic(entry.path, comicsAfter(entries.filter { it.type == FileType.Comic }.map { it.path }, entry.path))
                                            FileType.Pdf -> openers.pdf(entry.path)
                                            else -> scope.launch { snackbar.showSnackbar(resources.getString(R.string.vault_cannot_open)) }
                                        }
                                    }
                                },
                                onLongClick = { viewModel.toggle(entry.path) },
                            )
                        }
                    }
                }
            }
        }
    }
    VaultPicker(viewModel.outside) { onMove(viewModel.chooseOutside()) }
    state.rename?.let { RenameDialog(it, viewModel::setRenameText, viewModel::confirmRename, viewModel::dismissRename) }
    when (dialog) {
        Dialogs.None -> Unit
        Dialogs.NewFolder -> NewFolder(viewModel) { dialog = Dialogs.None }
        Dialogs.Erase -> AlertDialog(
            onDismissRequest = { dialog = Dialogs.None },
            title = { Text(pluralStringResource(R.plurals.vault_erase_title, state.selection.size, state.selection.size)) },
            text = { Text(stringResource(R.string.vault_erase_body)) },
            confirmButton = { PrimaryButton(onClick = { dialog = Dialogs.None; viewModel.erase() }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { QuietButton(onClick = { dialog = Dialogs.None }) { Text(stringResource(R.string.action_cancel)) } },
        )
        Dialogs.Export -> Password(twice = true, onDismiss = { dialog = Dialogs.None }) { password ->
            dialog = Dialogs.None
            viewModel.askExport(password)
        }
        Dialogs.Import -> Password(twice = false, onDismiss = { dialog = Dialogs.None }) { password ->
            dialog = Dialogs.None
            importPassword = password
            pickFile.launch(arrayOf("*/*"))
        }
    }
}

@Composable
private fun Progress(text: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRow(entry: FileEntry, picked: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (picked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(
                if (picked) Icons.Default.CheckCircle else if (entry.isDirectory) Glyphs.Drive else Glyphs.Book.takeIf { entry.type == FileType.Comic } ?: Glyphs.Frame,
                contentDescription = null,
                tint = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val model: Any? = when (entry.type) {
                FileType.Image, FileType.Gif, FileType.Video -> File(entry.path)
                FileType.Comic -> ComicCover(entry.path, entry.modifiedMillis, entry.sizeBytes)
                else -> null
            }
            if (model != null && !picked) AsyncImage(model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NewFolder(viewModel: VaultViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_folder_title)) },
        text = {
            OutlinedTextField(
                name,
                { name = it; refused = false },
                singleLine = true,
                isError = refused,
                supportingText = if (refused) ({ Text(stringResource(R.string.vault_bad_name)) }) else null,
            )
        },
        confirmButton = {
            PrimaryButton(
                onClick = { scope.launch { if (viewModel.createFolder(name) is CreateFolderResult.Created) onDismiss() else refused = true } },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.vault_create)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Asks the password of an export, typed twice when it is being set. */
@Composable
private fun Password(twice: Boolean, onDismiss: () -> Unit, onDone: (CharArray) -> Unit) {
    val first = remember { TextFieldState() }
    val second = remember { TextFieldState() }
    val valid = if (twice) first.text.length >= MinPasswordLength && first.text.contentEquals(second.text) else first.text.isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (twice) R.string.vault_export else R.string.vault_import)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (twice) Text(stringResource(R.string.vault_password_rule, MinPasswordLength), style = MaterialTheme.typography.bodyMedium)
                OutlinedSecureTextField(first, label = { Text(stringResource(R.string.vault_password)) }, textObfuscationMode = TextObfuscationMode.Hidden)
                if (twice) {
                    OutlinedSecureTextField(second, label = { Text(stringResource(R.string.vault_password_again)) }, textObfuscationMode = TextObfuscationMode.Hidden)
                }
            }
        },
        confirmButton = { PrimaryButton(onClick = { onDone(first.text.toString().toCharArray()) }, enabled = valid) { Text(stringResource(R.string.vault_continue)) } },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
