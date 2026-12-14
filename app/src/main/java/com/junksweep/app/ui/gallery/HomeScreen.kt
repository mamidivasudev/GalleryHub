package com.junksweep.app.ui.gallery

import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.horizontalScroll
import com.junksweep.app.ui.theme.tileBrush
import com.junksweep.app.ui.theme.folderApp
import com.junksweep.app.ui.theme.OptionRow
import com.junksweep.app.ui.theme.Leaf
import com.junksweep.app.ui.theme.IconTile
import com.junksweep.app.ui.theme.GlassCard
import com.junksweep.app.ui.theme.FolderIcon
import com.junksweep.app.ui.theme.Choice
import com.junksweep.app.ui.theme.Accent
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import com.junksweep.app.gallery.MAX_PINNED
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.junksweep.app.gallery.AlbumSort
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
    var menu by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    var nameDialog by remember { mutableStateOf(false) }
    var tabsDialog by remember { mutableStateOf(false) }

    val albums = remember(state.items, state.createdAlbums, state.hiddenAlbums, settings.sort) {
        state.albums(settings.sort, state.images).filterNot { it.path in state.hiddenAlbums }
    }
    val all = remember(state.items, state.hiddenAlbums) { state.itemsFor(Source.All) }
    // The album that was long-pressed, and the one a cover is being chosen for.
    var albumMenu by remember { mutableStateOf<String?>(null) }
    var coverFor by remember { mutableStateOf<String?>(null) }
    var hiddenList by remember { mutableStateOf(false) }
    val favorites = state.itemsFor(Source.Favorites)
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
        add(Tile("bin", "Recycle bin", state.trash.size, null, Icons.Outlined.Delete, Route.Grid(Source.Trash)))
        add(Tile("fav", "Favorites", favorites.size, favorites.firstOrNull(), Icons.Filled.Favorite, Route.Grid(Source.Favorites)))
    }.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }

    val files = when {
        query.isNotBlank() -> all.filter { it.name.contains(query.trim(), ignoreCase = true) }.take(300)
        settings.showAllFiles -> all
        else -> emptyList()
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth()) {
            Leaf(Modifier.align(Alignment.TopCenter).padding(start = 90.dp).size(96.dp, 56.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(Icons.Filled.Image, Accent.Teal, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                // Tapping the title switches between albums and all files.
                Column(
                    Modifier.weight(1f)
                        .clickable { vm.prefs.save(settings.copy(showAllFiles = !settings.showAllFiles)) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (settings.showAllFiles) "All files" else "Gallery Hub",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Icon(
                            Icons.Filled.ArrowDropDown,
                            "Switch between albums and all files",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                IconButton(onClick = { vm.open(Route.Settings) }) { Icon(Icons.Outlined.Settings, "Settings") }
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

        // The shortcuts and the heading stay put; only what is under them scrolls.
        if (query.isBlank()) {
            // The five share the width, so all of them show without scrolling.
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val each = Modifier.weight(1f)
                Shortcut("Clean", Icons.Filled.CleaningServices, Accent.Teal, each) { vm.open(Route.Clean) }
                Shortcut("Private", Icons.Filled.Lock, Accent.Purple, each) { vm.open(Route.Lock) }
                Shortcut("Recent", Icons.Filled.History, Accent.Amber, each) { vm.open(Route.Grid(Source.Recent)) }
                Shortcut("Bin", Icons.Outlined.Delete, Accent.Green, each) { vm.open(Route.Grid(Source.Trash)) }
                Shortcut("Options", Icons.Filled.Tune, Accent.Pink, each) { menu = true }
            }
            Text(
                if (settings.showAllFiles) "Photos" else "Albums",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
            )
        }

        val listMode = settings.listView && !settings.showAllFiles && query.isBlank()
        val grouped = settings.showAllFiles && query.isBlank()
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
    }

    albumMenu?.let { folder ->
        ChoiceDialog(
            File(folder).name,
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
                        Toast.makeText(context, "Hidden. Bring it back from Options.", Toast.LENGTH_SHORT).show()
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
    if (hiddenList) {
        ChoiceDialog(
            "Tap an album to show it",
            state.hiddenAlbums.sorted(),
            { "${File(it).name}  (${placeOf(it)})" },
            { vm.setAlbumHidden(it, false) },
        ) { hiddenList = false }
    }

    if (menu) {
        // Open fully, otherwise the last rows sit below the screen.
        ModalBottomSheet(
            onDismissRequest = { menu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            // The title stays put; only the options under it scroll.
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Gallery Options", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Manage view, files and albums",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { menu = false }) { Icon(Icons.Filled.Close, "Close") }
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        val toggle = { vm.prefs.save(settings.copy(showAllFiles = !settings.showAllFiles)) }
                        OptionRow("Display all files", "Every photo in one list", Icons.Outlined.Collections, Accent.Teal, toggle) {
                            Switch(settings.showAllFiles, { toggle() })
                        }
                    }
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Sort by", "Arrange your albums", Icons.Outlined.SwapVert, Accent.Blue, { sortMenu = true }) {
                            Box {
                                Choice(settings.sort.label + "  ▾", selected = false) { sortMenu = true }
                                DropdownMenu(sortMenu, { sortMenu = false }) {
                                    AlbumSort.entries.forEach { sort ->
                                        DropdownMenuItem(
                                            text = { Text(sort.label) },
                                            onClick = {
                                                sortMenu = false
                                                vm.prefs.save(settings.copy(sort = sort))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Group by date", "Headings between photos", Icons.Outlined.CalendarMonth, Accent.Teal, trailing = {})
                        Row(
                            Modifier.padding(start = 72.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GroupBy.entries.forEach { group ->
                                Choice(group.label, selected = settings.groupBy == group) {
                                    vm.prefs.save(settings.copy(groupBy = group))
                                }
                            }
                        }
                    }
                    if (state.hiddenAlbums.isNotEmpty()) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            OptionRow(
                                "Hidden albums", "${state.hiddenAlbums.size} hidden. Not the same as Private",
                                Icons.Outlined.VisibilityOff, Accent.Purple,
                                {
                                    menu = false
                                    hiddenList = true
                                },
                            )
                        }
                    }
                    // The choices sit under the title, as there is no room beside it.
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Displayed columns", "Items per row", Icons.Outlined.ViewColumn, Accent.Purple, trailing = {})
                        Row(
                            Modifier.padding(start = 72.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(3, 4, 5, 6).forEach { count ->
                                Choice("$count", selected = settings.columns == count) {
                                    vm.prefs.save(settings.copy(columns = count, listView = false))
                                }
                            }
                        }
                    }
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Change view mode", "How albums are shown", Icons.Outlined.GridView, Accent.Amber, trailing = {})
                        Row(
                            Modifier.padding(start = 72.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Choice("Grid", !settings.listView, Icons.Outlined.GridView) {
                                vm.prefs.save(settings.copy(listView = false))
                            }
                            Choice("List", settings.listView, Icons.AutoMirrored.Outlined.ViewList) {
                                vm.prefs.save(settings.copy(listView = true))
                            }
                        }
                    }
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Recycle bin", "View and restore deleted files", Icons.Outlined.Delete, Accent.Red, {
                            menu = false
                            vm.open(Route.Grid(Source.Trash))
                        })
                    }
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Folders in bottom bar", "Choose which folders to show", Icons.Outlined.Folder, Accent.Amber, {
                            menu = false
                            tabsDialog = true
                        })
                    }
                    GlassCard(Modifier.fillMaxWidth()) {
                        OptionRow("Create a new album", "Group your photos and videos", Icons.Outlined.Add, Accent.Green, {
                            menu = false
                            nameDialog = true
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
    if (tabsDialog) {
        // Every folder, including ones with only videos, and any chosen one that has since gone.
        val folders = remember(state.items, state.createdAlbums, settings.pinned) {
            (state.albums(AlbumSort.NAME).map { it.path } + settings.pinned).distinct()
        }
        var chosen by remember { mutableStateOf(settings.pinned) }
        // A folder ticked when all the places were taken, waiting to hear which one it replaces.
        var extra by remember { mutableStateOf<String?>(null) }
        Dialog(onDismissRequest = { tabsDialog = false }) {
            GlassCard(Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
                Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Outlined.Folder, Accent.Teal, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Choose up to $MAX_PINNED folders",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "To show in the bottom bar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { tabsDialog = false }) { Icon(Icons.Filled.Close, "Close") }
                    }
                    Text(
                        "Selected:  ${chosen.size} / $MAX_PINNED",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                    )
                    // The chosen folders, in bottom-bar order. Tap one to take it out.
                    if (chosen.isNotEmpty()) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            chosen.forEach { path ->
                                Choice("${File(path).name}  ✕", selected = true) { chosen = chosen - path }
                            }
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(folders, key = { it }) { path ->
                            val ticked = path in chosen
                            val name = File(path).name
                            val inside = state.items.filter { it.folder == path }
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .toggleable(ticked) {
                                            when {
                                                !it -> chosen = chosen - path
                                                chosen.size < MAX_PINNED -> chosen = chosen + path
                                                else -> extra = path
                                            }
                                        }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val picture = Modifier.size(52.dp, 42.dp).clip(RoundedCornerShape(10.dp))
                                    val cover = inside.firstOrNull()
                                    if (cover != null && folderApp(name) == null) {
                                        Thumbnail(cover, picture)
                                    } else {
                                        Box(
                                            picture.background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            Alignment.Center,
                                        ) { FolderIcon(name, Modifier.size(28.dp)) }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${inside.size} item(s) · ${placeOf(path)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Checkbox(ticked, onCheckedChange = null)
                                }
                            }
                        }
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { tabsDialog = false }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                        Button(
                            onClick = {
                                vm.prefs.save(settings.copy(pinned = chosen))
                                tabsDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("✓  OK") }
                    }
                }
            }
        }
        extra?.let { added ->
            AlertDialog(
                onDismissRequest = { extra = null },
                title = { Text("Already $MAX_PINNED selected") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Which one should \"${File(added).name}\" replace?")
                        chosen.forEach { old ->
                            OutlinedButton(
                                onClick = {
                                    // Takes the same place in the bar as the one it replaces.
                                    chosen = chosen.map { if (it == old) added else it }
                                    extra = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "${File(old).name}  (${placeOf(old)})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { extra = null }) { Text("Keep as it is") } },
            )
        }
    }
    if (nameDialog) {
        NameDialog("Create a new album", { name ->
            if (!vm.createAlbum(name)) Toast.makeText(context, "That name can't be used", Toast.LENGTH_SHORT).show()
        }) { nameDialog = false }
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
