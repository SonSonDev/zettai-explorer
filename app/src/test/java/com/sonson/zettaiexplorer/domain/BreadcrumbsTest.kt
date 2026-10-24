package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class BreadcrumbsTest {
    private val root = File("/storage/emulated/0")

    @Test
    fun theRootAloneIsOneStepWithoutName() {
        assertEquals(listOf(Crumb(null, root.path)), breadcrumbs(root, root))
    }

    @Test
    fun eachFolderBelowTheRootIsAStep() {
        val dir = File(root, "DCIM/Camera")

        assertEquals(
            listOf(
                Crumb(null, root.path),
                Crumb("DCIM", File(root, "DCIM").path),
                Crumb("Camera", dir.path),
            ),
            breadcrumbs(root, dir),
        )
    }

    @Test
    fun aFolderOutsideTheRootFallsBackToTheRoot() {
        assertEquals(listOf(Crumb(null, root.path)), breadcrumbs(root, File("/somewhere/else")))
    }

    @Test
    fun aSiblingWithTheSamePrefixIsNotInsideTheRoot() {
        assertEquals(listOf(Crumb(null, root.path)), breadcrumbs(root, File("/storage/emulated/01/x")))
    }
}
