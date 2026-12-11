package com.junksweep.app.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min

/** Groups photos that look alike, using a 64-bit "difference hash" plus average brightness. */
object SimilarPhotos {

    private data class Print(val hash: Long, val brightness: Int)

    private val cache = HashMap<String, Print?>()

    /** Neighbours (by date) each photo is compared with. Look-alikes are usually taken close together. */
    private const val WINDOW = 60
    private const val MAX_BITS = 5
    private const val MAX_BRIGHTNESS_GAP = 10

    suspend fun find(
        context: Context,
        images: List<MediaItem>,
        onProgress: (Int, Int) -> Unit,
    ): List<List<MediaItem>> = withContext(Dispatchers.Default) {
        val sorted = images.sortedByDescending { it.modified }
        val prints = sorted.mapIndexed { i, item ->
            ensureActive()
            if (i % 25 == 0) onProgress(i, sorted.size)
            val key = "${item.path}:${item.modified}"
            synchronized(cache) { if (key in cache) return@mapIndexed cache[key] }
            val print = withContext(Dispatchers.IO) { fingerprint(context, item) }
            synchronized(cache) { cache[key] = print }
            print
        }

        val parent = IntArray(sorted.size) { it }
        fun root(i: Int): Int {
            var x = i
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }
        for (i in sorted.indices) {
            val a = prints[i] ?: continue
            for (j in i + 1 until min(sorted.size, i + WINDOW)) {
                val b = prints[j] ?: continue
                if (java.lang.Long.bitCount(a.hash xor b.hash) <= MAX_BITS &&
                    abs(a.brightness - b.brightness) <= MAX_BRIGHTNESS_GAP
                ) {
                    parent[root(j)] = root(i)
                }
            }
        }
        sorted.indices.groupBy { root(it) }.values
            .filter { it.size > 1 }
            .map { group -> group.map { sorted[it] } }
    }

    private fun fingerprint(context: Context, item: MediaItem): Print? = try {
        val thumb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && item.uri != null) {
            context.contentResolver.loadThumbnail(item.uri, Size(96, 96), null)
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(item.path, bounds)
            var sample = 1
            while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 96) sample *= 2
            BitmapFactory.decodeFile(item.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        thumb?.let { bitmap ->
            val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
            val pixels = IntArray(72)
            small.getPixels(pixels, 0, 9, 0, 0, 9, 8)
            val gray = IntArray(72) {
                val p = pixels[it]
                (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
            }
            var hash = 0L
            for (y in 0 until 8) for (x in 0 until 8) {
                hash = (hash shl 1) or if (gray[y * 9 + x] > gray[y * 9 + x + 1]) 1L else 0L
            }
            Print(hash, gray.sum() / gray.size)
        }
    } catch (e: Exception) {
        null
    }
}
