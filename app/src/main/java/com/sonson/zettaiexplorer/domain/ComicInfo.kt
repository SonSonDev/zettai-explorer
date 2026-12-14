package com.sonson.zettaiexplorer.domain

/**
 * The tags written in a comic archive's `ComicInfo.xml`: the comma-separated `<Tags>`, and the `<Writer>` and `<Penciller>`
 * as "artist:" tags. Only these flat elements are wanted, so they are picked out of the text rather than parsed as a
 * document (nothing to resolve, nothing to follow). Names are cleaned like typed ones, repeats are dropped.
 */
fun comicInfoTags(xml: String): List<String> {
    val tags = elementsOf(xml, "Tags").flatMap { it.split(',') }
    val artists = (elementsOf(xml, "Writer") + elementsOf(xml, "Penciller")).flatMap { it.split(',') }
        .mapNotNull { name -> name.trim().takeIf { it.isNotEmpty() }?.let { "artist:$it" } }
    return (artists + tags).mapNotNull(::cleanTagName).distinctBy(::normalize)
}

/**
 * [proposed] in the words of the tags [inUse]: a plain "english" becomes the "language:english" already there (every namespace holding
 * that value, when there are several); one no namespaced tag has as its value stays as written, and so does a namespaced one.
 */
fun asTagsInUse(proposed: List<String>, inUse: List<String>): List<String> = proposed.flatMap { tag ->
    val namespaced = if (tagNamespace(tag).isEmpty()) inUse.filter { tagNamespace(it).isNotEmpty() && sameTag(tagValue(it), tag) } else emptyList()
    namespaced.ifEmpty { listOf(tag) }
}.distinctBy(::normalize)

private fun elementsOf(xml: String, name: String): List<String> =
    Regex("<$name(?:\\s[^>]*)?>([^<]*)</$name>").findAll(xml).map { unescape(it.groupValues[1]) }.toList()

private val entity = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos);")

/** The five XML entities and numeric references, each replaced once. */
private fun unescape(text: String): String = entity.replace(text) { match ->
    when (val code = match.groupValues[1]) {
        "amp" -> "&"
        "lt" -> "<"
        "gt" -> ">"
        "quot" -> "\""
        "apos" -> "'"
        else -> {
            val point = if (code.startsWith("#x")) code.drop(2).toIntOrNull(16) else code.drop(1).toIntOrNull()
            if (point != null && Character.isValidCodePoint(point)) String(Character.toChars(point)) else match.value
        }
    }
}
