package com.junksweep.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import com.junksweep.app.ui.theme.Accent
import com.junksweep.app.ui.theme.tileBrush
import com.junksweep.app.gallery.folderName
import com.junksweep.app.ui.theme.BottomBar
import com.junksweep.app.ui.theme.BarEntry
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.outlined.Folder
import com.junksweep.app.gallery.Source
import java.io.File
import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.junksweep.app.MainViewModel
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.MAX_PINNED
import com.junksweep.app.ui.gallery.defaultTab
import com.junksweep.app.ui.gallery.tabName
import com.junksweep.app.gallery.Route
import com.junksweep.app.ui.gallery.FolderTabsDialog
import com.junksweep.app.ui.gallery.GalleryTab
import com.junksweep.app.util.Permissions

@Composable
fun JunkSweepApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    var hasStorage by remember { mutableStateOf(Permissions.hasStorageAccess(context)) }

    // Re-check when the user comes back from the Settings screen.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasStorage = Permissions.hasStorageAccess(context)
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasStorage = Permissions.hasStorageAccess(context)
        val activity = context as? Activity
        if (!hasStorage && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(
                activity, Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        ) {
            // Permanently denied: the system dialog no longer appears, so open app settings.
            Permissions.openAppSettings(context, context.packageName)
        }
    }

    if (!hasStorage) {
        PermissionScreen(onGrant = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Permissions.openAllFilesAccess(context)
            } else {
                legacyPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    )
                )
            }
        })
    } else {
        var tab by rememberSaveable { mutableIntStateOf(0) }
        val gallery: GalleryViewModel = viewModel()
        val galleryStack by gallery.stack.collectAsStateWithLifecycle()
        val settings by gallery.prefs.settings.collectAsStateWithLifecycle()
        // Tabs: 0 images, 1 cleaner (opened from the Clean shortcut), 2 videos, 3 favorites,
        // and from 4 up the folders chosen for the bottom bar.
        fun rootOf(tab: Int): Route? = when (tab) {
            0 -> Route.Home
            2 -> Route.Grid(Source.Videos)
            3 -> Route.Grid(Source.Favorites)
            SMART_TAB -> Route.Smart
            else -> settings.pinned.getOrNull(tab - 4)?.let { key ->
                defaultTab(key)?.route ?: Route.Grid(Source.Pinned(key))
            }
        }
        val inGallery = rootOf(tab) != null
        LaunchedEffect(tab, settings.pinned) {
            val root = rootOf(tab)
            if (root != null) gallery.show(root) else if (tab >= 4) tab = 0
        }
        var menuOpen by remember { mutableStateOf(false) }
        var choosingTabs by rememberSaveable { mutableStateOf(false) }
        fun select(next: Int) {
            menuOpen = false
            rootOf(next)?.let(gallery::show)
            tab = next
        }
        fun open(route: Route) {
            // The cleaner is not part of the gallery, so go back to the gallery first.
            if (!inGallery) select(0)
            menuOpen = false
            gallery.open(route)
        }
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                // Gallery sub-screens use the whole display.
                if (inGallery && galleryStack.size > 1) return@Scaffold
                BottomBar(
                    buildList {
                        add(BarEntry("Photos", Icons.Outlined.PhotoLibrary, tab == 0, color = Color(0xFF3B82F6)) { select(0) })
                        add(BarEntry("Videos", Icons.Outlined.VideoLibrary, tab == 2, color = Color(0xFFEF4444)) { select(2) })
                        settings.pinned.take(MAX_PINNED).forEachIndexed { index, path ->
                            // A green dot marks the tabs you chose yourself.
                            add(
                                BarEntry(tabName(path), defaultTab(path)?.icon ?: Icons.Outlined.Folder, tab == 4 + index, Color(0xFF22C55E), if (path == "@bin") Color(0xFFF97316) else null) {
                                    select(4 + index)
                                }
                            )
                        }
                        add(BarEntry("Smart", Icons.Outlined.AutoAwesome, tab == SMART_TAB, color = Color(0xFF8B5CF6)) { select(SMART_TAB) })
                        // Favorites is inside the menu, so this stays lit while looking at them.
                        add(
                            BarEntry("Menu", if (menuOpen) Icons.Filled.Close else Icons.Filled.Menu, menuOpen || tab == 3, color = Color(0xFFEC4899)) {
                                menuOpen = !menuOpen
                            }
                        )
                    },
                    // Holding any tab is a shortcut to choosing the folders shown here.
                    onHold = { menuOpen = false; choosingTabs = true },
                )
            }
        ) { padding ->
            val viewing = inGallery && galleryStack.last().let { it is Route.Viewer || it is Route.Editor || it is Route.Trim }
            Box(Modifier.fillMaxSize().padding(if (viewing) PaddingValues(0.dp) else padding)) {
                if (inGallery) {
                    GalleryTab(gallery, onRemoveJunk = { tab = 1; vm.scan() })
                } else {
                    // Back returns to the Clean screen it was opened from. The cleaner's own handler wins.
                    BackHandler { select(0) }
                    CleanerScreen(vm)
                }
                // Favorites has no tab of its own to leave by, so Back goes to the photos.
                BackHandler(enabled = tab == 3 && galleryStack.size == 1) { select(0) }
                if (menuOpen) {
                    BackHandler { menuOpen = false }
                    // Tapping anywhere else closes the menu.
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                            .pointerInput(Unit) { detectTapGestures { menuOpen = false } },
                    )
                    Column(
                        Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        // Favorites is at the bottom, nearest the thumb.
                        MenuEntry("Settings", Icons.Filled.Settings, Accent.Pink) { open(Route.Settings) }
                        if ("@bin" !in settings.pinned) {
                            MenuEntry("Bin", Icons.Outlined.Delete, Accent.Green) { open(Route.Grid(Source.Trash)) }
                        }
                        if ("@recent" !in settings.pinned) {
                            MenuEntry("Recent", Icons.Filled.History, Accent.Amber) { open(Route.Grid(Source.Recent)) }
                        }
                        if ("@private" !in settings.pinned) {
                            MenuEntry("Private", Icons.Filled.Lock, Accent.Purple) { open(Route.Lock) }
                        }
                        MenuEntry("Clean", Icons.Filled.CleaningServices, Accent.Teal) { open(Route.Clean) }
                        if ("@favorites" !in settings.pinned) {
                            MenuEntry("Favorites", Icons.Filled.Favorite, Accent.Red) { select(3) }
                        }
                    }
                }
            }
        }
        if (choosingTabs) FolderTabsDialog(gallery) { choosingTabs = false }
        if (!settings.demoSeen) {
            Demo { gallery.prefs.save(gallery.prefs.settings.value.copy(demoSeen = true)) }
        }
        }
    }
}

/** The number of the Smart tab; the numbers from 4 up are the folders chosen for the bar. */
private const val SMART_TAB = 100

/** One choice in the menu: its name, then its icon in a circle. */
@Composable
private fun MenuEntry(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.size(44.dp).background(tileBrush(color), CircleShape), Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
