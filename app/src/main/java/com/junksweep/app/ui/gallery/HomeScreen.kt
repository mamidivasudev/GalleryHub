package com.junksweep.app.ui.gallery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import com.junksweep.app.gallery.folderName
import com.junksweep.app.ui.theme.Leaf
import com.junksweep.app.ui.theme.IconTile
import com.junksweep.app.ui.theme.GlassCard
import com.junksweep.app.ui.theme.Choice
import com.junksweep.app.ui.theme.Accent
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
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

    val albums = remember(state.items, state.dotFiles, state.createdAlbums, state.hiddenAlbums, settings.sort) {
        state.albums(settings.sort, state.folderImages).filterNot { it.path in state.hiddenAlbums }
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

    Column(Modifier.fillMaxSize()) {
        // The title stays put, clear of the status bar; only the pictures scroll.
        Box(Modifier.fillMaxWidth()) {
            Leaf(Modifier.align(Alignment.TopCenter).padding(start = 90.dp).size(96.dp, 56.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GalleryLogo(Modifier.size(40.dp))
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
                Choice("All photos", pager.targetPage == 1) { scope.launch { pager.animateScrollToPage(1) } }
            }
        }

        @Composable
        fun Page(allPhotos: Boolean) {
            val files = remember(all, allPhotos, query) {
                when {
                    query.isNotBlank() -> all.filter { it.name.contains(query.trim(), ignoreCase = true) }.take(300)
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
            FastScroll(gridState, rows, grouped, Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(if (listMode) 1 else settings.columns),
                    modifier = Modifier.fillMaxSize(),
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
        }

        // A search shows albums and photos together, so there is nothing to swipe between.
        if (query.isNotBlank()) {
            Page(allPhotos = false)
        } else {
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                Page(allPhotos = page == 1)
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
        CoverDialog(state.folderImages.filter { it.folder == folder }, { vm.setCover(folder, it.path) }) { coverFor = null }
    }
}

/** The app's mark: a little landscape with a sun, on a bright tile. */
@Composable
private fun GalleryLogo(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(w * 0.28f)
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF7C4DFF), Color(0xFFFF4D8D), Color(0xFFFFA23A))),
            cornerRadius = corner,
        )
        // The photo inside the frame: sky, sun and two hills.
        val inset = w * 0.16f
        val frame = Path().apply {
            addRoundRect(RoundRect(inset, inset, w - inset, h - inset, CornerRadius(w * 0.12f)))
        }
        clipPath(frame) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF4FC3F7), Color(0xFFB3E5FC))))
            drawCircle(Color(0xFFFFD600), radius = w * 0.1f, center = Offset(w * 0.64f, h * 0.36f))
            val back = Path().apply {
                moveTo(w * 0.32f, h)
                lineTo(w * 0.66f, h * 0.5f)
                lineTo(w, h)
                close()
            }
            drawPath(back, Color(0xFF2E7D32))
            val front = Path().apply {
                moveTo(0f, h)
                lineTo(w * 0.36f, h * 0.44f)
                lineTo(w * 0.72f, h)
                close()
            }
            drawPath(front, Color(0xFF66BB6A))
        }
        drawPath(frame, Color.White, style = Stroke(width = w * 0.05f))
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
