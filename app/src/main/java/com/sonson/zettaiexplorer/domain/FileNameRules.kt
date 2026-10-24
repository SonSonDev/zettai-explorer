package com.sonson.zettaiexplorer.domain

/** Why a typed file name cannot be used. [Taken] is only known once the folder is checked (see `FileOperations.rename`). */
enum class NameProblem { Empty, Unchanged, InvalidChars, ReservedDots, TooLong, Taken }

/** Longest file name the common Android file systems accept, in UTF-8 bytes. */
private const val MaxNameBytes = 255

/** Checks [candidate] against the rules that need no disk access. Returns null when the name is acceptable. */
fun checkName(candidate: String, currentName: String): NameProblem? = when {
    candidate.isBlank() -> NameProblem.Empty
    candidate == currentName -> NameProblem.Unchanged
    candidate.any { it == '/' || it == '\u0000' } -> NameProblem.InvalidChars
    candidate == "." || candidate == ".." -> NameProblem.ReservedDots
    candidate.toByteArray(Charsets.UTF_8).size > MaxNameBytes -> NameProblem.TooLong
    else -> null
}
