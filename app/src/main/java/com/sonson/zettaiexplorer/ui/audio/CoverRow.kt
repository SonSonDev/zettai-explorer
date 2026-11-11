package com.sonson.zettaiexplorer.ui.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/**
 * The picture of a song (or of every song of a batch) and what can be done with it: choose another, or take it out. [mixed] says the songs
 * of a batch hold different pictures, so none is shown; [busy] switches the buttons off while the file is being written or the chosen
 * image prepared, [preparing] also shows the progress ring.
 */
@Composable
fun CoverRow(
    cover: ByteArray?,
    mixed: Boolean,
    unreadable: Boolean,
    busy: Boolean,
    preparing: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(96.dp).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            // The icon stays under the picture: it shows while the picture is decoded and when there is none.
            Icon(Glyphs.Audio, contentDescription = stringResource(R.string.songtags_cover_none), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            cover?.let { AsyncImage(it, contentDescription = stringResource(R.string.songtags_cover_current), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            if (preparing) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SecondaryButton(onClick = onPick, enabled = !busy) {
                Text(stringResource(if (cover == null && !mixed) R.string.songtags_cover_add else R.string.songtags_cover_change))
            }
            if (cover != null || mixed) QuietButton(onClick = onRemove, enabled = !busy) { Text(stringResource(R.string.songtags_cover_remove)) }
            if (mixed) {
                Text(stringResource(R.string.songtags_cover_mixed), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            if (unreadable) {
                Text(stringResource(R.string.songtags_cover_unreadable), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
