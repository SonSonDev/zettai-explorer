package com.sonson.zettaiexplorer.data.rules

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.SortRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A sort rule never moves what lies in an excluded folder, whether it walks the folders or reads the tags. */
class RuleRunnerExclusionTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val tags = TagStore(FakeItemTagDao())
    private val exclusions = ExclusionStore(FakeExcludedFolderDao())
    private val runner by lazy { RuleRunner(FileSource(Dispatchers.Unconfined), tags, exclusions) }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun rule(query: String, scope: File? = null) = SortRule(
        name = "r", query = query, type = null, scope = scope?.path, destination = File(tmp.root, "Documents/Invoices").path,
    )

    private fun names(rule: SortRule) = runBlocking { runner.preview(rule, listOf(tmp.root)).entries.map { it.name }.sorted() }

    @Test
    fun aNameRuleLeavesOutAnExcludedFolder() = runBlocking {
        file("Download/invoice-1.pdf")
        file("Archive/invoice-2.pdf")
        exclusions.add(File(tmp.root, "Archive").path)

        assertEquals(listOf("invoice-1.pdf"), names(rule("invoice")))
    }

    @Test
    fun aTagRuleLeavesOutAnExcludedFolderToo() = runBlocking {
        val a = file("Download/scan1.pdf")
        val b = file("Archive/scan2.pdf")
        tags.add(listOf(a.path, b.path), "invoice")
        exclusions.add(File(tmp.root, "Archive").path)

        assertEquals(listOf("scan1.pdf"), names(rule("#invoice")))
    }

    @Test
    fun aRuleWhoseFolderIsTheExcludedOneStillWorksThere() = runBlocking {
        file("Archive/invoice-2.pdf")
        exclusions.add(File(tmp.root, "Archive").path)

        assertEquals(listOf("invoice-2.pdf"), names(rule("invoice", scope = File(tmp.root, "Archive"))))
    }
}
