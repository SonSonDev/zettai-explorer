package com.sonson.zettaiexplorer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val LibraryPaneWidth = 280.dp

/** A library screen, with its panel fixed on the left when the window is wide. */
@Composable
internal fun LibraryFrame(wide: Boolean, panel: @Composable () -> Unit, content: @Composable () -> Unit) {
    if (!wide) {
        content()
        return
    }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.width(LibraryPaneWidth).fillMaxHeight().background(MaterialTheme.colorScheme.surface).statusBarsPadding().navigationBarsPadding()) {
            panel()
        }
        VerticalDivider()
        Box(Modifier.weight(1f)) { content() }
    }
}

/** The same links, closing the drawer they are tapped in first. */
internal fun LibraryLinks.closing(close: () -> Unit) = LibraryLinks(
    layout = layout,
    inPanel = inPanel,
    onOpenLibrary = { close(); onOpenLibrary(it) },
    onExplorer = { close(); onExplorer() },
)
