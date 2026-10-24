package com.sonson.zettaiexplorer.data.rules

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A saved search with a destination. [type] is a [com.sonson.zettaiexplorer.domain.TypeFilter] name (or null), [scope] the
 * folder searched (null = every volume, for a type view), [destination] the folder the matches are moved to.
 */
@Entity(tableName = "sort_rule")
data class SortRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val query: String,
    val type: String?,
    val scope: String?,
    val destination: String,
)
