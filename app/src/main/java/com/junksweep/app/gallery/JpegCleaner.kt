package com.junksweep.app.gallery

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Copies a JPEG without the parts that describe it: EXIF (which holds the location), XMP,
 * comments, and anything stuck on after the picture, such as the clip in a motion photo.
 * The picture itself is copied byte for byte, so nothing is lost in quality.
 */
object JpegCleaner {

    /** False if [input] is not a complete JPEG; [output] must then be thrown away. */
    fun clean(input: InputStream, output: OutputStream): Boolean {
        val src = input.buffered()
        val out = output.buffered()
        if (src.read() != 0xFF || src.read() != 0xD8) return false
        out.write(0xFF)
        out.write(0xD8)

        var marker = nextMarker(src)
        while (marker >= 0) {
            if (marker == END) {
                out.write(0xFF)
                out.write(END)
                out.flush()
                return true
            }
            val high = src.read()
            val low = src.read()
            if (high < 0 || low < 0) return false
            val length = (high shl 8) or low
            if (length < 2) return false
            val body = ByteArray(length - 2)
            if (!readFully(src, body)) return false
            if (keep(marker, body)) {
                out.write(0xFF)
                out.write(marker)
                out.write(high)
                out.write(low)
                out.write(body)
            }
            marker = if (marker == SCAN) copyPicture(src, out) else nextMarker(src)
        }
        return false
    }

    private const val END = 0xD9
    private const val SCAN = 0xDA

    private fun keep(marker: Int, body: ByteArray): Boolean = when (marker) {
        // APP0 is the JFIF header and APP14 says how Adobe files store colour.
        0xE0, 0xEE -> true
        // APP2 is kept only for the colour profile.
        0xE2 -> body.size > 11 && String(body, 0, 11, Charsets.US_ASCII) == "ICC_PROFILE"
        in 0xE1..0xEF, 0xFE -> false
        else -> true
    }

    private fun nextMarker(src: InputStream): Int {
        var byte = src.read()
        if (byte != 0xFF) return -1
        while (byte == 0xFF) byte = src.read()
        return byte
    }

    /** Copies compressed picture data and returns the marker that ends it. */
    private fun copyPicture(src: InputStream, out: OutputStream): Int {
        val buffer = ByteArrayOutputStream(1 shl 16)
        var found = -1
        var byte = src.read()
        while (byte >= 0) {
            if (byte == 0xFF) {
                var next = src.read()
                while (next == 0xFF) next = src.read()
                // FF00 is a real FF in the data, and D0 to D7 are restart points inside it.
                if (next == 0x00 || next in 0xD0..0xD7) {
                    buffer.write(0xFF)
                    buffer.write(next)
                } else {
                    found = next
                    break
                }
            } else {
                buffer.write(byte)
            }
            if (buffer.size() >= 1 shl 16) {
                buffer.writeTo(out)
                buffer.reset()
            }
            byte = src.read()
        }
        buffer.writeTo(out)
        return found
    }

    private fun readFully(src: InputStream, into: ByteArray): Boolean {
        var done = 0
        while (done < into.size) {
            val n = src.read(into, done, into.size - done)
            if (n < 0) return false
            done += n
        }
        return true
    }
}
