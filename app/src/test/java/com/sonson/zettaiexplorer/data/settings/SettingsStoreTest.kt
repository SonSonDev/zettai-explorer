package com.sonson.zettaiexplorer.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.domain.SortOrder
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
    fun theRecentDestinationsAreNewestFirstWithoutDuplicatesAndLimitedToThree() = runBlocking {
        val store = SettingsStore(InMemoryPreferences())
        assertEquals(emptyList<String>(), store.recentDestinations.first())

        listOf("/a", "/b", "/c", "/a", "/d").forEach { store.addRecentDestination(it) }

        assertEquals(listOf("/d", "/a", "/c"), store.recentDestinations.first())
    }

    @Test
    fun theExplorerSortAndViewDefaultThenAreKept() = runBlocking {
        val data = InMemoryPreferences()
        assertEquals(SortOrder(), SettingsStore(data).sortOrder.first())
        assertEquals(false, SettingsStore(data).gridView.first())

        SettingsStore(data).setSortOrder(SortOrder(SortKey.Modified, descending = true))
        SettingsStore(data).setGridView(true)

        assertEquals(SortOrder(SortKey.Modified, descending = true), SettingsStore(data).sortOrder.first())
        assertEquals(true, SettingsStore(data).gridView.first())
    }

    @Test
    fun theGalleryLayoutAndDensityDefaultToTheGridAtNormalSize() = runBlocking {
        val store = SettingsStore(InMemoryPreferences())

        assertEquals(GalleryLayout.Grid, store.galleryLayout.first())
        assertEquals(GalleryDensity.Normal, store.galleryDensity.first())
    }

    @Test
    fun theGalleryChoicesAreKeptIndependentlyOfTheAppearance() = runBlocking {
        val data = InMemoryPreferences()
        val store = SettingsStore(data)

        store.setGalleryLayout(GalleryLayout.Mosaic)
        store.setGalleryDensity(GalleryDensity.Roomy)
        store.setTheme(ThemeChoice.Sober)

        assertEquals(GalleryLayout.Mosaic, SettingsStore(data).galleryLayout.first())
        assertEquals(GalleryDensity.Roomy, SettingsStore(data).galleryDensity.first())
        assertEquals(Appearance(ThemeChoice.Sober, FontChoice.ZenKaku), SettingsStore(data).appearance.first())
    }

    @Test
    fun anUnknownStoredGalleryNameFallsBackToTheDefault() = runBlocking {
        val data = InMemoryPreferences()
        data.edit {
            it[stringPreferencesKey("gallery_layout")] = "Hologram"
            it[stringPreferencesKey("gallery_density")] = "Huge"
        }

        assertEquals(GalleryLayout.Grid, SettingsStore(data).galleryLayout.first())
        assertEquals(GalleryDensity.Normal, SettingsStore(data).galleryDensity.first())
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
