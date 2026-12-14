package com.sonson.zettaiexplorer.ui.viewer.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.PlaybackSpeeds
import com.sonson.zettaiexplorer.domain.VideoFit
import com.sonson.zettaiexplorer.domain.speedLabel
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ModalSheet

/**
 * Everything that can be done to the file on screen, in one panel from the bottom opened by the bar's "more" button, so the picture is
 * not crowded with buttons: for a video the two settings it has (speed, and how the picture fills the screen), then the actions as
 * rows, delete alone at the end in the destructive colour. Choosing a row closes the panel first, then acts.
 */
@Composable
fun ViewerActionsSheet(
    player: MediaPlayerState?,
    canEdit: Boolean,
    starred: Boolean,
    onDismiss: () -> Unit,
    onFavourite: () -> Unit,
    onTags: () -> Unit,
    onShare: () -> Unit,
    onCapture: () -> Unit,
    onEdit: () -> Unit,
    /** Opens the picture batch dialog for this picture; null for anything that is not a still picture. */
    onProcess: (() -> Unit)?,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    /** False in the vault: only how the video plays is offered. */
    actions: Boolean = true,
) {
    fun pick(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    ModalSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 8.dp)) {
            if (player != null) {
                SettingRow(R.string.video_speed) {
                    PlaybackSpeeds.forEach { value ->
                        FilterChip(selected = player.speed == value, onClick = { player.setSpeed(value) }, label = { Text(speedLabel(value)) })
                    }
                }
                SettingRow(R.string.video_picture) {
                    FilterChip(selected = player.fit == VideoFit.Fit, onClick = { player.fit = VideoFit.Fit }, label = { Text(stringResource(R.string.video_fit)) })
                    FilterChip(selected = player.fit == VideoFit.Fill, onClick = { player.fit = VideoFit.Fill }, label = { Text(stringResource(R.string.video_fill)) })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (!actions) return@Column
            ActionRow(if (starred) Icons.Default.Star else Glyphs.StarOutline, R.string.action_favourite, onClick = pick(onFavourite))
            ActionRow(Glyphs.Tag, R.string.action_tags, onClick = pick(onTags))
            ActionRow(Glyphs.Share, R.string.action_share, onClick = pick(onShare))
            if (player != null) ActionRow(Glyphs.Frame, R.string.action_capture_frame, onClick = pick(onCapture))
            if (canEdit) ActionRow(Glyphs.Crop, R.string.action_edit, onClick = pick(onEdit))
            if (onProcess != null) ActionRow(Glyphs.Resize, R.string.action_process_images, onClick = pick(onProcess))
            ActionRow(Glyphs.Pencil, R.string.action_rename, onClick = pick(onRename))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ActionRow(Glyphs.Trash, R.string.action_delete, color = MaterialTheme.colorScheme.error, onClick = pick(onDelete))
        }
    }
}

/** A setting with its name in front and its choices as chips, scrolling sideways when they do not fit. */
@Composable
private fun SettingRow(label: Int, choices: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { choices() }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: Int, color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(stringResource(label), color = color, style = MaterialTheme.typography.bodyLarge)
    }
}
