package com.sonson.zettaiexplorer.domain

/** One line of the tidy page: the files of these [extensions] lying directly in [source] belong in [destination]. */
data class TidyRule(val id: Long, val extensions: List<String>, val source: String, val destination: String)

/** What a line would move now. */
data class TidyMove(val rule: TidyRule, val paths: List<String>)

/**
 * The lines that can run now and the ones that have to wait: [waiting] says whether a destination is out of reach (the vault, while it is
 * locked). One line waiting never holds back the others.
 */
fun List<TidyMove>.splitWaiting(waiting: (String) -> Boolean): Pair<List<TidyMove>, List<TidyMove>> = partition { !waiting(it.rule.destination) }

private val extension = Regex("[\\p{L}\\p{N}_-]+(\\.[\\p{L}\\p{N}_-]+)*")

/** "mp3, .FLAC *.tar.gz" as the extensions meant: lower case, without the leading dot or star, each once. */
fun parseExtensions(typed: String): List<String> = typed.split(',', ';', ' ')
    .map { it.trim().removePrefix("*").removePrefix(".").lowercase() }
    .filter { extension.matches(it) }
    .distinct()

/** Which of [wanted] another line already takes from [source]: a file cannot be sent to two places. */
fun takenExtensions(rules: List<TidyRule>, wanted: List<String>, source: String, editing: Long?): List<String> {
    val taken = rules.filter { it.id != editing && it.source == source }.flatMapTo(HashSet()) { it.extensions }
    return wanted.filter { it in taken }
}

/**
 * What each line would move, in the order of [rules]. [filesIn] names the files (not the folders) lying directly in a folder.
 * Hidden files stay. A file two lines match goes to the one with the longest extension ("tar.gz" before "gz").
 */
fun tidyPlan(rules: List<TidyRule>, filesIn: (String) -> List<String>): List<TidyMove> {
    val moved = rules.associateWith { mutableListOf<String>() }
    rules.groupBy { it.source }.forEach { (source, lines) ->
        filesIn(source).filterNot { it.startsWith('.') }.forEach { name ->
            val line = lines
                .mapNotNull { rule -> rule.extensions.filter { name.hasExtension(it) }.maxOfOrNull { it.length }?.let { rule to it } }
                .maxByOrNull { it.second }
            if (line != null) moved.getValue(line.first).add("$source/$name")
        }
    }
    return rules.map { TidyMove(it, moved.getValue(it)) }
}

private fun String.hasExtension(wanted: String) = length > wanted.length + 1 && endsWith(".$wanted", ignoreCase = true)
