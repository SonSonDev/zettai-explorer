package com.sonson.zettaiexplorer.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/**
 * The phone's drawer, sliding in from the left edge: the app's name, the shortcuts, Favourites and the volumes (see
 * [DrawerPanel]). [content] gets a function that opens it (for the menu button). Choosing an entry closes it. The swipe is
 * off while selecting or searching, where it would fight other gestures.
 */
@Composable
internal fun PhoneDrawer(
    state: BrowserState,
    actions: BrowserActions,
    content: @Composable (openDrawer: () -> Unit) -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { drawerState.close() } }
    val inDrawer = actions.copy(
        onNavigate = { dir ->
            close()
            actions.onNavigate(dir)
        },
        onOpenType = { filter ->
            close()
            actions.onOpenType(filter)
        },
        onOpenFavourites = {
            close()
            actions.onOpenFavourites()
        },
    )
    BackHandler(enabled = drawerState.isOpen) { close() }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen || (!state.selecting && !state.searchOpen),
        drawerContent = {
            ModalDrawerSheet {
                DrawerPanel(state, inDrawer)
            }
        },
    ) {
        content { scope.launch { drawerState.open() } }
    }
}
