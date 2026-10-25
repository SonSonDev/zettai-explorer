package com.sonson.zettaiexplorer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The appearance setting. [appearance] is null until the stored choice has been read, so the first frame is never drawn in the
 * wrong theme. Writes run on the application scope: a tap is never lost if the screen goes away.
 */
class SettingsViewModel(
    private val store: SettingsStore,
    private val operationScope: CoroutineScope,
) : ViewModel() {
    val appearance: StateFlow<Appearance?> = store.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(choice: ThemeChoice) {
        operationScope.launch { store.setTheme(choice) }
    }

    fun setFont(choice: FontChoice) {
        operationScope.launch { store.setFont(choice) }
    }
}
