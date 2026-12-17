package com.sonson.zettaiexplorer.domain

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentsTest {
    private val zone = ZoneId.of("UTC")
    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val now = at(17, 20)

    @Test fun `the headings follow the calendar day, not 24 hours`() {
        assertEquals(RecentDay.Today, recentDay(at(17, 0), now, zone))
        assertEquals(RecentDay.Yesterday, recentDay(at(16, 23), now, zone))
        assertEquals(RecentDay.ThisWeek, recentDay(at(11, 12), now, zone))
        assertEquals(RecentDay.Earlier, recentDay(at(10, 12), now, zone))
    }

    @Test fun `a time in the future is counted with today`() {
        assertEquals(RecentDay.Today, recentDay(at(20, 9), now, zone))
    }

    @Test fun `files are grouped newest first and an empty heading is left out`() {
        val files = listOf(
            RecentFile("/s/old.pdf", at(1, 9)),
            RecentFile("/s/a.jpg", at(17, 9)),
            RecentFile("/s/b.jpg", at(17, 18)),
            RecentFile("/s/c.cbz", at(16, 8)),
        )
        val groups = groupRecents(files, now, zone)
        assertEquals(listOf(RecentDay.Today, RecentDay.Yesterday, RecentDay.Earlier), groups.map { it.first })
        assertEquals(listOf("/s/b.jpg", "/s/a.jpg"), groups[0].second.map { it.path })
    }

    @Test fun `a filter keeps only the kind asked`() {
        val files = listOf(RecentFile("/s/a.jpg", at(17, 9)), RecentFile("/s/b.pdf", at(17, 10)))
        val groups = groupRecents(files, now, zone) { matchesKind(it.path, RecentKind.Pdf) }
        assertEquals(listOf("/s/b.pdf"), groups.single().second.map { it.path })
    }

    @Test fun `only what a viewer shows is recordable`() {
        assertTrue(isRecordable("/s/a.JPG"))
        assertTrue(isRecordable("/s/a.cbz"))
        assertTrue(isRecordable("/s/a.md"))
        assertFalse(isRecordable("/s/a.mp3"))
        assertFalse(isRecordable("/s/a.apk"))
        assertNull(recentKindOf("/s/a.apk"))
        assertEquals(RecentKind.Documents, recentKindOf("/s/a.zip"))
    }
}
