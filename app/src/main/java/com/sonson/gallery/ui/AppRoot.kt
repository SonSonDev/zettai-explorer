package com.sonson.gallery.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.sonson.gallery.domain.FileType
import com.sonson.gallery.ui.browser.BrowserScreen
import com.sonson.gallery.ui.browser.BrowserViewModel
import com.sonson.gallery.ui.browser.Listing
import com.sonson.gallery.ui.viewer.image.ImageViewerScreen

/** Destinations. Keys carry ids (a path), never objects. */
sealed interface Screen {
    data object Browser : Screen
    data class ImageViewer(val path: String) : Screen
}

/**
 * Navigation 3 back stack: a plain list we push to and pop from. The browser ViewModel lives above the stack so the
 * folder, sort and scroll position survive opening and closing the viewer.
 */
@Composable
fun AppRoot(browser: BrowserViewModel) {
    val backStack = remember { mutableStateListOf<Screen>(Screen.Browser) }
    val browserState by browser.state.collectAsStateWithLifecycle()

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Screen.Browser> {
                BrowserScreen(
                    viewModel = browser,
                    onOpenImage = { path -> backStack.add(Screen.ImageViewer(path)) },
                )
            }
            entry<Screen.ImageViewer> { key ->
                val images = (browserState.listing as? Listing.Content)?.entries
                    ?.filter { it.type == FileType.Image || it.type == FileType.Gif }
                    .orEmpty()
                ImageViewerScreen(
                    entries = images,
                    startPath = key.path,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
