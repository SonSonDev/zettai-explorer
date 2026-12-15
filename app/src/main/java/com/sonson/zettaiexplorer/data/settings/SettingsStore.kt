package com.sonson.zettaiexplorer.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.domain.ComicFill
import com.sonson.zettaiexplorer.domain.ComicOverrides
import com.sonson.zettaiexplorer.domain.decodeOverrides
import com.sonson.zettaiexplorer.domain.decodeLonePages
import com.sonson.zettaiexplorer.domain.encodeOverrides
import com.sonson.zettaiexplorer.domain.withOverrides
import com.sonson.zettaiexplorer.domain.encodeLonePages
import com.sonson.zettaiexplorer.domain.withLonePages
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.DefaultLargeFileMb
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.ReadingDirection
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.domain.decodeResumes
import com.sonson.zettaiexplorer.domain.encodeResumes
import com.sonson.zettaiexplorer.domain.enumOrDefault
import com.sonson.zettaiexplorer.domain.withResume
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

const val MaxRecentDestinations = 3

/** The user's settings, kept in a small preferences file: the appearance and how the Gallery lays its pictures out. */
class SettingsStore(private val dataStore: DataStore<Preferences>) : ComicMemory {
    private val themeKey = stringPreferencesKey("theme")
    private val fontKey = stringPreferencesKey("font")
    private val galleryLayoutKey = stringPreferencesKey("gallery_layout")
    private val cleanupLargeKey = intPreferencesKey("cleanup_large_mb")
    private val galleryDensityKey = stringPreferencesKey("gallery_density")
    private val htmlNetworkKey = booleanPreferencesKey("html_network")
    private val tabsAtBottomKey = booleanPreferencesKey("tabs_at_bottom")
    private val ftpKeepScreenOnKey = booleanPreferencesKey("ftp_keep_screen_on")
    private val ftpUserKey = stringPreferencesKey("ftp_user")
    private val ftpPasswordKey = stringPreferencesKey("ftp_password_sealed")
    private val homeOrderKey = stringPreferencesKey("home_order")
    private val homeHiddenKey = stringPreferencesKey("home_hidden")
    private val recentDestinationsKey = stringPreferencesKey("recent_destinations")
    private val sortKeyKey = stringPreferencesKey("sort_key")
    private val sortDescendingKey = booleanPreferencesKey("sort_descending")
    private val gridViewKey = booleanPreferencesKey("grid_view")
    private val videoResumeKey = stringPreferencesKey("video_resume")
    private val comicDirectionKey = stringPreferencesKey("comic_direction")

    override val comicDirection: Flow<ReadingDirection> =
        dataStore.data.map { enumOrDefault(it[comicDirectionKey], ReadingDirection.LeftToRight) }

    override suspend fun setComicDirection(direction: ReadingDirection) {
        dataStore.edit { it[comicDirectionKey] = direction.name }
    }

    private val comicSortKey = stringPreferencesKey("comic_sort")

    val comicSort: Flow<ComicSort> = dataStore.data.map { enumOrDefault(it[comicSortKey], ComicSort.Name) }

    suspend fun setComicSort(sort: ComicSort) {
        dataStore.edit { it[comicSortKey] = sort.name }
    }

    private val comicShortTitlesKey = booleanPreferencesKey("comic_short_titles")

    val comicShortTitles: Flow<Boolean> = dataStore.data.map { it[comicShortTitlesKey] ?: false }

    suspend fun setComicShortTitles(short: Boolean) {
        dataStore.edit { it[comicShortTitlesKey] = short }
    }

    private val comicLandscapeKey = stringPreferencesKey("comic_landscape")

    override val comicLandscape: Flow<ComicLandscape> =
        dataStore.data.map { enumOrDefault(it[comicLandscapeKey], ComicLandscape.SameAsPortrait) }

    override suspend fun setComicLandscape(choice: ComicLandscape) {
        dataStore.edit { it[comicLandscapeKey] = choice.name }
    }

    private val comicScrollKey = stringPreferencesKey("comic_scroll")

    override val comicScroll: Flow<ComicScroll> = dataStore.data.map { enumOrDefault(it[comicScrollKey], ComicScroll.Paged) }

    override suspend fun setComicScroll(scroll: ComicScroll) {
        dataStore.edit { it[comicScrollKey] = scroll.name }
    }

    private val comicPagesKey = stringPreferencesKey("comic_pages")

    override val comicPages: Flow<ComicPages> = dataStore.data.map { enumOrDefault(it[comicPagesKey], ComicPages.Single) }

    override suspend fun setComicPages(pages: ComicPages) {
        dataStore.edit { it[comicPagesKey] = pages.name }
    }

    private val comicTurnKey = stringPreferencesKey("comic_turn")

    override val comicTurn: Flow<ComicTurn> = dataStore.data.map { prefs ->
        // "Flip", the first turn on the spine, became the curl.
        enumOrDefault(prefs[comicTurnKey]?.replace("Flip", "Curl"), ComicTurn.Slide)
    }

    override suspend fun setComicTurn(turn: ComicTurn) {
        dataStore.edit { it[comicTurnKey] = turn.name }
    }

    private val comicFirstAloneKey = booleanPreferencesKey("comic_first_alone")

    override val comicFirstAlone: Flow<Boolean> = dataStore.data.map { it[comicFirstAloneKey] ?: true }

    override suspend fun setComicFirstAlone(alone: Boolean) {
        dataStore.edit { it[comicFirstAloneKey] = alone }
    }

    private val comicLoneKey = stringPreferencesKey("comic_lone_pages")

    override suspend fun comicLonePages(path: String): Set<Int> =
        decodeLonePages(dataStore.data.first()[comicLoneKey]).firstOrNull { it.first == path }?.second.orEmpty()

    override suspend fun setComicLonePages(path: String, pages: Set<Int>) {
        dataStore.edit { it[comicLoneKey] = encodeLonePages(withLonePages(decodeLonePages(it[comicLoneKey]), path, pages)) }
    }

    private val comicFillKey = stringPreferencesKey("comic_fill")

    override val comicFill: Flow<ComicFill> = dataStore.data.map { enumOrDefault(it[comicFillKey], ComicFill.White) }

    override suspend fun setComicFill(fill: ComicFill) {
        dataStore.edit { it[comicFillKey] = fill.name }
    }

    private val comicOverridesKey = stringPreferencesKey("comic_filling")

    override suspend fun comicOverrides(path: String): ComicOverrides =
        decodeOverrides(dataStore.data.first()[comicOverridesKey]).firstOrNull { it.first == path }?.second ?: ComicOverrides()

    override suspend fun setComicOverrides(path: String, overrides: ComicOverrides) {
        dataStore.edit { it[comicOverridesKey] = encodeOverrides(withOverrides(decodeOverrides(it[comicOverridesKey]), path, overrides)) }
    }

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

    /** The size, in MB, above which the clean-up page lists a file as large. */
    val cleanupLargeMb: Flow<Int> = dataStore.data.map { it[cleanupLargeKey] ?: DefaultLargeFileMb }

    suspend fun setCleanupLargeMb(megabytes: Int) {
        dataStore.edit { it[cleanupLargeKey] = megabytes }
    }

    /** Whether the pages of the HTML viewer may use the network (off until the user allows it). */
    val htmlNetwork: Flow<Boolean> = dataStore.data.map { it[htmlNetworkKey] ?: false }

    suspend fun setHtmlNetwork(allowed: Boolean) {
        dataStore.edit { it[htmlNetworkKey] = allowed }
    }

    /** Whether the bar that switches between the explorer and the libraries sits at the bottom of the screen instead of in the panel. */
    val tabsAtBottom: Flow<Boolean> = dataStore.data.map { it[tabsAtBottomKey] ?: false }

    suspend fun setTabsAtBottom(atBottom: Boolean) {
        dataStore.edit { it[tabsAtBottomKey] = atBottom }
    }

    /** The chosen FTP user, and its password already encrypted (see FtpLoginStore); null where nothing was chosen. */
    val ftpLogin: Flow<Pair<String?, String?>> = dataStore.data.map { it[ftpUserKey] to it[ftpPasswordKey] }

    suspend fun setFtpLogin(user: String, sealedPassword: String?) {
        dataStore.edit {
            it[ftpUserKey] = user
            if (sealedPassword == null) it.remove(ftpPasswordKey) else it[ftpPasswordKey] = sealedPassword
        }
    }

    /** Whether the screen stays lit while the FTP server runs and the app is in front. */
    val ftpKeepScreenOn: Flow<Boolean> = dataStore.data.map { it[ftpKeepScreenOnKey] ?: false }

    suspend fun setFtpKeepScreenOn(keep: Boolean) {
        dataStore.edit { it[ftpKeepScreenOnKey] = keep }
    }

    suspend fun setGalleryDensity(choice: GalleryDensity) {
        dataStore.edit { it[galleryDensityKey] = choice.name }
    }

    /** How the explorer sorts and shows a folder (name ascending, as a list, until the user changes it). */
    val sortOrder: Flow<SortOrder> = dataStore.data.map {
        SortOrder(enumOrDefault(it[sortKeyKey], SortKey.Name), it[sortDescendingKey] ?: false)
    }

    val gridView: Flow<Boolean> = dataStore.data.map { it[gridViewKey] ?: false }

    suspend fun setSortOrder(order: SortOrder) {
        dataStore.edit {
            it[sortKeyKey] = order.key.name
            it[sortDescendingKey] = order.descending
        }
    }

    suspend fun setGridView(grid: Boolean) {
        dataStore.edit { it[gridViewKey] = grid }
    }

    /** The last folders a move or a copy was sent to, newest first (at most [MaxRecentDestinations]). */
    val recentDestinations: Flow<List<String>> = dataStore.data.map { decodeRecent(it[recentDestinationsKey]) }

    /** [path] becomes the newest destination; one already there moves to the front instead of appearing twice. */
    suspend fun addRecentDestination(path: String) {
        dataStore.edit {
            val updated = (listOf(path) + decodeRecent(it[recentDestinationsKey]).filter { other -> other != path }).take(MaxRecentDestinations)
            it[recentDestinationsKey] = updated.joinToString("\n")
        }
    }

    private fun decodeRecent(stored: String?): List<String> = stored.orEmpty().split('\n').filter { it.isNotBlank() }

    /** Where the video at [path] was left, if it is remembered (see `VideoResume.kt`). */
    suspend fun videoResume(path: String): Long? = decodeResumes(dataStore.data.first()[videoResumeKey]).firstOrNull { it.first == path }?.second

    /** Remembers [path] at [pointMs], or forgets it when [pointMs] is null. */
    suspend fun setVideoResume(path: String, pointMs: Long?) {
        dataStore.edit { it[videoResumeKey] = encodeResumes(withResume(decodeResumes(it[videoResumeKey]), path, pointMs)) }
    }

    /** Which entries the home page, the drawer and the tablet pane show, and in what order (the default until the user changes it). */
    val homeLayout: Flow<HomeLayout> = dataStore.data.map { HomeLayout.decode(it[homeOrderKey], it[homeHiddenKey]) }

    suspend fun setHomeLayout(layout: HomeLayout) {
        val (order, hidden) = layout.encode()
        dataStore.edit {
            it[homeOrderKey] = order
            it[homeHiddenKey] = hidden
        }
    }
}
