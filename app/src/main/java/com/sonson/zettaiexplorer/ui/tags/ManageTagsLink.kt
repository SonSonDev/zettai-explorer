package com.sonson.zettaiexplorer.ui.tags

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Opens the "Manage tags" page. Provided once for the whole app so the tag panel (shared by four screens) and the settings can offer it
 * without each screen passing a callback down; a preview or a test gets none, and then shows no link.
 */
val LocalOpenTagManager = staticCompositionLocalOf<(() -> Unit)?> { null }
