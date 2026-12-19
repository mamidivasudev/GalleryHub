package com.junksweep.app.ui.gallery

import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import com.junksweep.app.util.formatBytes
import com.junksweep.app.ui.theme.DeleteRed
import androidx.compose.ui.res.painterResource
import com.junksweep.app.R
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import com.junksweep.app.gallery.folderName
import com.junksweep.app.ui.theme.Leaf
import com.junksweep.app.ui.theme.GlassCard
import com.junksweep.app.ui.theme.Choice
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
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
/** A shortcut to a group of photos found by what is written in them. */
@Composable
private fun SmartChip(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun HomeScreen(vm: GalleryViewModel) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val albums = remember(state.items, state.dotFiles, state.createdAlbums, state.hiddenAlbums, settings.sort) {
        state.albums(settings.sort, state.folderImages).filterNot { it.path in state.hiddenAlbums }
    }
    val all = remember(state.items, state.hiddenAlbums) { state.itemsFor(Source.All) }
    // Pictures ticked on the All files page.
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    val selected = all.filter { it.path in chosen }
    val selecting = selected.isNotEmpty()
    val paths = selected.map { it.path }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLock by remember { mutableStateOf(false) }
    BackHandler(enabled = selecting) { chosen = emptySet() }
    // Photos with the searched words written in them.
    val textHits by produceState(emptySet<String>(), query, state.indexDone, state.items) {
        value = if (query.trim().length < 2) emptySet() else {
            delay(250)
            vm.textMatches(query)
        }
    }
    // What could be cleared out of the way, shown as a card on the Albums page.
    val screenshots = remember(state.items) { state.itemsFor(Source.Screenshots) }
    val bigVideos = remember(state.items) { state.itemsFor(Source.LargeVideos) }
    val freeable = remember(screenshots, bigVideos) { screenshots.sumOf { it.size } + bigVideos.sumOf { it.size } }
    val receipts = remember(state.items, state.smart) { state.itemsFor(Source.Receipts) }
    val documents = remember(state.items, state.smart) { state.itemsFor(Source.Documents) }
    val forwards = remember(state.items) { state.itemsFor(Source.Forwards) }
    val copies = remember(state.items, state.copies) { state.itemsFor(Source.Copies) }
    var cardHidden by rememberSaveable { mutableStateOf(false) }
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

    // One button slides the screen down so the top of it is within reach of a thumb.
    var lowered by rememberSaveable { mutableStateOf(false) }
    val lowerHeight by animateFloatAsState(if (lowered) 0.6f else 1f, label = "one hand")
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(lowerHeight)) {
        // The title stays put, clear of the status bar; only the pictures scroll.
        Box(Modifier.fillMaxWidth()) {
            Leaf(Modifier.align(Alignment.TopCenter).padding(start = 90.dp).size(96.dp, 56.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.ic_gallery), null, Modifier.size(40.dp))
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

        // Albums and All photos sit side by side, so a swipe slides from one to the other.
        val pager = rememberPagerState(initialPage = if (settings.showAllFiles) 1 else 0) { 2 }
        val scope = rememberCoroutineScope()
        // Remembered once the page has come to rest, so saving never interrupts the slide.
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.collect { page ->
                val saved = vm.prefs.settings.value
                if (saved.showAllFiles != (page == 1)) vm.prefs.save(saved.copy(showAllFiles = page == 1))
            }
        }

        // This changes what is shown, so it stays with the title; the rest is in the menu.
        if (query.isBlank()) {
            Row(
                Modifier.padding(start = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Choice("Albums", pager.targetPage == 0) { scope.launch { pager.animateScrollToPage(0) } }
                Choice("All files", pager.targetPage == 1) { scope.launch { pager.animateScrollToPage(1) } }
            }
        }

        @Composable
        fun Page(allPhotos: Boolean) {
            val files = remember(all, allPhotos, query, textHits) {
                when {
                    query.isNotBlank() -> all.filter {
                        it.name.contains(query.trim(), ignoreCase = true) || it.path in textHits
                    }.take(300)
                    allPhotos -> all
                    else -> emptyList()
                }
            }
            val listMode = settings.listView && !allPhotos && query.isBlank()
            val grouped = allPhotos && query.isBlank()
            val rows = remember(files, settings.groupBy, grouped) {
                timeline(files, if (grouped) settings.groupBy else GroupBy.NONE)
            }
            val gridState = rememberLazyGridState()
            // The shortcuts are added above whatever is on screen, so bring them into view.
            LaunchedEffect(receipts.isNotEmpty(), documents.isNotEmpty()) {
                if (gridState.firstVisibleItemIndex <= 2) gridState.scrollToItem(0)
            }
            FastScroll(gridState, rows, grouped, Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(if (listMode) 1 else settings.columns),
                    // Long-press, then slide across pictures to select them all.
                    modifier = Modifier.fillMaxSize()
                        .dragToSelect(gridState, if (grouped) files.map { it.path } else emptyList(), chosen) { chosen = it },
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.message?.let { message ->
                        item(key = "message", span = { GridItemSpan(maxLineSpan) }) {
                            Text(message, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (state.loading) {
                        item(key = "loading", span = { GridItemSpan(maxLineSpan) }) { Text("Loading photos…") }
                    }
                    if (query.isNotBlank() && state.indexTotal > 0) {
                        item(key = "indexing", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Still reading photos for text search: ${state.indexDone} of ${state.indexTotal}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!allPhotos && query.isBlank() && (receipts.isNotEmpty() || documents.isNotEmpty())) {
                        item(key = "smart", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (receipts.isNotEmpty()) {
                                    SmartChip("Receipts", "${receipts.size} photos", Icons.Filled.Receipt, Modifier.weight(1f)) {
                                        vm.open(Route.Grid(Source.Receipts))
                                    }
                                }
                                if (documents.isNotEmpty()) {
                                    SmartChip("Documents", "${documents.size} photos", Icons.Filled.Description, Modifier.weight(1f)) {
                                        vm.open(Route.Grid(Source.Documents))
                                    }
                                }
                            }
                        }
                    }
                    if (!allPhotos && query.isBlank() && (forwards.isNotEmpty() || copies.isNotEmpty())) {
                        item(key = "smart2", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (forwards.isNotEmpty()) {
                                    SmartChip("Forwards", "${forwards.size} · ${formatBytes(forwards.sumOf { it.size })}", Icons.Filled.Forum, Modifier.weight(1f)) {
                                        vm.open(Route.Grid(Source.Forwards))
                                    }
                                }
                                if (copies.isNotEmpty()) {
                                    SmartChip("Copies", "${copies.size} · ${formatBytes(copies.sumOf { it.size })}", Icons.Filled.ContentCopy, Modifier.weight(1f)) {
                                        vm.open(Route.Grid(Source.Copies))
                                    }
                                }
                            }
                        }
                    }
                    if (!allPhotos && query.isBlank() && !cardHidden && freeable >= 50L * 1024 * 1024) {
                        item(key = "cleanup", span = { GridItemSpan(maxLineSpan) }) {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CleaningServices, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Free up ${formatBytes(freeable)}", fontWeight = FontWeight.Bold)
                                        Text(
                                            listOfNotNull(
                                                screenshots.size.takeIf { it > 0 }?.let { "$it screenshots" },
                                                bigVideos.size.takeIf { it > 0 }?.let { "$it large videos" },
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    TextButton(onClick = { vm.open(Route.Clean) }) { Text("Clean up") }
                                    IconButton(onClick = { cardHidden = true }) { Icon(Icons.Filled.Close, "Hide") }
                                }
                            }
                        }
                    }
                    if (!allPhotos || query.isNotBlank()) {
                        items(tiles, key = { "a:${it.key}" }) { tile ->
                            val hold = tile.folder?.let { folder -> { albumMenu = folder } }
                            if (listMode) AlbumRow(tile, hold) { vm.open(tile.route) }
                            else AlbumCell(tile, hold) { vm.open(tile.route) }
                        }
                    }
                    if (files.isNotEmpty()) {
                        if (query.isNotBlank()) {
                            item(key = "files_title", span = { GridItemSpan(maxLineSpan) }) {
                                val byText = files.count { it.path in textHits && !it.name.contains(query.trim(), ignoreCase = true) }
                                Text(
                                    if (byText > 0) "Photos · $byText with this text inside" else "Photos",
                                    style = MaterialTheme.typography.titleMedium,
                                )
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
                                is Timeline.Photo -> {
                                    val item = row.item
                                    val ticked = item.path in chosen
                                    Box(
                                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).semantics {
                                            if (grouped) onLongClick { chosen = chosen + item.path; true }
                                        }.clickable {
                                            when {
                                                selecting -> chosen = if (ticked) chosen - item.path else chosen + item.path
                                                else -> vm.open(Route.Viewer(Source.All, item.path))
                                            }
                                        },
                                    ) {
                                        Thumbnail(item, Modifier.matchParentSize())
                                        if (ticked) {
                                            Box(Modifier.matchParentSize().background(Color(0x66000000)))
                                            Icon(
                                                Icons.Filled.CheckCircle, "Selected", tint = Color.White,
                                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // A search shows albums and photos together, so there is nothing to swipe between.
        if (query.isNotBlank()) {
            Page(allPhotos = false)
        } else {
            HorizontalPager(
                pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1,
                userScrollEnabled = !selecting,
            ) { page ->
                Page(allPhotos = page == 1)
            }
            if (selecting) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        val each = Modifier.weight(1f)
                        Action("Share", Icons.Outlined.Share, each) { share(context, selected) }
                        Action("Favorite", Icons.Outlined.FavoriteBorder, each) {
                            vm.toggleFavorite(paths)
                            chosen = emptySet()
                        }
                        Action("Lock", Icons.Outlined.Lock, each) { confirmLock = true }
                        Action("Delete", Icons.Outlined.Delete, each, DeleteRed) { confirmDelete = true }
                    }
                }
            }
        }
    }
    if (!selecting) {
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

    if (confirmLock) {
        LockDialog(paths.size, onYes = { vm.hide(paths); chosen = emptySet() }, onDismiss = { confirmLock = false })
    }
    if (confirmDelete) {
        val permanent = !settings.useRecycleBin
        ConfirmDialog(
            title = if (permanent) "Delete permanently?" else "Move to recycle bin?",
            text = "${selected.size} item(s), ${formatBytes(selected.sumOf { it.size })}." +
                if (permanent) " This can't be undone." else " You can restore them later.",
            confirm = "Delete",
            onConfirm = { vm.delete(paths); chosen = emptySet() },
            onDismiss = { confirmDelete = false },
        )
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
        CoverDialog(state.folderImages.filter { it.folder == folder }, { vm.setCover(folder, it.path) }) { coverFor = null }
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
