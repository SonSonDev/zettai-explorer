package com.sonson.zettaiexplorer.ui.html

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The HTML viewer's one choice: whether the page may use the network. [allowNetwork] is null until the stored choice has been read, so the page
 * is never loaded first and blocked afterwards (or the reverse). The choice is the Settings page's own, kept across launches.
 */
class HtmlViewerViewModel(
    private val store: SettingsStore,
    private val operationScope: CoroutineScope,
) : ViewModel() {
    val allowNetwork: StateFlow<Boolean?> = store.htmlNetwork.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setAllowNetwork(allowed: Boolean) {
        operationScope.launch { store.setHtmlNetwork(allowed) }
    }
}
