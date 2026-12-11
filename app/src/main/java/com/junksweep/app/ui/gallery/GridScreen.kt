package com.junksweep.app.ui.gallery

import com.junksweep.app.ui.theme.DeleteRed
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.clickable
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source
import com.junksweep.app.util.formatBytes
import java.io.File

@Composable
fun GridScreen(vm: GalleryViewModel, source: Source) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    val items = remember(state.items, state.trash, state.hidden, state.favorites, state.recentClearedAt, source) {
        state.itemsFor(source)
    }
    var chosen by rememberSaveable(stateSaver = listSaver<Set<String>, String>({ it.toList() }, { it.toSet() })) {
        mutableStateOf(emptySet<String>())
    }
    // Ignore ticks for files that no longer exist here.
    val selected = items.filter { it.path in chosen }
    val paths = selected.map { it.path }
    val selecting = selected.isNotEmpty()
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLock by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var pickAlbum by remember { mutableStateOf(false) }
    var newAlbum by remember { mutableStateOf(false) }

    BackHandler(enabled = selecting) { chosen = emptySet() }
    // As the root of the Favorites tab there is nowhere to go back to.
    val isRoot = vm.stack.collectAsStateWithLifecycle().value.size == 1

    fun done() {
        chosen = emptySet()
    }

    fun moveTo(folder: String) {
        vm.move(paths, folder)
        done()
    }

    Column(Modifier.fillMaxSize()) {
        TopRow(
            if (selecting) "${selected.size} selected · ${formatBytes(selected.sumOf { it.size })}" else titleOf(source),
            onBack = if (isRoot && !selecting) null else ({ if (selecting) done() else vm.back() }),
        ) {
            if (selecting) {
                IconButton(onClick = { chosen = items.map { it.path }.toSet() }) {
                    Icon(Icons.Filled.SelectAll, "Select all")
                }
                IconButton(onClick = { done() }) { Icon(Icons.Filled.Close, "Clear selection") }
            } else if (source == Source.Recent && items.isNotEmpty()) {
                TextButton(onClick = { confirmClear = true }) { Text("Clear") }
            } else if (source == Source.Trash && items.isNotEmpty()) {
                TextButton(onClick = { chosen = items.map { it.path }.toSet(); confirmDelete = true }) { Text("Empty", color = DeleteRed) }
            }
        }
        state.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                Text(if (source == Source.Favorites) "Tap the heart on a photo to add it here" else "Nothing here")
            }
        } else {
            val gridState = rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Fixed(settings.columns),
                state = gridState,
                // Long-press, then slide across pictures to select them all.
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .dragToSelect(gridState, items.map { it.path }, chosen) { chosen = it },
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(items, key = { it.path }) { item ->
                    val ticked = item.path in chosen
                    Box(
                        // Long presses are handled by the grid, so a drag can follow one.
                        Modifier.aspectRatio(1f).semantics {
                            onLongClick { chosen = chosen + item.path; true }
                        }.clickable(
                            onClick = {
                                when {
                                    selecting -> chosen = if (ticked) chosen - item.path else chosen + item.path
                                    else -> vm.open(Route.Viewer(source, item.path))
                                }
                            },
                        )
                    ) {
                        Thumbnail(item, Modifier.matchParentSize())
                        if (source == Source.LargeVideos) {
                            Text(
                                formatBytes(item.size),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.BottomStart).background(Color(0x99000000)).padding(4.dp),
                            )
                        }
                        if (ticked) {
                            Box(Modifier.matchParentSize().background(Color(0x66000000)))
                            Icon(
                                Icons.Filled.CheckCircle,
                                "Selected",
                                tint = Color.White,
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
        if (selecting) {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    when (source) {
                        Source.Trash -> TextButton(onClick = { vm.restoreFromTrash(paths); done() }) { Text("Restore") }
                        Source.Private -> TextButton(onClick = { vm.unhide(paths); done() }) { Text("Unlock") }
                        else -> {
                            TextButton(onClick = { share(context, selected) }) { Text("Share") }
                            TextButton(onClick = { vm.toggleFavorite(paths); done() }) { Text("Favorite") }
                            TextButton(onClick = { pickAlbum = true }) { Text("Move") }
                            TextButton(onClick = { confirmLock = true }) { Text("Lock") }
                        }
                    }
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Delete", color = DeleteRed)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Clear recent?",
            text = "This only empties the Recent list. Your photos are not deleted.",
            confirm = "Clear",
            onConfirm = vm::clearRecent,
            onDismiss = { confirmClear = false },
        )
    }
    if (confirmLock) {
        LockDialog(paths.size, onYes = { vm.hide(paths); done() }, onDismiss = { confirmLock = false })
    }
    if (confirmDelete) {
        val permanent = source == Source.Trash || source == Source.Private || !settings.useRecycleBin
        ConfirmDialog(
            title = if (permanent) "Delete permanently?" else "Move to recycle bin?",
            text = "${selected.size} item(s), ${formatBytes(selected.sumOf { it.size })}." +
                if (permanent) " This can't be undone." else " You can restore them later.",
            confirm = "Delete",
            onConfirm = {
                when (source) {
                    Source.Trash -> vm.deleteFromTrash(paths)
                    Source.Private -> vm.deleteHidden(paths)
                    else -> vm.delete(paths)
                }
                done()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (pickAlbum) {
        val folders = listOf("") + state.albums(settings.sort).map { it.path }
        ChoiceDialog(
            "Move to album",
            folders,
            { if (it.isEmpty()) "+ New album" else "${File(it).name}  (${File(it).parentFile?.name})" },
            { if (it.isEmpty()) newAlbum = true else moveTo(it) },
        ) { pickAlbum = false }
    }
    if (newAlbum) {
        NameDialog("New album", { name ->
            val dir = vm.albumDir(name)
            if (dir == null) Toast.makeText(context, "That name can't be used", Toast.LENGTH_SHORT).show()
            else moveTo(dir.path)
        }) { newAlbum = false }
    }
}
