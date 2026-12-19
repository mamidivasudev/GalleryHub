package com.junksweep.app.gallery

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest
import java.security.SecureRandom

enum class ResumeMode(val label: String) { ASK("Ask every time"), ALWAYS("Always resume"), NEVER("Start over") }
enum class AlbumSort(val label: String) { RECENT("Newest first"), NAME("Name"), COUNT("Most items"), SIZE("Largest") }

enum class GroupBy(val label: String) { DAY("Day"), MONTH("Month"), YEAR("Year"), NONE("Off") }

const val MAX_PINNED = 3

data class Settings(
    val useRecycleBin: Boolean = true,
    val appLock: Boolean = false,
    /** Private asks for the fingerprint first, instead of the PIN. */
    val fingerFirst: Boolean = false,
    /** Folders given their own bottom tab, at most [MAX_PINNED]. */
    val pinned: List<String> = emptyList(),
    /** Null follows the phone's setting. */
    val darkMode: Boolean? = null,
    /** Light or dark as the phone is, instead of [darkMode]. */
    val followSystem: Boolean = false,
    val playInstantly: Boolean = true,
    val resume: ResumeMode = ResumeMode.ASK,
    val columns: Int = 4,
    val listView: Boolean = false,
    val showAllFiles: Boolean = false,
    val sort: AlbumSort = AlbumSort.RECENT,
    val groupBy: GroupBy = GroupBy.DAY,
    /** False until the first-use demo has been closed. */
    val demoSeen: Boolean = false,
    /** Also list what a file manager would call hidden files. */
    val showHidden: Boolean = false,
    /** Read the words in photos, so that the search box can find them. */
    val searchText: Boolean = true,
)

class GalleryPrefs private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("gallery", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings

    private fun read() = Settings(
        useRecycleBin = prefs.getBoolean("bin", true),
        appLock = prefs.getBoolean("applock", false),
        fingerFirst = prefs.getBoolean("finger", false),
        // One path per line; a path cannot contain a line break in practice.
        pinned = prefs.getString("pinned", "").orEmpty().split('\n').filter { it.isNotEmpty() },
        darkMode = if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null,
        followSystem = prefs.getBoolean("followSystem", false),
        playInstantly = prefs.getBoolean("instant", true),
        resume = ResumeMode.entries.getOrElse(prefs.getInt("resume", 0)) { ResumeMode.ASK },
        columns = prefs.getInt("columns", 4),
        listView = prefs.getBoolean("list", false),
        showAllFiles = prefs.getBoolean("all", false),
        sort = AlbumSort.entries.getOrElse(prefs.getInt("sort", 0)) { AlbumSort.RECENT },
        groupBy = GroupBy.entries.getOrElse(prefs.getInt("group", 0)) { GroupBy.DAY },
        demoSeen = prefs.getBoolean("demoSeen", false),
        showHidden = prefs.getBoolean("hiddenFiles", false),
        searchText = prefs.getBoolean("searchText", true),
    )

    fun save(s: Settings) {
        prefs.edit().apply {
            putBoolean("bin", s.useRecycleBin)
            putBoolean("applock", s.appLock)
            putBoolean("finger", s.fingerFirst)
            putString("pinned", s.pinned.joinToString("\n"))
            if (s.darkMode == null) remove("dark") else putBoolean("dark", s.darkMode)
            putBoolean("followSystem", s.followSystem)
            putBoolean("instant", s.playInstantly)
            putInt("resume", s.resume.ordinal)
            putInt("columns", s.columns)
            putBoolean("list", s.listView)
            putBoolean("all", s.showAllFiles)
            putInt("sort", s.sort.ordinal)
            putInt("group", s.groupBy.ordinal)
            putBoolean("demoSeen", s.demoSeen)
            putBoolean("hiddenFiles", s.showHidden)
            putBoolean("searchText", s.searchText)
        }.apply()
        _settings.value = s
    }

    /** Photos older than this are left out of Recent; set by its Clear button. */
    var recentClearedAt: Long
        get() = prefs.getLong("recentCleared", 0)
        set(value) = prefs.edit().putLong("recentCleared", value).apply()

    var favorites: Set<String>
        get() = prefs.getStringSet("favorites", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("favorites", value).apply()

    var albums: Set<String>
        get() = prefs.getStringSet("albums", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("albums", value).apply()

    /** Folders left out of the gallery. Their files are not moved or changed. */
    var hiddenAlbums: Set<String>
        get() = prefs.getStringSet("hiddenAlbums", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("hiddenAlbums", value).apply()

    /** Chosen album pictures: folder to file. One "folder, line break, file" per entry. */
    var covers: Map<String, String>
        get() = prefs.getStringSet("covers", emptySet()).orEmpty()
            .associate { it.substringBefore('\n') to it.substringAfter('\n') }
        set(value) = prefs.edit().putStringSet("covers", value.map { "${it.key}\n${it.value}" }.toSet()).apply()

    /** Every setting, favorite, album choice and cover as text. The PIN and video positions are left out. */
    fun exportBackup(): String {
        val out = JSONObject()
        for ((key, value) in prefs.all) {
            if (key == "pin" || key == "salt" || key.startsWith("pos:")) continue
            val entry = JSONObject()
            when (value) {
                is Boolean -> entry.put("t", "b").put("v", value)
                is Int -> entry.put("t", "i").put("v", value)
                is Long -> entry.put("t", "l").put("v", value)
                is String -> entry.put("t", "s").put("v", value)
                is Set<*> -> entry.put("t", "ss").put("v", JSONArray(value.map { it.toString() }))
                else -> continue
            }
            out.put(key, entry)
        }
        return JSONObject().put("app", "Gallery Hub").put("version", 1).put("prefs", out).toString()
    }

    /** Puts a backup made by [exportBackup] back. False if the text is not a backup. */
    fun importBackup(text: String): Boolean = try {
        val root = JSONObject(text)
        if (root.optString("app") != "Gallery Hub") throw IllegalArgumentException("not a backup")
        val all = root.getJSONObject("prefs")
        val edit = prefs.edit()
        for (key in all.keys()) {
            if (key == "pin" || key == "salt" || key.startsWith("pos:")) continue
            val entry = all.getJSONObject(key)
            when (entry.getString("t")) {
                "b" -> edit.putBoolean(key, entry.getBoolean("v"))
                "i" -> edit.putInt(key, entry.getInt("v"))
                "l" -> edit.putLong(key, entry.getLong("v"))
                "s" -> edit.putString(key, entry.getString("v"))
                "ss" -> {
                    val list = entry.getJSONArray("v")
                    edit.putStringSet(key, (0 until list.length()).map { list.getString(it) }.toSet())
                }
            }
        }
        edit.apply()
        _settings.value = read()
        true
    } catch (e: Exception) {
        false
    }

    fun videoPosition(path: String): Int = prefs.getInt("pos:$path", 0)
    fun saveVideoPosition(path: String, ms: Int) =
        prefs.edit().apply { if (ms > 0) putInt("pos:$path", ms) else remove("pos:$path") }.apply()

    // The private folder hides files behind a PIN; it does not encrypt them.
    val hasPin: Boolean get() = prefs.contains("pin")

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        prefs.edit().putString("salt", salt).putString("pin", hash(salt, pin)).apply()
    }

    fun checkPin(pin: String): Boolean =
        prefs.getString("pin", null) == hash(prefs.getString("salt", "").orEmpty(), pin)

    private fun hash(salt: String, pin: String) =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray()).toHex()

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    companion object {
        @Volatile private var instance: GalleryPrefs? = null

        fun get(context: Context): GalleryPrefs = instance ?: synchronized(this) {
            instance ?: GalleryPrefs(context.applicationContext).also { instance = it }
        }
    }
}
