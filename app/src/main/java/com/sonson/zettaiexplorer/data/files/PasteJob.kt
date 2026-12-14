package com.sonson.zettaiexplorer.data.files

import java.io.File

/**
 * Everything a background paste needs, so it can run (and resume after a process death) without the screen that
 * started it. [decisions] settles the name clashes found before the start, keyed by source name.
 */
data class PasteJob(
    val id: String,
    val mode: ClipboardMode,
    val destination: String,
    val paths: List<String>,
    val decisions: Map<String, ConflictChoice> = emptyMap(),
    /** The items that go elsewhere than [destination] (the tidy page moves to several folders), by source path. */
    val into: Map<String, String> = emptyMap(),
)

/** Line-based text format: values are escaped so a file name holding a newline or a tab cannot break the job. */
internal fun PasteJob.encode(): String = buildString {
    appendLine("v1")
    appendLine("id=${id.escaped()}")
    appendLine("mode=${mode.name}")
    appendLine("destination=${destination.escaped()}")
    decisions.forEach { (name, choice) -> appendLine("decision=${choice.name}\t${name.escaped()}") }
    into.forEach { (path, dir) -> appendLine("into=${path.escaped()}\t${dir.escaped()}") }
    paths.forEach { appendLine("path=${it.escaped()}") }
}

internal fun decodePasteJob(text: String): PasteJob? {
    val lines = text.lines().filter { it.isNotEmpty() }
    if (lines.firstOrNull() != "v1") return null
    var id: String? = null
    var mode: ClipboardMode? = null
    var destination: String? = null
    val decisions = linkedMapOf<String, ConflictChoice>()
    val paths = mutableListOf<String>()
    val into = linkedMapOf<String, String>()
    for (line in lines.drop(1)) {
        val key = line.substringBefore('=')
        val value = line.substringAfter('=', missingDelimiterValue = "")
        when (key) {
            "id" -> id = value.unescaped()
            "mode" -> mode = ClipboardMode.entries.firstOrNull { it.name == value }
            "destination" -> destination = value.unescaped()
            "decision" -> {
                val choice = ConflictChoice.entries.firstOrNull { it.name == value.substringBefore('\t') } ?: return null
                decisions[value.substringAfter('\t').unescaped()] = choice
            }
            "path" -> paths += value.unescaped()
            "into" -> into[value.substringBefore('\t').unescaped()] = value.substringAfter('\t').unescaped()
            else -> return null
        }
    }
    return PasteJob(id ?: return null, mode ?: return null, destination ?: return null, paths, decisions, into)
}

private fun String.escaped() =
    replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")

private fun String.unescaped(): String {
    val out = StringBuilder()
    var i = 0
    while (i < length) {
        val c = this[i]
        if (c == '\\' && i + 1 < length) {
            out.append(
                when (val next = this[i + 1]) {
                    'n' -> '\n'
                    'r' -> '\r'
                    't' -> '\t'
                    else -> next
                },
            )
            i += 2
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

/**
 * Jobs on disk: `<id>.job` (written once, atomically) and `<id>.done` (how many items are finished, rewritten as the
 * paste advances). A killed process resumes from the `.done` count instead of starting over.
 */
class PasteJobStore(private val dir: File) {
    fun save(job: PasteJob) {
        dir.mkdirs()
        val temp = File(dir, "${job.id}.job.tmp")
        temp.writeText(job.encode())
        check(temp.renameTo(File(dir, "${job.id}.job"))) { "cannot store job ${job.id}" }
        saveDone(job.id, 0)
    }

    fun saveDone(id: String, done: Int) {
        dir.mkdirs()
        File(dir, "$id.done").writeText(done.toString())
    }

    /** The job and how many of its items were already finished, or null when it is missing or unreadable. */
    fun load(id: String): Pair<PasteJob, Int>? {
        val job = File(dir, "$id.job").takeIf { it.isFile }?.let { decodePasteJob(it.readText()) } ?: return null
        val done = File(dir, "$id.done").takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull() ?: 0
        return job to done.coerceIn(0, job.paths.size)
    }

    fun delete(id: String) {
        File(dir, "$id.job").delete()
        File(dir, "$id.done").delete()
        File(dir, "$id.job.tmp").delete()
    }
}
