package com.sonson.zettaiexplorer.data.backup

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId

/** An import file bigger than this is refused without being read: the real data is a few kilobytes. */
const val MaxImportBytes = 8 * 1024 * 1024

/**
 * The file side of the export and the import, kept free of Android types: [writeExport] puts the JSON in a folder the
 * caller shares, [import] feeds a text to the [BackupStore]. The screen owns the share sheet and the file picker.
 */
class DataTransfer(
    private val store: BackupStore,
    private val io: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Writes the export into [dir] (created if needed) and removes the earlier exports there. Returns the new file. */
    suspend fun writeExport(dir: File): File = withContext(io) {
        val text = store.export()
        dir.mkdirs()
        dir.listFiles { file -> file.name.startsWith(FilePrefix) }?.forEach { it.delete() }
        val day = Instant.ofEpochMilli(clock()).atZone(ZoneId.systemDefault()).toLocalDate()
        File(dir, "$FilePrefix$day.json").also { it.writeText(text) }
    }

    /** Imports the text [read] returns; null means the file could not be read or is too big, which counts as invalid. */
    suspend fun import(read: () -> String?): ImportResult {
        val text = withContext(io) { read() } ?: return ImportResult.Invalid
        return store.import(text)
    }

    private companion object {
        const val FilePrefix = "zettai-data-"
    }
}
