package com.junksweep.app.ui.gallery

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.junksweep.app.gallery.MediaItem
import com.junksweep.app.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DetailsDialog(item: MediaItem, onDismiss: () -> Unit) {
    val lines by produceState(basics(item), item.path) {
        value = basics(item) + withContext(Dispatchers.IO) {
            runCatching { if (item.isVideo) videoLines(item.path) else photoLines(item.path) }.getOrDefault(emptyList())
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name) },
        text = {
            SelectionContainer {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    lines.forEach { (label, value) ->
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(value, Modifier.padding(bottom = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private fun basics(item: MediaItem): List<Pair<String, String>> {
    val format = DateFormat.getDateTimeInstance()
    return buildList {
        if (item.taken > 0) add("Taken" to format.format(Date(item.taken)))
        add("Modified" to format.format(Date(item.modified)))
        add("Size" to formatBytes(item.size))
        add("Type" to File(item.path).extension.uppercase(Locale.ROOT))
        add("Folder" to item.folder)
    }
}

private fun photoLines(path: String): List<Pair<String, String>> {
    val exif = ExifInterface(path)
    fun tag(name: String) = exif.getAttribute(name)?.trim()?.takeIf { it.isNotEmpty() }
    return buildList {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth > 0) add("Resolution" to resolution(bounds.outWidth, bounds.outHeight))

        val make = tag(ExifInterface.TAG_MAKE)
        val model = tag(ExifInterface.TAG_MODEL)
        // Many phones repeat the maker's name at the start of the model.
        val camera = if (make != null && model?.startsWith(make, ignoreCase = true) == true) model
        else listOfNotNull(make, model).joinToString(" ")
        if (camera.isNotEmpty()) add("Camera" to camera)

        val aperture = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0)
        if (aperture > 0) add("Aperture" to "f/%.1f".format(aperture))

        val seconds = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
        if (seconds > 0) {
            add("Shutter speed" to if (seconds < 1) "1/${(1 / seconds).roundToInt()} s" else "%.1f s".format(seconds))
        }

        tag(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { add("ISO" to it) }

        val focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0)
        if (focal > 0) add("Focal length" to "%.1f mm".format(focal))

        exif.latLong?.let { (latitude, longitude) ->
            add("Location" to String.format(Locale.US, "%.6f, %.6f", latitude, longitude))
        }
    }
}

private fun videoLines(path: String): List<Pair<String, String>> {
    val video = MediaMetadataRetriever()
    try {
        video.setDataSource(path)
        fun number(key: Int) = video.extractMetadata(key)?.toLongOrNull() ?: 0
        return buildList {
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            if (width > 0 && height > 0) add("Resolution" to resolution(width, height))
            val seconds = number(MediaMetadataRetriever.METADATA_KEY_DURATION) / 1000
            if (seconds > 0) add("Length" to "%d:%02d".format(seconds / 60, seconds % 60))
            video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)?.let { add("Location" to it) }
        }
    } finally {
        video.release()
    }
}

private fun resolution(width: Int, height: Int) =
    "$width × $height (%.1f MP)".format(width.toLong() * height / 1_000_000.0)
