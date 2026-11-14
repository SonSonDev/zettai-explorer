package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TerminalCommandTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aLoneCdIsRecognisedWithItsArgument() {
        assertEquals(CdRequest(""), parseCd("cd"))
        assertEquals(CdRequest("Photos"), parseCd("  cd Photos "))
        assertEquals(CdRequest("My Photos"), parseCd("cd \"My Photos\""))
        assertEquals(CdRequest("My Photos"), parseCd("cd 'My Photos'"))
        assertEquals(CdRequest("My Photos"), parseCd("cd My\\ Photos"))
    }

    @Test
    fun anythingElseIsLeftToTheShell() {
        assertNull(parseCd("ls"))
        assertNull(parseCd("cdrecord x"))
        assertNull(parseCd("cd a && ls"))
        assertNull(parseCd("cd a; ls"))
        assertNull(parseCd("cd \$HOME"))
    }

    @Test
    fun cdResolvesRelativeParentAndStartFolders() {
        val start = temp.newFolder("start")
        val sub = File(start, "sub").apply { mkdirs() }
        assertEquals(sub.canonicalFile, resolveCd(CdRequest("sub"), start, start))
        assertEquals(start.canonicalFile, resolveCd(CdRequest(".."), sub, start))
        assertEquals(start.canonicalFile, resolveCd(CdRequest(""), sub, start))
        assertEquals(start.canonicalFile, resolveCd(CdRequest("~"), sub, start))
        assertEquals(sub.canonicalFile, resolveCd(CdRequest("~/sub"), start, start))
        assertEquals(sub.canonicalFile, resolveCd(CdRequest(sub.path), temp.root, start))
    }

    @Test
    fun cdRefusesAMissingFolderAndAFile() {
        val start = temp.newFolder("start")
        File(start, "a.txt").writeText("x")
        assertNull(resolveCd(CdRequest("nope"), start, start))
        assertNull(resolveCd(CdRequest("a.txt"), start, start))
    }

    @Test
    fun ansiSequencesAreRemoved() {
        assertEquals("red and plain", stripAnsi("\u001B[31mred\u001B[0m and plain"))
        assertEquals("plain", stripAnsi("plain"))
    }
}
