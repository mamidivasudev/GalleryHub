package com.junksweep.app.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.junksweep.app.gallery.HiddenStore
import com.junksweep.app.util.displayPath
import com.junksweep.app.util.installedApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

/**
 * Walks shared storage once and sorts what it finds into junk categories.
 * Nothing is deleted here except in [delete], which only runs after the user confirms.
 */
class JunkScanner(private val context: Context) {

    private val root: File = Environment.getExternalStorageDirectory()

    suspend fun scan(onProgress: (String) -> Unit): Map<JunkCategory, List<JunkItem>> =
        withContext(Dispatchers.IO) {
            val found = JunkCategory.entries.associateWith { mutableListOf<JunkItem>() }

            onProgress("Checking app leftovers…")
            findLeftovers(found.getValue(JunkCategory.APP_LEFTOVERS))

            onProgress("Scanning WhatsApp media…")
            findWhatsAppMedia(found.getValue(JunkCategory.WHATSAPP_MEDIA))

            onProgress("Scanning files…")
            val emptyDirs = mutableListOf<File>()
            val bySize = HashMap<Long, MutableList<File>>()
            var count = 0
            walk(root, 0, emptyDirs) { file ->
                count++
                if (count % 250 == 0) onProgress("Scanned $count files…")
                classify(file, found, bySize)
            }

            topmost(emptyDirs).forEach {
                found.getValue(JunkCategory.EMPTY_FOLDERS) +=
                    JunkItem(it.path, 0L, JunkCategory.EMPTY_FOLDERS, isDirectory = true)
            }

            onProgress("Checking for duplicates…")
            findDuplicates(bySize, found.getValue(JunkCategory.DUPLICATES))

            found.mapValues { (_, list) -> list.sortedByDescending { it.size } }
        }

    suspend fun delete(items: List<JunkItem>): CleanResult = withContext(Dispatchers.IO) {
        val rootCanonical = root.canonicalPath
        var freed = 0L
        var failed = 0
        val deleted = mutableSetOf<String>()

        for (item in items.distinctBy { it.path }) {
            val file = File(item.path)
            val canonical = runCatching { file.canonicalPath }.getOrNull()
            // Safety: never touch anything outside shared storage, or the storage root itself.
            if (canonical == null || !canonical.startsWith("$rootCanonical/")) {
                failed++
                continue
            }
            if (!file.exists()) {
                deleted += item.path
                continue
            }
            val ok = when {
                // Files may have appeared since the scan, so only remove folders that are still empty.
                item.category == JunkCategory.EMPTY_FOLDERS -> deleteEmptyTree(file)
                file.isDirectory -> file.deleteRecursively()
                else -> file.delete()
            }
            if (ok) {
                freed += item.size
                deleted += item.path
            } else {
                failed++
            }
        }

        // Let the gallery / media apps know these files are gone.
        if (deleted.isNotEmpty()) {
            MediaScannerConnection.scanFile(context, deleted.toTypedArray(), null, null)
        }
        CleanResult(freed, deleted, failed)
    }

    // ---------------------------------------------------------------------

    /** Returns true if [dir] contains no files at any depth. */
    private fun walk(
        dir: File,
        depth: Int,
        emptyDirs: MutableList<File>,
        onFile: (File) -> Unit,
    ): Boolean {
        if (depth > MAX_DEPTH) return false
        val children = dir.listFiles() ?: return false
        var empty = true
        for (child in children) {
            if (isSymlink(child)) {
                empty = false
                continue
            }
            if (child.isDirectory) {
                // Android/ holds app-owned data; it is handled separately by findLeftovers().
                // The recycle bin and private folder are the user's own; they are never junk.
                if (depth == 0 && (child.name == "Android" ||
                        child.name == HiddenStore.TRASH || child.name == HiddenStore.PRIVATE)
                ) {
                    empty = false
                    continue
                }
                if (!walk(child, depth + 1, emptyDirs, onFile)) empty = false
            } else {
                empty = false
                onFile(child)
            }
        }
        val isStandardFolder = depth == 1 && dir.name in STANDARD_DIRS
        if (empty && depth > 0 && !isStandardFolder) emptyDirs += dir
        return empty
    }

    private fun classify(
        file: File,
        found: Map<JunkCategory, MutableList<JunkItem>>,
        bySize: MutableMap<Long, MutableList<File>>,
    ) {
        val name = file.name.lowercase()
        val size = file.length()

        when {
            name.endsWith(".apk") || name.endsWith(".apks") || name.endsWith(".xapk") ->
                found.getValue(JunkCategory.APK_FILES) += JunkItem(file.path, size, JunkCategory.APK_FILES)

            file.path.contains("/.thumbnails/") || name.endsWith(".tmp") ||
                name.endsWith(".temp") || name.endsWith(".log") ->
                found.getValue(JunkCategory.TEMP_FILES) += JunkItem(file.path, size, JunkCategory.TEMP_FILES)
        }

        if (size >= LARGE_FILE_BYTES) {
            found.getValue(JunkCategory.LARGE_FILES) += JunkItem(file.path, size, JunkCategory.LARGE_FILES)
        }
        if (size >= DUPLICATE_MIN_BYTES) {
            bySize.getOrPut(size) { mutableListOf() } += file
        }
    }

    private fun findLeftovers(out: MutableList<JunkItem>) {
        val installed = installedApps(context.packageManager).map { it.packageName }.toHashSet()
        for (sub in listOf("Android/data", "Android/obb", "Android/media")) {
            // On Android 11+ Android/data and Android/obb are usually not readable — listFiles() returns null.
            val dirs = File(root, sub).listFiles() ?: continue
            for (dir in dirs) {
                if (!dir.isDirectory) continue
                val pkg = dir.name
                if (!pkg.contains('.') || pkg.startsWith(".") || pkg in installed) continue
                // WhatsApp's folder holds personal chats media; it is listed under WhatsApp media instead.
                if (sub == "Android/media" && pkg in WHATSAPP_PACKAGES) continue
                out += JunkItem(
                    path = dir.path,
                    size = dirSize(dir),
                    category = JunkCategory.APP_LEFTOVERS,
                    isDirectory = true,
                    note = "Left by $pkg",
                )
            }
        }
    }

    private fun findWhatsAppMedia(out: MutableList<JunkItem>) {
        val bases = listOf(
            File(root, "Android/media/com.whatsapp/WhatsApp/Media"),
            File(root, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"),
            File(root, "WhatsApp/Media"),
        )
        for (base in bases) {
            if (!base.isDirectory) continue
            base.walkTopDown()
                .filter { it.isFile && it.name != ".nomedia" }
                .forEach { f ->
                    val folder = f.relativeTo(base).path.substringBefore('/')
                    out += JunkItem(f.path, f.length(), JunkCategory.WHATSAPP_MEDIA, note = folder)
                }
        }
    }

    private fun findDuplicates(bySize: Map<Long, List<File>>, out: MutableList<JunkItem>) {
        for ((size, files) in bySize) {
            if (files.size < 2) continue
            val byHash = files.groupBy { md5(it) }
            for ((hash, same) in byHash) {
                if (hash == null || same.size < 2) continue
                val sorted = same.sortedBy { it.lastModified() }
                val original = sorted.first()
                sorted.drop(1).forEach {
                    out += JunkItem(
                        path = it.path,
                        size = size,
                        category = JunkCategory.DUPLICATES,
                        note = "Copy of ${displayPath(original.path)}",
                    )
                }
            }
        }
    }

    /** Deletes [dir] and its sub-folders, but never a file: File.delete() fails on non-empty folders. */
    private fun deleteEmptyTree(dir: File): Boolean {
        dir.listFiles()?.forEach { if (it.isDirectory && !isSymlink(it)) deleteEmptyTree(it) }
        return dir.delete()
    }

    private fun topmost(dirs: List<File>): List<File> {
        val paths = dirs.map { it.path }.toHashSet()
        return dirs.filter { it.parent !in paths }
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun isSymlink(file: File): Boolean =
        runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    private fun md5(file: File): String? = try {
        val md = MessageDigest.getInstance("MD5")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                md.update(buffer, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }

    companion object {
        private const val MAX_DEPTH = 30
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
        private const val LARGE_FILE_BYTES = 100L * 1024 * 1024
        private const val DUPLICATE_MIN_BYTES = 512L * 1024

        /** Standard top-level folders we never report as "empty" junk. */
        private val STANDARD_DIRS = setOf(
            "Alarms", "Audiobooks", "DCIM", "Documents", "Download", "Movies", "Music",
            "Notifications", "Pictures", "Podcasts", "Recordings", "Ringtones",
        )
    }
}
