package com.junksweep.app.gallery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlin.math.max
import kotlin.math.min

/** Finds photos that are out of focus or far too dark, from a small copy of each. */
object PhotoQuality {
    enum class Problem { Blurry, Dark }

    private const val SIZE = 160
    /** Edge strength below this means almost no sharp detail. */
    private const val BLUR_BELOW = 28.0
    /** Average brightness below this (0 to 255) is a photo you can barely see. */
    private const val DARK_BELOW = 38

    /** Null if the photo can't be read. An empty set means it looks fine. */
    fun check(path: String): Set<Problem>? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || min(bounds.outWidth, bounds.outHeight) < 300) null
        else {
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
            val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            bitmap?.let { measure(it) }
        }
    } catch (e: Exception) {
        null
    }

    private fun measure(bitmap: Bitmap): Set<Problem> {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = IntArray(w * h) {
            val p = pixels[it]
            (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
        }
        val mean = gray.sum() / gray.size
        // Variance of the Laplacian: sharp photos have strong edges, blurry ones don't.
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val l = (4 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]).toDouble()
            sum += l
            sumSq += l * l
            n++
        }
        val variance = if (n == 0) 0.0 else sumSq / n - (sum / n) * (sum / n)
        return buildSet {
            if (mean < DARK_BELOW) add(Problem.Dark)
            // A dark photo is always flat, so only call it blurry when it is bright enough to judge.
            else if (variance < BLUR_BELOW) add(Problem.Blurry)
        }
    }
}
