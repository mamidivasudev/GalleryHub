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
/** Paths of the photos that look like receipts, and of those that look like documents. */
data class SmartGroups(val receipts: Set<String> = emptySet(), val documents: Set<String> = emptySet())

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

    /** Sorts the photos read so far into receipts and documents, by the words found in them. */
    fun groups(): SmartGroups {
        val receipts = HashSet<String>()
        val documents = HashSet<String>()
        readableDatabase.rawQuery("SELECT path, body FROM t WHERE length(body) >= 15", null).use {
            while (it.moveToNext()) {
                val path = it.getString(0)
                val body = it.getString(1)
                val r = score(body, RECEIPT_WORDS, RECEIPT_STRONG)
                val receiptSign = RECEIPT_STRONG.any { it in body }
                val d = score(body, DOCUMENT_WORDS, DOCUMENT_STRONG)
                when {
                    r >= 3 && r >= d && (receiptSign || r >= 9) -> receipts += path
                    d >= 3 -> documents += path
                }
            }
        }
        return SmartGroups(receipts, documents)
    }

    private fun score(body: String, words: List<String>, strong: List<String>): Int =
        words.count { it in body } + 2 * strong.count { it in body }

    companion object {
        private val RECEIPT_WORDS = listOf(
            "total", "amount", "paid", "payment", "bill", "gst", "tax", "qty", "subtotal", "discount",
            "balance", "cash", "upi", "txn", "transaction", "order", "debited", "credited", "₹", "rs.",
            "inr", "price", "item", "thank you", "customer", "date",
        )
        private val RECEIPT_STRONG = listOf(
            "receipt", "invoice", "gstin", "transaction id", "payment successful", "paid successfully",
            "order id", "grand total", "net amount", "upi ref", "utr",
        )
        private val DOCUMENT_WORDS = listOf(
            "name", "date of birth", "dob", "address", "father", "signature", "government", "certificate",
            "number", "valid", "issued", "authority", "republic", "card", "form", "applicant", "gender",
            "male", "female", "district", "pin code", "mobile", "photo",
        )
        private val DOCUMENT_STRONG = listOf(
            "aadhaar", "aadhar", "unique identification", "permanent account", "income tax", "passport",
            "driving licen", "voter", "election commission", "ration card", "marksheet", "mark sheet",
            "bonafide", "transfer certificate", "birth certificate", "ifsc", "passbook", "pan card",
            "government of india", "enrolment", "application form",
        )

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
