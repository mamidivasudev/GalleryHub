package com.junksweep.app.gallery

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognizer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The words found in each photo, kept on the phone so that the search box can find a photo by
 * what is written in it. Nothing leaves the phone.
 */
class TextIndex(context: Context) : SQLiteOpenHelper(context.applicationContext, "textindex.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE t (path TEXT PRIMARY KEY, modified INTEGER NOT NULL, body TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    /** Photos already read, with the change time they had then. */
    fun known(): Map<String, Long> {
        val map = HashMap<String, Long>()
        readableDatabase.rawQuery("SELECT path, modified FROM t", null).use {
            while (it.moveToNext()) map[it.getString(0)] = it.getLong(1)
        }
        return map
    }

    fun put(path: String, modified: Long, body: String) {
        val values = ContentValues().apply {
            put("path", path)
            put("modified", modified)
            put("body", body.lowercase())
        }
        writableDatabase.insertWithOnConflict("t", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Photos whose text contains [query]. */
    fun search(query: String): Set<String> {
        val escaped = query.lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        val found = LinkedHashSet<String>()
        readableDatabase.rawQuery(
            "SELECT path FROM t WHERE body LIKE ? ESCAPE '\\' LIMIT 500",
            arrayOf("%$escaped%"),
        ).use { while (it.moveToNext()) found += it.getString(0) }
        return found
    }

    /** Forgets photos that are gone. */
    fun keepOnly(paths: Set<String>) {
        val db = writableDatabase
        val gone = known().keys.filter { it !in paths }
        db.beginTransaction()
        try {
            gone.forEach { db.delete("t", "path = ?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")

        /** Reads the words in one photo. The picture is made smaller first, so that this is quick. */
        suspend fun read(reader: TextRecognizer, path: String): String {
            val bitmap = ImageTools.decodeUpright(path, 1600)
            return try {
                val image = InputImage.fromBitmap(bitmap, 0)
                suspendCancellableCoroutine { waiting ->
                    reader.process(image)
                        .addOnSuccessListener { waiting.resume(it.text) }
                        .addOnFailureListener { waiting.resumeWithException(it) }
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
