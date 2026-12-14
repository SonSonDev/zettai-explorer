package com.sonson.zettaiexplorer.data.vault

import com.sonson.zettaiexplorer.data.backup.BackupComic
import com.sonson.zettaiexplorer.data.backup.BackupDao
import com.sonson.zettaiexplorer.data.backup.BackupFavourite
import com.sonson.zettaiexplorer.data.backup.BackupTag
import com.sonson.zettaiexplorer.data.comic.ComicProgressEntity
import com.sonson.zettaiexplorer.data.favourites.FavouriteEntity
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity
import com.sonson.zettaiexplorer.domain.uniqueName
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.channels.SeekableByteChannel
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZMethod
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream

/** The one entry of the password archive: names inside a tar are hidden by the encryption, names of a 7z are not. */
private const val TarName = "vault.tar"
private const val ManifestName = "manifest.json"
private const val FilesPrefix = "files/"
private const val BufferSize = 256 * 1024

/** What the database knows about the vault's files, with paths relative to the vault. */
@Serializable
private data class VaultManifest(
    val tags: List<BackupTag> = emptyList(),
    val favourites: List<BackupFavourite> = emptyList(),
    val comics: List<BackupComic> = emptyList(),
)

sealed interface VaultImport {
    data class Done(val files: Int) : VaultImport

    /** A wrong password, a damaged archive, or one this app did not write. Nothing was changed. */
    data object Failed : VaultImport
}

/**
 * Saves the whole vault as a 7z protected by a password (AES-256), which 7-Zip opens on a computer, and reads one back.
 * An import only adds: a name already taken at the top of the vault keeps both.
 */
class VaultArchive(private val root: File, private val dao: BackupDao, private val io: CoroutineDispatcher) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Writes "vault-[day].7z" in [folder], never over an existing file, and returns it. [onProgress] counts files. */
    suspend fun export(folder: File, day: String, password: CharArray, onProgress: (Int, Int) -> Unit = { _, _ -> }): File = withContext(io) {
        val target = File(folder, uniqueName("vault-$day.7z") { File(folder, it).exists() })
        val part = File(folder, ".${target.name}.part")
        val entries = root.walkTopDown().filter { it != root }.toList()
        val total = entries.count { it.isFile }
        try {
            SevenZOutputFile(part, password).use { seven ->
                seven.setContentCompression(SevenZMethod.COPY) // pictures and videos do not compress
                seven.putArchiveEntry(SevenZArchiveEntry().apply { name = TarName })
                val sink = object : OutputStream() {
                    override fun write(b: Int) = seven.write(b)
                    override fun write(b: ByteArray, off: Int, len: Int) = seven.write(b, off, len)
                }
                val tar = TarArchiveOutputStream(Unclosed(sink), "UTF-8")
                tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX)
                val manifest = json.encodeToString(VaultManifest.serializer(), manifest()).toByteArray()
                tar.putArchiveEntry(TarArchiveEntry(ManifestName).apply { size = manifest.size.toLong() })
                tar.write(manifest)
                tar.closeArchiveEntry()
                var done = 0
                for (file in entries) {
                    coroutineContext.ensureActive()
                    val name = FilesPrefix + file.relativeTo(root).invariantSeparatorsPath
                    if (file.isDirectory) {
                        tar.putArchiveEntry(TarArchiveEntry("$name/"))
                    } else {
                        tar.putArchiveEntry(TarArchiveEntry(name).apply { size = file.length(); setModTime(file.lastModified()) })
                        file.inputStream().use { it.copyTo(tar, BufferSize) }
                        onProgress(++done, total)
                    }
                    tar.closeArchiveEntry()
                }
                tar.close()
                seven.closeArchiveEntry()
            }
            if (!part.renameTo(target)) throw IOException("cannot name ${target.name}")
            target
        } finally {
            part.delete()
        }
    }

    /** Reads an export back. Everything is unpacked aside first: a wrong password or a damaged archive changes nothing. */
    suspend fun import(open: () -> SeekableByteChannel, password: CharArray): VaultImport = withContext(io) {
        val staging = File(root.parentFile, "vault-import.part")
        staging.deleteRecursively()
        try {
            var manifest: VaultManifest? = null
            var files = 0
            SevenZFile.builder().setSeekableByteChannel(open()).setPassword(password).get().use { seven ->
                val entry = seven.nextEntry?.takeIf { it.name == TarName } ?: return@withContext VaultImport.Failed
                val tar = TarArchiveInputStream(seven.getInputStream(entry), "UTF-8")
                while (true) {
                    coroutineContext.ensureActive()
                    val item = tar.nextEntry ?: break
                    if (item.name == ManifestName) {
                        manifest = json.decodeFromString(VaultManifest.serializer(), tar.readBytes().decodeToString())
                        continue
                    }
                    if (!item.name.startsWith(FilesPrefix)) continue
                    val relative = item.name.removePrefix(FilesPrefix).trimEnd('/')
                    if (relative.isEmpty() || relative.split('/').any { it == ".." || it.isEmpty() }) return@withContext VaultImport.Failed
                    val out = File(staging, relative)
                    if (item.isDirectory) {
                        out.mkdirs()
                    } else if (item.isFile) {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { tar.copyTo(it, BufferSize) }
                        if (out.length() != item.size) return@withContext VaultImport.Failed
                        out.setLastModified(item.lastModifiedDate.time)
                        files++
                    }
                }
            }
            val read = manifest ?: return@withContext VaultImport.Failed
            root.mkdirs()
            // Where each top-level item of the archive ends up: a taken name keeps both.
            val renamed = staging.listFiles().orEmpty().associate { item ->
                val name = uniqueName(item.name) { File(root, it).exists() }
                if (!item.renameTo(File(root, name))) return@withContext VaultImport.Failed
                item.name to name
            }
            restore(read, renamed)
            VaultImport.Done(files)
        } catch (_: IOException) {
            VaultImport.Failed
        } catch (_: IllegalArgumentException) {
            VaultImport.Failed // a manifest that is not what this app writes
        } finally {
            staging.deleteRecursively()
        }
    }

    private suspend fun manifest(): VaultManifest {
        val prefix = root.path + "/"
        fun inside(path: String) = path.replace(File.separatorChar, '/').startsWith(prefix.replace(File.separatorChar, '/'))
        fun relative(path: String) = File(path).relativeTo(root).invariantSeparatorsPath
        return VaultManifest(
            tags = dao.tags().filter { inside(it.path) }.map { BackupTag(relative(it.path), it.name) },
            favourites = dao.favourites().filter { inside(it.path) }.map { BackupFavourite(relative(it.path), it.addedAt) },
            comics = dao.comics().filter { inside(it.path) }.map { BackupComic(relative(it.path), it.page, it.pageCount, it.finished, it.readAt) },
        )
    }

    private suspend fun restore(manifest: VaultManifest, renamed: Map<String, String>) {
        fun place(relative: String): String {
            val top = relative.substringBefore('/')
            val rest = relative.removePrefix(top)
            return File(root, (renamed[top] ?: top) + rest).path
        }
        dao.merge(
            favourites = manifest.favourites.map { FavouriteEntity(place(it.path), it.addedAt) },
            tags = manifest.tags.map { ItemTagEntity(place(it.path), it.name) },
            rules = emptyList(),
            comics = manifest.comics.map { ComicProgressEntity(place(it.path), it.page, it.pageCount, it.finished, it.readAt) },
        )
    }

    /** The tar must end without closing the 7z entry it is written into. */
    private class Unclosed(out: OutputStream) : FilterOutputStream(out) {
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun close() = flush()
    }
}
