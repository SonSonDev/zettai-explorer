package com.sonson.zettaiexplorer.data.rules

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the DAO in ViewModel tests; the real SQL is covered by [RuleStoreTest]. */
class FakeSortRuleDao : SortRuleDao {
    private val rows = MutableStateFlow<List<SortRuleEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAll() = rows.map { list -> list.sortedWith(compareBy({ it.name.lowercase() }, { it.id })) }

    override suspend fun add(rule: SortRuleEntity) {
        rows.value += rule.copy(id = nextId++)
    }

    override suspend fun delete(id: Long) {
        rows.value = rows.value.filterNot { it.id == id }
    }
}
