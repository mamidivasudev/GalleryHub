package com.junksweep.app.gallery

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class MediaItem(
    val path: String,
    val size: Long,
    val modified: Long,
    val isVideo: Boolean,
    val durationMs: Long = 0,
    /** MediaStore address, needed to share or edit. Null for hidden files. */
    val uri: Uri? = null,
    /** When the picture was taken, or 0 if the file doesn't say. */
    val taken: Long = 0,
) {
    /** The date the gallery sorts and groups by. */
    val date: Long get() = if (taken > 0) taken else modified

    val name: String get() = File(path).name
    val folder: String get() = File(path).parent.orEmpty()
}

object MediaRepository {

    suspend fun load(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        val hasDuration = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val columns = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.DATA)
            add(MediaStore.Files.FileColumns.SIZE)
            add(MediaStore.Files.FileColumns.DATE_MODIFIED)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            if (hasDuration) {
                add("duration")
                add("datetaken")
            }
        }.toTypedArray()
        val image = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
        val video = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO

        val items = mutableListOf<MediaItem>()
        context.contentResolver.query(
            MediaStore.Files.getContentUri("external"),
            columns,
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN ($image,$video)",
            null,
            "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(1) ?: continue
                val size = c.getLong(2)
                if (size <= 0) continue
                val isVideo = c.getInt(4) == video
                val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                items += MediaItem(
                    path = path,
                    size = size,
                    modified = c.getLong(3) * 1000,
                    isVideo = isVideo,
                    durationMs = if (hasDuration) c.getLong(5) else 0,
                    uri = ContentUris.withAppendedId(base, c.getLong(0)),
                    taken = if (hasDuration) c.getLong(6) else 0,
                )
            }
        }
        items.sortedByDescending { it.date }
    }
}
