package com.junksweep.app.gallery

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import org.json.JSONObject
import java.io.File

/**
 * A hidden folder on shared storage that files can be moved into and back out of.
 * Used for the recycle bin and the private folder. An index file inside remembers
 * where each file came from, so it survives reinstalling the app.
 */
class HiddenStore(private val context: Context, dirName: String) {

    private val dir = File(Environment.getExternalStorageDirectory(), dirName)
    private val index = File(dir, "index.json")

    private fun readIndex(): JSONObject =
        runCatching { JSONObject(index.readText()) }.getOrDefault(JSONObject())

    private fun prepare() {
        dir.mkdirs()
        File(dir, ".nomedia").createNewFile()
    }

    fun list(): List<MediaItem> =
        dir.listFiles().orEmpty()
            .filter { it.isFile && it.name != "index.json" && it.name != ".nomedia" }
            .map { MediaItem(it.path, it.length(), it.lastModified(), isVideoName(it.name)) }
            .sortedByDescending { it.modified }

    /** Moves files in. Returns the original paths that were moved. */
    @Synchronized
    fun add(paths: List<String>): List<String> = moveIn(paths).map { it.first }

    /** Moves one file in. Returns where it is now, so the move can be undone. */
    @Synchronized
    fun addOne(path: String): String? = moveIn(listOf(path)).firstOrNull()?.second

    /** Returns (original path, path in here) for every file that was moved. */
    private fun moveIn(paths: List<String>): List<Pair<String, String>> {
        prepare()
        val json = readIndex()
        val moved = mutableListOf<Pair<String, String>>()
        for (path in paths) {
            val source = File(path)
            if (!source.isFile) continue
            val target = freeName(dir, source.name)
            if (moveFile(source, target)) {
                json.put(target.name, path)
                moved += path to target.path
                // Saved each time, so a file moved just before the app is killed still knows where it came from.
                index.writeText(json.toString())
            }
        }
        scan(moved.map { it.first })
        return moved
    }

    /** Moves files back where they came from. Returns where they are now. */
    fun restore(paths: List<String>): List<String> = moveOut(paths)

    /** Moves one file back. Returns where it ended up. */
    fun restoreOne(path: String): String? = moveOut(listOf(path)).firstOrNull()

    @Synchronized
    private fun moveOut(paths: List<String>): List<String> {
        val json = readIndex()
        val restored = mutableListOf<String>()
        for (path in paths) {
            val source = File(path)
            val original = json.optString(source.name)
            val wanted = if (original.isNotEmpty()) File(original)
            else File(Environment.getExternalStorageDirectory(), "Pictures/Restored/${source.name}")
            val parent = wanted.parentFile ?: continue
            parent.mkdirs()
            val target = freeName(parent, wanted.name)
            if (moveFile(source, target)) {
                json.remove(source.name)
                restored += target.path
            }
        }
        index.writeText(json.toString())
        scan(restored)
        return restored
    }

    @Synchronized
    fun delete(paths: List<String>): Int {
        val json = readIndex()
        var count = 0
        for (path in paths) {
            val file = File(path)
            if (file.parentFile == dir && file.delete()) {
                json.remove(file.name)
                count++
            }
        }
        if (dir.exists()) index.writeText(json.toString())
        return count
    }

    private fun scan(paths: List<String>) {
        if (paths.isNotEmpty()) MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
    }

    companion object {
        const val TRASH = ".JunkSweepTrash"
        const val PRIVATE = ".JunkSweepPrivate"

        fun isVideoName(name: String): Boolean =
            name.substringAfterLast('.').lowercase() in setOf("mp4", "mkv", "webm", "3gp", "mov", "avi")

        /** A file name in [folder] that doesn't overwrite anything. */
        fun freeName(folder: File, name: String): File {
            var target = File(folder, name)
            val base = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
            var n = 1
            while (target.exists()) target = File(folder, "$base ($n)$ext").also { n++ }
            return target
        }

        /** Renames, or copies then deletes when the target is on another volume. */
        fun moveFile(source: File, target: File): Boolean {
            if (source.renameTo(target)) return true
            return try {
                source.copyTo(target)
                target.setLastModified(source.lastModified())
                source.delete() || run { target.delete(); false }
            } catch (e: Exception) {
                if (source.exists()) target.delete()
                false
            }
        }
    }
}
