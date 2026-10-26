package com.sonson.zettaiexplorer.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.domain.enumOrDefault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The user's settings, kept in a small preferences file: the appearance and how the Gallery lays its pictures out. */
class SettingsStore(private val dataStore: DataStore<Preferences>) {
    private val themeKey = stringPreferencesKey("theme")
    private val fontKey = stringPreferencesKey("font")
    private val galleryLayoutKey = stringPreferencesKey("gallery_layout")
    private val galleryDensityKey = stringPreferencesKey("gallery_density")
    private val htmlNetworkKey = booleanPreferencesKey("html_network")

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

    val galleryLayout: Flow<GalleryLayout> = dataStore.data.map { enumOrDefault(it[galleryLayoutKey], GalleryLayout.Grid) }

    val galleryDensity: Flow<GalleryDensity> = dataStore.data.map { enumOrDefault(it[galleryDensityKey], GalleryDensity.Normal) }

    suspend fun setGalleryLayout(choice: GalleryLayout) {
        dataStore.edit { it[galleryLayoutKey] = choice.name }
    }

    /** Whether the pages of the HTML viewer may use the network (off until the user allows it). */
    val htmlNetwork: Flow<Boolean> = dataStore.data.map { it[htmlNetworkKey] ?: false }

    suspend fun setHtmlNetwork(allowed: Boolean) {
        dataStore.edit { it[htmlNetworkKey] = allowed }
    }

    suspend fun setGalleryDensity(choice: GalleryDensity) {
        dataStore.edit { it[galleryDensityKey] = choice.name }
    }
}
