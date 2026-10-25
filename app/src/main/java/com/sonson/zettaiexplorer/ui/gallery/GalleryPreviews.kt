package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.groupByDay
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.time.ZoneOffset

private const val Day = 86_400_000L

private val previewEntries = listOf(
    FileEntry("/storage/emulated/0/DCIM/a.jpg", "a.jpg", FileType.Image, 2_000_000, 1_761_400_000_000),
    FileEntry("/storage/emulated/0/DCIM/b.mp4", "b.mp4", FileType.Video, 9_000_000, 1_761_400_000_000 - 60_000),
    FileEntry("/storage/emulated/0/DCIM/c.gif", "c.gif", FileType.Gif, 400_000, 1_761_400_000_000 - Day),
)

private val previewState = GalleryState(loading = false, entries = previewEntries, groups = groupByDay(previewEntries, ZoneOffset.UTC))

@Preview(showBackground = true)
@Composable
private fun GalleryPreview() {
    ZettaiExplorerTheme(darkTheme = false) { GalleryContent(previewState, {}, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GalleryDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { GalleryContent(previewState, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun GalleryEmptyPreview() {
    ZettaiExplorerTheme(darkTheme = false) { GalleryContent(GalleryState(loading = false), {}, {}, {}, {}) }
}
