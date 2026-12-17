package com.sonson.zettaiexplorer.data.recents

import com.sonson.zettaiexplorer.domain.MaxRecents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentStoreTest {
    private class FakeDao : RecentDao {
        val rows = MutableStateFlow<Map<String, Long>>(emptyMap())
        override fun observeAll(): Flow<List<RecentEntity>> = rows.map { m -> m.map { RecentEntity(it.key, it.value) }.sortedByDescending { it.openedAt } }
        override suspend fun put(row: RecentEntity) { rows.value = rows.value + (row.path to row.openedAt) }
        override suspend fun delete(path: String) { rows.value = rows.value - path }
        override suspend fun deleteAll(paths: List<String>) { rows.value = rows.value - paths.toSet() }
        override suspend fun clear() { rows.value = emptyMap() }
        override suspend fun trim(keep: Int) {
            val kept = rows.value.entries.sortedByDescending { it.value }.take(keep).map { it.key }.toSet()
            rows.value = rows.value.filterKeys { it in kept }
        }
        override suspend fun move(from: String, to: String) {
            rows.value = rows.value.mapKeys { (p, _) -> if (p == from || p.startsWith("$from/")) to + p.removePrefix(from) else p }
        }
    }

    private var time = 0L
    private val store = RecentStore(FakeDao(), clock = { ++time })

    @Test fun `opening a file again moves it to the top without repeating it`() = runBlocking {
        store.record("/s/a.jpg")
        store.record("/s/b.jpg")
        store.record("/s/a.jpg")
        assertEquals(listOf("/s/a.jpg", "/s/b.jpg"), store.all.first().map { it.path })
    }

    @Test fun `only the latest ones are kept`() = runBlocking {
        repeat(MaxRecents + 5) { store.record("/s/$it.jpg") }
        val all = store.all.first()
        assertEquals(MaxRecents, all.size)
        assertEquals("/s/${MaxRecents + 4}.jpg", all.first().path)
    }

    @Test fun `clear and forget empty the list`() = runBlocking {
        store.record("/s/a.jpg")
        store.record("/s/b.jpg")
        store.forget(listOf("/s/a.jpg"))
        assertEquals(listOf("/s/b.jpg"), store.all.first().map { it.path })
        store.clear()
        assertEquals(emptyList<String>(), store.all.first().map { it.path })
    }

    @Test fun `a renamed folder is followed`() = runBlocking {
        store.record("/s/Old/a.jpg")
        store.moved("/s/Old", "/s/New")
        assertEquals(listOf("/s/New/a.jpg"), store.all.first().map { it.path })
    }
}
