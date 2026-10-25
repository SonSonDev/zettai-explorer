package com.sonson.zettaiexplorer.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.domain.enumOrDefault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The user's settings, kept in a small preferences file. Only the appearance for now. */
class SettingsStore(private val dataStore: DataStore<Preferences>) {
    private val themeKey = stringPreferencesKey("theme")
    private val fontKey = stringPreferencesKey("font")

    val appearance: Flow<Appearance> = dataStore.data.map { prefs ->
        val defaults = Appearance()
        Appearance(
            theme = enumOrDefault(prefs[themeKey], defaults.theme),
            font = enumOrDefault(prefs[fontKey], defaults.font),
        )
    }

    suspend fun setTheme(choice: ThemeChoice) {
        dataStore.edit { it[themeKey] = choice.name }
    }

    suspend fun setFont(choice: FontChoice) {
        dataStore.edit { it[fontKey] = choice.name }
    }
}
