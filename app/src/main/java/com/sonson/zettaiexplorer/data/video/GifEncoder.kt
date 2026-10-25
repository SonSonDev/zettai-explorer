package com.sonson.zettaiexplorer.data.video

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Writes an animated GIF (89a) of [width] x [height] frames to [out], one [addFrame] per picture, then [finish]. Each frame carries its own
 * 256-colour palette, chosen by median cut, so a video that changes scene does not stay stuck with the colours of its first frame. Frames are
 * written whole (no difference coding), which keeps the encoder simple and the file larger. Pure JVM: no Android class is used, so it is
 * tested by decoding its output with the JDK's own GIF reader.
 *
 * [delayCentiseconds] is the time a frame stays on screen; [loops] 0 means forever.
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
    private val delayCentiseconds: Int,
    private val loops: Int = 0,
) {
    private var started = false
    private val lzw = Lzw()

    init {
        require(width in 1..0xFFFF && height in 1..0xFFFF) { "size out of range: $width x $height" }
    }

    /** Adds a frame of [argb] pixels, row by row from the top left; alpha is ignored (the frame is opaque). */
    fun addFrame(argb: IntArray) {
        require(argb.size == width * height) { "expected ${width * height} pixels, got ${argb.size}" }
        if (!started) writeHeader()
        val quantized = quantize(argb)
        // Graphic control extension: frame kept as drawn, shown for the delay.
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04, (delayCentiseconds and 0xFF).toByte(), (delayCentiseconds shr 8 and 0xFF).toByte(), 0x00, 0x00))
        // Image descriptor: the whole frame, with a local colour table of 256 entries.
        out.write(0x2C)
        writeShort(0)
        writeShort(0)
        writeShort(width)
        writeShort(height)
        out.write(0x87)
        out.write(quantized.palette)
        out.write(MinCodeSize)
        val data = lzw.encode(quantized.indices)
        var offset = 0
        while (offset < data.size) {
            val length = minOf(255, data.size - offset)
            out.write(length)
            out.write(data, offset, length)
            offset += length
        }
        out.write(0x00)
    }

    /** Ends the file. The stream is flushed but left open. */
    fun finish() {
        if (!started) writeHeader()
        out.write(0x3B)
        out.flush()
    }

    private fun writeHeader() {
        started = true
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(width)
        writeShort(height)
        out.write(0x70) // no global colour table, 8 bits per colour
        out.write(0x00)
        out.write(0x00)
        // Netscape extension: how many times to play.
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, (loops and 0xFF).toByte(), (loops shr 8 and 0xFF).toByte(), 0x00))
    }

    private fun writeShort(value: Int) {
        out.write(value and 0xFF)
        out.write(value shr 8 and 0xFF)
    }

    private class Quantized(val palette: ByteArray, val indices: ByteArray)

    /** Reduces [argb] to at most 256 colours: the colours are counted on 5 bits a channel, then the boxes of colours are halved until there are 256. */
    private fun quantize(argb: IntArray): Quantized {
        val histogram = IntArray(Bins)
        for (pixel in argb) histogram[binOf(pixel)]++
        val used = IntArray(Bins)
        var usedCount = 0
        for (bin in 0 until Bins) if (histogram[bin] > 0) used[usedCount++] = bin

        val boxes = ArrayList<Box>()
        boxes += Box(used.copyOf(usedCount), 0, usedCount)
        while (boxes.size < 256) {
            // The box with the most pixels that can still be cut.
            var best = -1
            var bestWeight = 0L
            for (i in boxes.indices) {
                val box = boxes[i]
                if (box.size < 2) continue
                val weight = box.population(histogram)
                if (weight > bestWeight) {
                    bestWeight = weight
                    best = i
                }
            }
            if (best < 0) break
            val box = boxes[best]
            val channel = box.widestChannel()
            box.sortBy(channel)
            val half = box.medianIndex(histogram)
            boxes[best] = Box(box.bins, box.from, half)
            boxes += Box(box.bins, half, box.to)
        }

        val palette = ByteArray(768)
        val lookup = IntArray(Bins)
        for ((index, box) in boxes.withIndex()) {
            var r = 0L
            var g = 0L
            var b = 0L
            var total = 0L
            for (k in box.from until box.to) {
                val bin = box.bins[k]
                val weight = histogram[bin].toLong()
                r += weight * expand(bin shr 10 and 31)
                g += weight * expand(bin shr 5 and 31)
                b += weight * expand(bin and 31)
                total += weight
                lookup[bin] = index
            }
            palette[index * 3] = (r / total).toByte()
            palette[index * 3 + 1] = (g / total).toByte()
            palette[index * 3 + 2] = (b / total).toByte()
        }
        val indices = ByteArray(argb.size)
        for (i in argb.indices) indices[i] = lookup[binOf(argb[i])].toByte()
        return Quantized(palette, indices)
    }

    /** A run of the used colour bins, [from] until [to], that median cut treats as one group. */
    private class Box(val bins: IntArray, val from: Int, val to: Int) {
        val size: Int get() = to - from

        fun population(histogram: IntArray): Long {
            var total = 0L
            for (k in from until to) total += histogram[bins[k]]
            return total
        }

        /** The channel (0 red, 1 green, 2 blue) whose values spread the most in this box. */
        fun widestChannel(): Int {
            var minR = 31; var maxR = 0; var minG = 31; var maxG = 0; var minB = 31; var maxB = 0
            for (k in from until to) {
                val bin = bins[k]
                val r = bin shr 10 and 31
                val g = bin shr 5 and 31
                val b = bin and 31
                if (r < minR) minR = r
                if (r > maxR) maxR = r
                if (g < minG) minG = g
                if (g > maxG) maxG = g
                if (b < minB) minB = b
                if (b > maxB) maxB = b
            }
            val rr = maxR - minR
            val gg = maxG - minG
            val bb = maxB - minB
            return if (rr >= gg && rr >= bb) 0 else if (gg >= bb) 1 else 2
        }

        fun sortBy(channel: Int) {
            val shift = when (channel) { 0 -> 10; 1 -> 5; else -> 0 }
            val slice = bins.copyOfRange(from, to)
            val sorted = slice.sortedBy { it shr shift and 31 }
            for (k in sorted.indices) bins[from + k] = sorted[k]
        }

        /** Where to cut so that both halves hold about as many pixels, and neither is empty. */
        fun medianIndex(histogram: IntArray): Int {
            val half = population(histogram) / 2
            var running = 0L
            for (k in from until to - 1) {
                running += histogram[bins[k]]
                if (running >= half) return k + 1
            }
            return to - 1
        }
    }

    /** GIF's LZW compression of 8-bit indices, reusing its dictionary between frames. */
    private class Lzw {
        // The dictionary maps (prefix code, next byte) to a code; a stamp says whether an entry belongs to the current table, so clearing is free.
        private val codes = IntArray(TableSize * 256)
        private val stamps = IntArray(TableSize * 256)
        private var generation = 0

        private var buffer = ByteArrayOutputStream()
        private var bits = 0
        private var bitCount = 0

        fun encode(indices: ByteArray): ByteArray {
            buffer = ByteArrayOutputStream(indices.size / 2 + 16)
            bits = 0
            bitCount = 0
            var codeSize = MinCodeSize + 1
            var next = FirstFreeCode
            generation++
            emit(ClearCode, codeSize)
            var prefix = indices[0].toInt() and 0xFF
            for (i in 1 until indices.size) {
                val c = indices[i].toInt() and 0xFF
                val key = prefix * 256 + c
                if (stamps[key] == generation) {
                    prefix = codes[key]
                    continue
                }
                emit(prefix, codeSize)
                if (next > (1 shl codeSize) - 1 && codeSize < 12) codeSize++
                if (next < TableSize) {
                    codes[key] = next++
                    stamps[key] = generation
                } else {
                    emit(ClearCode, codeSize)
                    generation++
                    next = FirstFreeCode
                    codeSize = MinCodeSize + 1
                }
                prefix = c
            }
            emit(prefix, codeSize)
            emit(EndCode, codeSize)
            if (bitCount > 0) buffer.write(bits and 0xFF)
            return buffer.toByteArray()
        }

        private fun emit(code: Int, size: Int) {
            bits = bits or (code shl bitCount)
            bitCount += size
            while (bitCount >= 8) {
                buffer.write(bits and 0xFF)
                bits = bits ushr 8
                bitCount -= 8
            }
        }
    }

    private companion object {
        const val MinCodeSize = 8
        const val ClearCode = 1 shl MinCodeSize
        const val EndCode = ClearCode + 1
        const val FirstFreeCode = ClearCode + 2
        const val TableSize = 4096
        const val Bins = 32768

        fun binOf(argb: Int): Int = ((argb shr 19) and 31 shl 10) or ((argb shr 11) and 31 shl 5) or ((argb shr 3) and 31)

        /** A 5-bit channel value back on the 0 to 255 scale (31 gives 255). */
        fun expand(v: Int): Int = (v shl 3) or (v shr 2)
    }
}
