package com.sonson.zettaiexplorer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.browser.BrowserScreen
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.browser.Listing
import com.sonson.zettaiexplorer.ui.rules.RulesScreen
import com.sonson.zettaiexplorer.ui.settings.AppearanceDialog
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.trash.TrashScreen
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.viewer.image.ImageViewerScreen
import com.sonson.zettaiexplorer.ui.viewer.pdf.PdfViewerScreen
import com.sonson.zettaiexplorer.ui.viewer.video.VideoViewerScreen

/** Destinations. Keys carry ids (a path), never objects. */
sealed interface Screen {
    data object Browser : Screen
    data class ImageViewer(val path: String) : Screen
    data class VideoViewer(val path: String) : Screen
    data class PdfViewer(val path: String) : Screen
    data object Trash : Screen
    data object Rules : Screen
}

/**
 * Navigation 3 back stack: a plain list we push to and pop from. The browser and trash ViewModels live above the
 * stack so the folder, sort and scroll position survive opening and closing a screen.
 */
@Composable
fun AppRoot(
    browser: BrowserViewModel,
    trash: TrashViewModel,
    rules: RulesViewModel,
    transfer: DataTransfer,
    settings: SettingsViewModel,
) {
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    val backStack = remember { mutableStateListOf<Screen>(Screen.Browser) }
    val browserState by browser.state.collectAsStateWithLifecycle()

    // Leaving the trash may have restored files into the folder being browsed: reload it.
    fun pop() {
        if (backStack.removeLastOrNull() == Screen.Trash) browser.refresh()
    }

    NavDisplay(
        backStack = backStack,
        onBack = ::pop,
        entryProvider = entryProvider {
            entry<Screen.Browser> {
                BrowserScreen(
                    viewModel = browser,
                    onOpenImage = { path -> backStack.add(Screen.ImageViewer(path)) },
                    onOpenVideo = { path -> backStack.add(Screen.VideoViewer(path)) },
                    onOpenPdf = { path -> backStack.add(Screen.PdfViewer(path)) },
                    onOpenTrash = { backStack.add(Screen.Trash) },
                    onOpenRules = { backStack.add(Screen.Rules) },
                    transfer = transfer,
                    onOpenAppearance = { showAppearance = true },
                )
            }
            entry<Screen.PdfViewer> { key -> PdfViewerScreen(path = key.path, onBack = ::pop) }
            entry<Screen.VideoViewer> { key -> VideoViewerScreen(path = key.path, onBack = ::pop) }
            entry<Screen.Rules> {
                // Confirming a run goes back to the explorer, where the paste shows its banner and asks about clashes.
                RulesScreen(
                    viewModel = rules,
                    onRun = { paths, destination ->
                        pop()
                        browser.moveInto(paths, destination)
                    },
                    onBack = ::pop,
                )
            }
            entry<Screen.Trash> { TrashScreen(viewModel = trash, onBack = ::pop) }
            entry<Screen.ImageViewer> { key ->
                val images = (browserState.listing as? Listing.Content)?.entries
                    ?.filter { it.type == FileType.Image || it.type == FileType.Gif }
                    .orEmpty()
                ImageViewerScreen(entries = images, startPath = key.path, onBack = ::pop)
            }
        },
    )
    if (showAppearance) {
        val current by settings.appearance.collectAsStateWithLifecycle()
        current?.let {
            AppearanceDialog(it, onTheme = settings::setTheme, onFont = settings::setFont, onDone = { showAppearance = false })
        }
    }
}
