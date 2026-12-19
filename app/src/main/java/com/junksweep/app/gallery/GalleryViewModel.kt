package com.junksweep.app.gallery

import android.app.Application
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.junksweep.app.util.formatBytes
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A set of items that can be shown in a grid. */
sealed interface Source {
    data object All : Source
    data object Videos : Source
    data object Recent : Source
    data object Favorites : Source
    data object LargeVideos : Source
    data object Screenshots : Source
    /** Photos with the look of receipts and bills, found from the words in them. */
    data object Receipts : Source
    data object Documents : Source
    /** Pictures and videos that came in through WhatsApp, which are mostly forwards. */
    data object Forwards : Source
    /** Extra copies of a file that is already there, byte for byte. The oldest is kept out of this list. */
    data object Copies : Source
    /** Photos that are out of focus or too dark to see. */
    data object Poor : Source
    data object Trash : Source
    data object Private : Source
    data class Folder(val path: String) : Source
    /** A folder with its own bottom tab: everything in it, photos and videos. */
    data class Pinned(val path: String) : Source
}

sealed interface Route {
    data object Home : Route
    data class Grid(val source: Source) : Route
    data class Viewer(val source: Source, val path: String) : Route
    data class Editor(val path: String) : Route
    data class Trim(val path: String) : Route
    data object Clean : Route
    data object Similar : Route
    /** The Smart tab: groups the app found by itself. */
    data object Smart : Route
    data object Organize : Route
    data object Settings : Route
    data object Storage : Route
    data object Lock : Route
}

data class Album(val path: String, val name: String, val items: List<MediaItem>) {
    val size: Long get() = items.sumOf { it.size }
}

/** A file just swiped into the recycle bin, with what it takes to put it back. */
data class Undo(val item: MediaItem, val trashed: String, val index: Int, val favorite: Boolean)

data class GalleryState(
    val undo: Undo? = null,
    /** Set after an undo so the viewer can jump back to that item. */
    val restored: String? = null,
    val loading: Boolean = true,
    val items: List<MediaItem> = emptyList(),
    val trash: List<MediaItem> = emptyList(),
    val hidden: List<MediaItem> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val createdAlbums: Set<String> = emptySet(),
    val similar: List<List<MediaItem>>? = null,
    val similarProgress: String = "",
    val message: String? = null,
    val recentClearedAt: Long = 0,
    val hiddenAlbums: Set<String> = emptySet(),
    val covers: Map<String, String> = emptyMap(),
    /** Hidden files, when the setting shows them. Kept apart so they don't flood All photos or Recent. */
    val dotFiles: List<MediaItem> = emptyList(),
    /** Photos being read for the text search: how many in all and how many done. 0 when idle. */
    val indexTotal: Int = 0,
    val indexDone: Int = 0,
    val smart: SmartGroups = SmartGroups(),
    val copies: Set<String> = emptySet(),
    val poor: Set<String> = emptySet(),
) {
    /** What the Images tab shows. Videos have their own tab. */
    val images: List<MediaItem> get() = items.filterNot { it.isVideo }

    /** What albums are made of: the Images tab's photos, plus those in hidden folders. */
    val folderImages: List<MediaItem> get() = withDotFiles(images) { !it.isVideo }

    private fun withDotFiles(list: List<MediaItem>, keep: (MediaItem) -> Boolean): List<MediaItem> =
        if (dotFiles.isEmpty()) list else (list + dotFiles.filter(keep)).sortedByDescending { it.date }

    /** Everything outside the hidden albums. */
    private val shown: List<MediaItem>
        get() = if (hiddenAlbums.isEmpty()) items else items.filterNot { it.folder in hiddenAlbums }

    fun itemsFor(source: Source): List<MediaItem> = when (source) {
        // Photos and videos together, so a new recording is seen at the top.
        Source.All -> shown
        Source.Videos -> withDotFiles(shown.filter { it.isVideo }) { it.isVideo && it.folder !in hiddenAlbums }
        Source.Recent -> maxOf(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000, recentClearedAt).let { since ->
            shown.filter { !it.isVideo && it.modified > since }
        }
        Source.Favorites -> withDotFiles(items.filter { it.path in favorites }) { it.path in favorites }
        Source.LargeVideos -> items.filter { it.isVideo && it.size >= LARGE_VIDEO_BYTES }
            .sortedByDescending { it.size }
        Source.Screenshots -> items.filter { it.isScreenshot() }
        Source.Receipts -> shown.filter { it.path in smart.receipts }
        Source.Documents -> shown.filter { it.path in smart.documents }
        Source.Forwards -> shown.filter { it.isForward() }
        Source.Copies -> shown.filter { it.path in copies }
        Source.Poor -> shown.filter { it.path in poor }
        Source.Trash -> trash
        Source.Private -> hidden
        is Source.Folder -> folderImages.filter { it.folder == source.path }
        is Source.Pinned -> withDotFiles(items.filter { it.folder == source.path }) { it.folder == source.path }
    }

    fun albums(sort: AlbumSort, from: List<MediaItem> = items): List<Album> {
        val byFolder = from.groupBy { it.folder }
        val empty = createdAlbums.filter { it !in byFolder && File(it).isDirectory }
        val albums = byFolder.map { (path, list) -> Album(path, folderName(path), list) } +
            empty.map { Album(it, folderName(it), emptyList()) }
        return when (sort) {
            AlbumSort.RECENT -> albums.sortedByDescending { it.items.firstOrNull()?.date ?: Long.MAX_VALUE }
            AlbumSort.NAME -> albums.sortedBy { it.name.lowercase() }
            AlbumSort.COUNT -> albums.sortedByDescending { it.items.size }
            AlbumSort.SIZE -> albums.sortedByDescending { it.size }
        }
    }

    companion object {
        const val LARGE_VIDEO_BYTES = 20L * 1024 * 1024
    }
}

/** The name a folder is shown by. The top of the storage is otherwise just "0". */
fun folderName(path: String): String =
    if (File(path) == Environment.getExternalStorageDirectory()) "Internal storage" else File(path).name

private val FORWARD_NAME = Regex("-WA\\d+")

/** Received through WhatsApp (not sent from this phone). */
fun MediaItem.isForward(): Boolean =
    path.contains("/WhatsApp", ignoreCase = true) && !path.contains("/Sent", ignoreCase = true) &&
        FORWARD_NAME.containsMatchIn(name)

fun MediaItem.isScreenshot(): Boolean =
    !isVideo && (path.contains("/Screenshots/", ignoreCase = true) || name.startsWith("Screenshot", ignoreCase = true))

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    val prefs = GalleryPrefs.get(application)
    private val trash = HiddenStore(application, HiddenStore.TRASH)
    private val private = HiddenStore(application, HiddenStore.PRIVATE)

    private val _state = MutableStateFlow(
        GalleryState(
            favorites = prefs.favorites,
            createdAlbums = prefs.albums,
            recentClearedAt = prefs.recentClearedAt,
            hiddenAlbums = prefs.hiddenAlbums,
            covers = prefs.covers,
        )
    )
    val state = _state.asStateFlow()

    private val _stack = MutableStateFlow<List<Route>>(listOf(Route.Home))
    val stack = _stack.asStateFlow()

    private var similarJob: Job? = null
    private val index = TextIndex(application)
    private var indexJob: Job? = null
    private var copiesJob: Job? = null
    private var poorJob: Job? = null
    private val quality = HashMap<String, Boolean>()
    private val hashes = HashMap<String, String?>()

    // Each bottom tab keeps its own place, filed under its first screen.
    private val saved = mutableMapOf<Route, List<Route>>()
    private var root: Route = Route.Home

    fun show(next: Route) {
        if (next == root) return
        saved[root] = _stack.value
        root = next
        _state.update { it.copy(message = null, restored = null) }
        _stack.value = saved[next] ?: listOf(next)
    }

    fun open(route: Route) {
        // A leftover "restored" would make the next viewer jump to the wrong photo.
        _state.update { it.copy(message = null, restored = null) }
        _stack.update { it + route }
    }

    fun back() {
        _stack.update { if (it.size > 1) it.dropLast(1) else it }
    }

    /** Back to the PIN screen, from wherever inside Private we were. */
    fun leavePrivate() {
        _stack.update { val at = it.indexOf(Route.Lock); if (at < 0) it else it.take(at + 1) }
    }

    fun setAlbumHidden(folder: String, hidden: Boolean) {
        val next = if (hidden) prefs.hiddenAlbums + folder else prefs.hiddenAlbums - folder
        prefs.hiddenAlbums = next
        _state.update { it.copy(hiddenAlbums = next) }
    }

    /** A null file goes back to the newest picture. */
    fun setCover(folder: String, file: String?) {
        val next = if (file == null) prefs.covers - folder else prefs.covers + (folder to file)
        prefs.covers = next
        _state.update { it.copy(covers = next) }
    }

    /** Empties the Recent list. No file is touched; photos added from now on show up again. */
    fun clearRecent() {
        val now = System.currentTimeMillis()
        prefs.recentClearedAt = now
        _state.update { it.copy(recentClearedAt = now) }
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                val items = MediaRepository.load(getApplication())
                val (t, h) = withContext(Dispatchers.IO) { trash.list() to private.list() }
                _state.update { it.copy(loading = false, items = items, trash = t, hidden = h) }
                startIndexing()
                findCopies()
                findPoor()
                // Walking the storage takes longer, so the gallery is already on screen by then.
                val dot = if (prefs.settings.value.showHidden) DotFiles.load(getApplication()) else emptyList()
                // The setting may have been turned off while the storage was being walked.
                _state.update { it.copy(dotFiles = if (prefs.settings.value.showHidden) dot else emptyList()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, message = "Couldn't load photos: ${e.message}") }
            }
        }
    }

    /** Reads the words in photos that are new or changed, one at a time, newest first. */
    fun startIndexing() {
        if (!prefs.settings.value.searchText) return
        if (indexJob?.isActive == true) return
        indexJob = viewModelScope.launch(Dispatchers.Default) {
            val images = _state.value.items.filter {
                !it.isVideo && File(it.path).extension.lowercase() in TextIndex.IMAGE_EXTENSIONS
            }
            refreshGroups()
            val known = index.known()
            val todo = images.filter { known[it.path] != it.modified }
            if (todo.isNotEmpty()) {
                _state.update { it.copy(indexTotal = todo.size, indexDone = 0) }
                val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                try {
                    for ((i, item) in todo.withIndex()) {
                        ensureActive()
                        // A photo that can't be read is kept as empty, so it isn't tried again.
                        val text = runCatching { TextIndex.read(reader, item.path) }.getOrDefault("")
                        index.put(item.path, item.modified, text)
                        if (i % 5 == 4 || i == todo.lastIndex) _state.update { it.copy(indexDone = i + 1) }
                        if (i % 100 == 99) refreshGroups()
                    }
                } finally {
                    reader.close()
                    _state.update { it.copy(indexTotal = 0, indexDone = 0) }
                }
            }
            index.keepOnly(images.map { it.path }.toSet())
            refreshGroups()
        }
    }

    /** Finds files that are the same as another, by size first and then by their content. */
    private fun findCopies() {
        copiesJob?.cancel()
        copiesJob = viewModelScope.launch(Dispatchers.IO) {
            val extra = HashSet<String>()
            _state.value.items.filter { it.size >= 10_000 }.groupBy { it.size }.values.filter { it.size > 1 }
                .forEach { group ->
                    val byHash = HashMap<String, MutableList<MediaItem>>()
                    for (item in group) {
                        ensureActive()
                        val key = "${item.path}:${item.modified}"
                        val hash = synchronized(hashes) { hashes.containsKey(key) to hashes[key] }
                            .let { (known, value) -> if (known) value else quickHash(item.path).also { h -> synchronized(hashes) { hashes[key] = h } } }
                        if (hash != null) byHash.getOrPut(hash) { mutableListOf() }.add(item)
                    }
                    byHash.values.filter { it.size > 1 }.forEach { same ->
                        same.sortedBy { it.modified }.drop(1).forEach { extra += it.path }
                    }
                }
            _state.update { it.copy(copies = extra) }
        }
    }

    /** Picks out photos that are blurry or dark. Each is looked at once; the answer is remembered. */
    private fun findPoor() {
        poorJob?.cancel()
        poorJob = viewModelScope.launch(Dispatchers.IO) {
            val found = HashSet<String>()
            val images = _state.value.items.filter { !it.isVideo && !it.isScreenshot() && !it.isForward() }
            for ((i, item) in images.withIndex()) {
                ensureActive()
                val key = "${item.path}:${item.modified}"
                val bad = synchronized(quality) { quality[key] } ?: run {
                    val result = PhotoQuality.check(item.path)?.isNotEmpty() ?: false
                    synchronized(quality) { quality[key] = result }
                    result
                }
                if (bad) found += item.path
                if (i % 150 == 149) _state.update { it.copy(poor = found.toSet()) }
            }
            _state.update { it.copy(poor = found) }
        }
    }

    /** The size, the start and the end of a file, enough to tell two files apart for certain in practice. */
    private fun quickHash(path: String): String? = runCatching {
        val digest = java.security.MessageDigest.getInstance("SHA-1")
        java.io.RandomAccessFile(path, "r").use { file ->
            val length = file.length()
            val buffer = ByteArray(256 * 1024)
            digest.update(length.toString().toByteArray())
            var read = file.read(buffer)
            if (read > 0) digest.update(buffer, 0, read)
            if (length > buffer.size) {
                file.seek(maxOf(0L, length - buffer.size))
                read = file.read(buffer)
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun backupText(): String = prefs.exportBackup()

    /** Puts a backup back and reloads the gallery. False if the file is not a Gallery Hub backup. */
    fun restoreBackup(text: String): Boolean {
        val ok = prefs.importBackup(text)
        if (ok) {
            _state.update {
                it.copy(
                    favorites = prefs.favorites, createdAlbums = prefs.albums, recentClearedAt = prefs.recentClearedAt,
                    hiddenAlbums = prefs.hiddenAlbums, covers = prefs.covers,
                )
            }
            refresh()
        }
        return ok
    }

    private fun refreshGroups() {
        val groups = runCatching { index.groups() }.getOrNull() ?: return
        _state.update { it.copy(smart = groups) }
    }

    fun setSearchText(on: Boolean) {
        prefs.save(prefs.settings.value.copy(searchText = on))
        if (on) startIndexing() else {
            indexJob?.cancel()
            _state.update { it.copy(indexTotal = 0, indexDone = 0) }
        }
    }

    /** Photos with [query] written in them. */
    suspend fun textMatches(query: String): Set<String> =
        withContext(Dispatchers.IO) { runCatching { index.search(query.trim()) }.getOrDefault(emptySet()) }

    fun setShowHidden(show: Boolean) {
        prefs.save(prefs.settings.value.copy(showHidden = show))
        refresh()
    }

    fun toggleFavorite(paths: Collection<String>) {
        val current = prefs.favorites
        val next = if (current.containsAll(paths)) current - paths.toSet() else current + paths
        prefs.favorites = next
        _state.update { it.copy(favorites = next) }
    }

    /** Deletes, or moves to the recycle bin when that setting is on. */
    fun delete(paths: List<String>) = change {
        val total = _state.value.run { items + dotFiles }.filter { it.path in paths }.sumOf { it.size }
        if (prefs.settings.value.useRecycleBin) {
            val moved = trash.add(paths)
            forget(moved)
            "Moved ${moved.size} item(s) to the recycle bin." + failures(paths.size - moved.size)
        } else {
            val deleted = paths.filter { File(it).delete() }
            if (deleted.isNotEmpty()) {
                MediaScannerConnection.scanFile(getApplication(), deleted.toTypedArray(), null, null)
            }
            forget(deleted)
            val freed = if (deleted.size == paths.size) " (${formatBytes(total)})" else ""
            "Deleted ${deleted.size} item(s)$freed." + failures(paths.size - deleted.size)
        }
    }

    /** Swipe to delete: always goes to the recycle bin, so that it can be undone. */
    fun binWithUndo(item: MediaItem, onFailed: () -> Unit) {
        viewModelScope.launch {
            val trashed = withContext(Dispatchers.IO) { runCatching { trash.addOne(item.path) }.getOrNull() }
            if (trashed == null) {
                _state.update { it.copy(message = "Couldn't move this file to the recycle bin.") }
                onFailed()
                return@launch
            }
            val index = _state.value.items.indexOfFirst { it.path == item.path }
            val favorite = item.path in prefs.favorites
            forget(listOf(item.path))
            val bin = withContext(Dispatchers.IO) { trash.list() }
            _state.update { it.copy(trash = bin, undo = Undo(item, trashed, index, favorite), message = null) }
        }
    }

    fun undoBin() {
        val undo = _state.value.undo ?: return
        _state.update { it.copy(undo = null) }
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { trash.restoreOne(undo.trashed) }.getOrNull() }
            if (path == null) {
                _state.update { it.copy(message = "Couldn't restore it. Look in the recycle bin.") }
                return@launch
            }
            if (undo.favorite) prefs.favorites = prefs.favorites + path
            val bin = withContext(Dispatchers.IO) { trash.list() }
            _state.update { s ->
                val back = undo.item.copy(path = path)
                // It was not in the main list if it is a hidden file.
                if (undo.index < 0) {
                    val dot = (s.dotFiles.filterNot { it.path == path } + back).sortedByDescending { it.date }
                    return@update s.copy(dotFiles = dot, trash = bin, favorites = prefs.favorites, restored = path)
                }
                val items = s.items.filterNot { it.path == path }.toMutableList()
                items.add(undo.index.coerceIn(0, items.size), back)
                s.copy(items = items, trash = bin, favorites = prefs.favorites, restored = path)
            }
        }
    }

    fun dismissUndo() = _state.update { it.copy(undo = null) }

    fun restoredShown() = _state.update { it.copy(restored = null) }

    fun deleteFromTrash(paths: List<String>) = change {
        "Permanently deleted ${trash.delete(paths)} item(s)."
    }

    fun restoreFromTrash(paths: List<String>) = change { restored(trash.restore(paths)) }

    fun hide(paths: List<String>) = change {
        val moved = private.add(paths)
        forget(moved)
        "Moved ${moved.size} item(s) to Private." + failures(paths.size - moved.size)
    }

    fun unhide(paths: List<String>) = change { restored(private.restore(paths)) }

    fun deleteHidden(paths: List<String>) = change { "Permanently deleted ${private.delete(paths)} item(s)." }

    /** Returns false if the name can't be used. */
    fun createAlbum(name: String): Boolean {
        val dir = albumDir(name) ?: return false
        if (!dir.isDirectory && !dir.mkdirs()) return false
        val next = prefs.albums + dir.path
        prefs.albums = next
        _state.update { it.copy(createdAlbums = next, message = "Album \"${folderName(dir.path)}\" created.") }
        return true
    }

    fun move(paths: List<String>, folder: String) = change {
        val dir = File(folder).apply { mkdirs() }
        val changed = mutableListOf<String>()
        var count = 0
        var there = 0
        for (path in paths) {
            val source = File(path)
            // Already in that folder: nothing to do, and not a failure.
            if (source.parent == dir.path) {
                there++
                continue
            }
            val target = HiddenStore.freeName(dir, source.name)
            if (HiddenStore.moveFile(source, target)) {
                count++
                changed += path
                changed += target.path
                if (path in prefs.favorites) prefs.favorites = prefs.favorites - path + target.path
            }
        }
        val wasHidden = _state.value.dotFiles.any { it.path in changed }
        // A file leaving a hidden folder is only listed again by reloading.
        if (wasHidden) {
            _state.update { s -> s.copy(dotFiles = s.dotFiles.filterNot { it.path in changed }) }
            scanThenRefresh(*changed.toTypedArray())
        } else if (changed.isNotEmpty()) {
            MediaScannerConnection.scanFile(getApplication(), changed.toTypedArray(), null, null)
        }
        // Show the result right away; the media database catches up a moment later.
        _state.update { s ->
            val moved = changed.chunked(2).associate { it[0] to it[1] }
            s.copy(
                items = s.items.map { item -> moved[item.path]?.let { item.copy(path = it) } ?: item },
                favorites = prefs.favorites,
            )
        }
        "Moved $count item(s) to ${folderName(dir.path)}." + failures(paths.size - count - there)
    }

    fun rename(path: String, newName: String) = change {
        val source = File(path)
        val name = newName.trim()
        val target = File(source.parentFile, if (source.extension.isEmpty()) name else "$name.${source.extension}")
        when {
            name.isEmpty() || name.startsWith(".") || name.any { it in "/\\:*?\"<>|" } -> "That name can't be used."
            target.path == source.path -> "Name unchanged."
            target.exists() -> "A file with that name already exists."
            !source.renameTo(target) -> "Couldn't rename this file."
            else -> {
                if (path in prefs.favorites) prefs.favorites = prefs.favorites - path + target.path
                _state.update { s ->
                    s.copy(
                        items = s.items.map { if (it.path == path) it.copy(path = target.path) else it },
                        favorites = prefs.favorites,
                    )
                }
                scanThenRefresh(path, target.path)
                "Renamed to ${target.name}."
            }
        }
    }

    fun copy(path: String, folder: String) = change {
        val source = File(path)
        val dir = File(folder).apply { mkdirs() }
        val target = HiddenStore.freeName(dir, source.name)
        source.copyTo(target)
        target.setLastModified(source.lastModified())
        scanThenRefresh(target.path)
        "Copied to ${folderName(dir.path)}."
    }

    fun resize(path: String, percent: Int) = change {
        val target = ImageTools.resize(path, percent)
        scanThenRefresh(target.path)
        "Saved ${target.name} (${formatBytes(target.length())})."
    }

    fun toPdf(path: String) = change {
        val target = ImageTools.toPdf(path)
        scanThenRefresh(target.path)
        "Saved Documents/${target.name}."
    }

    /** Saves the frame being shown in a video as a photo. */
    fun snapshot(path: String, positionMs: Int) = change {
        val retriever = MediaMetadataRetriever()
        val frame = try {
            retriever.setDataSource(path)
            retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
        } finally {
            retriever.release()
        }
        if (frame == null) return@change "Couldn't capture this frame."
        val dir = File(Environment.getExternalStorageDirectory(), "Pictures/Gallery Hub").apply { mkdirs() }
        val target = HiddenStore.freeName(dir, "${File(path).nameWithoutExtension}_${positionMs / 1000}s.jpg")
        target.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        scanThenRefresh(target.path)
        "Saved Pictures/Gallery Hub/${target.name}."
    }

    /** Tells the media database about changed files, then reloads once it has caught up. */
    private fun scanThenRefresh(vararg paths: String) {
        var left = paths.size
        MediaScannerConnection.scanFile(getApplication(), arrayOf(*paths), null) { _, _ ->
            if (--left == 0) refresh()
        }
    }

    fun albumDir(name: String): File? {
        val clean = name.trim()
        if (clean.isEmpty() || clean.startsWith(".") || clean.any { it in "/\\:*?\"<>|" }) return null
        return File(Environment.getExternalStorageDirectory(), "Pictures/$clean")
    }

    fun findSimilar() {
        if (similarJob?.isActive == true) return
        similarJob = viewModelScope.launch {
            _state.update { it.copy(similar = null, similarProgress = "Looking for similar photos…") }
            val images = _state.value.items.filterNot { it.isVideo }
            val sets = SimilarPhotos.find(getApplication(), images) { done, total ->
                _state.update { it.copy(similarProgress = "Checked $done of $total photos…") }
            }
            // Drop anything deleted while we were looking.
            val present = _state.value.items.mapTo(HashSet()) { it.path }
            _state.update { s ->
                s.copy(similar = sets.map { set -> set.filter { it.path in present } }.filter { it.size > 1 })
            }
        }
    }

    private fun forget(paths: List<String>) {
        val gone = paths.toHashSet()
        prefs.favorites = prefs.favorites - gone
        _state.update { s ->
            s.copy(
                items = s.items.filterNot { it.path in gone },
                dotFiles = s.dotFiles.filterNot { it.path in gone },
                similar = s.similar?.map { set -> set.filterNot { it.path in gone } }?.filter { it.size > 1 },
                favorites = prefs.favorites,
            )
        }
    }

    /** Restored files go back into the gallery as soon as the media database knows them. */
    private fun restored(paths: List<String>): String {
        if (paths.isNotEmpty()) scanThenRefresh(*paths.toTypedArray())
        return "Restored ${paths.size} item(s)."
    }

    private fun failures(count: Int) = if (count > 0) " $count couldn't be processed." else ""

    private fun change(action: () -> String) {
        viewModelScope.launch {
            val message = try {
                withContext(Dispatchers.IO) { action() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Something went wrong: ${e.message}"
            } catch (e: OutOfMemoryError) {
                "This image is too large for that."
            }
            val (t, h) = withContext(Dispatchers.IO) { trash.list() to private.list() }
            _state.update { it.copy(trash = t, hidden = h, message = message) }
        }
    }
}
