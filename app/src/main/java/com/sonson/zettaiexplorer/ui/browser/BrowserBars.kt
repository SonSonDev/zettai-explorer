package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.Progress

internal val BarButtonHeight = 48.dp

/**
 * Bottom bar while files are selected: frequent actions on the left (each an icon over its label, so they are told apart at a
 * glance), the destructive one alone on the far right. Rename and "Folder" need exactly one item (the latter only in a list of results); share needs files only (no folder).
 */
@Composable
fun SelectionBar(
    canRename: Boolean,
    canShare: Boolean,
    starred: Boolean,
    onFavourite: () -> Unit,
    onTags: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    /** Cut, Copy and Rename belong to a folder being browsed; a list that cannot paste (the Gallery) leaves them out. */
    clipboardActions: Boolean = true,
    /** In a list of results: opens the folder of the one item selected. Null where the list is a folder (there is nowhere to go). */
    onShowFolder: (() -> Unit)? = null,
    canShowFolder: Boolean = false,
    /** Zips the selection into the folder being browsed; null where there is no such folder (a list of results, the Gallery). */
    onZip: (() -> Unit)? = null,
    /** Opens the properties of the one item selected; null where there is no such dialog (the Gallery). */
    onProperties: (() -> Unit)? = null,
    canProperties: Boolean = false,
    /** Puts the full path of every selected item on the clipboard; null where paths mean nothing to show (the Gallery). */
    onCopyPath: (() -> Unit)? = null,
    /** Pins a shortcut to the one item selected on the home screen; null where there is no such entry (the Gallery). */
    onPin: (() -> Unit)? = null,
    canPin: Boolean = false,
    /** Move or copy the selection to a folder chosen from a picker. */
    onMoveTo: (() -> Unit)? = null,
    onCopyTo: (() -> Unit)? = null,
    /** Opens the one file selected in the text editor whatever its extension; null where there is no editor entry (the Gallery). */
    onEditText: (() -> Unit)? = null,
    canEditText: Boolean = false,
    /** Opens the picture batch dialog; null where there is none. Enabled only when the selection holds nothing but still pictures. */
    onProcessImages: (() -> Unit)? = null,
    onMoveToVault: (() -> Unit)? = null,
    canProcessImages: Boolean = false,
) {
    val grey = MaterialTheme.colorScheme.onSurface
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The frequent actions scroll when the screen is narrow or the font large; Delete stays put, whole, on the right.
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                if (clipboardActions) {
                    BarAction(Glyphs.Cut, R.string.action_cut, grey, onClick = onCut)
                    BarAction(Glyphs.Copy, R.string.action_copy, grey, onClick = onCopy)
                    BarAction(Glyphs.Pencil, R.string.action_rename, grey, enabled = canRename, onClick = onRename)
                }
                if (onShowFolder != null) BarAction(Glyphs.Folder, R.string.action_show_folder, grey, enabled = canShowFolder, onClick = onShowFolder)
                BarAction(Glyphs.Share, R.string.action_share, grey, enabled = canShare, onClick = onShare)
                BarAction(
                    icon = if (starred) Icons.Default.Star else Glyphs.StarOutline,
                    label = R.string.action_favourite,
                    tint = if (starred) MaterialTheme.colorScheme.primary else grey,
                    onClick = onFavourite,
                )
                MoreActions(
                    tint = grey,
                    onZip = if (clipboardActions) onZip else null,
                    onTags = onTags,
                    onProperties = onProperties,
                    canProperties = canProperties,
                    onCopyPath = onCopyPath,
                    onPin = onPin,
                    canPin = canPin,
                    onMoveTo = onMoveTo,
                    onCopyTo = onCopyTo,
                    onEditText = onEditText,
                    canEditText = canEditText,
                    onProcessImages = onProcessImages,
                    onMoveToVault = onMoveToVault,
                    canProcessImages = canProcessImages,
                )
            }
            BarAction(Glyphs.Trash, R.string.action_delete, MaterialTheme.colorScheme.error, onClick = onDelete)
        }
    }
}

/**
 * The actions used less often, behind one "More" button so the bar always fits a phone and nothing hides past its edge: Zip (where a
 * folder is being browsed), Tags and Properties (one item at a time).
 */
@Composable
private fun MoreActions(
    tint: Color,
    onZip: (() -> Unit)?,
    onTags: () -> Unit,
    onProperties: (() -> Unit)?,
    canProperties: Boolean,
    onCopyPath: (() -> Unit)?,
    onPin: (() -> Unit)?,
    canPin: Boolean,
    onMoveTo: (() -> Unit)?,
    onCopyTo: (() -> Unit)?,
    onEditText: (() -> Unit)?,
    canEditText: Boolean,
    onProcessImages: (() -> Unit)?,
    onMoveToVault: (() -> Unit)?,
    canProcessImages: Boolean,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        BarAction(Icons.Default.MoreVert, R.string.action_more, tint, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onMoveTo != null) MoreItem(Glyphs.Cut, R.string.action_move_to) { open = false; onMoveTo() }
            if (onCopyTo != null) MoreItem(Glyphs.Copy, R.string.action_copy_to) { open = false; onCopyTo() }
            if (onZip != null) MoreItem(Glyphs.Archive, R.string.action_zip) { open = false; onZip() }
            if (onMoveToVault != null) MoreItem(Icons.Default.Lock, R.string.vault_move_in) { open = false; onMoveToVault() }
            if (onEditText != null) MoreItem(Glyphs.Pencil, R.string.action_edit_text, enabled = canEditText) { open = false; onEditText() }
            if (onProcessImages != null) MoreItem(Glyphs.Resize, R.string.action_process_images, enabled = canProcessImages) { open = false; onProcessImages() }
            MoreItem(Glyphs.Tag, R.string.action_tags) { open = false; onTags() }
            if (onCopyPath != null) MoreItem(Glyphs.Copy, R.string.action_copy_path) { open = false; onCopyPath() }
            if (onPin != null) MoreItem(Glyphs.Home, R.string.action_pin_home, enabled = canPin) { open = false; onPin() }
            if (onProperties != null) MoreItem(Glyphs.Info, R.string.action_properties, enabled = canProperties) { open = false; onProperties() }
        }
    }
}

@Composable
private fun MoreItem(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) },
        enabled = enabled,
        onClick = onClick,
    )
}

/** One action of the bar: an icon over a short label, at least 56 by 56 dp. A disabled one is dimmed. */
@Composable
internal fun BarAction(icon: ImageVector, label: Int, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    val color = if (enabled) tint else tint.copy(alpha = 0.38f)
    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/** Bottom bar while the clipboard holds files and nothing is selected: paste into the folder being browsed. */
@Composable
fun PasteBar(
    mode: ClipboardMode,
    count: Int,
    canPaste: Boolean,
    busy: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = pluralStringResource(
                        if (mode == ClipboardMode.Cut) R.plurals.clipboard_move else R.plurals.clipboard_copy,
                        count,
                        count,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!canPaste && !busy) {
                    Text(
                        text = stringResource(R.string.paste_pick_other),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            QuietButton(onClick = onCancel, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_cancel))
            }
            PrimaryButton(onClick = onPaste, enabled = canPaste && !busy, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_paste_here))
            }
        }
    }
}

@Composable
fun ProgressBanner(progress: Progress, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.progress_working, progress.done.coerceAtMost(progress.total), progress.total) +
                    if (progress.current.isNotEmpty()) " · ${progress.current}" else "",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f),
            )
            QuietButton(onClick = onCancel, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_cancel))
            }
        }
        LinearProgressIndicator(
            progress = { if (progress.total == 0) 0f else progress.done.toFloat() / progress.total },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}
