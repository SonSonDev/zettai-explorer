package com.sonson.zettaiexplorer.ui

import androidx.navigation3.runtime.NavKey
import com.sonson.zettaiexplorer.ui.settings.SettingsPage
import kotlinx.serialization.Serializable

/** Destinations. Keys carry ids (a path), never objects; serializable so the back stack is saved with the activity. */
@Serializable
sealed interface Screen : NavKey {
    /** The home page: the base of the back stack; the tiles lead to the explorer, the libraries and the other pages. */
    @Serializable data object Home : Screen

    /**
     * The files of one type (Images, Videos…) or the Favourites, opened from a tile of the home. It shows the explorer's results view in a page of
     * its own (no folder tabs, no folder tree); which view is held by the explorer's ViewModel, so a restored stack with nothing to show closes it.
     */
    @Serializable data object Results : Screen

    /** The explorer (folders, type views, Favourites, search, folder tabs), pushed on the home. */
    @Serializable data object Browser : Screen
    /**
     * [fromGallery]: the viewer swipes through the Gallery's media instead of the explorer's listing; [solo]: it shows this one file only (from a
     * notification or the list of exports). [session] is new at each opening, so a viewer never reuses the list a former opening of the same file
     * took (files may have been added, deleted or exported since).
     */
    @Serializable data class Media(val path: String, val fromGallery: Boolean = false, val solo: Boolean = false, val session: Long = 0L) : Screen
    @Serializable data object Gallery : Screen

    /** The music library (songs, albums, artists, folders); what it plays is held by the playback service. */
    @Serializable data object Music : Screen

    /** Every comic as a wall of covers. */
    @Serializable data object ComicLibrary : Screen

    /**
     * The image editor, opened from the viewer on the picture at [path]. [session] is new at each opening: a rotation keeps it (and the
     * editor with its steps), but opening the same picture again starts a fresh editor instead of finding the old one.
     */
    @Serializable data class ImageEditor(val path: String, val session: Long) : Screen

    /** The video editor, the same way. */
    @Serializable data class VideoEditor(val path: String, val session: Long) : Screen
    @Serializable data class PdfViewer(val path: String) : Screen
    /**
     * A comic archive (cbz) read page by page; [session] is new at each opening, so it reads the saved page again. [following]
     * are the comics after it in the list it was opened from, fixed then: reading must not reorder what comes next.
     */
    @Serializable data class Comic(val path: String, val session: Long, val following: List<String> = emptyList()) : Screen
    @Serializable data class HtmlViewer(val path: String) : Screen

    /** A plain text file (notes, logs, JSON, source code) shown read-only by the app. */
    @Serializable data class TextViewer(val path: String) : Screen

    /** A file edited as text, any extension (only when it fits the viewer's limit). [fromViewer]: the text viewer is just below on the stack. */
    @Serializable data class TextEdit(val path: String, val fromViewer: Boolean = false) : Screen

    /** An archive opened like a read-only folder (browse, extract). */
    @Serializable data class Archive(val path: String) : Screen

    /**
     * Files another app shared to this one: [uris] are the links to read (good only while the app stays open), [session] is new at each
     * share so a second one never finds the screen of the first.
     */
    @Serializable data class Receive(val uris: List<String>, val session: Long) : Screen

    /**
     * The form that edits the tags of the song at [path] (title, artist, album...), opened from the music library and the player.
     * [session] is new at each opening, so a second edit of the same song starts a fresh form instead of finding the saved one.
     */
    @Serializable data class SongTagEdit(val path: String, val session: Long) : Screen

    /**
     * The form that edits the same fields of several songs. Only the [session] number travels here: the paths (hundreds, for an album)
     * stay in the music library ViewModel, which would not survive a restart, so the screen then finds nothing to edit and closes.
     */
    @Serializable data class SongTagBatch(val session: Long) : Screen

    /** The audio player's full screen; what it plays is held by the playback service, not by this key. */
    @Serializable data object Player : Screen
    @Serializable data object Exports : Screen
    @Serializable data object Cleanup : Screen

    /** The terminal, starting in the folder [path]; [session] is new at each opening so a second one starts with an empty log. */
    @Serializable data object Ftp : Screen

    /** Rename, merge and delete the tags. */
    @Serializable data object ManageTags : Screen

    /** The files opened lately, by day. */
    @Serializable data object Recents : Screen

    @Serializable data object Tags : Screen

    /** The tools (clean-up, vault, tidy up, rules, terminal, FTP, exports), opened from a tile of the home page. */
    @Serializable data object Tools : Screen
    @Serializable data class Terminal(val path: String, val session: Long) : Screen

    /** The search for identical files under [path]; [session] is new at each opening so a second search starts afresh. */
    @Serializable data class Duplicates(val path: String, val session: Long) : Screen
    @Serializable data object Trash : Screen
    /** The page sorting a folder's files into others by type. */
    @Serializable data object Tidy : Screen
    /** The private vault; only on the stack while it is open. */
    @Serializable data object Vault : Screen
    @Serializable data object Rules : Screen

    /** The rename page for several items; only the [session] number travels here, the entries stay in the browser ViewModel. */
    @Serializable data class BatchRename(val session: Long) : Screen
    @Serializable data object Settings : Screen

    /** One page of the settings, opened from the list of categories. */
    @Serializable data class SettingsSection(val page: SettingsPage) : Screen

    /** The folders of one view (a `FolderSection` name), opened from the settings' Folders page. */
    @Serializable data class SectionFolders(val section: String) : Screen
}
