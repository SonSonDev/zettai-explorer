package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The phone's side panel of the folder view: the tree of the folders, the same as the tablet's fixed pane. The libraries, the types,
 * Favourites, Recent, Tags, Downloads and Trash are on the home page and the sections are switched by the tabs at the bottom, so none of
 * them is repeated here.
 */
@Composable
internal fun DrawerPanel(state: BrowserState, actions: BrowserActions, modifier: Modifier = Modifier) {
    FolderTreePane(state, actions, modifier)
}
