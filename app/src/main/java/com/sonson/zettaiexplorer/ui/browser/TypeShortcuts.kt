package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.TypeFilter

/** Shortcuts shown at the storage root: the favourites, four type scans and the Download folder. */
@Composable
fun TypeShortcuts(onFavourites: () -> Unit, onType: (TypeFilter) -> Unit, onDownloads: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(onClick = onFavourites, label = { Text(stringResource(R.string.shortcut_favourites)) })
        TypeFilter.entries.forEach { filter ->
            AssistChip(onClick = { onType(filter) }, label = { Text(stringResource(filter.label())) })
        }
        AssistChip(onClick = onDownloads, label = { Text(stringResource(R.string.shortcut_downloads)) })
    }
}

internal fun TypeFilter.label(): Int = when (this) {
    TypeFilter.Images -> R.string.shortcut_images
    TypeFilter.Videos -> R.string.shortcut_videos
    TypeFilter.Pdf -> R.string.shortcut_pdf
    TypeFilter.Apk -> R.string.shortcut_apk
}
