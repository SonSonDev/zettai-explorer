package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.sonson.zettaiexplorer.data.files.Clipboard
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.io.File

private val previewEntries = listOf(
    FileEntry("/storage/emulated/0/DCIM", "DCIM", FileType.Folder, 0, 1_700_000_000_000),
    FileEntry("/storage/emulated/0/photo.jpg", "photo.jpg", FileType.Image, 2_400_000, 1_700_000_000_000),
    FileEntry("/storage/emulated/0/doc.pdf", "a-very-long-document-name-that-must-be-truncated.pdf", FileType.Pdf, 820_000, 1_700_000_000_000),
    FileEntry("/storage/emulated/0/app.apk", "app.apk", FileType.Apk, 31_000_000, 1_700_000_000_000),
)

private val previewState = BrowserState(
    dir = File("/storage/emulated/0/Download"),
    atRoot = false,
    listing = Listing.Content(previewEntries),
    tags = mapOf("/storage/emulated/0/photo.jpg" to listOf("voyage", "plage")),
    favourites = setOf("/storage/emulated/0/doc.pdf"),
)

@Preview(showBackground = true)
@Composable
private fun BrowserContentPreview() {
    ZettaiExplorerTheme(darkTheme = false) { BrowserContent(previewState, BrowserActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun BrowserContentDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { BrowserContent(previewState, BrowserActions()) }
}

@Preview(showBackground = true)
@Composable
private fun BrowserContentSoberPreview() {
    ZettaiExplorerTheme(Appearance(ThemeChoice.Sober, FontChoice.System), darkTheme = false) {
        BrowserContent(previewState, BrowserActions())
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowserContentInkPreview() {
    ZettaiExplorerTheme(Appearance(ThemeChoice.Ink), darkTheme = false) { BrowserContent(previewState, BrowserActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121824)
@Composable
private fun BrowserContentInkDarkPreview() {
    ZettaiExplorerTheme(Appearance(ThemeChoice.Ink), darkTheme = true) { BrowserContent(previewState, BrowserActions()) }
}

@Preview(showBackground = true)
@Composable
private fun BrowserGridPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        BrowserContent(previewState.copy(viewMode = ViewMode.Grid), BrowserActions())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun BrowserGridDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) {
        BrowserContent(
            previewState.copy(viewMode = ViewMode.Grid, selection = setOf("/storage/emulated/0/photo.jpg")),
            BrowserActions(),
        )
    }
}

@Preview(showBackground = true, widthDp = 1000, heightDp = 600)
@Composable
private fun BrowserTabletPreview() {
    val root = File("/storage/emulated/0")
    val dcim = File(root, "DCIM")
    ZettaiExplorerTheme(darkTheme = false) {
        BrowserContent(
            previewState.copy(
                root = root,
                dir = dcim,
                atRoot = false,
                treeExpanded = setOf(root.path, dcim.path),
                treeChildren = mapOf(
                    root.path to listOf(dcim, File(root, "Download"), File(root, "Music")),
                    dcim.path to listOf(File(dcim, "Camera"), File(dcim, "Screenshots")),
                ),
            ),
            BrowserActions(),
            twoPane = true,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowserSearchPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        BrowserContent(
            previewState.copy(searchOpen = true, query = "photo", listing = Listing.Content(previewEntries.filter { "photo" in it.name })),
            BrowserActions(),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun BrowserSearchEmptyDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) {
        BrowserContent(previewState.copy(searchOpen = true, query = "zzz", listing = Listing.Empty), BrowserActions())
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowserSelectionPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        BrowserContent(
            previewState.copy(selection = setOf("/storage/emulated/0/photo.jpg", "/storage/emulated/0/app.apk")),
            BrowserActions(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowserPastePreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        BrowserContent(
            previewState.copy(clipboard = Clipboard(listOf("/a", "/b"), ClipboardMode.Cut)),
            BrowserActions(),
            canPaste = true,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowserEmptyPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        BrowserContent(previewState.copy(listing = Listing.Empty), BrowserActions())
    }
}

@Preview(showBackground = true)
@Composable
private fun RenameDialogPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        RenameDialog(
            prompt = RenamePrompt("/a/photo.jpg", "photo.jpg", "photo.jpg", com.sonson.zettaiexplorer.domain.NameProblem.Taken),
            onTextChange = {},
            onConfirm = {},
            onDismiss = {},
        )
    }
}
