package com.junksweep.app.ui.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.junksweep.app.gallery.folderName
import com.junksweep.app.ui.theme.tileBrush
import com.junksweep.app.ui.theme.Leaf
import com.junksweep.app.ui.theme.IconTile
import com.junksweep.app.ui.theme.GlassCard
import com.junksweep.app.ui.theme.Choice
import com.junksweep.app.ui.theme.Accent
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.outlined.Folder
import java.io.File
import android.content.Intent
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.junksweep.app.gallery.GroupBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.MediaItem
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source
import androidx.compose.material.icons.filled.Settings

private data class Tile(
    val key: String,
    val name: String,
    val count: Int,
    val cover: MediaItem?,
    val icon: ImageVector,
    val route: Route,
    /** Set for real albums, which have a long-press menu. */
    val folder: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: GalleryViewModel) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val albums = remember(state.items, state.createdAlbums, state.hiddenAlbums, settings.sort) {
        state.albums(settings.sort, state.images).filterNot { it.path in state.hiddenAlbums }
    }
    val all = remember(state.items, state.hiddenAlbums) { state.itemsFor(Source.All) }
    // The album that was long-pressed, and the one a cover is being chosen for.
    var albumMenu by remember { mutableStateOf<String?>(null) }
    var coverFor by remember { mutableStateOf<String?>(null) }
    val tiles = buildList {
        albums.forEach {
            add(
                Tile(
                    it.path, it.name, it.items.size,
                    it.items.firstOrNull { item -> item.path == state.covers[it.path] } ?: it.items.firstOrNull(),
                    Icons.Outlined.Collections, Route.Grid(Source.Folder(it.path)), folder = it.path,
                )
            )
        }
    }.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }

    val files = when {
        query.isNotBlank() -> all.filter { it.name.contains(query.trim(), ignoreCase = true) }.take(300)
        settings.showAllFiles -> all
        else -> emptyList()
    }

    Column(Modifier.fillMaxSize()) {
        if (searching) {
            // Opening search brings up the keyboard straight away; back closes it again.
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            BackHandler {
                searching = false
                query = ""
            }
            OutlinedTextField(
                query,
                { query = it },
                singleLine = true,
                placeholder = { Text("Search photos and albums") },
                trailingIcon = {
                    IconButton(onClick = {
                        searching = false
                        query = ""
                    }) { Icon(Icons.Filled.Close, "Close search") }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus),
            )
        }

        val listMode = settings.listView && !settings.showAllFiles && query.isBlank()
        val grouped = settings.showAllFiles && query.isBlank()
        val rows = remember(files, settings.groupBy, grouped) {
            timeline(files, if (grouped) settings.groupBy else GroupBy.NONE)
        }
        val gridState = rememberLazyGridState()
        // The buttons sit within reach of a thumb, and get out of the way while scrolling down.
        var panelShown by remember(settings.showAllFiles) { mutableStateOf(true) }
        var panelHeight by remember { mutableIntStateOf(0) }
        val hideOnScroll = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (consumed.y < -2f) panelShown = false else if (consumed.y > 2f) panelShown = true
                    return Offset.Zero
                }
            }
        }
        val panelSpace = with(LocalDensity.current) { panelHeight.toDp() }
        val showPanel = panelShown && query.isBlank()
        val allPhotos by rememberUpdatedState(settings.showAllFiles)
        val current by rememberUpdatedState(settings)

        // A sideways swipe moves between Albums and All photos.
        Box(
            Modifier.fillMaxSize().nestedScroll(hideOnScroll).pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = {
                        val far = 72.dp.toPx()
                        if (query.isBlank() && (moved < -far && !allPhotos || moved > far && allPhotos)) {
                            vm.prefs.save(current.copy(showAllFiles = !allPhotos))
                        }
                    },
                ) { change, amount ->
                    moved += amount
                    change.consume()
                }
            },
        ) {
        FastScroll(gridState, rows, grouped, Modifier.fillMaxSize(), if (showPanel) panelSpace else 0.dp) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(if (listMode) 1 else settings.columns),
            modifier = Modifier.fillMaxSize(),
            // Room at the end, so the last row can be scrolled clear of the buttons.
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = panelSpace + 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (query.isBlank()) {
                item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth()) {
                        Leaf(Modifier.align(Alignment.TopCenter).padding(start = 90.dp).size(96.dp, 56.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconTile(Icons.Filled.Image, Accent.Teal, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Gallery Hub",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text(
                                    "Organize. Clean. Edit. Protect.",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    // Wraps onto a second line on narrow screens instead of being cut off.
                                    maxLines = 2,
                                )
                            }
                            IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Outlined.Search, "Search") }
                            IconButton(onClick = {
                                try {
                                    context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "No camera app found", Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                                    Alignment.Center,
                                ) { Icon(Icons.Outlined.PhotoCamera, "Camera", modifier = Modifier.size(22.dp)) }
                            }
                        }
                    }
                }
            }
            state.message?.let { message ->
                item(key = "message", span = { GridItemSpan(maxLineSpan) }) {
                    Text(message, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (state.loading) {
                item(key = "loading", span = { GridItemSpan(maxLineSpan) }) { Text("Loading photos…") }
            }
            if (!settings.showAllFiles || query.isNotBlank()) {
                items(tiles, key = { "a:${it.key}" }) { tile ->
                    val hold = tile.folder?.let { folder -> { albumMenu = folder } }
                    if (listMode) AlbumRow(tile, hold) { vm.open(tile.route) }
                    else AlbumCell(tile, hold) { vm.open(tile.route) }
                }
            }
            if (files.isNotEmpty()) {
                if (query.isNotBlank()) {
                    item(key = "files_title", span = { GridItemSpan(maxLineSpan) }) {
                        Text("Photos", style = MaterialTheme.typography.titleMedium)
                    }
                }
                items(
                    rows,
                    key = { it.key },
                    span = { GridItemSpan(if (it is Timeline.Heading) maxLineSpan else 1) },
                    contentType = { it is Timeline.Heading },
                ) { row ->
                    when (row) {
                        is Timeline.Heading -> DateHeading(row.label)
                        is Timeline.Photo -> Thumbnail(
                            row.item,
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .clickable { vm.open(Route.Viewer(Source.All, row.item.path)) },
                        )
                    }
                }
            }
        }
        }
        androidx.compose.animation.AnimatedVisibility(
            showPanel,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            Column(
                Modifier.fillMaxWidth().onSizeChanged { panelHeight = it.height }
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.97f))
                    // Stops touches between the buttons from reaching the pictures underneath.
                    .pointerInput(Unit) { detectTapGestures {} }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Albums", !settings.showAllFiles) { vm.prefs.save(settings.copy(showAllFiles = false)) }
                    Choice("All photos", settings.showAllFiles) { vm.prefs.save(settings.copy(showAllFiles = true)) }
                }
                // The five share the width, so all of them show without scrolling.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val each = Modifier.weight(1f)
                    Shortcut("Clean", Icons.Filled.CleaningServices, Accent.Teal, each) { vm.open(Route.Clean) }
                    Shortcut("Private", Icons.Filled.Lock, Accent.Purple, each) { vm.open(Route.Lock) }
                    Shortcut("Recent", Icons.Filled.History, Accent.Amber, each) { vm.open(Route.Grid(Source.Recent)) }
                    Shortcut("Bin", Icons.Outlined.Delete, Accent.Green, each) { vm.open(Route.Grid(Source.Trash)) }
                    Shortcut("Settings", Icons.Filled.Settings, Accent.Pink, each) { vm.open(Route.Settings) }
                }
            }
        }
        }
    }

    albumMenu?.let { folder ->
        ChoiceDialog(
            folderName(folder),
            buildList {
                add("Hide album")
                add("Choose cover")
                if (folder in state.covers) add("Use newest photo as cover")
            },
            { it },
            {
                when (it) {
                    "Hide album" -> {
                        vm.setAlbumHidden(folder, true)
                        Toast.makeText(context, "Hidden. Bring it back from Settings.", Toast.LENGTH_SHORT).show()
                    }
                    "Choose cover" -> coverFor = folder
                    else -> vm.setCover(folder, null)
                }
            },
        ) { albumMenu = null }
    }
    coverFor?.let { folder ->
        CoverDialog(state.images.filter { it.folder == folder }, { vm.setCover(folder, it.path) }) { coverFor = null }
    }
}

@Composable
private fun Shortcut(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(tileBrush(color))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Cover(tile: Tile, modifier: Modifier) {
    val shape = modifier.clip(RoundedCornerShape(8.dp))
    if (tile.cover != null) {
        Thumbnail(tile.cover, shape)
    } else {
        Box(shape.background(MaterialTheme.colorScheme.surfaceContainerHighest), Alignment.Center) {
            Icon(tile.icon, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCell(tile: Tile, onHold: (() -> Unit)?, onClick: () -> Unit) {
    // A clean square picture with the name underneath it, never on top.
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).combinedClickable(onLongClick = onHold, onClick = onClick)) {
        Cover(tile, Modifier.fillMaxWidth().aspectRatio(1f))
        val style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp, lineHeight = 14.sp)
        Text(
            tile.name,
            style = style,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
        Text(
            "${tile.count}",
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumRow(tile: Tile, onHold: (() -> Unit)?, onClick: () -> Unit) {
    GlassCard(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).combinedClickable(onLongClick = onHold, onClick = onClick),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(tile, Modifier.size(64.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(tile.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${tile.count} item(s)", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
