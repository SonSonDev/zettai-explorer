package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * The folder change a terminal line asks for, when the whole line is a `cd` (the shell runs each line in its own process, so a `cd`
 * could not carry over; the terminal screen keeps the folder itself). [target] is the raw argument, empty for a bare `cd`.
 */
data class CdRequest(val target: String)

/** Reads [line] as a lone `cd`, or returns null when it is anything else (including `cd x && ls`, which the shell runs as it is). */
fun parseCd(line: String): CdRequest? {
    val text = line.trim()
    if (text != "cd" && !text.startsWith("cd ") && !text.startsWith("cd\t")) return null
    val argument = text.removePrefix("cd").trim()
    if (argument.any { it in ";&|<>`$()" }) return null
    return CdRequest(unquote(argument))
}

private fun unquote(text: String): String {
    if (text.length >= 2 && (text.first() == '"' && text.last() == '"' || text.first() == '\'' && text.last() == '\'')) {
        return text.substring(1, text.length - 1)
    }
    return text.replace("\\ ", " ")
}

/**
 * The folder [request] leads to from [current], or null when it is not an existing folder. A bare `cd` and `~` go to [start]; a
 * relative path is read from [current]; `.` and `..` steps are resolved.
 */
fun resolveCd(request: CdRequest, current: File, start: File): File? {
    val target = request.target
    val base = when {
        target.isEmpty() || target == "~" -> start
        target.startsWith("~/") -> File(start, target.removePrefix("~/"))
        File(target).isAbsolute -> File(target)
        else -> File(current, target)
    }
    val resolved = runCatching { base.canonicalFile }.getOrNull() ?: return null
    return resolved.takeIf { it.isDirectory }
}

private val AnsiEscape = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]")

/** [text] without the colour and cursor sequences some programs print even when they are not on a real terminal. */
fun stripAnsi(text: String): String = text.replace(AnsiEscape, "")
