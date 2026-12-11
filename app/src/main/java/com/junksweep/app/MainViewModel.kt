package com.junksweep.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.junksweep.app.data.JunkCategory
import com.junksweep.app.data.JunkItem
import com.junksweep.app.data.JunkScanner
import com.junksweep.app.data.StorageInfo
import com.junksweep.app.util.formatBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CleanerUiState(
    val storageTotal: Long = 0,
    val storageFree: Long = 0,
    val scanning: Boolean = false,
    val cleaning: Boolean = false,
    val progress: String = "",
    val hasScanned: Boolean = false,
    val results: Map<JunkCategory, List<JunkItem>> = emptyMap(),
    val selected: Set<String> = emptySet(),
    val expanded: Set<JunkCategory> = emptySet(),
    val lastCleanMessage: String? = null,
) {
    val allItems: List<JunkItem> get() = results.values.flatten()

    fun selectedItems(): List<JunkItem> =
        allItems.filter { it.path in selected }.distinctBy { it.path }

    val selectedCount: Int get() = selectedItems().size
    val selectedBytes: Long get() = selectedItems().sumOf { it.size }
    val totalJunkBytes: Long get() = allItems.distinctBy { it.path }.sumOf { it.size }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = JunkScanner(application)

    private val _cleaner = MutableStateFlow(CleanerUiState())
    val cleaner: StateFlow<CleanerUiState> = _cleaner.asStateFlow()

    init {
        refreshStorage()
    }

    private fun refreshStorage() {
        val info = StorageInfo.read()
        _cleaner.update { it.copy(storageTotal = info.total, storageFree = info.free) }
    }

    // ---------------- Junk cleaner ----------------

    fun scan() {
        val current = _cleaner.value
        if (current.scanning || current.cleaning) return
        _cleaner.update { it.copy(scanning = true, progress = "Starting scan…", lastCleanMessage = null) }
        viewModelScope.launch {
            try {
                val results = scanner.scan { msg -> _cleaner.update { s -> s.copy(progress = msg) } }
                val preselected = results
                    .filterKeys { it.selectedByDefault }
                    .values.flatten()
                    // Android/media can hold personal photos and files, so the user must opt in.
                    .filterNot { it.category == JunkCategory.APP_LEFTOVERS && "/Android/media/" in it.path }
                    // APKs kept elsewhere may be backups; only downloaded installers are pre-selected.
                    .filterNot { it.category == JunkCategory.APK_FILES && "/Download/" !in it.path }
                    .map { it.path }
                    .toSet()
                _cleaner.update {
                    it.copy(
                        scanning = false,
                        hasScanned = true,
                        results = results,
                        selected = preselected,
                        expanded = emptySet(),
                    )
                }
            } catch (e: Exception) {
                _cleaner.update { it.copy(scanning = false, lastCleanMessage = "Scan failed: ${e.message}") }
            }
            refreshStorage()
        }
    }

    fun toggleItem(item: JunkItem) = _cleaner.update { s ->
        s.copy(selected = if (item.path in s.selected) s.selected - item.path else s.selected + item.path)
    }

    fun toggleCategory(category: JunkCategory) = _cleaner.update { s ->
        val paths = s.results[category].orEmpty().map { it.path }
        val allSelected = paths.isNotEmpty() && s.selected.containsAll(paths)
        s.copy(selected = if (allSelected) s.selected - paths.toSet() else s.selected + paths)
    }

    fun toggleExpanded(category: JunkCategory) = _cleaner.update { s ->
        s.copy(expanded = if (category in s.expanded) s.expanded - category else s.expanded + category)
    }

    fun clean() {
        val state = _cleaner.value
        if (state.scanning || state.cleaning) return
        val toDelete = state.selectedItems()
        if (toDelete.isEmpty()) return
        _cleaner.update { it.copy(cleaning = true, lastCleanMessage = null) }
        viewModelScope.launch {
            val result = try {
                scanner.delete(toDelete)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _cleaner.update { it.copy(cleaning = false, lastCleanMessage = "Clean failed: ${e.message}") }
                return@launch
            }
            _cleaner.update { s ->
                val remaining = s.results.mapValues { (_, items) ->
                    items.filterNot { result.wasRemoved(it.path) }
                }
                val remainingPaths = remaining.values.flatten().map { it.path }.toSet()
                s.copy(
                    cleaning = false,
                    results = remaining,
                    selected = s.selected intersect remainingPaths,
                    lastCleanMessage = buildString {
                        append("Freed ${formatBytes(result.freedBytes)}.")
                        if (result.failed > 0) append(" ${result.failed} item(s) couldn't be deleted.")
                    },
                )
            }
            refreshStorage()
        }
    }
}
