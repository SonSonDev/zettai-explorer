package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileNameRulesTest {
    @Test
    fun ordinaryNameIsAccepted() {
        assertNull(checkName("holiday.jpg", "photo.jpg"))
    }

    @Test
    fun blankNameIsRejected() {
        assertEquals(NameProblem.Empty, checkName("   ", "photo.jpg"))
        assertEquals(NameProblem.Empty, checkName("", "photo.jpg"))
    }

    @Test
    fun sameNameIsUnchanged() {
        assertEquals(NameProblem.Unchanged, checkName("photo.jpg", "photo.jpg"))
    }

    @Test
    fun caseOnlyChangeIsAllowed() {
        assertNull(checkName("Photo.jpg", "photo.jpg"))
    }

    @Test
    fun slashAndNulAreRejected() {
        assertEquals(NameProblem.InvalidChars, checkName("a/b", "x"))
        assertEquals(NameProblem.InvalidChars, checkName("a\u0000b", "x"))
    }

    @Test
    fun dotNamesAreReserved() {
        assertEquals(NameProblem.ReservedDots, checkName(".", "x"))
        assertEquals(NameProblem.ReservedDots, checkName("..", "x"))
    }

    @Test
    fun dotPrefixedNameIsAllowed() {
        assertNull(checkName(".hidden", "x"))
    }

    @Test
    fun lengthIsCountedInBytesNotCharacters() {
        assertNull(checkName("a".repeat(255), "x"))
        assertEquals(NameProblem.TooLong, checkName("a".repeat(256), "x"))
        // 128 two-byte characters = 256 bytes
        assertEquals(NameProblem.TooLong, checkName("é".repeat(128), "x"))
    }
}
