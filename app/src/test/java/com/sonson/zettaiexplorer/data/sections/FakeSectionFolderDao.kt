package com.sonson.zettaiexplorer.data.sections

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the DAO in ViewModel tests; the real SQL is covered by [SectionFolderStoreTest]. */
class FakeSectionFolderDao : SectionFolderDao {
    private val rows = MutableStateFlow<List<SectionFolderEntity>>(emptyList())

    override fun observeAll() = rows.map { list -> list.sortedWith(compareBy({ it.section }, { it.path })) }

    override suspend fun set(row: SectionFolderEntity) {
        rows.value = rows.value.filterNot { it.section == row.section && it.path == row.path } + row
    }

    override suspend fun remove(section: String, path: String) {
        rows.value = rows.value.filterNot { it.section == section && it.path == path }
    }

    override suspend fun move(from: String, to: String) {
        rows.value = rows.value.map {
            if (it.path == from || it.path.startsWith("$from/")) it.copy(path = to + it.path.substring(from.length)) else it
        }.distinctBy { it.section to it.path }
    }
}
