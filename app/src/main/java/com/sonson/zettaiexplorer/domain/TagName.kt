package com.sonson.zettaiexplorer.domain

private const val MaxTagLength = 40

/**
 * A typed tag as it will be stored: a single word (so `#word` can be searched), without a leading "#", at most 40
 * characters. Inner whitespace becomes "-". Null when nothing is left.
 */
fun cleanTagName(typed: String): String? =
    typed.trim().trimStart('#').trim().replace(Regex("""\s+"""), "-").take(MaxTagLength).takeIf { it.isNotEmpty() }

/** Whether two spellings are the same tag: accents and case do not count ("Été" and "ete"). */
fun sameTag(a: String, b: String): Boolean = normalize(a) == normalize(b)

/** The tags in use that a typed filter keeps (accents and case ignored); all of them when nothing is typed. */
fun filterTags(all: List<String>, query: String): List<String> {
    val typed = query.trim()
    return if (typed.isEmpty()) all else all.filter { normalize(it).contains(normalize(typed)) }
}

/** Whether the typed text can become a new tag: something is typed and no tag in use has that spelling. */
fun canCreateTag(all: List<String>, query: String): Boolean = query.trim().let { it.isNotEmpty() && all.none { tag -> sameTag(tag, it) } }
