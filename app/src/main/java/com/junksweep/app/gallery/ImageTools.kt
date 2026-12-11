package com.junksweep.app.gallery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.os.Environment
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Makes new files from a photo. The original is never changed. */
object ImageTools {

    /** Saves a smaller copy next to the original and returns it. */
    fun resize(path: String, percent: Int): File {
        val source = File(path)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        check(bounds.outWidth > 0) { "This image can't be read" }
        val longSide = max(bounds.outWidth, bounds.outHeight)
        val wanted = (longSide * percent / 100).coerceIn(1, MAX_SIDE)
        val bitmap = decodeUpright(path, wanted)

        val png = source.extension.equals("png", ignoreCase = true)
        val target = HiddenStore.freeName(
            source.parentFile ?: error("No folder"),
            "${source.nameWithoutExtension}_${percent}pct.${if (png) "png" else "jpg"}",
        )
        target.outputStream().use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
        }
        bitmap.recycle()
        return target
    }

    /** Saves a one-page PDF of the photo in Documents and returns it. */
    fun toPdf(path: String): File {
        val bitmap = decodeUpright(path, PDF_SIDE)
        val folder = File(Environment.getExternalStorageDirectory(), "Documents").apply { mkdirs() }
        val target = HiddenStore.freeName(folder, "${File(path).nameWithoutExtension}.pdf")
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create())
            page.canvas.drawBitmap(bitmap, null, Rect(0, 0, bitmap.width, bitmap.height), null)
            pdf.finishPage(page)
            target.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
            bitmap.recycle()
        }
        return target
    }

    /** Decodes with the longest side no larger than [side], applying the camera's rotation tag. */
    private fun decodeUpright(path: String, side: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val longSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longSide / (sample * 2) >= side) sample *= 2
        val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("This image can't be read")
        val scale = minOf(1f, side.toFloat() / max(decoded.width, decoded.height))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).roundToInt().coerceAtLeast(1),
                (decoded.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
        } else decoded

        val degrees = when (
            runCatching {
                ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)
            }.getOrDefault(0)
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return scaled
        return Bitmap.createBitmap(
            scaled, 0, 0, scaled.width, scaled.height, Matrix().apply { postRotate(degrees) }, true,
        )
    }

    private const val MAX_SIDE = 4096
    private const val PDF_SIDE = 2000
}
