package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MimeTypesTest {
    @Test
    fun singleTypeIsKept() {
        assertEquals("image/jpeg", commonMimeType(listOf("image/jpeg")))
    }

    @Test
    fun sameTypeRepeatedIsKept() {
        assertEquals("application/pdf", commonMimeType(listOf("application/pdf", "application/pdf")))
    }

    @Test
    fun sameMajorTypeWidensTheSubtype() {
        assertEquals("image/*", commonMimeType(listOf("image/jpeg", "image/png")))
    }

    @Test
    fun mixedTypesFallBackToAny() {
        assertEquals("*/*", commonMimeType(listOf("image/jpeg", "video/mp4")))
    }

    @Test
    fun emptyListFallsBackToAny() {
        assertEquals("*/*", commonMimeType(emptyList()))
    }
}
