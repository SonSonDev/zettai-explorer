package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.ModalSheet
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.styledRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import com.sonson.zettaiexplorer.ui.browser.message
import com.sonson.zettaiexplorer.ui.theme.FieldActionButton
import java.io.File

/**
 * The words of the picker for one use: its title, the mark on a folder already chosen, and the action under the list. With [named] the
 * action also names the folder it applies to ("Move here · ZSorted"), for the short wordings where that fits.
 */
data class PickerTexts(val title: Int, val mark: Int, val add: Int, val remove: Int, val named: Boolean = false)

/** The settings page's use: choosing the folders to exclude from scans. */
val ExcludePickerTexts = PickerTexts(R.string.picker_title, R.string.picker_excluded_mark, R.string.picker_exclude, R.string.picker_include)

/** A section's use: choosing the folders it reads from. */
val IncludePickerTexts = PickerTexts(R.string.picker_title, R.string.picker_included_mark, R.string.picker_include_add, R.string.picker_include_remove)

/**
 * A panel from the bottom to choose a folder without typing a path (docs/DESIGN.md, "Modals"): the path as tappable steps, the
 * sub-folders of the folder shown as rows with a chevron (a tap goes in), and under them the one action, which names its target when
 * [PickerTexts.named]. With several volumes it opens on their list, otherwise inside the only one. The panel keeps its height whatever the
 * folder holds, so the action never moves under the finger. Folders already chosen ([marked]) carry a mark; nothing is chosen from the list
 * of storages. [onStorages] (several volumes only) goes back to that list. [recents] are shortcuts to the last destinations. With
 * [onCreateFolder] a "+" at the end of the path makes a folder inside the one shown and goes into it.
 */
@Composable
fun FolderPickerDialog(
    state: PickerState,
    marked: Set<String>,
    onOpen: (File) -> Unit,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    texts: PickerTexts = ExcludePickerTexts,
    onStorages: (() -> Unit)? = null,
    recents: List<String> = emptyList(),
    onCreateFolder: ((String) -> Unit)? = null,
    onCreateEdited: () -> Unit = {},
) {
    val dir = state.dir
    // The creation form replaces the footer; it closes by itself once the folder is made and the picker has moved into it.
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(dir) { creating = false }
    ModalSheet(onDismiss = onClose) {
        Text(
            stringResource(texts.title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Breadcrumb(dir, state.volumes, onOpen, if (state.volumes.size > 1) onStorages else null) }
            if (onCreateFolder != null && dir != null && !creating) {
                IconButton(onClick = { creating = true }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_folder_title))
                }
            }
        }
        if (recents.isNotEmpty()) RecentChips(recents, onOpen)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.6f)) {
            if (dir == null) {
                items(state.volumes, key = { it.path }) { volume ->
                    PickerRow(Glyphs.Drive, volume.label ?: stringResource(R.string.storage_root), chevron = true, markText = null) { onOpen(volume.dir) }
                }
            } else {
                items(state.folders, key = { it.path }) { folder ->
                    val mark = if (folder.path in marked) stringResource(texts.mark) else null
                    PickerRow(Glyphs.Folder, folder.name, chevron = true, markText = mark) { onOpen(folder) }
                }
                if (state.folders.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            stringResource(R.string.picker_empty),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (creating && onCreateFolder != null) {
            NewFolderForm(state, onCreateFolder, onCreateEdited, onCancel = { creating = false })
        } else {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuietButton(onClick = onClose) { Text(stringResource(R.string.picker_close)) }
                Spacer(Modifier.weight(1f))
                if (dir != null) {
                    val label = stringResource(if (dir.path in marked) texts.remove else texts.add)
                    // A storage's root is named by the storage ("Internal storage"), not by its folder on disk (which is "0").
                    val volume = state.volumes.firstOrNull { it.dir == dir }
                    val target = if (volume != null) volume.label ?: stringResource(R.string.storage_root) else dir.name
                    PrimaryButton(onClick = onToggle) {
                        Text(if (texts.named) "$label \u00b7 $target" else label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** The name of the folder to make, with its "+" button attached; the reason a name was refused is written under the field. */
@Composable
private fun NewFolderForm(state: PickerState, onCreate: (String) -> Unit, onEdited: () -> Unit, onCancel: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val problem = state.createProblem
    val failed = state.createFailed
    val canCreate = name.isNotBlank()
    Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    onEdited()
                },
                modifier = Modifier.weight(1f).focusRequester(focus),
                singleLine = true,
                label = { Text(stringResource(R.string.new_folder_hint)) },
                isError = problem != null || failed,
                supportingText = when {
                    problem != null -> ({ Text(stringResource(problem.message())) })
                    failed -> ({ Text(stringResource(R.string.new_folder_failed)) })
                    else -> null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canCreate) onCreate(name) }),
            )
            // Level with the field, not with its supporting text.
            FieldActionButton(
                onClick = { onCreate(name) },
                icon = Icons.Default.Add,
                contentDescription = stringResource(R.string.new_folder_create),
                enabled = canCreate,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        QuietButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
    }
}

/** The last destinations as chips, newest first: one tap puts the picker inside that folder. */
@Composable
private fun RecentChips(paths: List<String>, onOpen: (File) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.picker_recent), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        paths.forEach { path ->
            FilterChip(
                selected = false,
                onClick = { onOpen(File(path)) },
                label = { Text(File(path).name, maxLines = 1) },
                leadingIcon = { Icon(Glyphs.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

/** The path as steps from the storage's root to the folder shown; every step but the last opens that folder. Scrolls to the deepest one. */
@Composable
private fun Breadcrumb(dir: File?, volumes: List<StorageRoot>, onOpen: (File) -> Unit, onStorages: (() -> Unit)?) {
    val scroll = rememberScrollState()
    LaunchedEffect(dir) { scroll.animateScrollTo(scroll.maxValue) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onStorages != null && dir != null) {
            Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onStorages), contentAlignment = Alignment.Center) {
                Icon(Glyphs.Drive, contentDescription = stringResource(R.string.picker_storages), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        if (dir == null) {
            Crumb(stringResource(R.string.picker_storages), last = true, onClick = {})
            return@Row
        }
        val root = volumes.firstOrNull { dir == it.dir || dir.startsWith(it.dir) }
        val steps = buildList {
            var step: File? = dir
            while (step != null && (root == null || step != root.dir)) {
                add(step)
                step = step.parentFile
            }
            if (root != null) add(root.dir)
        }.reversed()
        steps.forEachIndexed { index, step ->
            if (index > 0) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
            val label = if (index == 0 && root != null) root.label ?: stringResource(R.string.storage_root) else step.name
            Crumb(label, last = index == steps.lastIndex) { onOpen(step) }
        }
    }
}

/** One step of the path, centred in 48 dp of height; the last one is the folder shown (heavier, not pressable). */
@Composable
private fun Crumb(label: String, last: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clickable(enabled = !last, role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            fontWeight = if (last) FontWeight.Medium else null,
            maxLines = 1,
        )
    }
}

/** A row of the list: the explorer's own row look (height, hairline), a type icon, the name, a chevron that says it opens, a mark if chosen. */
@Composable
private fun PickerRow(icon: ImageVector, label: String, chevron: Boolean, markText: String?, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Row(
        Modifier
            .styledRow(selected = markText != null)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(style.badgeSize), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = LocalTypeTints.current.folder, modifier = Modifier.size(24.dp))
        }
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (markText != null) {
            Text(markText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (chevron) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}
