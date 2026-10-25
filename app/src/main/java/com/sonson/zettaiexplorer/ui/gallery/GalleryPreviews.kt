package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GalleryCollection
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.collectionSummaries
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.galleryFolders
import com.sonson.zettaiexplorer.domain.groupByDay
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.time.ZoneOffset

private const val Day = 86_400_000L

private val previewEntries = listOf(
    FileEntry("/storage/emulated/0/DCIM/a.jpg", "a.jpg", FileType.Image, 2_000_000, 1_761_400_000_000),
    FileEntry("/storage/emulated/0/DCIM/b.mp4", "b.mp4", FileType.Video, 9_000_000, 1_761_400_000_000 - 60_000),
    FileEntry("/storage/emulated/0/DCIM/c.gif", "c.gif", FileType.Gif, 400_000, 1_761_400_000_000 - Day),
)

private val previewState = GalleryState(
    loading = false,
    entries = previewEntries,
    groups = groupByDay(previewEntries, ZoneOffset.UTC),
    favourites = setOf("/storage/emulated/0/DCIM/a.jpg"),
    tags = mapOf("/storage/emulated/0/DCIM/c.gif" to listOf("voyage")),
)

@Composable
private fun Preview(state: GalleryState, dark: Boolean) {
    val snackbar = remember { SnackbarHostState() }
    ZettaiExplorerTheme(darkTheme = dark) { GalleryContent(state, snackbar, GalleryActions()) }
}

@Preview(showBackground = true)
@Composable
private fun GalleryPreview() = Preview(previewState, dark = false)

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GalleryDarkPreview() = Preview(previewState, dark = true)

@Preview(showBackground = true)
@Composable
private fun GallerySelectionPreview() =
    Preview(previewState.copy(selection = setOf("/storage/emulated/0/DCIM/b.mp4")), dark = false)

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GallerySelectionDarkPreview() =
    Preview(previewState.copy(selection = setOf("/storage/emulated/0/DCIM/b.mp4")), dark = true)

@Preview(showBackground = true)
@Composable
private fun GalleryEmptyPreview() = Preview(GalleryState(loading = false), dark = false)

private val foldersState = previewState.copy(view = GalleryView.Folders, folders = galleryFolders(previewEntries))

@Preview(showBackground = true)
@Composable
private fun GalleryFoldersPreview() = Preview(foldersState, dark = false)

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GalleryFoldersDarkPreview() = Preview(foldersState, dark = true)

private val previewCollections = listOf(
    GalleryCollection(1, "Screenshots", listOf("/storage/emulated/0/DCIM", "/storage/emulated/0/Pictures/RetroArch")),
    GalleryCollection(2, "Empty", emptyList()),
)

private val collectionsState = previewState.copy(
    view = GalleryView.Collections,
    collections = previewCollections,
    summaries = collectionSummaries(previewEntries, previewCollections),
)

@Preview(showBackground = true)
@Composable
private fun GalleryCollectionsPreview() = Preview(collectionsState, dark = false)

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GalleryCollectionsDarkPreview() = Preview(collectionsState, dark = true)

private val shapedEntries = previewEntries.mapIndexed { index, entry -> entry.copy(aspectRatio = listOf(1.5f, 0.7f, 1.8f)[index % 3]) }

private val shapedState = previewState.copy(entries = shapedEntries, groups = groupByDay(shapedEntries, ZoneOffset.UTC))

@Preview(showBackground = true)
@Composable
private fun GalleryMosaicPreview() = Preview(shapedState.copy(layout = GalleryLayout.Mosaic), dark = false)

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun GalleryMasonryDarkPreview() = Preview(shapedState.copy(layout = GalleryLayout.Masonry), dark = true)

@Preview(showBackground = true)
@Composable
private fun GalleryColumnPreview() = Preview(shapedState.copy(layout = GalleryLayout.Column), dark = false)

@Composable
private fun WidePreview(state: GalleryState, dark: Boolean) {
    val snackbar = remember { SnackbarHostState() }
    ZettaiExplorerTheme(darkTheme = dark) { GalleryContent(state, snackbar, GalleryActions(), wide = true) }
}

@Preview(showBackground = true, widthDp = 900, heightDp = 560)
@Composable
private fun GalleryFoldersWidePreview() = WidePreview(foldersState.copy(folder = foldersState.folders.first().path), dark = false)

@Preview(showBackground = true, widthDp = 900, heightDp = 560, backgroundColor = 0xFF121212)
@Composable
private fun GalleryCollectionsWideDarkPreview() = WidePreview(collectionsState.copy(collection = 1L), dark = true)
