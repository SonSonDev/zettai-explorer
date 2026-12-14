package com.sonson.zettaiexplorer.domain

private const val MaxTagLength = 40

/**
 * A typed tag as it will be stored: a single word (so `#word` can be searched), without a leading "#", at most 40
 * characters. Inner whitespace becomes "-". Null when nothing is left.
 */
fun cleanTagName(typed: String): String? {
    val text = typed.trim().trimStart('#').trim()
    // "artist: big boss" is the namespace "artist" and the value "big boss": no space is kept around the colon.
    val namespace = text.substringBefore(':', "").trim()
    val value = if (':' in text) text.substringAfter(':').trim() else text
    if (value.isEmpty()) return null
    val joined = if (namespace.isEmpty()) value else "$namespace:$value"
    return joined.replace(Regex("""\s+"""), "-").take(MaxTagLength)
}

/** The part before the colon ("artist" in "artist:mimo"), lower case so two spellings share a chip; empty for a plain tag. */
fun tagNamespace(name: String): String = name.substringBefore(':', "").lowercase()

/** The part after the colon, or the whole plain tag. */
fun tagValue(name: String): String = if (':' in name) name.substringAfter(':') else name

/** The namespaces present in [tags], in alphabetical order. */
fun tagNamespaces(tags: List<String>): List<String> = tags.map(::tagNamespace).filter { it.isNotEmpty() }.distinct().sorted()

/** What "Create" would make of the typed text while the chip of [namespace] is chosen: a bare value goes into it. */
fun newTagName(typed: String, namespace: String?): String? {
    val clean = cleanTagName(typed) ?: return null
    return if (namespace == null || ':' in clean) clean else cleanTagName("$namespace:$clean")
}

/** Whether two spellings are the same tag: accents and case do not count ("Été" and "ete"). */
fun sameTag(a: String, b: String): Boolean = normalize(a) == normalize(b)

/** The tags in use that a typed filter keeps (accents and case ignored); all of them when nothing is typed. */
fun filterTags(all: List<String>, query: String): List<String> {
    val typed = query.trim()
    return if (typed.isEmpty()) all else all.filter { normalize(it).contains(normalize(typed)) }
}

/** Whether the typed text can become a new tag: something is typed and no tag in use has that spelling. */
fun canCreateTag(all: List<String>, query: String): Boolean = query.trim().let { it.isNotEmpty() && all.none { tag -> sameTag(tag, it) } }
