package com.sonson.zettaiexplorer.data.home

import android.content.Context
import android.provider.MediaStore
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.audio.AudioIndex
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.comicLibrary
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.recents.RecentStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.domain.HomeCounts
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.IndexedFile
import com.sonson.zettaiexplorer.domain.VolumeSpace
import com.sonson.zettaiexplorer.domain.audioLibrary
import com.sonson.zettaiexplorer.domain.countFileTypes
import com.sonson.zettaiexplorer.domain.galleryEntries
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/** Every file the system media index knows on the mounted volumes, whatever its kind, with its size (the index can lag behind the disk). */
interface FilePathIndex {
    suspend fun all(): List<IndexedFile>
}

/** [FilePathIndex] read from `MediaStore.Files`: one query for the path and size of every file that has a type. */
class MediaStoreFilePathIndex(private val context: Context, private val dispatcher: CoroutineDispatcher) : FilePathIndex {
    override suspend fun all(): List<IndexedFile> = withContext(dispatcher) {
        val result = ArrayList<IndexedFile>()
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val columns = arrayOf(MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.SIZE)
        // A row with no MIME type is a folder: only files are counted.
        context.contentResolver.query(uri, columns, "${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL", null, null)?.use { cursor ->
            val data = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
            val size = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            while (cursor.moveToNext()) cursor.getString(data)?.let { result += IndexedFile(it, cursor.getLong(size)) }
        }
        result
    }
}

/** Where the home page gets the counts of its tiles. */
fun interface HomeCountSource {
    suspend fun count(): HomeCounts
}

/**
 * What the home page's tiles show, made from the sources that already know it: the Gallery and Music from the lists those screens show
 * (same rules, so the numbers match), the file types and the downloads from the media index (counted and weighed), the favourites from
 * the database, the trash from its own folder, and the room left on each volume from the file system. A source that fails leaves its tiles
 * without that figure; the others still show theirs. The index can lag a little behind the disk, and a list that walks the folders can differ
 * by a few items: the figures are a guide. Everything runs on [dispatcher], off the main thread.
 */
class HomeCounter(
    private val filePaths: FilePathIndex,
    private val media: MediaIndex,
    private val audio: AudioIndex,
    private val comics: ComicIndex,
    private val exclusions: ExclusionStore,
    private val sectionFolders: SectionFolderStore,
    private val favourites: FavouriteStore,
    private val recents: RecentStore,
    private val tags: TagStore,
    private val volumes: VolumeSource,
    /** The number of items in the trash and what they weigh. */
    private val trash: suspend () -> Pair<Int, Long>,
    /** The internal storage's Download folder, null when unknown. */
    private val downloadsDir: String?,
    private val dispatcher: CoroutineDispatcher,
) : HomeCountSource {
    override suspend fun count(): HomeCounts = withContext(dispatcher) {
        val excluded = exclusions.paths.first()
        val sections = sectionFolders.folders.first()
        val parts = ArrayList<HomeCounts>()
        suspend fun part(block: suspend () -> HomeCounts) {
            try {
                parts += block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A provider that is not ready or a permission: that source shows nothing.
            }
        }
        part { countFileTypes(filePaths.all(), excluded, downloadsDir, sections) }
        part {
            val entries = galleryEntries(media.all(), GalleryFilter.All, emptySet(), sections.scope(FolderSection.Gallery, excluded)) { true }
            HomeCounts(mapOf(HomeEntry.Gallery to entries.size), mapOf(HomeEntry.Gallery to entries.sumOf { it.sizeBytes }))
        }
        part {
            val music = sections.scope(FolderSection.Music, excluded)
            val songs = audioLibrary(audio.all(), music.included, music.excluded) { true }
            HomeCounts(mapOf(HomeEntry.Music to songs.size), mapOf(HomeEntry.Music to songs.sumOf { it.sizeBytes }))
        }
        part {
            val books = comicLibrary(comics.all(), sections.scope(FolderSection.Comics, excluded), ComicSort.Name) { true }
            HomeCounts(mapOf(HomeEntry.Comics to books.size), mapOf(HomeEntry.Comics to books.sumOf { it.sizeBytes }))
        }
        part { HomeCounts(mapOf(HomeEntry.Favourites to favourites.paths.first().size)) }
        // A file that was deleted since is not counted (the page drops it too).
        part { HomeCounts(mapOf(HomeEntry.Recents to recents.all.first().count { File(it.path).exists() })) }
        // The tags in use, not the tagged files: that is what the Tags page lists first.
        part { HomeCounts(mapOf(HomeEntry.Tags to tags.tagsByPath.first().values.flatten().toSet().size)) }
        part {
            val (items, bytes) = trash()
            HomeCounts(mapOf(HomeEntry.Trash to items), mapOf(HomeEntry.Trash to bytes))
        }
        part {
            HomeCounts(spaces = volumes.roots().associate { root -> root.path to File(root.path).let { VolumeSpace(it.totalSpace, it.usableSpace) } })
        }
        parts.fold(HomeCounts()) { all, one -> all + one }
    }
}
