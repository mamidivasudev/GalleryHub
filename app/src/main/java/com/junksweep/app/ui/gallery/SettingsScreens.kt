package com.junksweep.app.ui.gallery

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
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
import com.junksweep.app.ui.theme.OptionRow
import com.junksweep.app.ui.theme.folderApp
import java.io.File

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
        Box(Modifier.fillMaxWidth()) {
            Icon(
                Icons.Outlined.Settings,
                null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(64.dp),
            )
            Column {
                TopRow("Settings", vm::back)
                Text(
                    "View, albums, privacy and more",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 56.dp, bottom = 8.dp),
                )
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Group(
                "View", "Grid or list, columns, date groups, sorting",
                Icons.Outlined.GridView, Accent.Amber, open, { open = it },
            ) {
                OptionRow("Albums shown as", "A grid of pictures, or a list", Icons.Outlined.GridView, Accent.Amber, trailing = {})
                ChoiceRow {
                    Choice("Grid", !settings.listView, Icons.Outlined.GridView) {
                        vm.prefs.save(settings.copy(listView = false))
                    }
                    Choice("List", settings.listView, Icons.AutoMirrored.Outlined.ViewList) {
                        vm.prefs.save(settings.copy(listView = true))
                    }
                }
                Line()
                OptionRow("Columns", "Pictures in each row", Icons.Outlined.ViewColumn, Accent.Purple, trailing = {})
                ChoiceRow {
                    listOf(3, 4, 5, 6).forEach { count ->
                        Choice("$count", selected = settings.columns == count) {
                            vm.prefs.save(settings.copy(columns = count, listView = false))
                        }
                    }
                }
                Line()
                OptionRow("Group by date", "Headings between photos", Icons.Outlined.CalendarMonth, Accent.Teal, trailing = {})
                ChoiceRow {
                    GroupBy.entries.forEach { group ->
                        Choice(group.label, selected = settings.groupBy == group) {
                            vm.prefs.save(settings.copy(groupBy = group))
                        }
                    }
                }
                Line()
                OptionRow("Sort albums by", "Order on the home screen", Icons.Outlined.SwapVert, Accent.Blue, { sortMenu = true }) {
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
                Line()
                Toggle(
                    "Show hidden files", "Photos in hidden folders appear in Albums and Videos",
                    Icons.Outlined.Visibility, Accent.Red, settings.showHidden, vm::setShowHidden,
                )
            }
            Group(
                "Albums", "New album, bottom bar folders, hidden albums",
                Icons.Outlined.Collections, Accent.Green, open, { open = it },
            ) {
                OptionRow("Create a new album", "Group your photos and videos", Icons.Outlined.Add, Accent.Green, {
                    nameDialog = true
                })
                Line()
                OptionRow("Folders in bottom bar", "Choose which folders to show", Icons.Outlined.Folder, Accent.Amber, {
                    tabsDialog = true
                })
                if (state.hiddenAlbums.isNotEmpty()) {
                    Line()
                    OptionRow(
                        "Hidden albums", "${state.hiddenAlbums.size} hidden. Not the same as Private",
                        Icons.Outlined.VisibilityOff, Accent.Purple, { hiddenList = true },
                    )
                }
            }
            Group(
                "Privacy", "App lock and the Private folder",
                Icons.Outlined.Shield, Accent.Purple, open, { open = it },
            ) {
                Toggle(
                    "App lock", "Ask for your fingerprint or screen lock to open this gallery",
                    Icons.Outlined.Lock, Accent.Purple, settings.appLock, ::lock,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OptionRow(
                    "Open Private with", "Asked first when you tap Private",
                    Icons.Outlined.Fingerprint, Accent.Teal, trailing = {},
                )
                // The choices sit under the title, as there is no room beside it.
                Row(
                    Modifier.padding(start = 72.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Choice("PIN", !settings.fingerFirst) {
                        // Leaving fingerprint asks for it, or anyone could switch and make their own PIN.
                        if (settings.fingerFirst && AppLock.hasBiometric(activity)) {
                            AppLock.authenticateBiometric(activity, "Open Private with PIN", negative = "Cancel") {
                                vm.prefs.save(vm.prefs.settings.value.copy(fingerFirst = false))
                            }
                        } else {
                            vm.prefs.save(settings.copy(fingerFirst = false))
                        }
                    }
                    Choice("Fingerprint", settings.fingerFirst) {
                        if (AppLock.hasBiometric(activity)) {
                            vm.prefs.save(settings.copy(fingerFirst = true))
                        } else {
                            Toast.makeText(activity, "Add a fingerprint in your phone's settings first", Toast.LENGTH_LONG)
                                .show()
                        }
                    }
                }
            }
            Group(
                "Videos", "Autoplay and resume",
                Icons.Outlined.PlayCircle, Accent.Blue, open, { open = it },
            ) {
                Toggle(
                    "Play instantly", "Videos play when opened, without tapping Play",
                    Icons.Outlined.PlayArrow, Accent.Blue, settings.playInstantly,
                ) { vm.prefs.save(settings.copy(playInstantly = it)) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OptionRow(
                    "Resume playback", "Continue where you left off",
                    Icons.Outlined.Replay, Accent.Purple, { resumeMenu = true },
                ) {
                    Box {
                        Choice(settings.resume.label + "  ▾", selected = false) { resumeMenu = true }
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
                "General", "Recycle bin, dark mode and the demo",
                Icons.Outlined.Settings, Accent.Teal, open, { open = it },
            ) {
                Toggle(
                    "Move to recycle bin instead of permanently deleting",
                    "Deleted photos can be restored until you empty the bin",
                    Icons.Outlined.Delete, Accent.Amber, settings.useRecycleBin,
                ) { vm.prefs.save(settings.copy(useRecycleBin = it)) }
                Line()
                Toggle(
                    "Dark mode", "Use a dark theme for a comfortable view",
                    Icons.Outlined.DarkMode, Accent.Blue, settings.darkMode ?: true,
                ) { vm.prefs.save(settings.copy(darkMode = it)) }
                Line()
                OptionRow("Watch the demo", "What you can do in the app", Icons.Outlined.PlayCircle, Accent.Purple, {
                    vm.prefs.save(settings.copy(demoSeen = false))
                })
            }
            Spacer(Modifier.height(16.dp))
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
                                Choice("${folderName(path)}  ✕", selected = true) { chosen = chosen - path }
                            }
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(folders, key = { it }) { path ->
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
                        Text("Which one should \"${folderName(added)}\" replace?")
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
                                    "${folderName(old)}  (${placeOf(old)})",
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

/** Choices sit under their title, as there is no room beside it. */
@Composable
private fun ChoiceRow(content: @Composable () -> Unit) {
    Row(Modifier.padding(start = 72.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}

@Composable
private fun Line() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** A heading that shows its settings when tapped. Opening one closes the others. */
@Composable
private fun Group(
    title: String,
    summary: String,
    icon: ImageVector,
    color: Color,
    open: String,
    onOpen: (String) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val expanded = open == title
    val toggle = { onOpen(if (expanded) "" else title) }
    GlassCard(Modifier.fillMaxWidth().animateContentSize()) {
        OptionRow(title, summary, icon, color, toggle) {
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                if (expanded) "Close" else "Open",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        if (expanded) {
            Line()
            // Set in from the heading, so they read as belonging to it.
            Column(Modifier.padding(start = 24.dp), content = content)
        }
    }
}

@Composable
private fun Toggle(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    OptionRow(title, subtitle, icon, color, { onChange(!checked) }) { Switch(checked, onChange) }
}
