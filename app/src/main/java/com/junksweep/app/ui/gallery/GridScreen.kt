package com.junksweep.app.ui.gallery

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material3.FloatingActionButton
import com.junksweep.app.gallery.folderName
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.junksweep.app.gallery.GroupBy
import com.junksweep.app.gallery.MediaItem
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source
import com.junksweep.app.util.formatBytes
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun GridScreen(vm: GalleryViewModel, source: Source) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    val items = remember(
        state.items, state.trash, state.hidden, state.favorites, state.recentClearedAt, state.hiddenAlbums, state.dotFiles, source,
    ) { state.itemsFor(source) }
    // The bin and Private have no dates worth grouping by, and large videos are listed by size.
    val dated = source != Source.Trash && source != Source.Private && source != Source.LargeVideos
    val groupBy = if (dated) settings.groupBy else GroupBy.NONE
    val rows = remember(items, groupBy) { timeline(items, groupBy) }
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

    val scope = rememberCoroutineScope()
    fun shareWithoutLocation(photos: List<MediaItem>) {
        scope.launch { PrivateShare.share(context, photos) }
    }

    fun done() {
        chosen = emptySet()
    }

    fun moveTo(folder: String) {
        vm.move(paths, folder)
        done()
    }

    // Inside a folder, one button slides the screen down so the top of it is within reach of a thumb.
    val canLower = source is Source.Folder || source is Source.Pinned || source == Source.Videos || source == Source.Favorites
    var lowered by remember(source) { mutableStateOf(false) }
    val height by animateFloatAsState(if (lowered) 0.6f else 1f, label = "one hand")

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(height)) {
        TopRow(
            if (selecting) "${selected.size} selected · ${formatBytes(selected.sumOf { it.size })}" else titleOf(source),
            onBack = if (isRoot && !selecting) null else ({ if (selecting) done() else vm.back() }),
        ) {
            if (selecting) {
                IconButton(onClick = { chosen = items.map { it.path }.toSet() }) {
                    Icon(Icons.Filled.SelectAll, "Select all")
                }
                IconButton(onClick = { done() }) { Icon(Icons.Filled.Close, "Clear selection") }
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
            // Recent and the bin have a button floating at the bottom right, within reach of a thumb.
            val floating = !selecting && (source == Source.Recent || source == Source.Trash)
            val under = if (floating || (canLower && !selecting)) 88.dp else 0.dp
            Box(Modifier.weight(1f).fillMaxWidth()) {
            FastScroll(gridState, rows, dated, Modifier.fillMaxSize(), bottomInset = under) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(settings.columns),
                state = gridState,
                // Long-press, then slide across pictures to select them all.
                modifier = Modifier.fillMaxSize()
                    .dragToSelect(gridState, items.map { it.path }, chosen) { chosen = it },
                // The extra space lets the last row scroll clear of the floating button.
                contentPadding = PaddingValues(start = 2.dp, top = 2.dp, end = 2.dp, bottom = under + 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(
                    rows,
                    key = { it.key },
                    span = { GridItemSpan(if (it is Timeline.Heading) maxLineSpan else 1) },
                    contentType = { it is Timeline.Heading },
                ) { row ->
                    if (row is Timeline.Heading) {
                        DateHeading(row.label)
                        return@items
                    }
                    val item = (row as Timeline.Photo).item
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
            if (floating) {
                val bin = source == Source.Trash
                ExtendedFloatingActionButton(
                    onClick = {
                        if (bin) {
                            chosen = items.map { it.path }.toSet()
                            confirmDelete = true
                        } else {
                            confirmClear = true
                        }
                    },
                    icon = { Icon(if (bin) Icons.Outlined.Delete else Icons.Filled.Close, null) },
                    text = { Text(if (bin) "Empty bin" else "Clear") },
                    containerColor = if (bin) DeleteRed else MaterialTheme.colorScheme.primary,
                    contentColor = if (bin) Color.White else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
            }
        }
        if (selecting) {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    val each = Modifier.weight(1f)
                    when (source) {
                        Source.Trash -> {
                            Action("Restore", Icons.Outlined.RestoreFromTrash, each) {
                                vm.restoreFromTrash(paths)
                                done()
                            }
                            Action("Delete", Icons.Outlined.Delete, each, DeleteRed) { confirmDelete = true }
                        }

                        Source.Private -> {
                            Action("Unlock", Icons.Outlined.LockOpen, each) {
                                vm.unhide(paths)
                                done()
                            }
                            Action("Delete", Icons.Outlined.Delete, each, DeleteRed) { confirmDelete = true }
                        }

                        else -> {
                            Action("Share", Icons.Outlined.Share, each) { share(context, selected) }
                            if (selected.none { it.isVideo }) {
                                Action("No location", Icons.Outlined.LocationOff, each) { shareWithoutLocation(selected) }
                            }
                            Action("Favorite", Icons.Outlined.FavoriteBorder, each) {
                                vm.toggleFavorite(paths)
                                done()
                            }
                            Action("Move", Icons.AutoMirrored.Outlined.DriveFileMove, each) { pickAlbum = true }
                            Action("WhatsApp", WhatsAppIcon, each, WhatsAppGreen) { shareToWhatsApp(context, selected) }
                            Action("Delete", Icons.Outlined.Delete, each, DeleteRed) { confirmDelete = true }
                            Action("Lock", Icons.Outlined.Lock, each) { confirmLock = true }
                        }
                    }
                }
            }
        }
    }
    if (canLower && !selecting) {
        FloatingActionButton(
            onClick = { lowered = !lowered },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Icon(
                if (lowered) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown,
                if (lowered) "Move the screen back up" else "One-hand mode: move the screen down",
            )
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
            { if (it.isEmpty()) "+ New album" else "${folderName(it)}  (${placeOf(it)})" },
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

/** One button of the selection bar: an icon with its name under it. */
@Composable
fun Action(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The name below says what it is, so the icon needs no description of its own.
        Icon(icon, null, tint = if (icon === WhatsAppIcon) Color.Unspecified else tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
