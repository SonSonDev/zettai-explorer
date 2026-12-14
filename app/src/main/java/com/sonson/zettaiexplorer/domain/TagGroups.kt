package com.sonson.zettaiexplorer.domain

/** The tags of one namespace ("" for the plain ones), in the order they are offered. */
data class TagGroup(val namespace: String, val tags: List<String>)

/** How many items carry each tag, from the tags of every tagged item. */
fun tagUsage(tagged: Collection<List<String>>): Map<String, Int> = tagged.flatten().groupingBy { it }.eachCount()

/** [tags] by namespace, namespaces in alphabetical order and the plain tags last; in a group the most used first, then by name. */
fun tagGroups(tags: List<String>, usage: Map<String, Int>): List<TagGroup> = tags
    .groupBy(::tagNamespace)
    .map { (namespace, own) ->
        TagGroup(namespace, own.sortedWith(compareByDescending<String> { usage[it] ?: 0 }.thenBy { it.lowercase() }))
    }
    .sortedWith(compareBy<TagGroup> { it.namespace.isEmpty() }.thenBy { it.namespace })
