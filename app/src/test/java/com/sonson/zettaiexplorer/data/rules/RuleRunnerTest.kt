package com.sonson.zettaiexplorer.data.rules

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** What a rule would move: the saved search run again on temp folders, minus what is already at the destination. */
class RuleRunnerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val tags = TagStore(FakeItemTagDao())
    private val exclusions = ExclusionStore(FakeExcludedFolderDao())
    private lateinit var runner: RuleRunner
    private lateinit var destination: File

    @Before
    fun setUp() {
        runner = RuleRunner(FileSource(Dispatchers.Unconfined), tags, exclusions)
        destination = File(tmp.root, "Documents/Invoices")
    }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun rule(query: String, type: TypeFilter? = null, scope: File? = null) =
        SortRule(name = "r", query = query, type = type, scope = scope?.path, destination = destination.path)

    private fun names(rule: SortRule) = runBlocking { runner.preview(rule, listOf(tmp.root)).entries.map { it.name }.sorted() }

    @Test
    fun aNameRuleFindsTheMatchesEverywhereWhenItHasNoFolder() {
        file("Download/invoice-1.pdf")
        file("Mail/invoice-2.pdf")
        file("Mail/photo.jpg")

        assertEquals(listOf("invoice-1.pdf", "invoice-2.pdf"), names(rule("invoice")))
    }

    @Test
    fun aRuleWithAFolderStaysInsideIt() {
        file("Download/invoice-1.pdf")
        file("Mail/invoice-2.pdf")

        assertEquals(listOf("invoice-1.pdf"), names(rule("invoice", scope = File(tmp.root, "Download"))))
    }

    @Test
    fun aTypeNarrowsTheMatches() {
        file("Download/invoice.pdf")
        file("Download/invoice.jpg")

        assertEquals(listOf("invoice.pdf"), names(rule("invoice", type = TypeFilter.Pdf)))
    }

    @Test
    fun aTagRuleReadsTheTagTable() = runBlocking {
        val a = file("Download/scan1.pdf")
        file("Download/scan2.pdf")
        tags.add(listOf(a.path), "invoice")

        assertEquals(listOf("scan1.pdf"), names(rule("#invoice")))
    }

    @Test
    fun whatIsAlreadyInTheDestinationIsLeftAlone() {
        file("Download/invoice-1.pdf")
        file("Documents/Invoices/invoice-0.pdf")

        assertEquals(listOf("invoice-1.pdf"), names(rule("invoice")))
    }

    @Test
    fun thePreviewSaysWhetherTheDestinationExists() = runBlocking {
        file("Download/invoice-1.pdf")
        assertFalse(runner.preview(rule("invoice"), listOf(tmp.root)).destinationExists)

        destination.mkdirs()
        assertTrue(runner.preview(rule("invoice"), listOf(tmp.root)).destinationExists)
    }

    @Test
    fun hiddenFilesAreNeverMoved() {
        file("Download/.invoice-hidden.pdf")
        file("Download/invoice.pdf")

        assertEquals(listOf("invoice.pdf"), names(rule("invoice")))
    }

    @Test
    fun anEmptyQueryMovesNothing() {
        file("Download/invoice.pdf")

        assertEquals(emptyList<String>(), names(rule("  ")))
    }
}
