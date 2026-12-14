package com.junksweep.app.ui.gallery

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.junksweep.app.gallery.ImageTools
import com.junksweep.app.gallery.JpegCleaner
import com.junksweep.app.gallery.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Shares copies of photos that carry no location or camera details. The originals are not touched. */
object PrivateShare {

    suspend fun share(context: Context, photos: List<MediaItem>) {
        val uris = withContext(Dispatchers.IO) {
            try {
                val root = File(context.cacheDir, "share")
                // Old copies go after a day; newer ones may still be uploading somewhere.
                root.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > DAY }
                    ?.forEach { it.deleteRecursively() }
                val folder = File(root, System.currentTimeMillis().toString()).apply { mkdirs() }
                photos.mapIndexed { i, item ->
                    val copy = cleanCopy(File(item.path), File(folder, "$i"))
                    FileProvider.getUriForFile(context, "${context.packageName}.share", copy)
                }
            } catch (e: Exception) {
                null
            } catch (e: OutOfMemoryError) {
                null
            }
        }
        // Sharing the originals instead would give away what was meant to be removed.
        if (uris.isNullOrEmpty()) {
            Toast.makeText(context, "Couldn't remove the details, so nothing was shared", Toast.LENGTH_LONG).show()
            return
        }
        send(context, ArrayList(uris))
    }

    private fun cleanCopy(source: File, folder: File): File {
        folder.mkdirs()
        val jpeg = File(folder, "${source.nameWithoutExtension}.jpg")
        val cleaned = source.inputStream().use { input ->
            jpeg.outputStream().use { JpegCleaner.clean(input, it) }
        }
        if (cleaned) {
            // Without this a sideways camera photo would arrive sideways.
            val turn = ExifInterface(source).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)
            if (turn > ExifInterface.ORIENTATION_NORMAL) {
                ExifInterface(jpeg).apply {
                    setAttribute(ExifInterface.TAG_ORIENTATION, turn.toString())
                    saveAttributes()
                }
            }
            return jpeg
        }
        jpeg.delete()
        // Other formats are redrawn, which leaves every detail behind.
        val png = source.extension.equals("png", ignoreCase = true)
        val target = File(folder, "${source.nameWithoutExtension}.${if (png) "png" else "jpg"}")
        val bitmap = ImageTools.decodeUpright(source.path, ImageTools.MAX_SIDE)
        target.outputStream().use {
            check(bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it))
        }
        bitmap.recycle()
        return target
    }

    private fun send(context: Context, uris: ArrayList<Uri>) {
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Lets the share sheet read the copies too, so it can show what is being sent.
        intent.clipData = ClipData.newUri(context.contentResolver, "Photos", uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share without location"))
        } catch (e: Exception) {
            Toast.makeText(context, "Couldn't share these files", Toast.LENGTH_SHORT).show()
        }
    }

    private const val DAY = 24L * 60 * 60 * 1000
}
