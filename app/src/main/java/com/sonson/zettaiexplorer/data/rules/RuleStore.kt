package com.sonson.zettaiexplorer.data.rules

import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The saved sort rules. A rule whose stored type name is unknown (a removed filter) loses its type rather than breaking. */
class RuleStore(private val dao: SortRuleDao) {
    val rules: Flow<List<SortRule>> = dao.observeAll().map { rows -> rows.map { it.toRule() } }

    suspend fun add(rule: SortRule) {
        dao.add(SortRuleEntity(name = rule.name, query = rule.query, type = rule.type?.name, scope = rule.scope, destination = rule.destination))
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private fun SortRuleEntity.toRule() = SortRule(
        id = id,
        name = name,
        query = query,
        type = TypeFilter.entries.firstOrNull { it.name == type },
        scope = scope,
        destination = destination,
    )
}
