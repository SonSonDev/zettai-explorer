package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class BatchRenameTest {
    private fun file(name: String, dir: String = "/d", modified: Long = 0L, folder: Boolean = false) =
        BatchItem("$dir/$name", name, folder, modified)

    private fun plan(items: List<BatchItem>, scheme: BatchScheme, existing: Map<String, Set<String>> = emptyMap()) =
        planBatchRename(items, scheme, existing, ZoneOffset.UTC)

    private fun names(plan: BatchPlan) = plan.rows.map { it.newName }

    @Test
    fun replaceInNameKeepsExtension() {
        val p = plan(listOf(file("IMG_1.jpg"), file("IMG_2.jpg")), BatchScheme.Replace("IMG", "Trip"))
        assertEquals(listOf("Trip_1.jpg", "Trip_2.jpg"), names(p))
        assertTrue(p.canApply)
    }

    @Test
    fun replaceInNameDoesNotTouchTheExtension() {
        assertEquals(listOf("a.jpg"), names(plan(listOf(file("a.jpg")), BatchScheme.Replace("jpg", "png"))))
    }

    @Test
    fun replaceInExtensionOnly() {
        val p = plan(listOf(file("a.jpeg"), file("jpeg.txt"), file("noext")), BatchScheme.Replace("jpeg", "jpg", RenamePart.Extension))
        assertEquals(listOf("a.jpg", "jpeg.txt", "noext"), names(p))
    }

    @Test
    fun emptiedExtensionLosesItsDot() {
        assertEquals(listOf("a"), names(plan(listOf(file("a.tmp")), BatchScheme.Replace("tmp", "", RenamePart.Extension))))
    }

    @Test
    fun replaceInBothSeesTheWholeName() {
        assertEquals(listOf("a_b_jpg"), names(plan(listOf(file("a.b.jpg")), BatchScheme.Replace(".", "_", RenamePart.Both))))
    }

    @Test
    fun replaceCanIgnoreCase() {
        val items = listOf(file("Holiday.jpg"))
        assertEquals(listOf("Holiday.jpg"), names(plan(items, BatchScheme.Replace("holiday", "Trip"))))
        assertEquals(listOf("Trip.jpg"), names(plan(items, BatchScheme.Replace("holiday", "Trip", ignoreCase = true))))
    }

    @Test
    fun emptySearchChangesNothing() {
        val p = plan(listOf(file("a.jpg")), BatchScheme.Replace("", "x"))
        assertEquals(0, p.changeCount)
        assertFalse(p.canApply)
    }

    @Test
    fun foldersAndHiddenNamesHaveNoExtension() {
        assertEquals("v1.2-old", names(plan(listOf(file("v1.2", folder = true)), BatchScheme.AddText("-old"))).single())
        assertEquals(".bashrc-old", names(plan(listOf(file(".bashrc")), BatchScheme.AddText("-old"))).single())
        assertEquals("a.-old", names(plan(listOf(file("a.")), BatchScheme.AddText("-old"))).single())
    }

    @Test
    fun addTextAfterOrBeforeTheName() {
        val items = listOf(file("a.jpg"))
        assertEquals("a-edit.jpg", names(plan(items, BatchScheme.AddText("-edit", atEnd = true))).single())
        assertEquals("old-a.jpg", names(plan(items, BatchScheme.AddText("old-", atEnd = false))).single())
    }

    @Test
    fun indexCountsFromTheStartNumber() {
        val items = listOf(file("x.jpg"), file("y.png"), file("z"))
        assertEquals(listOf("Trip 5.jpg", "Trip 6.png", "Trip 7"), names(plan(items, BatchScheme.Format("Trip", NumberStyle.Index, start = 5))))
    }

    @Test
    fun numberCanComeFirst() {
        val p = plan(listOf(file("x.jpg")), BatchScheme.Format("Trip", NumberStyle.Index, numberAtEnd = false))
        assertEquals("1 Trip.jpg", p.rows.single().newName)
    }

    @Test
    fun counterPadsToTheWidestNumber() {
        val few = plan(listOf(file("a.jpg"), file("b.jpg")), BatchScheme.Format("P", NumberStyle.Counter))
        assertEquals(listOf("P 01.jpg", "P 02.jpg"), names(few))
        val many = plan((1..120).map { file("f$it.jpg") }, BatchScheme.Format("P", NumberStyle.Counter))
        assertEquals("P 001.jpg", many.rows.first().newName)
        assertEquals("P 120.jpg", many.rows.last().newName)
        assertTrue(many.canApply)
    }

    @Test
    fun emptyNameLeavesOnlyTheNumber() {
        assertEquals("1.jpg", plan(listOf(file("a.jpg")), BatchScheme.Format("", NumberStyle.Index)).rows.single().newName)
    }

    @Test
    fun dateComesFromTheModifiedTime() {
        // 2024-10-31 14:05:09 UTC
        val modified = 1_730_383_509_000L
        val items = listOf(file("a.jpg", modified = modified))
        assertEquals("Day 2024-10-31.jpg", names(plan(items, BatchScheme.Format("Day", NumberStyle.Date))).single())
        assertEquals("Day 2024-10-31 14-05-09.jpg", names(plan(items, BatchScheme.Format("Day", NumberStyle.DateTime))).single())
    }

    @Test
    fun sameDateTwiceIsADuplicate() {
        val items = listOf(file("a.jpg", modified = 5), file("b.jpg", modified = 5))
        val p = plan(items, BatchScheme.Format("Day", NumberStyle.Date))
        assertEquals(listOf(BatchProblem.Duplicate, BatchProblem.Duplicate), p.rows.map { it.problem })
        assertFalse(p.canApply)
    }

    @Test
    fun sameNameInTwoFoldersIsNotADuplicate() {
        // Two results "Same.jpg", but in two folders (a search result list can mix folders).
        val items = listOf(file("a.jpg", dir = "/one"), file("b.jpg", dir = "/two"))
        val p = plan(items, BatchScheme.Replace("a", "b"))
        assertNull(p.rows[0].problem)
        val numbered = plan(items, BatchScheme.Format("Same", NumberStyle.Index, start = 1))
        assertEquals(listOf("Same 1.jpg", "Same 2.jpg"), names(numbered))
        assertTrue(numbered.canApply)
    }

    @Test
    fun aNameAlreadyInTheFolderIsTaken() {
        val items = listOf(file("a.jpg"))
        val p = plan(items, BatchScheme.Replace("a", "b"), mapOf("/d" to setOf("a.jpg", "b.jpg")))
        assertEquals(BatchProblem.Taken, p.rows.single().problem)
        assertFalse(p.canApply)
    }

    @Test
    fun takenIgnoresLetterCase() {
        val p = plan(listOf(file("a.jpg")), BatchScheme.Replace("a", "B"), mapOf("/d" to setOf("a.jpg", "b.jpg")))
        assertEquals(BatchProblem.Taken, p.rows.single().problem)
    }

    @Test
    fun aChangeOfCaseAloneIsAllowed() {
        val p = plan(listOf(file("a.jpg")), BatchScheme.Replace("a", "A"), mapOf("/d" to setOf("a.jpg")))
        assertNull(p.rows.single().problem)
        assertTrue(p.canApply)
    }

    @Test
    fun anUnchangedRowIsNeverAProblem() {
        val p = plan(listOf(file("a.jpg"), file("b.jpg")), BatchScheme.Replace("a", "x"), mapOf("/d" to setOf("a.jpg", "b.jpg")))
        assertEquals(listOf("x.jpg", "b.jpg"), names(p))
        assertEquals(1, p.changeCount)
        assertEquals(0, p.problemCount)
    }

    @Test
    fun invalidResultsAreFlagged() {
        val empty = plan(listOf(file("a")), BatchScheme.Replace("a", ""), emptyMap())
        assertEquals(BatchProblem.Empty, empty.rows.single().problem)
        val slash = plan(listOf(file("a.jpg")), BatchScheme.Replace("a", "x/y"))
        assertEquals(BatchProblem.InvalidChars, slash.rows.single().problem)
        val long = plan(listOf(file("a.jpg")), BatchScheme.Replace("a", "x".repeat(300)))
        assertEquals(BatchProblem.TooLong, long.rows.single().problem)
        val dots = plan(listOf(file("a..", folder = true)), BatchScheme.Replace("a", ""))
        assertEquals(BatchProblem.ReservedDots, dots.rows.single().problem)
    }

    @Test
    fun resultIsTrimmed() {
        assertEquals("a.jpg", names(plan(listOf(file("a .jpg")), BatchScheme.Replace(" ", ""))).single())
        assertEquals("a", names(plan(listOf(file("a_")), BatchScheme.Replace("_", " "))).single())
    }
}
