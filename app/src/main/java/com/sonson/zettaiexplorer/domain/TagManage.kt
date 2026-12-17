package com.sonson.zettaiexplorer.domain

/** One tag turned into another. [merges] is true when the new name is a tag in use already, so the two become one. */
data class TagChange(val from: String, val to: String, val merges: Boolean)

/**
 * What typing [typed] as the new name of [from] does, among the tags in use. Null when the name is empty or is what the tag
 * already is. A name that matches another tag ignoring accents and case takes that tag's spelling, so there are never two.
 */
fun planRename(existing: List<String>, from: String, typed: String): TagChange? {
    val clean = cleanTagName(typed) ?: return null
    val other = existing.firstOrNull { it != from && sameTag(it, clean) }
    val to = other ?: clean
    return if (to == from) null else TagChange(from, to, merges = other != null)
}

/** A namespace as typed: one word, no colon, no leading "#". Null when nothing is left. */
fun cleanNamespaceName(typed: String): String? =
    typed.replace(':', ' ').trim().trimStart('#').trim().replace(Regex("""\s+"""), "-").take(NamespaceMaxLength).ifEmpty { null }

private const val NamespaceMaxLength = 40

/** Every tag of [namespace] given the namespace [typed]; empty when the name is empty or changes nothing. */
fun planNamespaceRename(existing: List<String>, namespace: String, typed: String): List<TagChange> {
    val newNamespace = cleanNamespaceName(typed) ?: return emptyList()
    return existing.filter { tagNamespace(it) == namespace }.mapNotNull { name ->
        planRename(existing, name, "$newNamespace:${tagValue(name)}")
    }
}

/** What merging [names] into [target] does: every other name becomes [target]. */
fun planMerge(names: Collection<String>, target: String): List<TagChange> =
    names.filter { it != target }.map { TagChange(it, target, merges = true) }
