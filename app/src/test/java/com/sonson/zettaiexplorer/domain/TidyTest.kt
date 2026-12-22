package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TidyTest {
    private val files = mapOf(
        "/s/Download" to listOf("a.CBZ", "b.pdf", "c.mp3", "d.flac", ".hidden.pdf", "pdf", "e.tar.gz", "f.gz"),
        "/s/Other" to listOf("g.pdf"),
    )

    private fun plan(vararg rules: TidyRule) = tidyPlan(rules.toList()) { files[it].orEmpty() }

    @Test
    fun `typed extensions are cleaned and repeats dropped`() {
        assertEquals(listOf("mp3", "flac", "tar.gz"), parseExtensions(" .MP3, *.flac;tar.gz  mp3 ,, / "))
    }

    @Test
    fun `each line takes the files of its types lying directly in its source`() {
        val moves = plan(
            TidyRule(1, listOf("cbz"), "/s/Download", "/s/Comics"),
            TidyRule(2, listOf("mp3", "flac", "pdf"), "/s/Download", "/s/Music"),
        )
        assertEquals(listOf("/s/Download/a.CBZ"), moves[0].paths)
        // Not the hidden one, nor a file merely called "pdf".
        assertEquals(listOf("/s/Download/b.pdf", "/s/Download/c.mp3", "/s/Download/d.flac"), moves[1].paths)
    }

    @Test
    fun `a file goes to one line only, the longest extension first`() {
        val moves = plan(
            TidyRule(1, listOf("gz"), "/s/Download", "/s/A"),
            TidyRule(2, listOf("tar.gz"), "/s/Download", "/s/B"),
        )
        assertEquals(listOf("/s/Download/f.gz"), moves[0].paths)
        assertEquals(listOf("/s/Download/e.tar.gz"), moves[1].paths)
    }

    @Test
    fun `a type is taken once per source folder`() {
        val rules = listOf(TidyRule(1, listOf("pdf"), "/s/Download", "/s/A"))
        assertEquals(listOf("pdf"), takenExtensions(rules, listOf("pdf", "cbz"), "/s/Download", editing = null))
        assertEquals(emptyList<String>(), takenExtensions(rules, listOf("pdf"), "/s/Other", editing = null))
        assertEquals(emptyList<String>(), takenExtensions(rules, listOf("pdf"), "/s/Download", editing = 1))
    }

    @Test
    fun aLineWaitingForTheLockedVaultNeverHoldsBackTheOthers() {
        val lines = plan(
            TidyRule(1, listOf("cbz"), "/s/Download", "/s/Comics"),
            TidyRule(2, listOf("pdf"), "/s/Download", "/vault/Docs"),
        )

        val (now, held) = lines.splitWaiting { it.startsWith("/vault") }

        assertEquals(listOf(1L), now.map { it.rule.id })
        assertEquals(listOf(2L), held.map { it.rule.id })
        assertEquals(lines, lines.splitWaiting { false }.first)
    }
}
