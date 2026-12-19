package com.junksweep.app.ui.gallery

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source

@Composable
fun GalleryTab(vm: GalleryViewModel, onRemoveJunk: () -> Unit) {
    val stack by vm.stack.collectAsStateWithLifecycle()
    val route = stack.last()
    val holder = rememberSaveableStateHolder()
    var unlocked by remember { mutableStateOf(false) }

    // Photos may have changed while we were away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
    // Lock the private folder again as soon as it is left.
    LaunchedEffect(stack) {
        if (stack.none { it == Route.Lock }) unlocked = false
    }
    // Leaving the app locks it too, so coming back asks for the PIN again.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (Route.Lock in vm.stack.value) {
            unlocked = false
            vm.leavePrivate()
        }
    }
    // Keeps private pictures out of the recent-apps preview.
    val activity = LocalContext.current as Activity
    val appLock = vm.prefs.settings.collectAsStateWithLifecycle().value.appLock
    val inPrivate = Route.Lock in stack
    LaunchedEffect(inPrivate, appLock) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(!inPrivate && !appLock)
        }
    }

    BackHandler(enabled = stack.size > 1) { vm.back() }

    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.undo) {
        if (state.undo != null) {
            delay(5000)
            vm.dismissUndo()
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Keeps scroll positions and ticks of each screen while others are opened on top.
        holder.SaveableStateProvider("${stack.size}:$route") {
            when (route) {
                Route.Home -> HomeScreen(vm)
                is Route.Grid -> GridScreen(vm, route.source)
                is Route.Viewer -> ViewerScreen(vm, route.source, route.path)
                is Route.Editor -> EditorScreen(vm, route.path)
                is Route.Trim -> TrimScreen(vm, route.path)
                Route.Clean -> CleanScreen(vm, onRemoveJunk)
                Route.Similar -> SimilarScreen(vm)
                Route.Smart -> SmartScreen(vm)
                Route.Organize -> OrganizeScreen(vm)
                Route.Settings -> SettingsScreen(vm)
                Route.Storage -> StorageScreen(vm)
                Route.Lock ->
                    if (unlocked) GridScreen(vm, Source.Private)
                    else LockScreen(vm) { unlocked = true }
            }
        }
        // Lives here, not in the viewer, so it stays when the last photo of an album is swiped away.
        if (state.undo != null) {
            val above = if (route is Route.Viewer) Modifier.navigationBarsPadding().padding(bottom = 112.dp)
            else Modifier.padding(bottom = 12.dp)
            UndoBar("Moved to recycle bin", vm::undoBin, Modifier.align(Alignment.BottomCenter).then(above))
        }
    }
}
