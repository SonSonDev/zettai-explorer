package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComicInfoTest {
    @Test
    fun `reads tags and authors`() {
        val xml = """<?xml version="1.0"?><ComicInfo><Title>x</Title><Writer>Ann Lee</Writer>
            <Tags>female: long hair, parody:a &amp; b, color, Color</Tags></ComicInfo>"""
        assertEquals(listOf("artist:Ann-Lee", "female:long-hair", "parody:a-&-b", "color"), comicInfoTags(xml))
    }

    @Test
    fun `a file without them or a damaged one gives nothing`() {
        assertEquals(emptyList<String>(), comicInfoTags("<ComicInfo><Tags></Tags></ComicInfo>"))
        assertEquals(emptyList<String>(), comicInfoTags("<Tags>cut off"))
        assertEquals(listOf("&#99999999;"), comicInfoTags("<Tags>&#99999999;</Tags>"))
    }

    @Test
    fun `a plain tag of the file is offered as the namespaced tag already in use`() {
        val mine = listOf("language:english", "english", "artist:Kuro", "character:kuro", "color")
        assertEquals(listOf("language:english"), asTagsInUse(listOf("English"), mine))
        // Several namespaces hold the value: all are offered. Nothing matching: the word stays as written.
        assertEquals(listOf("artist:Kuro", "character:kuro", "full-color"), asTagsInUse(listOf("kuro", "full-color"), mine))
        // A namespaced proposal is left alone, and nothing is offered twice.
        assertEquals(listOf("language:english"), asTagsInUse(listOf("language:english", "english"), mine))
    }
}
