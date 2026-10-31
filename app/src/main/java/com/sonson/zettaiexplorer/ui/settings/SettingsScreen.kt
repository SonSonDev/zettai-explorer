package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.ui.browser.rememberDataTransferActions
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import kotlinx.serialization.Serializable

/** The pages the settings are split into; the list shows one row for each. */
@Serializable
enum class SettingsPage(val title: Int, val summary: Int) {
    Appearance(R.string.settings_cat_appearance, R.string.settings_cat_appearance_summary),
    Folders(R.string.settings_cat_folders, R.string.settings_cat_folders_summary),
    Html(R.string.settings_html_title, R.string.settings_cat_html_summary),
    Data(R.string.settings_data_title, R.string.settings_cat_data_summary),
}

private fun SettingsPage.icon(): ImageVector = when (this) {
    SettingsPage.Appearance -> Glyphs.Contrast
    SettingsPage.Folders -> Glyphs.Folder
    SettingsPage.Html -> Glyphs.Html
    SettingsPage.Data -> Glyphs.Drive
}

/** The settings: a short list of categories, each opening its own page (see [SettingsPageScreen]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onOpen: (SettingsPage) -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = { SettingsTopBar(R.string.settings_title, onBack) }) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            SettingsPage.entries.forEach { page ->
                item(key = page.name) { CategoryRow(page, onClick = { onOpen(page) }) }
            }
        }
    }
}

@Composable
private fun CategoryRow(page: SettingsPage, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(page.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(page.title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(page.summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar(title: Int, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(title)) },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up)) }
        },
    )
}

/**
 * One page of the settings: the appearance (theme, typeface, the home page's entries; applied at once), the folders excluded from
 * scans and read by the player, the HTML pages' network, or the export and import of the organisation data. Sections of one page are
 * told apart by a heading and a hairline, not by cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPageScreen(page: SettingsPage, viewModel: SettingsViewModel, transfer: DataTransfer, onBack: () -> Unit) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val excluded by viewModel.excluded.collectAsStateWithLifecycle()
    val audioFolders by viewModel.audioPaths.collectAsStateWithLifecycle()
    val pickerPurpose by viewModel.pickerPurpose.collectAsStateWithLifecycle()
    val htmlNetwork by viewModel.htmlNetwork.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayout.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val picker by viewModel.picker.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val data = rememberDataTransferActions(transfer, snackbar)
    Scaffold(topBar = { SettingsTopBar(page.title, onBack) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            when (page) {
                SettingsPage.Appearance -> {
                    item { Heading(R.string.appearance_title, Glyphs.Contrast) }
                    item { appearance?.let { AppearanceSection(it, viewModel::setTheme, viewModel::setFont) } }
                    item { Divider() }
                    item { Heading(R.string.settings_home_title, Glyphs.Home) }
                    item { Hint(R.string.settings_home_hint) }
                    item { homeLayout?.let { HomeSettingsSection(it, viewModel::moveHomeEntry, viewModel::showHomeEntry) } }
                    item { ActionRow(R.string.settings_home_reset, Glyphs.Undo, viewModel::resetHomeLayout) }
                }
                SettingsPage.Folders -> {
                    item { Heading(R.string.settings_excluded_title, Glyphs.FolderOff) }
                    item { Hint(R.string.settings_excluded_hint) }
                    item { ActionRow(R.string.picker_choose, Glyphs.Folder, viewModel::openPicker) }
                    item { ExclusionAdd(form, viewModel::typeExcluded, viewModel::addExcluded) }
                    folderList(excluded, R.string.settings_excluded_empty, "excluded", R.string.excluded_remove, viewModel::removeExcluded)
                    item { Divider() }
                    item { Heading(R.string.settings_audio_title, Glyphs.Audio) }
                    item { Hint(R.string.settings_audio_hint) }
                    item { ActionRow(R.string.picker_choose, Glyphs.Folder, viewModel::openAudioPicker) }
                    folderList(audioFolders, R.string.settings_audio_empty, "audio", R.string.audio_folder_remove, viewModel::removeAudioFolder)
                }
                SettingsPage.Html -> {
                    item { htmlNetwork?.let { SwitchRow(R.string.settings_html_network, it, viewModel::setHtmlNetwork) } }
                    item { Hint(R.string.settings_html_hint, small = true) }
                }
                SettingsPage.Data -> {
                    item { ActionRow(R.string.export_data, Glyphs.TrayUp, data.onExport) }
                    item { ActionRow(R.string.import_data, Glyphs.TrayDown, data.onImport) }
                }
            }
        }
    }
    picker?.let { state ->
        FolderPickerDialog(
            state = state,
            marked = (if (pickerPurpose == PickerPurpose.Audio) audioFolders else excluded).orEmpty().toSet(),
            texts = if (pickerPurpose == PickerPurpose.Audio) AudioPickerTexts else ExcludePickerTexts,
            onOpen = viewModel::pickerOpen,
            onUp = viewModel::pickerUp,
            onToggle = viewModel::pickerToggleCurrent,
            onClose = viewModel::closePicker,
        )
    }
}

/** The explanation under a heading. */
@Composable
private fun Hint(text: Int, small: Boolean = false) {
    Text(
        stringResource(text),
        modifier = Modifier.padding(horizontal = 16.dp),
        style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The folders of a list (none while it loads), with its "nothing chosen" line and a cross on each. */
private fun LazyListScope.folderList(paths: List<String>?, empty: Int, keyPrefix: String, removeLabel: Int, onRemove: (String) -> Unit) {
    if (paths != null && paths.isEmpty()) {
        item {
            Text(stringResource(empty), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
    paths?.forEach { path -> item(key = "$keyPrefix:$path") { FolderRow(path, removeLabel) { onRemove(path) } } }
}
