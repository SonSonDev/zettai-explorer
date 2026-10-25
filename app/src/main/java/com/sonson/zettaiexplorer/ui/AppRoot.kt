package com.sonson.zettaiexplorer.ui

import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerViewModel
import com.sonson.zettaiexplorer.ui.viewer.media.MediaViewerScreen
import com.sonson.zettaiexplorer.domain.FileEntry
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.ui.browser.BrowserScreen
import com.sonson.zettaiexplorer.ui.browser.BrowserViewModel
import com.sonson.zettaiexplorer.ui.browser.Listing
import com.sonson.zettaiexplorer.ui.rules.RulesScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesViewModel
import com.sonson.zettaiexplorer.ui.theme.Motion
import com.sonson.zettaiexplorer.ui.trash.TrashScreen
import com.sonson.zettaiexplorer.ui.trash.TrashViewModel
import com.sonson.zettaiexplorer.ui.viewer.pdf.PdfViewerScreen
import kotlinx.serialization.Serializable

/** Destinations. Keys carry ids (a path), never objects; serializable so the back stack is saved with the activity. */
@Serializable
sealed interface Screen : NavKey {
    @Serializable data object Browser : Screen
    @Serializable data class Media(val path: String) : Screen
    @Serializable data class PdfViewer(val path: String) : Screen
    @Serializable data object Trash : Screen
    @Serializable data object Rules : Screen
    @Serializable data object Settings : Screen
}

/**
 * Navigation 3 back stack: a list we push to and pop from, saved like `rememberSaveable` state, so a theme switch, a rotation or
 * a font change (which recreate the activity) keep the screen being shown instead of falling back to the explorer. The browser and trash ViewModels live above the
 * stack so the folder, sort and scroll position survive opening and closing a screen.
 */
@Composable
fun AppRoot(
    browser: BrowserViewModel,
    trash: TrashViewModel,
    rules: RulesViewModel,
    transfer: DataTransfer,
    settings: SettingsViewModel,
    newMediaViewer: (List<FileEntry>) -> MediaViewerViewModel,
) {
    val backStack = rememberNavBackStack(Screen.Browser)
    val browserState by browser.state.collectAsStateWithLifecycle()

    // Leaving the trash may have restored files into the folder being browsed: reload it.
    fun pop() {
        if (backStack.removeLastOrNull() == Screen.Trash) browser.refresh()
    }

    NavDisplay(
        backStack = backStack,
        onBack = ::pop,
        transitionSpec = { Motion.forward(this) },
        popTransitionSpec = { Motion.backward(this) },
        predictivePopTransitionSpec = { Motion.backward(this) },
        entryProvider = entryProvider {
            entry<Screen.Browser> {
                BrowserScreen(
                    viewModel = browser,
                    onOpenMedia = { path -> backStack.add(Screen.Media(path)) },
                    onOpenPdf = { path -> backStack.add(Screen.PdfViewer(path)) },
                    onOpenTrash = { backStack.add(Screen.Trash) },
                    onOpenRules = { backStack.add(Screen.Rules) },
                    onOpenSettings = { backStack.add(Screen.Settings) },
                )
            }
            entry<Screen.PdfViewer> { key -> PdfViewerScreen(path = key.path, onBack = ::pop) }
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
            entry<Screen.Settings> { SettingsScreen(viewModel = settings, transfer = transfer, onBack = ::pop) }
            entry<Screen.Trash> { TrashScreen(viewModel = trash, onBack = ::pop) }
            entry<Screen.Media> { key ->
                // The viewer takes a snapshot of the explorer's listing when it opens: the images and videos, in list order.
                val listing = (browserState.listing as? Listing.Content)?.entries.orEmpty()
                val viewer: MediaViewerViewModel = viewModel(
                    key = "media:${key.path}",
                    factory = viewModelFactory { initializer { newMediaViewer(listing) } },
                )
                // A delete or a rename made in the viewer leaves the explorer's listing out of date: reload it once the viewer has closed.
                DisposableEffect(viewer) { onDispose { if (viewer.state.value.changed) browser.refresh() } }
                MediaViewerScreen(viewModel = viewer, startPath = key.path, onBack = ::pop)
            }
        },
    )
}
