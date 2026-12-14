package com.junksweep.app.ui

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
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import com.junksweep.app.gallery.Route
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
            else -> settings.pinned.getOrNull(tab - 4)?.let { Route.Grid(Source.Pinned(it)) }
        }
        val inGallery = rootOf(tab) != null
        LaunchedEffect(tab, settings.pinned) {
            val root = rootOf(tab)
            if (root != null) gallery.show(root) else if (tab >= 4) tab = 0
        }
        fun select(next: Int) {
            rootOf(next)?.let(gallery::show)
            tab = next
        }
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                // Gallery sub-screens use the whole display.
                if (inGallery && galleryStack.size > 1) return@Scaffold
                BottomBar(
                    buildList {
                        add(BarEntry("Photos", Icons.Outlined.PhotoLibrary, tab == 0) { select(0) })
                        add(BarEntry("Videos", Icons.Outlined.VideoLibrary, tab == 2) { select(2) })
                        settings.pinned.take(MAX_PINNED).forEachIndexed { index, path ->
                            add(BarEntry(folderName(path), Icons.Outlined.Folder, tab == 4 + index) { select(4 + index) })
                        }
                        add(BarEntry("Favorites", Icons.Outlined.FavoriteBorder, tab == 3) { select(3) })
                    }
                )
            }
        ) { padding ->
            val viewing = inGallery && galleryStack.last() is Route.Viewer
            Box(Modifier.fillMaxSize().padding(if (viewing) PaddingValues(0.dp) else padding)) {
                if (inGallery) {
                    GalleryTab(gallery, onRemoveJunk = { tab = 1; vm.scan() })
                } else {
                    // Back returns to the Clean screen it was opened from. The cleaner's own handler wins.
                    BackHandler { select(0) }
                    CleanerScreen(vm)
                }
            }
        }
    }
}
