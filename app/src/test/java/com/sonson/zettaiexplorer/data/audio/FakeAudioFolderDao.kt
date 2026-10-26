package com.sonson.zettaiexplorer.data.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the DAO in ViewModel tests; the real SQL is covered by [AudioFolderStoreTest]. */
class FakeAudioFolderDao : AudioFolderDao {
    private val rows = MutableStateFlow<List<AudioFolderEntity>>(emptyList())

    override fun observeAll() = rows.map { list -> list.sortedBy { it.path } }

    override suspend fun add(row: AudioFolderEntity) {
        if (rows.value.none { it.path == row.path }) rows.value += row
    }

    override suspend fun remove(path: String) {
        rows.value = rows.value.filterNot { it.path == path }
    }

    override suspend fun move(from: String, to: String) {
        rows.value = rows.value.map {
            if (it.path == from || it.path.startsWith("$from/")) AudioFolderEntity(to + it.path.substring(from.length)) else it
        }.distinctBy { it.path }
    }
}
