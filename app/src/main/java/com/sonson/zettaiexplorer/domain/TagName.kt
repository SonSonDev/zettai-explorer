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
