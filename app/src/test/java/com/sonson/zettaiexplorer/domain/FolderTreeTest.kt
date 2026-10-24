package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FolderTreeTest {
    private val root = File("/storage/emulated/0")
    private val dcim = File(root, "DCIM")
    private val camera = File(dcim, "Camera")
    private val music = File(root, "Music")

    @Test
    fun aCollapsedRootIsOneRow() {
        val rows = treeRows(listOf(StorageRoot(root.path, null, true)), emptyMap(), setOf())

        assertEquals(1, rows.size)
        assertEquals(TreeRow(root.path, null, 0, expanded = false, loaded = false), rows.single())
    }

    @Test
    fun anExpandedFolderShowsItsChildrenOneLevelDeeper() {
        val rows = treeRows(listOf(StorageRoot(root.path, null, true)), mapOf(root.path to listOf(dcim, music)), setOf(root.path))

        assertEquals(listOf(null, "DCIM", "Music"), rows.map { it.name })
        assertEquals(listOf(0, 1, 1), rows.map { it.depth })
    }

    @Test
    fun aCollapsedChildHidesItsOwnChildren() {
        val children = mapOf(root.path to listOf(dcim), dcim.path to listOf(camera))

        val rows = treeRows(listOf(StorageRoot(root.path, null, true)), children, setOf(root.path))

        assertEquals(listOf(null, "DCIM"), rows.map { it.name })
        assertTrue(rows.last().loaded)
        assertFalse(rows.last().expanded)
    }

    @Test
    fun nestedExpansionKeepsSiblingOrder() {
        val children = mapOf(root.path to listOf(dcim, music), dcim.path to listOf(camera))

        val rows = treeRows(listOf(StorageRoot(root.path, null, true)), children, setOf(root.path, dcim.path))

        assertEquals(listOf(null, "DCIM", "Camera", "Music"), rows.map { it.name })
        assertEquals(listOf(0, 1, 2, 1), rows.map { it.depth })
    }

    @Test
    fun anExpandedFolderNotListedYetShowsNoChildrenAndIsNotLoaded() {
        val rows = treeRows(listOf(StorageRoot(root.path, null, true)), emptyMap(), setOf(root.path))

        assertEquals(1, rows.size)
        assertTrue(rows.single().expanded)
        assertFalse(rows.single().loaded)
    }

    @Test
    fun everyVolumeIsATopLevelLineWithItsLabel() {
        val card = File("/storage/1234-ABCD")
        val roots = listOf(StorageRoot(root.path, null, true), StorageRoot(card.path, "SD card", false))

        val rows = treeRows(roots, mapOf(root.path to listOf(dcim)), setOf(root.path))

        assertEquals(listOf(null, "DCIM", "SD card"), rows.map { it.name })
        assertEquals(listOf(0, 1, 0), rows.map { it.depth })
    }

    @Test
    fun theCurrentFolderAndAllItsAncestorsAreExpanded() {
        assertEquals(setOf(root.path, dcim.path, camera.path), pathToExpand(root, camera))
    }

    @Test
    fun theRootAloneExpandsOnlyTheRoot() {
        assertEquals(setOf(root.path), pathToExpand(root, root))
    }
}
