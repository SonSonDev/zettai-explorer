package com.sonson.zettaiexplorer.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What "Replace text" looks at: the name without its extension, the extension alone, or the whole name. */
enum class RenamePart { Name, Extension, Both }

/** What "Format" puts next to the name. */
enum class NumberStyle { Index, Counter, Date, DateTime }

/** How a batch of names is rebuilt: the three modes of the Finder's "Rename". Every one keeps the extension unless told otherwise. */
sealed interface BatchScheme {
    /** Replaces [find] by [with] in [part]. An empty [find] changes nothing. */
    data class Replace(val find: String, val with: String, val part: RenamePart = RenamePart.Name, val ignoreCase: Boolean = false) : BatchScheme

    /** Puts [text] before the name, or after it (before the extension) when [atEnd]. */
    data class AddText(val text: String, val atEnd: Boolean = true) : BatchScheme

    /**
     * Gives every file [name] and a number or a date. [Index][NumberStyle.Index] counts from [start]; [Counter][NumberStyle.Counter]
     * does too, padded with zeros to the width of the last number (at least [CounterMinWidth]); the dates are the file's modified date.
     */
    data class Format(val name: String, val style: NumberStyle = NumberStyle.Index, val start: Int = 1, val numberAtEnd: Boolean = true) : BatchScheme
}

const val CounterMinWidth = 2

/** A file or folder of the selection, in the order it is shown. */
data class BatchItem(val path: String, val name: String, val isDirectory: Boolean, val modifiedMillis: Long)

/** Why a new name cannot be used. [Duplicate] is two items given the same name; [Taken] is a name already used in the folder. */
enum class BatchProblem { Empty, InvalidChars, ReservedDots, TooLong, Duplicate, Taken }

data class BatchRow(val item: BatchItem, val newName: String, val problem: BatchProblem?) {
    val changed: Boolean get() = newName != item.name
}

data class BatchPlan(val rows: List<BatchRow>) {
    val changeCount: Int get() = rows.count { it.changed }
    val problemCount: Int get() = rows.count { it.problem != null }

    /** Something changes and nothing is wrong, like the Finder, which refuses the whole batch rather than renaming part of it. */
    val canApply: Boolean get() = changeCount > 0 && problemCount == 0
}

private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")

// No colon: some file systems (FAT cards) refuse it in a name.
private val dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss")

/**
 * Applies [scheme] to [items] and checks the result. [existingNames] maps a folder's path to the lower-cased names it holds, so
 * a new name already used by something else in the folder is flagged: that includes the other items of the batch, even when
 * they are being renamed too (swapping names is not supported). A change of letter case alone is never a clash.
 */
fun planBatchRename(
    items: List<BatchItem>,
    scheme: BatchScheme,
    existingNames: Map<String, Set<String>>,
    zone: ZoneId = ZoneId.systemDefault(),
): BatchPlan {
    val counterWidth = if (scheme is BatchScheme.Format) {
        maxOf(CounterMinWidth, (scheme.start.toLong() + items.size - 1).toString().length)
    } else {
        0
    }
    val candidates = items.mapIndexed { index, item -> newNameOf(item, index, scheme, counterWidth, zone) }
    val claimed = HashMap<String, Int>()
    items.forEachIndexed { i, item ->
        if (candidates[i] != item.name) claimed.merge(parentOf(item.path) + "/" + candidates[i].lowercase(), 1, Int::plus)
    }
    val rows = items.mapIndexed { i, item ->
        val name = candidates[i]
        val problem = when {
            name == item.name -> null
            else -> when (checkName(name, item.name)) {
                NameProblem.Empty -> BatchProblem.Empty
                NameProblem.InvalidChars -> BatchProblem.InvalidChars
                NameProblem.ReservedDots -> BatchProblem.ReservedDots
                NameProblem.TooLong -> BatchProblem.TooLong
                else -> {
                    val parent = parentOf(item.path)
                    val key = name.lowercase()
                    when {
                        (claimed[parent + "/" + key] ?: 0) > 1 -> BatchProblem.Duplicate
                        key != item.name.lowercase() && key in existingNames[parent].orEmpty() -> BatchProblem.Taken
                        else -> null
                    }
                }
            }
        }
        BatchRow(item, name, problem)
    }
    return BatchPlan(rows)
}

private fun parentOf(path: String): String = path.substringBeforeLast('/', "")

/** Splits at the last dot, the dot going with the extension; a folder, a ".hidden" name and a trailing dot have none. */
internal fun splitExtension(name: String, isDirectory: Boolean): Pair<String, String> {
    val dot = name.lastIndexOf('.')
    return if (isDirectory || dot <= 0 || dot == name.length - 1) name to "" else name.substring(0, dot) to name.substring(dot)
}

private fun newNameOf(item: BatchItem, index: Int, scheme: BatchScheme, counterWidth: Int, zone: ZoneId): String {
    val (base, extension) = splitExtension(item.name, item.isDirectory)
    val result = when (scheme) {
        is BatchScheme.Replace -> if (scheme.find.isEmpty()) {
            item.name
        } else {
            fun swap(text: String) = text.replace(scheme.find, scheme.with, scheme.ignoreCase)
            when (scheme.part) {
                RenamePart.Name -> swap(base) + extension
                RenamePart.Both -> swap(item.name)
                // Nothing to change on a name with no extension; an emptied extension takes its dot away.
                RenamePart.Extension -> if (extension.isEmpty()) {
                    item.name
                } else {
                    swap(extension.drop(1)).let { if (it.isEmpty()) base else "$base.$it" }
                }
            }
        }
        is BatchScheme.AddText -> if (scheme.atEnd) base + scheme.text + extension else scheme.text + base + extension
        is BatchScheme.Format -> {
            val tail = when (scheme.style) {
                NumberStyle.Index -> (scheme.start.toLong() + index).toString()
                NumberStyle.Counter -> (scheme.start.toLong() + index).toString().padStart(counterWidth, '0')
                NumberStyle.Date -> Instant.ofEpochMilli(item.modifiedMillis).atZone(zone).format(dateFormat)
                NumberStyle.DateTime -> Instant.ofEpochMilli(item.modifiedMillis).atZone(zone).format(dateTimeFormat)
            }
            val core = if (scheme.name.isEmpty()) tail else if (scheme.numberAtEnd) "${scheme.name} $tail" else "$tail ${scheme.name}"
            core + extension
        }
    }
    return result.trim()
}
