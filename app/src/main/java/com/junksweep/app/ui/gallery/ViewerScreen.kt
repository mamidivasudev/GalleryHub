package com.junksweep.app.ui.gallery

import com.junksweep.app.gallery.folderName
import com.junksweep.app.gallery.Route
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.TextFields
import com.junksweep.app.ui.theme.DeleteRed
import android.view.WindowManager
import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.print.PrintHelper
import coil.compose.AsyncImage
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.MediaItem
import com.junksweep.app.gallery.Source
import com.junksweep.app.util.formatBytes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val BarColor = Color(0xFF121826)
private val MenuColor = Color(0xFF1E2538)
private val Muted = Color(0xFF8C9AB8)

private enum class AlbumAction { COPY, MOVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(vm: GalleryViewModel, source: Source, startPath: String) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    val items = remember(state.items, state.trash, state.hidden, state.favorites, state.hiddenAlbums, state.dotFiles, source) {
        state.itemsFor(source)
    }
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { vm.back() }
        return
    }
    val pager = rememberPagerState(
        initialPage = items.indexOfFirst { it.path == startPath }.coerceAtLeast(0),
    ) { items.size }
    val item = items[pager.currentPage.coerceIn(0, items.lastIndex)]
    val hiddenSource = source == Source.Trash || source == Source.Private

    var bars by remember { mutableStateOf(true) }
    var slideshow by remember { mutableStateOf(false) }
    var rotation by remember(item.path) { mutableFloatStateOf(0f) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLock by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var textFrom by remember { mutableStateOf<String?>(null) }
    var resize by remember { mutableStateOf(false) }
    var albumAction by remember { mutableStateOf<AlbumAction?>(null) }
    val video = remember { VideoState() }
    val inPip = rememberInPip()
    var locked by remember { mutableStateOf(false) }
    var playlist by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf<Level?>(null) }
    var shownLevel by remember { mutableStateOf<Level?>(null) }
    // Stays up for a moment after the finger is lifted.
    LaunchedEffect(level) {
        if (level == null) delay(600)
        shownLevel = level
    }
    var topHeight by remember { mutableIntStateOf(0) }
    var bottomHeight by remember { mutableIntStateOf(0) }
    var newAlbumFor by remember { mutableStateOf<AlbumAction?>(null) }

    // White status bar icons on the dark viewer; put them back on the way out.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as Activity).window
        val insets = WindowCompat.getInsetsController(window, view)
        val statusWasLight = insets.isAppearanceLightStatusBars
        val navigationWasLight = insets.isAppearanceLightNavigationBars
        insets.isAppearanceLightStatusBars = false
        insets.isAppearanceLightNavigationBars = false
        onDispose {
            (view.context as Activity).requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            // Hand the brightness back to the phone.
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            insets.show(WindowInsetsCompat.Type.systemBars())
            insets.isAppearanceLightStatusBars = statusWasLight
            insets.isAppearanceLightNavigationBars = navigationWasLight
        }
    }

    // Full screen hides the phone's bars too, so they don't draw over the photo.
    LaunchedEffect(bars, locked) {
        val insets = WindowCompat.getInsetsController((view.context as Activity).window, view)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (bars && !locked) insets.show(WindowInsetsCompat.Type.systemBars())
        else insets.hide(WindowInsetsCompat.Type.systemBars())
    }

    LaunchedEffect(state.message) {
        state.message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    LaunchedEffect(slideshow) {
        view.keepScreenOn = slideshow
        while (slideshow) {
            delay(3000)
            pager.animateScrollToPage((pager.currentPage + 1) % items.size)
        }
    }
    fun stopSlideshow() {
        slideshow = false
        bars = true
    }
    BackHandler(enabled = slideshow) { stopSlideshow() }
    // A locked screen ignores Back too.
    BackHandler(enabled = locked) {}
    LaunchedEffect(item.path) {
        video.wanted = false
        locked = false
    }
    // The video buttons get out of the way by themselves.
    LaunchedEffect(bars, video.playing, item.path, menu) {
        if (item.isVideo && bars && video.playing && !menu) {
            delay(4000)
            bars = false
        }
    }

    // Swipe down to delete.
    var drag by remember { mutableStateOf(Offset.Zero) }
    var armed by remember { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(item)
    val scope = rememberCoroutineScope()
    // The item on its way into the bin, how far along it is, and how far the next one has slid in.
    var leaving by remember { mutableStateOf<String?>(null) }
    var fallen by remember { mutableFloatStateOf(0f) }
    val arrived = remember { Animatable(1f) }
    fun settle() {
        drag = Offset.Zero
        armed = false
        fallen = 0f
        leaving = null
    }
    LaunchedEffect(items) {
        if (leaving != null && items.none { it.path == leaving }) {
            arrived.snapTo(0f)
            settle()
            arrived.animateTo(1f, tween(260))
        }
    }
    // A small buzz at the point where letting go will delete.
    LaunchedEffect(armed) { if (armed) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    LaunchedEffect(item.path) { if (item.isVideo) zoomed = false }
    LaunchedEffect(state.restored, items) {
        val index = items.indexOfFirst { it.path == state.restored }
        if (index >= 0) {
            pager.scrollToPage(index)
            vm.restoredShown()
        }
    }

    fun apply(action: AlbumAction, folder: String) {
        if (action == AlbumAction.COPY) vm.copy(item.path, folder) else vm.move(listOf(item.path), folder)
    }

    val activity = view.context as Activity
    val showBars = bars && !inPip && !locked
    // The buttons sit on top of a video. A photo is kept between the bars.
    val inset = with(LocalDensity.current) {
        if (showBars && !item.isVideo) PaddingValues(top = topHeight.toDp(), bottom = bottomHeight.toDp())
        else PaddingValues(0.dp)
    }
    val videoPages = items.indices.filter { items[it].isVideo }
    fun goTo(page: Int) {
        scope.launch { pager.scrollToPage(page) }
    }

    @Composable
    fun overflow() {
        DropdownMenu(menu, { menu = false }, containerColor = MenuColor) {
            @Composable
            fun entry(label: String, icon: ImageVector, onClick: () -> Unit) = DropdownMenuItem(
                text = { Text(label, color = if (label == "Delete") DeleteRed else Color.White) },
                leadingIcon = { Icon(icon, null, tint = if (label == "Delete") DeleteRed else Color.White) },
                onClick = {
                    menu = false
                    onClick()
                },
            )
            // A video has no bottom bar of actions, so they are listed here.
            if (item.isVideo) {
                when (source) {
                    Source.Trash -> entry("Restore", Icons.Outlined.RestoreFromTrash) {
                        vm.restoreFromTrash(listOf(item.path))
                    }

                    Source.Private -> entry("Unlock", Icons.Outlined.LockOpen) { vm.unhide(listOf(item.path)) }

                    else -> entry("Share", Icons.Outlined.Share) { share(context, listOf(item)) }
                }
                if (!hiddenSource) {
                    entry("Trim", Icons.Outlined.ContentCut) { vm.open(Route.Trim(item.path)) }
                    entry("Edit with another app", Icons.Outlined.AutoFixHigh) { edit(context, item) }
                    entry("Lock (Private)", Icons.Outlined.Lock) { confirmLock = true }
                }
            }
            if (!item.isVideo) entry("Info", Icons.Outlined.Info) { info = true }
            if (!item.isVideo && !hiddenSource) entry("Lock (Private)", Icons.Outlined.Lock) { confirmLock = true }
            if (!hiddenSource) {
                entry("Rename", Icons.Outlined.DriveFileRenameOutline) { rename = true }
                if (!item.isVideo) {
                    entry("Share without location", Icons.Outlined.LocationOff) {
                        scope.launch { PrivateShare.share(context, listOf(item)) }
                    }
                    entry("Extract text", Icons.Outlined.TextFields) { textFrom = item.path }
                    entry("Google Lens", Icons.Outlined.ImageSearch) { lens(context, item) }
                    entry("Set as", Icons.Outlined.Wallpaper) { setAs(context, item) }
                }
                entry("Slide show", Icons.Outlined.Slideshow) {
                    slideshow = true
                    bars = false
                }
                entry("Copy to", Icons.Outlined.ContentCopy) { albumAction = AlbumAction.COPY }
                entry("Move to", Icons.AutoMirrored.Outlined.DriveFileMove) { albumAction = AlbumAction.MOVE }
                entry("Open with", Icons.AutoMirrored.Outlined.OpenInNew) { openWith(context, item) }
                if (!item.isVideo) {
                    entry("Resize", Icons.Outlined.AspectRatio) { resize = true }
                    entry("Print", Icons.Outlined.Print) { print(context, item) }
                    entry("Convert to PDF", Icons.Outlined.PictureAsPdf) { vm.toPdf(item.path) }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(if (showBars && !item.isVideo) BarColor else Color.Black)) {
        Box(
            Modifier.fillMaxSize().padding(inset).background(Color.Black).clipToBounds().sideSwipes(
                activity,
                enabled = { current.isVideo && !locked && !inPip },
                // Turning the volume up or down means wanting to hear it.
                onVolume = { if (video.muted) video.toggleMute() },
                onChange = { level = it },
            ).swipeToBin(
                enabled = { x ->
                    // The sides of a video are for brightness and volume.
                    (!current.isVideo || (x > SIDE && x < 1f - SIDE)) && !hiddenSource && !zoomed && !slideshow && !locked && !inPip &&
                        !pager.isScrollInProgress && leaving == null
                },
                onDrag = { moved, ready ->
                    drag = moved
                    armed = ready
                },
                onDelete = { from ->
                    val target = current
                    leaving = target.path
                    drag = from
                    armed = true
                    scope.launch {
                        animate(0f, 1f, animationSpec = tween(300, easing = FastOutLinearInEasing)) { v, _ ->
                            fallen = v
                        }
                        vm.binWithUndo(target, onFailed = ::settle)
                    }
                },
            ),
        ) {
            HorizontalPager(
                pager,
                Modifier.fillMaxSize().graphicsLayer {
                    // Follows the finger, then drops into the bin, shrinking and fading.
                    val held = 1f - (drag.getDistance() / size.width).coerceIn(0f, 0.5f)
                    val scale = held + (0.06f - held) * fallen
                    scaleX = scale
                    scaleY = scale
                    translationX = drag.x * (1f - fallen) + (1f - arrived.value) * size.width
                    translationY = drag.y + (size.height * 0.42f - drag.y) * fallen
                    alpha = if (fallen >= 1f) 0f else 1f - fallen * fallen * 0.7f
                },
                userScrollEnabled = !locked && !inPip,
                key = { items[it].path },
            ) { page ->
                val shown = items[page]
                val active = pager.settledPage == page
                if (shown.isVideo) {
                    VideoPage(vm, shown, active, video) {
                        if (slideshow) stopSlideshow() else bars = !bars
                    }
                } else {
                    ZoomableImage(
                        shown,
                        active,
                        if (page == pager.currentPage) rotation else 0f,
                        onZoomed = { zoomed = it },
                    ) {
                        if (slideshow) stopSlideshow() else bars = !bars
                    }
                }
            }
            if (drag != Offset.Zero) {
                Icon(
                    Icons.Outlined.Delete,
                    "Release to delete",
                    Modifier.align(Alignment.BottomCenter)
                        .padding(24.dp)
                        .size(64.dp)
                        .background(if (armed) Color(0xFFE5484D) else Color(0x88000000), CircleShape)
                        .padding(14.dp),
                    tint = Color.White,
                )
            }
        }

        if (showBars) {
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (item.isVideo) Shade else BarColor)
                        .onSizeChanged { topHeight = it.height }
                        // Stops touches on the bar from reaching what is underneath.
                        .pointerInput(Unit) { detectTapGestures {} }
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = vm::back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(dayOf(item.date), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(timeOf(item.date), color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    // A photo has these at the bottom, within reach of one thumb.
                    if (item.isVideo) {
                        if (!hiddenSource) {
                            val favorite = item.path in state.favorites
                            IconButton(onClick = { vm.toggleFavorite(listOf(item.path)) }) {
                                Icon(
                                    if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    if (favorite) "Remove from favorites" else "Add to favorites",
                                    tint = if (favorite) Color(0xFFFF5370) else Color.White,
                                )
                            }
                        }
                        IconButton(onClick = { info = true }) { Icon(Icons.Outlined.Info, "Details", tint = Color.White) }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = Color.White) }
                            overflow()
                        }
                    }
                }
                if (item.isVideo) {
                    VideoTools(
                        video,
                        Modifier,
                        onLock = { locked = true },
                        // Private and binned videos are not copied out or floated over other apps.
                        onSnapshot = if (hiddenSource) null else ({ vm.snapshot(item.path, video.position) }),
                        onFloat = if (hiddenSource) null else ({ floatVideo(activity, video) }),
                    )
                }
            }

            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(if (item.isVideo) Shade else BarColor)
                    .onSizeChanged { bottomHeight = it.height }
                    .pointerInput(Unit) { detectTapGestures {} }
                    .navigationBarsPadding(),
            ) {
                if (item.isVideo) {
                    val before = videoPages.lastOrNull { it < pager.currentPage }
                    val after = videoPages.firstOrNull { it > pager.currentPage }
                    VideoControls(
                        video,
                        Modifier.padding(bottom = 4.dp),
                        onPlaylist = { playlist = true },
                        onPrevious = before?.let { page -> { goTo(page) } },
                        onNext = after?.let { page -> { goTo(page) } },
                        onRotate = { rotateScreen(activity) },
                        onDelete = { confirmDelete = true },
                        onWhatsApp = if (hiddenSource) null else ({ shareToWhatsApp(context, listOf(item)) }),
                    )
                } else {
                    // One row, so each button takes an equal share of the width.
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 2.dp)) {
                        val each = Modifier.weight(1f)
                        when (source) {
                            Source.Trash -> BarButton("Restore", Icons.Outlined.RestoreFromTrash, each) {
                                vm.restoreFromTrash(listOf(item.path))
                            }

                            Source.Private -> BarButton("Unlock", Icons.Outlined.LockOpen, each) {
                                vm.unhide(listOf(item.path))
                            }

                            else -> BarButton("Share", Icons.Outlined.Share, each) { share(context, listOf(item)) }
                        }
                        // Order: Share, Edit, Rotate, Favorite, Delete, More (Info and Lock are in More).
                        if (!hiddenSource) {
                            BarButton("Edit", Icons.Outlined.AutoFixHigh, each) { vm.open(Route.Editor(item.path)) }
                        }
                        BarButton("Rotate", Icons.Outlined.RotateRight, each) { rotation += 90f }
                        if (!hiddenSource) {
                            val favorite = item.path in state.favorites
                            BarButton(
                                "Favorite",
                                if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                each,
                                if (favorite) Color(0xFFFF5370) else Color.White,
                            ) { vm.toggleFavorite(listOf(item.path)) }
                        }
                        if (!hiddenSource) {
                            BarButton("WhatsApp", WhatsAppIcon, each, WhatsAppGreen) { shareToWhatsApp(context, listOf(item)) }
                        }
                        BarButton("Delete", Icons.Outlined.Delete, each, DeleteRed) { confirmDelete = true }
                        Box(each) {
                            BarButton("More", Icons.Filled.MoreVert, Modifier.fillMaxWidth()) { menu = true }
                            overflow()
                        }
                    }
                }
            }
        }

        (level ?: shownLevel)?.let { LevelBadge(it, Modifier.align(Alignment.Center)) }

        if (locked && !inPip) {
            RoundButton(
                Icons.Filled.Lock,
                "Unlock the screen",
                Modifier.align(Alignment.CenterStart).padding(start = 16.dp),
            ) {
                locked = false
                bars = true
            }
        }
    }

    if (playlist) {
        ModalBottomSheet(onDismissRequest = { playlist = false }) {
            LazyColumn(Modifier.navigationBarsPadding()) {
                items(videoPages) { page ->
                    val entry = items[page]
                    ListItem(
                        headlineContent = { Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(formatBytes(entry.size)) },
                        leadingContent = { Thumbnail(entry, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))) },
                        trailingContent = if (page == pager.currentPage) {
                            { Icon(Icons.Filled.PlayArrow, "Playing now", tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            playlist = false
                            goTo(page)
                        },
                    )
                }
            }
        }
    }

    textFrom?.let { path -> ExtractTextDialog(path) { textFrom = null } }
    if (confirmLock) {
        LockDialog(1, onYes = { vm.hide(listOf(item.path)) }, onDismiss = { confirmLock = false })
    }
    if (confirmDelete) {
        val permanent = hiddenSource || !settings.useRecycleBin
        ConfirmDialog(
            title = if (permanent) "Delete permanently?" else "Move to recycle bin?",
            text = "${item.name}, ${formatBytes(item.size)}." + if (permanent) " This can't be undone." else "",
            confirm = "Delete",
            onConfirm = {
                when (source) {
                    Source.Trash -> vm.deleteFromTrash(listOf(item.path))
                    Source.Private -> vm.deleteHidden(listOf(item.path))
                    else -> vm.delete(listOf(item.path))
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (info) DetailsDialog(item) { info = false }
    if (rename) {
        val file = File(item.path)
        var name by remember(item.path) { mutableStateOf(file.nameWithoutExtension) }
        AlertDialog(
            onDismissRequest = { rename = false },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(name, { name = it }, singleLine = true, suffix = { Text(".${file.extension}") })
            },
            confirmButton = {
                TextButton(onClick = { rename = false; vm.rename(item.path, name) }, enabled = name.isNotBlank()) {
                    Text("Rename")
                }
            },
            dismissButton = { TextButton(onClick = { rename = false }) { Text("Cancel") } },
        )
    }
    if (resize) {
        ChoiceDialog("Save a smaller copy", listOf(75, 50, 25), { "$it% of the original" }, { vm.resize(item.path, it) }) {
            resize = false
        }
    }
    albumAction?.let { action ->
        val folders = listOf("") + state.albums(settings.sort).map { it.path }.filter { it != item.folder }
        ChoiceDialog(
            if (action == AlbumAction.COPY) "Copy to album" else "Move to album",
            folders,
            { if (it.isEmpty()) "+ New album" else "${folderName(it)}  (${placeOf(it)})" },
            { if (it.isEmpty()) newAlbumFor = action else apply(action, it) },
        ) { albumAction = null }
    }
    newAlbumFor?.let { action ->
        NameDialog("New album", { name ->
            val dir = vm.albumDir(name)
            if (dir == null) Toast.makeText(context, "That name can't be used", Toast.LENGTH_SHORT).show()
            else apply(action, dir.path)
        }) { newAlbumFor = null }
    }
}

private val Shade = Color(0x99000000)

private fun dayOf(time: Long): String {
    val year = Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.YEAR)
    val pattern = if (year == Calendar.getInstance().get(Calendar.YEAR)) "MMMM d" else "MMMM d, yyyy"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(time))
}

private fun timeOf(time: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(time))

private fun setAs(context: Context, item: MediaItem) {
    val uri = item.uri ?: return
    val intent = Intent(Intent.ACTION_ATTACH_DATA)
        .addCategory(Intent.CATEGORY_DEFAULT)
        .setDataAndType(uri, "image/*")
        .putExtra("mimeType", "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    start(context, Intent.createChooser(intent, "Set as"))
}

private fun openWith(context: Context, item: MediaItem) {
    val uri = item.uri ?: return
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, if (item.isVideo) "video/*" else "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    start(context, Intent.createChooser(intent, "Open with"))
}

private fun start(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No app can do this", Toast.LENGTH_SHORT).show()
    }
}

private fun print(context: Context, item: MediaItem) {
    val uri = item.uri ?: return
    try {
        PrintHelper(context).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap(item.name, uri)
    } catch (e: Exception) {
        Toast.makeText(context, "Couldn't print this image", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun BarButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (icon === WhatsAppIcon) Color.Unspecified else tint)
        // Small enough that eight names sit side by side.
        Text(label, color = if (tint == DeleteRed) DeleteRed else Muted, fontSize = 10.5.sp, maxLines = 1, softWrap = false)
    }
}

/** Pinch or double-tap to zoom. One-finger swipes go to the pager unless zoomed in. */
@Composable
private fun ZoomableImage(
    item: MediaItem,
    active: Boolean,
    rotation: Float,
    onZoomed: (Boolean) -> Unit,
    onTap: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(active, scale > 1f) { if (active) onZoomed(scale > 1f) }
    LaunchedEffect(active) {
        if (!active) {
            scale = 1f
            offset = Offset.Zero
        }
    }
    val tap by rememberUpdatedState(onTap)
    AsyncImage(
        model = File(item.path),
        contentDescription = item.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2.5f
                        offset = Offset.Zero
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                            val maxX = size.width * (scale - 1) / 2
                            val maxY = size.height * (scale - 1) / 2
                            val moved = offset + event.calculatePan()
                            offset = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                // A sideways picture has to shrink to stay inside the screen.
                val fit = if (rotation % 180f != 0f && size.width > 0f && size.height > 0f) {
                    minOf(size.width / size.height, size.height / size.width)
                } else 1f
                rotationZ = rotation
                scaleX = scale * fit
                scaleY = scale * fit
                translationX = offset.x
                translationY = offset.y
            },
    )
}
