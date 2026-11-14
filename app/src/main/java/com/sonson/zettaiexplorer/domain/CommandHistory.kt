package com.sonson.zettaiexplorer.domain

/**
 * The command lines of a terminal session, for the up and down buttons. [older] goes back one line, [newer] forward; past the newest
 * line [newer] gives an empty string (the field the user was typing in is cleared, as in a shell). A line equal to the last one is not
 * kept twice, and only the last [limit] lines are kept.
 */
class CommandHistory(private val limit: Int = 100) {
    private val lines = ArrayList<String>()
    private var position = 0

    /** Records a line that was run; the next [older] starts again from the newest. */
    fun add(line: String) {
        if (line.isNotBlank() && lines.lastOrNull() != line) {
            lines += line
            if (lines.size > limit) lines.removeAt(0)
        }
        position = lines.size
    }

    /** The line before the one shown, or null when there is none (the oldest stays shown). */
    fun older(): String? {
        if (lines.isEmpty() || position == 0) return null
        position -= 1
        return lines[position]
    }

    /** The line after the one shown, an empty string past the newest, or null when no line is being recalled. */
    fun newer(): String? {
        if (position >= lines.size) return null
        position += 1
        return lines.getOrElse(position) { "" }
    }
}
