package com.junksweep.app.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.media.MediaScannerConnection
import androidx.compose.ui.geometry.Offset
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A pen line, in the pixels of the picture. */
data class Stroke(val points: List<Offset>, val color: Int, val width: Float)

/** A line of text, centred on [x],[y] in the pixels of the picture. */
data class Label(val text: String, val x: Float, val y: Float, val size: Float, val color: Int)

/** Colour changes. Every value but [filter] runs from -100 to 100. */
data class Tune(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val warmth: Int = 0,
    val filter: Int = 0,
)

/** One step of an edit. The bitmap is shared between steps that don't change it. */
data class Snap(
    val bitmap: Bitmap,
    val tune: Tune = Tune(),
    val strokes: List<Stroke> = emptyList(),
    val labels: List<Label> = emptyList(),
)

/** A crop area in the pixels of the picture. */
data class CropBox(val l: Float, val t: Float, val r: Float, val b: Float) {
    val width get() = r - l
    val height get() = b - t
}

/** The photo editor's drawing and saving. */
object PhotoEditor {

    /** Long side of the picture while it is edited. */
    const val WORK_SIDE = 2560

    val FILTERS: List<String> = listOf("Original", "B&W", "Noir", "Sepia", "Vivid", "Warm", "Cool", "Fade", "Vintage", "Drama")

    fun load(path: String): Bitmap {
        val bitmap = ImageTools.decodeUpright(path, WORK_SIDE)
        return if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
    }

    // ---- colour ----

    private fun contrast(c: Float, shift: Float = 0f): ColorMatrix {
        val t = 128f * (1 - c) + shift
        return ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f))
    }

    private fun tint(r: Float, g: Float, b: Float) = ColorMatrix(
        floatArrayOf(r, 0f, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
    )

    private fun sepia() = ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    private fun saturation(s: Float) = ColorMatrix().apply { setSaturation(s) }

    private fun filterMatrix(index: Int): ColorMatrix = when (index) {
        1 -> saturation(0f)
        2 -> saturation(0f).apply { postConcat(contrast(1.4f, -10f)) }
        3 -> sepia()
        4 -> saturation(1.5f).apply { postConcat(contrast(1.1f)) }
        5 -> tint(1.1f, 1.02f, 0.88f)
        6 -> tint(0.9f, 1.0f, 1.12f)
        7 -> saturation(0.85f).apply { postConcat(contrast(0.8f, 28f)) }
        8 -> sepia().apply { postConcat(saturation(0.7f)); postConcat(contrast(0.88f, 18f)) }
        9 -> saturation(1.2f).apply { postConcat(contrast(1.3f, -12f)) }
        else -> ColorMatrix()
    }

    fun isPlain(t: Tune) = t == Tune()

    /** The filter first, then the four sliders on top of it. */
    fun matrix(t: Tune): ColorMatrix {
        val m = filterMatrix(t.filter)
        if (t.saturation != 0) m.postConcat(saturation(1 + t.saturation / 100f))
        if (t.contrast != 0 || t.brightness != 0) {
            m.postConcat(contrast(1 + t.contrast / 100f, t.brightness / 100f * 80f))
        }
        if (t.warmth != 0) {
            val w = t.warmth / 100f
            m.postConcat(tint(1 + 0.2f * w, 1 + 0.03f * w, 1 - 0.2f * w))
        }
        return m
    }

    fun paintFor(t: Tune): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        if (!isPlain(t)) colorFilter = ColorMatrixColorFilter(matrix(t))
    }

    // ---- drawing on top ----

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    fun drawOverlay(canvas: Canvas, strokes: List<Stroke>, labels: List<Label>) {
        for (s in strokes) {
            if (s.points.isEmpty()) continue
            strokePaint.color = s.color
            strokePaint.strokeWidth = s.width
            if (s.points.size == 1) {
                strokePaint.style = Paint.Style.FILL
                canvas.drawCircle(s.points[0].x, s.points[0].y, s.width / 2, strokePaint)
            } else {
                strokePaint.style = Paint.Style.STROKE
                val path = Path().apply {
                    moveTo(s.points[0].x, s.points[0].y)
                    for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
                }
                canvas.drawPath(path, strokePaint)
            }
        }
        for (l in labels) {
            textPaint.textSize = l.size
            textPaint.color = l.color
            textPaint.setShadowLayer(l.size / 14f, 0f, l.size / 24f, 0x99000000.toInt())
            // The text is centred on its point, not sitting on a line.
            val centre = l.y - (textPaint.descent() + textPaint.ascent()) / 2
            canvas.drawText(l.text, l.x, centre, textPaint)
        }
    }

    fun labelBounds(l: Label): RectF {
        textPaint.textSize = l.size
        val half = textPaint.measureText(l.text) / 2
        return RectF(l.x - half, l.y - l.size * 0.6f, l.x + half, l.y + l.size * 0.6f)
    }

    // ---- shape ----

    /** Puts pen lines and text into the picture itself, so that it can be cut or turned. */
    fun bake(s: Snap): Bitmap {
        if (s.strokes.isEmpty() && s.labels.isEmpty()) return s.bitmap
        val out = s.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        drawOverlay(Canvas(out), s.strokes, s.labels)
        return out
    }

    fun rotate(b: Bitmap, degrees: Float): Bitmap =
        Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(degrees) }, true)

    fun flip(b: Bitmap, horizontal: Boolean): Bitmap = Bitmap.createBitmap(
        b, 0, 0, b.width, b.height,
        Matrix().apply { if (horizontal) postScale(-1f, 1f) else postScale(1f, -1f) }, true,
    )

    fun crop(b: Bitmap, box: CropBox): Bitmap {
        val l = box.l.toInt().coerceIn(0, b.width - 1)
        val t = box.t.toInt().coerceIn(0, b.height - 1)
        val w = box.width.toInt().coerceIn(1, b.width - l)
        val h = box.height.toInt().coerceIn(1, b.height - t)
        return Bitmap.createBitmap(b, l, t, w, h)
    }

    /** How much of the picture is left when it is levelled by [angle] degrees and the blank corners are cut off. */
    fun levelScale(w: Int, h: Int, angle: Float): Float {
        val a = Math.toRadians(abs(angle).toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        return min(w / (w * c + h * s), h / (w * s + h * c)).coerceIn(0.05f, 1f)
    }

    fun level(b: Bitmap, angle: Float): Bitmap {
        val k = levelScale(b.width, b.height, angle)
        val w = (b.width * k).toInt().coerceAtLeast(1)
        val h = (b.height * k).toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.translate(w / 2f, h / 2f)
        canvas.rotate(angle)
        canvas.translate(-b.width / 2f, -b.height / 2f)
        canvas.drawBitmap(b, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    // ---- saving ----

    fun render(s: Snap): Bitmap {
        val out = Bitmap.createBitmap(s.bitmap.width, s.bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(s.bitmap, 0f, 0f, paintFor(s.tune))
        drawOverlay(canvas, s.strokes, s.labels)
        return out
    }

    fun canReplace(path: String) = File(path).extension.lowercase() in setOf("jpg", "jpeg", "png")

    private val KEPT_TAGS = listOf(
        ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL,
        ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_DATESTAMP, ExifInterface.TAG_GPS_TIMESTAMP,
    )

    /** Writes the edit into a file and returns it. Date and place of the original are kept. */
    fun save(context: Context, path: String, s: Snap, replace: Boolean): File {
        val source = File(path)
        val png = source.extension.equals("png", ignoreCase = true)
        val extension = if (png) "png" else "jpg"
        require(!replace || canReplace(path)) { "This kind of file can't be replaced" }

        val tags = if (png) emptyMap() else runCatching {
            val exif = ExifInterface(path)
            KEPT_TAGS.mapNotNull { tag -> exif.getAttribute(tag)?.let { tag to it } }.toMap()
        }.getOrDefault(emptyMap())

        val target = if (replace) source else HiddenStore.freeName(
            source.parentFile ?: error("No folder"),
            "${source.nameWithoutExtension}_edited.$extension",
        )
        val picture = render(s)
        val temp = File.createTempFile("edit", ".$extension", context.cacheDir)
        try {
            temp.outputStream().use {
                picture.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)
            }
            if (tags.isNotEmpty()) {
                runCatching {
                    val exif = ExifInterface(temp.path)
                    tags.forEach { (tag, value) -> exif.setAttribute(tag, value) }
                    exif.saveAttributes()
                }
            }
            temp.copyTo(target, overwrite = true)
        } finally {
            temp.delete()
            picture.recycle()
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), null, null)
        return target
    }
}
