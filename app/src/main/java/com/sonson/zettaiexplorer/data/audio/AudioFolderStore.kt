package com.sonson.zettaiexplorer.data.audio

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The folders the audio player reads (empty means every folder that is not excluded). Paths are the keys; `FileOperations` tells the
 * store when it moved or renamed something so a folder is followed. A folder that no longer exists is kept (a card may come back).
 */
class AudioFolderStore(private val dao: AudioFolderDao) {
    /** Every chosen path, sorted. */
    val paths: Flow<List<String>> = dao.observeAll().map { rows -> rows.map { it.path } }

    suspend fun add(path: String) = dao.add(AudioFolderEntity(path))

    suspend fun remove(path: String) = dao.remove(path)

    suspend fun moved(from: String, to: String) = dao.move(from, to)
}
