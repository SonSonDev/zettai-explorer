package com.sonson.zettaiexplorer.data.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DuplicateFinderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val finder = DuplicateFinder(Dispatchers.Unconfined)

    private fun file(path: String, content: ByteArray) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(content) }

    private fun file(path: String, text: String) = file(path, text.toByteArray())

    private fun find(excluded: Set<String> = emptySet()) = runBlocking { finder.find(tmp.root, excluded).last() }

    private fun names(scan: DuplicateScan) =
        scan.groups.map { group -> group.files.map { File(it.path).relativeTo(tmp.root).path.replace('\\', '/') } }

    @Test
    fun `identical files in different folders and with different names are one group`() {
        file("a/one.txt", "same content")
        file("b/two.jpg", "same content")
        file("c/other.txt", "different one")

        val scan = find()

        assertTrue(scan.done)
        assertEquals(listOf(listOf("a/one.txt", "b/two.jpg")), names(scan))
        assertEquals(3, scan.filesSeen)
    }

    @Test
    fun `same size but different content is not a duplicate`() {
        file("a.txt", "abcdef")
        file("b.txt", "abcdeg")

        assertTrue(find().groups.isEmpty())
    }

    @Test
    fun `a difference after the first 64 KiB is found by the full read`() {
        val head = ByteArray(70_000) { (it % 251).toByte() }
        val tail = head.copyOf().also { it[69_999] = 1 }
        file("a.bin", head)
        file("b.bin", tail)
        file("c.bin", head.copyOf())

        assertEquals(listOf(listOf("a.bin", "c.bin")), names(find()))
    }

    @Test
    fun `three copies make one group and two pairs make two, the biggest first`() {
        file("1.txt", "aaa")
        file("2.txt", "aaa")
        file("3.txt", "aaa")
        file("x.txt", "bbbb")
        file("y.txt", "bbbb")

        val scan = find()

        assertEquals(listOf(4L, 3L), scan.groups.map { it.sizeBytes })
        assertEquals(3, scan.groups[1].files.size)
    }

    @Test
    fun `empty files hidden files the trash and excluded folders are skipped`() {
        file("e1", ByteArray(0))
        file("e2", ByteArray(0))
        file(".h1.txt", "hidden")
        file(".h2.txt", "hidden")
        file(".trash/1/t.txt", "in the trash")
        file("keep.txt", "in the trash")
        file("skip/s.txt", "excluded")
        file("real.txt", "excluded")

        val scan = find(excluded = setOf(File(tmp.root, "skip").path))

        assertTrue(scan.groups.isEmpty())
    }

    @Test
    fun `nothing is changed on disk`() {
        val a = file("a.txt", "same")
        val b = file("b.txt", "same")

        find()

        assertEquals("same", a.readText())
        assertEquals("same", b.readText())
    }
}
