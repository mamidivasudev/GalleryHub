package com.junksweep.app.ui.gallery

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Restore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.gallery.AlbumSort
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.GroupBy
import com.junksweep.app.gallery.MAX_PINNED
import com.junksweep.app.gallery.ResumeMode
import com.junksweep.app.gallery.folderName
import com.junksweep.app.ui.AppLock
import com.junksweep.app.ui.theme.Accent
import com.junksweep.app.ui.theme.Choice
import com.junksweep.app.ui.theme.FolderIcon
import com.junksweep.app.ui.theme.GlassCard
import com.junksweep.app.ui.theme.IconTile
import com.junksweep.app.ui.theme.folderApp

@Composable
fun SettingsScreen(vm: GalleryViewModel) {
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    // The one section that is open; all are closed to begin with.
    var open by rememberSaveable { mutableStateOf("") }
    var resumeMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var nameDialog by remember { mutableStateOf(false) }
    var tabsDialog by remember { mutableStateOf(false) }
    var hiddenList by remember { mutableStateOf(false) }
    val state by vm.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as FragmentActivity
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                activity.contentResolver.openOutputStream(uri)?.use { it.write(vm.backupText().toByteArray()) } != null
            }.getOrDefault(false)
            Toast.makeText(activity, if (ok) "Backup saved" else "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }
    val loadBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                activity.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            }.getOrNull()
            val ok = text != null && vm.restoreBackup(text)
            Toast.makeText(
                activity, if (ok) "Settings restored" else "That is not a Gallery Hub backup", Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun lock(on: Boolean) {
        // Both directions need a fingerprint, so nobody else can switch it off.
        if (!AppLock.isAvailable(activity)) {
            if (on) {
                Toast.makeText(activity, "Set up a screen lock on your phone first", Toast.LENGTH_LONG).show()
            } else {
                vm.prefs.save(settings.copy(appLock = false))
            }
        } else {
            AppLock.authenticate(activity, if (on) "Turn on app lock" else "Turn off app lock") {
                AppLock.unlock()
                vm.prefs.save(vm.prefs.settings.value.copy(appLock = on))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = vm::back),
                Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Customize your gallery experience",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Group(
                "View", "Layout, columns, sorting and bottom bar",
                Icons.Outlined.GridView, open, { open = it },
            ) {
                Setting("Album layout", "Show albums as a grid or list", Icons.Outlined.GridView) {
                    Segmented {
                        Segment("Grid", !settings.listView, Icons.Outlined.GridView) {
                            vm.prefs.save(settings.copy(listView = false))
                        }
                        Segment("List", settings.listView, Icons.AutoMirrored.Outlined.ViewList) {
                            vm.prefs.save(settings.copy(listView = true))
                        }
                    }
                }
                Line()
                Setting("Columns", "Pictures in each row", Icons.Outlined.ViewColumn) {
                    Pills {
                        listOf(3, 4, 5, 6).forEach { count ->
                            Pill("$count", settings.columns == count) {
                                vm.prefs.save(settings.copy(columns = count, listView = false))
                            }
                        }
                    }
                }
                Line()
                Setting("Group by date", "Add headings between photos", Icons.Outlined.CalendarMonth) {
                    Pills {
                        GroupBy.entries.forEach { group ->
                            Pill(group.label, settings.groupBy == group) {
                                vm.prefs.save(settings.copy(groupBy = group))
                            }
                        }
                    }
                }
                Line()
                Setting("Sort albums by", "Order on the home screen", Icons.Outlined.SwapVert, { sortMenu = true }) {
                    Box {
                        Dropdown(settings.sort.label) { sortMenu = true }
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
                Line()
                Toggle(
                    "Show hidden files", "Show photos from hidden folders",
                    Icons.Outlined.VisibilityOff, settings.showHidden, vm::setShowHidden,
                )
                Line()
                Link("Folders in bottom bar", "Choose which folders to show", Icons.Outlined.Folder) {
                    tabsDialog = true
                }
            }
            Group(
                "Albums", "Create albums and manage visibility",
                Icons.Outlined.Folder, open, { open = it },
            ) {
                Link("Create a new album", "Group your photos and videos", Icons.Outlined.Add) { nameDialog = true }
                if (state.hiddenAlbums.isNotEmpty()) {
                    Line()
                    Link(
                        "Hidden albums", "${state.hiddenAlbums.size} hidden. Not the same as Private",
                        Icons.Outlined.VisibilityOff,
                    ) { hiddenList = true }
                }
            }
            Group(
                "Privacy", "App lock and Private folder",
                Icons.Outlined.Lock, open, { open = it },
            ) {
                Toggle(
                    "App lock", "Ask for your fingerprint or screen lock to open this gallery",
                    Icons.Outlined.Shield, settings.appLock, ::lock,
                )
                Line()
                Setting("Open Private with", "Asked first when you tap Private", Icons.Outlined.Fingerprint) {
                    Segmented {
                        Segment("PIN", !settings.fingerFirst) {
                            // Leaving fingerprint asks for it, or anyone could switch and make their own PIN.
                            if (settings.fingerFirst && AppLock.hasBiometric(activity)) {
                                AppLock.authenticateBiometric(activity, "Open Private with PIN", negative = "Cancel") {
                                    vm.prefs.save(vm.prefs.settings.value.copy(fingerFirst = false))
                                }
                            } else {
                                vm.prefs.save(settings.copy(fingerFirst = false))
                            }
                        }
                        Segment("Fingerprint", settings.fingerFirst) {
                            if (AppLock.hasBiometric(activity)) {
                                vm.prefs.save(settings.copy(fingerFirst = true))
                            } else {
                                Toast.makeText(activity, "Add a fingerprint in your phone's settings first", Toast.LENGTH_LONG)
                                    .show()
                            }
                        }
                    }
                }
            }
            Group(
                "Videos", "Autoplay and resume playback",
                Icons.Outlined.PlayArrow, open, { open = it },
            ) {
                Toggle(
                    "Play instantly", "Videos play when opened, without tapping Play",
                    Icons.Outlined.PlayCircle, settings.playInstantly,
                ) { vm.prefs.save(settings.copy(playInstantly = it)) }
                Line()
                Setting("Resume playback", "Continue where you left off", Icons.Outlined.Replay, { resumeMenu = true }) {
                    Box {
                        Dropdown(settings.resume.label) { resumeMenu = true }
                        DropdownMenu(resumeMenu, { resumeMenu = false }) {
                            ResumeMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        resumeMenu = false
                                        vm.prefs.save(settings.copy(resume = mode))
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Group(
                "General", "Recycle bin, theme and app tutorial",
                Icons.Outlined.Settings, open, { open = it },
            ) {
                Toggle(
                    "Recycle bin", "Move deleted photos here instead of deleting them for good",
                    Icons.Outlined.Delete, settings.useRecycleBin,
                ) { vm.prefs.save(settings.copy(useRecycleBin = it)) }
                Line()
                Toggle(
                    "Search text in photos", "Read the words in photos on this phone, so the search finds them",
                    Icons.Outlined.ImageSearch, settings.searchText, vm::setSearchText,
                )
                Line()
                Setting("Appearance", "Choose your preferred theme", Icons.Outlined.Palette) {
                    // Dark is how the app starts, until something else is picked.
                    val light = !settings.followSystem && settings.darkMode == false
                    val dark = !settings.followSystem && !light
                    Segmented {
                        Segment("Light", light, Icons.Outlined.LightMode) {
                            vm.prefs.save(settings.copy(darkMode = false, followSystem = false))
                        }
                        Segment("Dark", dark, Icons.Outlined.DarkMode) {
                            vm.prefs.save(settings.copy(darkMode = true, followSystem = false))
                        }
                        Segment("System", settings.followSystem, Icons.Outlined.Computer) {
                            vm.prefs.save(settings.copy(followSystem = true))
                        }
                    }
                }
                Line()
                Link("App tutorial", "Learn about features and tips", Icons.Outlined.PlayCircle) {
                    vm.prefs.save(settings.copy(demoSeen = false))
                }
                Line()
                Link("Back up settings", "Save favorites, pinned tabs and choices to a file", Icons.Outlined.Backup) {
                    saveBackup.launch("gallery-hub-backup.json")
                }
                Line()
                Link("Restore settings", "Load a backup made on this or another phone", Icons.Outlined.Restore) {
                    loadBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (tabsDialog) FolderTabsDialog(vm) { tabsDialog = false }
    if (nameDialog) {
        NameDialog("Create a new album", { name ->
            val made = vm.createAlbum(name)
            Toast.makeText(activity, if (made) "Album created" else "That name can't be used", Toast.LENGTH_SHORT).show()
        }) { nameDialog = false }
    }
    if (hiddenList) {
        ChoiceDialog(
            "Tap an album to show it",
            state.hiddenAlbums.sorted(),
            { "${folderName(it)}  (${placeOf(it)})" },
            { vm.setAlbumHidden(it, false) },
        ) { hiddenList = false }
    }
}

/** A heading that opens and closes the list under it. */
@Composable
private fun SectionTitle(title: String, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        Icon(
            if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            if (open) "Close" else "Open",
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Chooses the folders that get their own tab in the bottom bar. */
@Composable
fun FolderTabsDialog(vm: GalleryViewModel, onClose: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    // Every folder, including ones with only videos, and any chosen one that has since gone.
    val folders = remember(state.items, state.createdAlbums, settings.pinned) {
        (state.albums(AlbumSort.NAME).map { it.path } + settings.pinned.filter { defaultTab(it) == null }).distinct()
    }
    var chosen by remember { mutableStateOf(settings.pinned) }
    // A folder ticked when all the places were taken, waiting to hear which one it replaces.
    var extra by remember { mutableStateOf<String?>(null) }
    // Both lists start closed; a tap on the title opens or closes it.
    var selectedOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var foldersOpen by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = { onClose() }) {
        GlassCard(Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
            Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Outlined.Folder, Accent.Teal, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Choose up to $MAX_PINNED tabs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "To show in the bottom bar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onClose() }) { Icon(Icons.Filled.Close, "Close") }
                }
                // The chosen tabs, in bottom-bar order. Tap the title to see them; tap one to take it out.
                SectionTitle("Selected:  ${chosen.size} / $MAX_PINNED", selectedOpen) { selectedOpen = !selectedOpen }
                if (selectedOpen) {
                    chosen.forEach { key ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .clickable { chosen = chosen - key }.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tabName(key), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.Close, "Take out", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (chosen.isEmpty()) {
                        Text("Nothing chosen yet", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                    }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "defaults_title") {
                        SectionTitle("From the menu", menuOpen) { menuOpen = !menuOpen }
                    }
                    items(if (menuOpen) DefaultTabs else emptyList(), key = { it.key }) { tab ->
                        val ticked = tab.key in chosen
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .toggleable(ticked) {
                                        when {
                                            !it -> chosen = chosen - tab.key
                                            chosen.size < MAX_PINNED -> chosen = chosen + tab.key
                                            else -> extra = tab.key
                                        }
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(52.dp, 42.dp).clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    Alignment.Center,
                                ) { Icon(tab.icon, null, tint = MaterialTheme.colorScheme.primary) }
                                Spacer(Modifier.width(12.dp))
                                Text(tab.label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Checkbox(ticked, onCheckedChange = null)
                            }
                        }
                    }
                    item(key = "folders_title") {
                        SectionTitle("Folders", foldersOpen) { foldersOpen = !foldersOpen }
                    }
                    items(if (foldersOpen) folders else emptyList(), key = { it }) { path ->
                        val ticked = path in chosen
                        val name = folderName(path)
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
                    OutlinedButton(onClick = { onClose() }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            vm.prefs.save(settings.copy(pinned = chosen))
                            onClose()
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
                    Text("Which one should \"${tabName(added)}\" replace?")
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
                                if (defaultTab(old) != null) tabName(old) else "${folderName(old)}  (${placeOf(old)})",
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

@Composable
private fun Line() =
    HorizontalDivider(Modifier.padding(horizontal = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** A card with a heading that shows its settings when tapped. Opening one closes the others. */
@Composable
private fun Group(
    title: String,
    summary: String,
    icon: ImageVector,
    open: String,
    onOpen: (String) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val expanded = open == title
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainer.copy(alpha = 0.85f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(if (expanded) "" else title) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(colors.primaryContainer),
                    Alignment.Center,
                ) { Icon(icon, null, tint = colors.onPrimaryContainer) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    if (expanded) "Close" else "Open",
                    tint = colors.primary,
                )
            }
            if (expanded) {
                Line()
                content()
            }
        }
    }
}

/**
 * An icon, a title and a line of explanation, with a control on the right. When the screen is too
 * narrow for both, the control moves underneath.
 */
@Composable
private fun Setting(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: (() -> Unit)? = null,
    control: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box(Modifier.size(44.dp), Alignment.Center) { Icon(icon, null, Modifier.size(24.dp)) }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box { control() }
        },
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) { (iconPart, textPart, controlPart), constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val mark = iconPart.measure(loose)
        val start = mark.width + 12.dp.roundToPx()
        val end = controlPart.measure(loose)
        val room = width - start - end.width - 8.dp.roundToPx()
        // Beside the text as long as that keeps a readable width.
        val beside = room >= minOf(textPart.maxIntrinsicWidth(constraints.maxHeight), 110.dp.roundToPx())
        val text = textPart.measure(loose.copy(maxWidth = if (beside) room else width - start))
        val top = maxOf(mark.height, text.height)
        val height = if (beside) maxOf(top, end.height) else top + 8.dp.roundToPx() + end.height
        layout(width, height) {
            val middle = if (beside) height else top
            mark.placeRelative(0, (middle - mark.height) / 2)
            text.placeRelative(start, (middle - text.height) / 2)
            if (beside) {
                end.placeRelative(width - end.width, (height - end.height) / 2)
            } else {
                // Lined up with the text, or using the whole width if it is too long for that.
                end.placeRelative(if (start + end.width <= width) start else 0, height - end.height)
            }
        }
    }
}

/** A setting that opens something else. */
@Composable
private fun Link(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Setting(title, subtitle, icon, onClick) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}

@Composable
private fun Toggle(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Setting(title, subtitle, icon, { onChange(!checked) }) { Switch(checked, onChange) }
}

/** Buttons joined together, one of them chosen. */
@Composable
private fun Segmented(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            // Very large font sizes can make them wider than the screen.
            .horizontalScroll(rememberScrollState()),
    ) { content() }
}

@Composable
private fun Segment(label: String, selected: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimary else colors.onSurface
    Row(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.primary else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, tint = content, modifier = Modifier.size(16.dp)) }
        Text(label, color = content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Pills(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.clip(shape)
            .background(if (selected) colors.primary else Color.Transparent)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .widthIn(min = 34.dp)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) colors.onPrimary else colors.onSurface,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** The current choice and an arrow; tapping it lists the others. */
@Composable
private fun Dropdown(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp))
    }
}
