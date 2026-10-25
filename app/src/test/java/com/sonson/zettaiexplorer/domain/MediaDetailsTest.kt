package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class MediaDetailsTest {
    @Test
    fun `a fast shutter is a fraction and a slow one is seconds`() {
        assertEquals("1/250 s", formatExposure(1.0 / 250))
        assertEquals("1/2 s", formatExposure(0.5))
        assertEquals("2 s", formatExposure(2.0))
        assertEquals("1.3 s", formatExposure(1.3))
        assertNull(formatExposure(0.0))
        assertNull(formatExposure(null))
    }

    @Test
    fun `aperture and focal length drop a useless decimal`() {
        assertEquals("f/1.8", formatAperture(1.8))
        assertEquals("f/2", formatAperture(2.0))
        assertEquals("4.2 mm", formatFocalLength(4.2))
        assertNull(formatAperture(0.0))
    }

    @Test
    fun `coordinates name the hemisphere`() {
        assertEquals("48.8567° N, 2.3522° E", formatCoordinates(GeoPoint(48.8567, 2.3522)))
        assertEquals("33.8688° S, 151.2093° E", formatCoordinates(GeoPoint(-33.8688, 151.2093)))
        assertEquals("40.7128° N, 74.0060° W", formatCoordinates(GeoPoint(40.7128, -74.006)))
    }

    @Test
    fun `the camera name does not repeat its maker`() {
        assertEquals("Canon EOS R5", cameraName("Canon", "Canon EOS R5"))
        assertEquals("TestMake TestModel", cameraName("TestMake", "TestModel"))
        assertEquals("Canon", cameraName("Canon", null))
        assertEquals("Pixel 9", cameraName(null, "Pixel 9"))
        assertNull(cameraName(null, null))
        assertNull(cameraName("  ", ""))
    }

    @Test
    fun `the settings line keeps what exists in a fixed order`() {
        assertEquals("1/250 s · f/1.8 · 4.2 mm · ISO 100", exposureLine(1.0 / 250, 1.8, 4.2, 100))
        assertEquals("f/2 · ISO 400", exposureLine(null, 2.0, null, 400))
        assertNull(exposureLine(null, null, null, null))
    }

    @Test
    fun `a camera date is read as local time and a bad one is refused`() {
        val millis = parseExifDate("2026:10:20 08:15:00")
        assertNotNull(millis)
        val calendar = Calendar.getInstance().apply { timeInMillis = millis!! }
        assertEquals(2026, calendar.get(Calendar.YEAR))
        assertEquals(Calendar.OCTOBER, calendar.get(Calendar.MONTH))
        assertEquals(20, calendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, calendar.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, calendar.get(Calendar.MINUTE))
        assertNull(parseExifDate("not a date"))
        assertNull(parseExifDate("0000:00:00 00:00:00"))
        assertNull(parseExifDate(null))
    }
}
