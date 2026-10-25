package com.sonson.zettaiexplorer.data.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.awt.image.BufferedImage
import java.util.Random
import javax.imageio.ImageIO

/** The encoder's output is read back with the JDK's GIF decoder, so what is tested is what any viewer will see. */
class GifEncoderTest {
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /** The colour the encoder keeps for [argb]: each channel cut to 5 bits and spread back on 0 to 255. */
    private fun reduced(argb: Int): Int {
        fun channel(shift: Int): Int {
            val v = (argb shr shift and 255) shr 3
            return (v shl 3) or (v shr 2)
        }
        return rgb(channel(16), channel(8), channel(0))
    }

    private fun encode(width: Int, height: Int, frames: List<IntArray>, delay: Int = 10): ByteArray {
        val out = ByteArrayOutputStream()
        val encoder = GifEncoder(out, width, height, delay)
        frames.forEach { encoder.addFrame(it) }
        encoder.finish()
        return out.toByteArray()
    }

    private fun decode(bytes: ByteArray): List<BufferedImage> {
        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        reader.input = ImageIO.createImageInputStream(ByteArrayInputStream(bytes))
        return (0 until reader.getNumImages(true)).map { reader.read(it) }
    }

    @Test
    fun `the file starts and ends like a gif and carries the loop block`() {
        val bytes = encode(2, 2, listOf(IntArray(4) { rgb(255, 0, 0) }))

        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B, bytes.last().toInt())
        assertTrue(String(bytes, Charsets.ISO_8859_1).contains("NETSCAPE2.0"))
    }

    @Test
    fun `every frame comes back with its own colours`() {
        val red = IntArray(12) { rgb(255, 0, 0) }
        val blue = IntArray(12) { rgb(0, 0, 255) }

        val frames = decode(encode(4, 3, listOf(red, blue, red)))

        assertEquals(3, frames.size)
        assertEquals(4, frames[0].width)
        assertEquals(3, frames[0].height)
        assertEquals(rgb(255, 0, 0), frames[0].getRGB(2, 1))
        assertEquals(rgb(0, 0, 255), frames[1].getRGB(0, 0))
        assertEquals(rgb(255, 0, 0), frames[2].getRGB(3, 2))
    }

    @Test
    fun `a picture with many repeating patterns survives the table filling up`() {
        // 200 colours (fewer than 256, so each keeps its own palette entry, as the encoder rounds it to 5 bits a channel) placed at random:
        // thousands of codes and several table resets.
        val random = Random(42)
        val colours = IntArray(200) { rgb((it % 25) * 8 + 8, (it / 25) * 8 + 8, ((it * 7) % 32) * 8) }
        val width = 220
        val height = 180
        val pixels = IntArray(width * height) { colours[random.nextInt(colours.size)] }

        val decoded = decode(encode(width, height, listOf(pixels))).single()

        var wrong = 0
        for (y in 0 until height) for (x in 0 until width) if (decoded.getRGB(x, y) != reduced(pixels[y * width + x])) wrong++
        assertEquals(0, wrong)
    }

    @Test
    fun `a smooth gradient is reduced to a close approximation`() {
        val width = 128
        val height = 64
        val pixels = IntArray(width * height) { rgb((it % width) * 2, ((it / width) * 4) % 256, 128) }

        val decoded = decode(encode(width, height, listOf(pixels))).single()

        var worst = 0
        for (y in 0 until height) for (x in 0 until width) {
            val a = pixels[y * width + x]
            val b = decoded.getRGB(x, y)
            for (shift in intArrayOf(16, 8, 0)) worst = maxOf(worst, kotlin.math.abs((a shr shift and 255) - (b shr shift and 255)))
        }
        assertTrue("worst channel error $worst", worst <= 24)
    }

    @Test
    fun `odd sizes and a single pixel work`() {
        val one = decode(encode(1, 1, listOf(intArrayOf(rgb(10, 200, 30))))).single()
        assertEquals(1, one.width)
        val odd = decode(encode(3, 5, listOf(IntArray(15) { rgb(0, 255, 0) }))).single()
        assertEquals(3, odd.width)
        assertEquals(5, odd.height)
        assertEquals(rgb(0, 255, 0), odd.getRGB(2, 4))
    }
}
