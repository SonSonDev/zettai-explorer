package com.sonson.zettaiexplorer.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The appearance setting on an in-memory data store. The file-backed store replaces its file with a rename that fails on a
 * Windows host (and works on Android), so the real file is checked on an emulator instead.
 */
class SettingsStoreTest {
    @Test
    fun nothingStoredGivesTheDefaults() = runBlocking {
        assertEquals(Appearance(), SettingsStore(InMemoryPreferences()).appearance.first())
        assertEquals(Appearance(ThemeChoice.Ma, FontChoice.ZenKaku), Appearance())
    }

    @Test
    fun aChoiceIsKeptAndTheOtherStaysAsItWas() = runBlocking {
        val store = SettingsStore(InMemoryPreferences())

        store.setTheme(ThemeChoice.Sober)
        assertEquals(Appearance(ThemeChoice.Sober, FontChoice.ZenKaku), store.appearance.first())

        store.setFont(FontChoice.System)
        assertEquals(Appearance(ThemeChoice.Sober, FontChoice.System), store.appearance.first())
    }

    @Test
    fun aNewStoreOnTheSameDataReadsTheSameChoices() = runBlocking {
        val data = InMemoryPreferences()
        SettingsStore(data).setTheme(ThemeChoice.Sober)
        SettingsStore(data).setFont(FontChoice.System)

        assertEquals(Appearance(ThemeChoice.Sober, FontChoice.System), SettingsStore(data).appearance.first())
    }

    @Test
    fun anUnknownStoredNameFallsBackToTheDefault() = runBlocking {
        val data = InMemoryPreferences()
        data.edit {
            it[stringPreferencesKey("theme")] = "Hologram"
            it[stringPreferencesKey("font")] = "ComicSans"
        }

        assertEquals(Appearance(), SettingsStore(data).appearance.first())
    }
}
