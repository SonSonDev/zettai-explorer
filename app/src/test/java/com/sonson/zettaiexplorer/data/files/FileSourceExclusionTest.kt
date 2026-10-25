package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.SearchQuery
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A scan leaves out the excluded folders it is given, and everything below them. */
class FileSourceExclusionTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val source = FileSource(Dispatchers.Unconfined)

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun excluded(vararg paths: String) = paths.map { File(tmp.root, it).path }.toSet()

    private fun names(filter: TypeFilter?, query: SearchQuery? = null, excluded: Set<String>) = runBlocking {
        source.scan(listOf(tmp.root), filter, showHidden = false, query = query, excluded = excluded).last().entries.map { it.name }.sorted()
    }

    @Test
    fun aTypeScanSkipsAnExcludedFolderAndWhatIsBelow() {
        file("a.jpg")
        file("Cache/b.jpg")
        file("Cache/deep/c.jpg")
        file("Other/d.jpg")

        assertEquals(listOf("a.jpg", "d.jpg"), names(TypeFilter.Images, excluded = excluded("Cache")))
    }

    @Test
    fun withoutExclusionsEverythingIsFound() {
        file("a.jpg")
        file("Cache/b.jpg")

        assertEquals(listOf("a.jpg", "b.jpg"), names(TypeFilter.Images, excluded = emptySet()))
    }

    @Test
    fun aNameSearchSkipsTheExcludedFolderAndDoesNotListItEither() {
        file("holiday.txt")
        file("holiday-cache/x.txt")
        file("Cache/holiday-b.txt")

        val query = SearchQuery.of("holiday")

        assertEquals(listOf("holiday-cache", "holiday.txt"), names(null, query, excluded("Cache")))
        assertEquals(listOf("holiday-b.txt", "holiday-cache", "holiday.txt"), names(null, query, emptySet()))
        assertEquals(listOf("holiday.txt"), names(null, query, excluded("holiday-cache", "Cache")))
    }

    @Test
    fun aNestedExclusionAlsoApplies() {
        file("a/keep.pdf")
        file("a/skip/x.pdf")

        assertEquals(listOf("keep.pdf"), names(TypeFilter.Pdf, excluded = excluded("a/skip")))
    }

    @Test
    fun aFolderNamedLikeAnExcludedPrefixIsStillScanned() {
        file("Cache2/a.jpg")
        file("Cache/b.jpg")

        assertEquals(listOf("a.jpg"), names(TypeFilter.Images, excluded = excluded("Cache")))
    }
}
