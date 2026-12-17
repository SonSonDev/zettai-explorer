package com.sonson.zettaiexplorer.data.incoming

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.sonson.zettaiexplorer.domain.documentIdToPath
import com.sonson.zettaiexplorer.domain.isInsideStorage
import com.sonson.zettaiexplorer.domain.safeIncomingName
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Brings what another app hands over (a link to open, or files shared) to files the app can use. A link that points at a real file
 * of the shared storage is used where it lies, so nothing is copied; any other (a mail attachment, a download provider) is copied into the
 * app's own cache, under `incoming/`, which is emptied of anything a day old at each launch.
 */
class IncomingFiles(private val context: Context, private val io: CoroutineDispatcher) {
    private val root = File(context.cacheDir, "incoming")

    /** The file [uri] stands for, where it lies when that is a shared storage, else a copy in the cache; null when it cannot be read. */
    suspend fun resolve(uri: Uri): String? = withContext(io) {
        realPath(uri)?.let { return@withContext it }
        copyToCache(uri, File(root, "view-${System.nanoTime()}"))?.path
    }

    /** Copies each of [uris] into a new folder of the cache; the ones that cannot be read are left out. Returns the folder's files. */
    suspend fun copyAll(uris: List<Uri>, onProgress: (done: Int) -> Unit = {}): List<File> = withContext(io) {
        val folder = File(root, "share-${System.nanoTime()}")
        uris.mapIndexedNotNull { index, uri ->
            copyToCache(uri, File(folder, index.toString())).also { onProgress(index + 1) }
        }
    }

    /** Deletes the folder [copyAll] made for [files], when nothing is going to use them. */
    suspend fun discard(files: List<File>) = withContext(io) {
        files.mapNotNull { it.parentFile?.parentFile }.distinct().filter { it.parentFile == root }.forEach { it.deleteRecursively() }
    }

    /** Deletes what the cache holds from a former launch. */
    suspend fun clearOld(maxAgeMillis: Long = DayMillis) = withContext(io) {
        val limit = System.currentTimeMillis() - maxAgeMillis
        root.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.deleteRecursively() }
    }

    private fun realPath(uri: Uri): String? {
        val path = when (uri.scheme) {
            ContentResolver.SCHEME_FILE -> uri.path
            ContentResolver.SCHEME_CONTENT -> when (uri.authority) {
                ExternalStorageAuthority -> runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                    ?.let { documentIdToPath(it, Environment.getExternalStorageDirectory().path) }
                // The media index and the downloads know the path of what they hold.
                MediaStore.AUTHORITY, DownloadsAuthority -> dataColumn(uri)
                else -> null
            }
            else -> null
        } ?: return null
        val file = File(path)
        return path.takeIf { isInsideStorage(path) && file.isFile && file.canRead() }
    }

    private fun dataColumn(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (_: RuntimeException) {
        null
    }

    private fun copyToCache(uri: Uri, folder: File): File? {
        val resolver = context.contentResolver
        val display = try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: RuntimeException) {
            null
        } ?: uri.lastPathSegment
        val target = File(folder, safeIncomingName(display, resolver.getType(uri)))
        return try {
            folder.mkdirs()
            val input = resolver.openInputStream(uri) ?: return null
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            target
        } catch (_: IOException) {
            folder.deleteRecursively()
            null
        } catch (_: SecurityException) {
            folder.deleteRecursively()
            null
        }
    }

    private companion object {
        const val ExternalStorageAuthority = "com.android.externalstorage.documents"
        const val DownloadsAuthority = "com.android.providers.downloads.documents"
        const val DayMillis = 24 * 60 * 60 * 1000L
    }
}
