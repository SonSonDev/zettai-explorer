package com.sonson.zettaiexplorer.ui.library

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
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

/** 360 dp from a window of 840 dp (a phone in landscape): long tag names need the room; 280 dp below that. */
@Composable
internal fun libraryPaneWidth(): Dp {
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return if (window >= 840.dp) 360.dp else 280.dp
}

/** A library screen, with its panel fixed on the left when the window is wide. */
@Composable
internal fun LibraryFrame(wide: Boolean, panel: @Composable () -> Unit, content: @Composable () -> Unit) {
    if (!wide) {
        content()
        return
    }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.width(libraryPaneWidth()).fillMaxHeight().background(MaterialTheme.colorScheme.surface).statusBarsPadding().navigationBarsPadding()) {
            panel()
        }
        VerticalDivider()
        Box(Modifier.weight(1f)) { content() }
    }
}

/** The same links, closing the drawer they are tapped in first. */
internal fun LibraryLinks.closing(close: () -> Unit) = LibraryLinks(
    layout = layout,
    onOpenLibrary = { close(); onOpenLibrary(it) },
    onExplorer = { close(); onExplorer() },
    onHome = { close(); onHome() },
    onVault = { close(); onVault() },
    onSettings = { close(); onSettings() },
)
