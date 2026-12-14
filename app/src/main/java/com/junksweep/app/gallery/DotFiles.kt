package com.junksweep.app.gallery

import android.content.Context
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The photos and videos a file manager only shows with "Show hidden files" on: names starting
 * with a dot, and anything in or under a folder that starts with a dot or holds a .nomedia file.
 * The media database doesn't list them, so the storage is walked.
 */
object DotFiles {

    private val IMAGES = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")

    /** This app's Private folder and bin stay out, or their contents would skip the PIN. */
    private val SKIPPED = setOf(HiddenStore.PRIVATE, HiddenStore.TRASH, ".thumbnails")

    suspend fun load(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val found = mutableListOf<MediaItem>()
        // Folders still to look in, each with whether it is already inside a hidden one.
        val queue = ArrayDeque(listOf(root to false))
        while (queue.isNotEmpty()) {
            ensureActive()
            val (dir, inside) = queue.removeLast()
            val children = dir.listFiles() ?: continue
            val hidden = inside || dir.name.startsWith(".") || children.any { it.name == ".nomedia" }
            for (file in children) {
                val name = file.name
                if (file.isDirectory) {
                    val appData = dir.name == "Android" && dir.parentFile == root && (name == "data" || name == "obb")
                    if (name !in SKIPPED && !appData) queue.add(file to hidden)
                    continue
                }
                if (!hidden && !name.startsWith(".")) continue
                // Files the phone has marked as deleted or not finished are not hidden pictures.
                if (name.startsWith(".trashed-") || name.startsWith(".pending-")) continue
                val isVideo = HiddenStore.isVideoName(name)
                if (!isVideo && name.substringAfterLast('.').lowercase() !in IMAGES) continue
                val size = file.length()
                if (size <= 0) continue
                found += MediaItem(
                    path = file.path,
                    size = size,
                    modified = file.lastModified(),
                    isVideo = isVideo,
                    // Lets them be shared and edited like any other photo.
                    uri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.share", file)
                    }.getOrNull(),
                )
            }
        }
        found.sortedByDescending { it.date }
    }
}
