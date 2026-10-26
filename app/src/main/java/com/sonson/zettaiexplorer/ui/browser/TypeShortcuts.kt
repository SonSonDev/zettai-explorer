package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.glyph

/** Shortcuts shown at the storage root: the Gallery, the favourites, six type scans and the Download folder. */
@Composable
fun TypeShortcuts(onGallery: () -> Unit, onMusic: () -> Unit, onFavourites: () -> Unit, onType: (TypeFilter) -> Unit, onDownloads: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val grey = MaterialTheme.colorScheme.onSurfaceVariant
        AssistChip(onClick = onGallery, label = { Text(stringResource(R.string.shortcut_gallery)) }, leadingIcon = { ChipIcon(Glyphs.Gallery, grey) })
        AssistChip(onClick = onMusic, label = { Text(stringResource(R.string.shortcut_music)) }, leadingIcon = { ChipIcon(Glyphs.Audio, grey) })
        AssistChip(onClick = onFavourites, label = { Text(stringResource(R.string.shortcut_favourites)) }, leadingIcon = { ChipIcon(Glyphs.StarOutline, grey) })
        TypeFilter.entries.forEach { filter ->
            AssistChip(
                onClick = { onType(filter) },
                label = { Text(stringResource(filter.label())) },
                leadingIcon = { ChipIcon(filter.fileType().glyph(), LocalTypeTints.current.of(filter.fileType())) },
            )
        }
        AssistChip(onClick = onDownloads, label = { Text(stringResource(R.string.shortcut_downloads)) }, leadingIcon = { ChipIcon(Glyphs.TrayDown, grey) })
    }
}

@Composable
private fun ChipIcon(icon: ImageVector, tint: Color) = Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))

/** The kind of file a shortcut stands for, to borrow its icon and its tint. */
internal fun TypeFilter.fileType(): FileType = when (this) {
    TypeFilter.Images -> FileType.Image
    TypeFilter.Videos -> FileType.Video
    TypeFilter.Audio -> FileType.Audio
    TypeFilter.Pdf -> FileType.Pdf
    TypeFilter.Html -> FileType.Html
    TypeFilter.Apk -> FileType.Apk
}

internal fun TypeFilter.label(): Int = when (this) {
    TypeFilter.Images -> R.string.shortcut_images
    TypeFilter.Videos -> R.string.shortcut_videos
    TypeFilter.Audio -> R.string.shortcut_audio
    TypeFilter.Pdf -> R.string.shortcut_pdf
    TypeFilter.Html -> R.string.shortcut_html
    TypeFilter.Apk -> R.string.shortcut_apk
}
