package com.sonson.zettaiexplorer.data.recents

import com.sonson.zettaiexplorer.domain.MaxRecents
import com.sonson.zettaiexplorer.domain.RecentFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The files opened lately, newest first. Kept only on the phone: it is not part of the data export. */
class RecentStore(private val dao: RecentDao, private val clock: () -> Long = System::currentTimeMillis) {
    val all: Flow<List<RecentFile>> = dao.observeAll().map { rows -> rows.map { RecentFile(it.path, it.openedAt) } }

    /** Notes that [path] was just opened; the oldest ones beyond [MaxRecents] are forgotten. */
    suspend fun record(path: String) {
        dao.put(RecentEntity(path, clock()))
        dao.trim(MaxRecents)
    }

    suspend fun forget(paths: List<String>) = dao.deleteAll(paths)

    suspend fun clear() = dao.clear()

    /** A file the app renamed or moved is followed. */
    suspend fun moved(from: String, to: String) = dao.move(from, to)
}
