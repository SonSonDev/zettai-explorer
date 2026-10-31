package com.sonson.zettaiexplorer.ui.settings

import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.ui.browser.rememberDataTransferActions

/**
 * The settings page: the appearance (theme and typeface, applied at once), the folders excluded from scans, and the export and
 * import of the organisation data. Sections are told apart by a heading and a hairline, not by cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, transfer: DataTransfer, onBack: () -> Unit) {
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item { Heading(R.string.appearance_title, Glyphs.Contrast) }
            item {
                appearance?.let { AppearanceSection(it, viewModel::setTheme, viewModel::setFont) }
            }
            item { Divider() }
            item { Heading(R.string.settings_home_title, Glyphs.Home) }
            item {
                Text(
                    stringResource(R.string.settings_home_hint),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { homeLayout?.let { HomeSettingsSection(it, viewModel::moveHomeEntry, viewModel::showHomeEntry) } }
            item { ActionRow(R.string.settings_home_reset, Glyphs.Undo, viewModel::resetHomeLayout) }
            item { Divider() }
            item { Heading(R.string.settings_html_title, Glyphs.Html) }
            item { htmlNetwork?.let { SwitchRow(R.string.settings_html_network, it, viewModel::setHtmlNetwork) } }
            item {
                Text(
                    stringResource(R.string.settings_html_hint),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { Divider() }
            item { Heading(R.string.settings_excluded_title, Glyphs.FolderOff) }
            item {
                Text(
                    stringResource(R.string.settings_excluded_hint),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { ActionRow(R.string.picker_choose, Glyphs.Folder, viewModel::openPicker) }
            item { ExclusionAdd(form, viewModel::typeExcluded, viewModel::addExcluded) }
            val folders = excluded
            if (folders != null && folders.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.settings_excluded_empty),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            folders?.let { list ->
                list.forEach { path -> item(key = "excluded:$path") { FolderRow(path, R.string.excluded_remove) { viewModel.removeExcluded(path) } } }
            }
            item { Divider() }
            item { Heading(R.string.settings_audio_title, Glyphs.Audio) }
            item {
                Text(
                    stringResource(R.string.settings_audio_hint),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { ActionRow(R.string.picker_choose, Glyphs.Folder, viewModel::openAudioPicker) }
            val music = audioFolders
            if (music != null && music.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.settings_audio_empty),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            music?.let { list ->
                list.forEach { path -> item(key = "audio:$path") { FolderRow(path, R.string.audio_folder_remove) { viewModel.removeAudioFolder(path) } } }
            }
            item { Divider() }
            item { Heading(R.string.settings_data_title, Glyphs.Drive) }
            item { ActionRow(R.string.export_data, Glyphs.TrayUp, data.onExport) }
            item { ActionRow(R.string.import_data, Glyphs.TrayDown, data.onImport) }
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

/** A label with a switch, the whole row being the target. */
@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(vertical = 8.dp))

@Composable
private fun Heading(text: Int, icon: ImageVector) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            stringResource(text),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AppearanceSection(appearance: Appearance, onTheme: (ThemeChoice) -> Unit, onFont: (FontChoice) -> Unit) {
    Column {
        Subheading(R.string.appearance_theme)
        Column(Modifier.selectableGroup()) {
            Choice(stringResource(R.string.theme_ma), appearance.theme == ThemeChoice.Ma) { onTheme(ThemeChoice.Ma) }
            Choice(stringResource(R.string.theme_ink), appearance.theme == ThemeChoice.Ink) { onTheme(ThemeChoice.Ink) }
            Choice(stringResource(R.string.theme_sober), appearance.theme == ThemeChoice.Sober) { onTheme(ThemeChoice.Sober) }
        }
        Subheading(R.string.appearance_font)
        Column(Modifier.selectableGroup()) {
            Choice(stringResource(R.string.font_zen), appearance.font == FontChoice.ZenKaku) { onFont(FontChoice.ZenKaku) }
            Choice(stringResource(R.string.font_system), appearance.font == FontChoice.System) { onFont(FontChoice.System) }
        }
        Text(
            stringResource(R.string.appearance_note),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Subheading(text: Int) {
    Text(stringResource(text), modifier = Modifier.padding(start = 16.dp, top = 8.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ExclusionAdd(form: ExclusionForm, onType: (String) -> Unit, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = form.typed,
            onValueChange = onType,
            label = { Text(stringResource(R.string.excluded_path_hint)) },
            singleLine = true,
            isError = form.problem != null,
            supportingText = { form.problem?.let { Text(stringResource(it.message())) } },
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAdd, enabled = form.typed.isNotBlank(), modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.excluded_add))
        }
    }
}

private fun ExclusionProblem.message(): Int = when (this) {
    ExclusionProblem.Invalid -> R.string.excluded_err_invalid
    ExclusionProblem.Outside -> R.string.excluded_err_outside
    ExclusionProblem.WholeVolume -> R.string.excluded_err_volume
    ExclusionProblem.NotAFolder -> R.string.excluded_err_missing
}

@Composable
private fun FolderRow(path: String, removeLabel: Int, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Glyphs.Folder, contentDescription = null, tint = LocalTypeTints.current.folder, modifier = Modifier.size(20.dp))
        Text(path, modifier = Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = onRemove) {
            Icon(Icons.Default.Close, contentDescription = stringResource(removeLabel, path))
        }
    }
}

@Composable
private fun ActionRow(label: Int, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}
