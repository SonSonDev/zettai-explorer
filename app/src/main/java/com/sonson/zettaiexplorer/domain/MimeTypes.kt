package com.sonson.zettaiexplorer.domain

/**
 * One MIME type describing all of [types], for a share intent: the type itself when they agree, the shared major
 * type with a wildcard subtype (image, then slash, then star) when only the subtype differs, and the any-type
 * wildcard otherwise, including for an empty list.
 */
fun commonMimeType(types: List<String>): String {
    val distinct = types.distinct()
    if (distinct.size == 1) return distinct.first()
    val majors = distinct.map { it.substringBefore('/') }.distinct()
    return if (majors.size == 1) "${majors.first()}/*" else "*/*"
}
