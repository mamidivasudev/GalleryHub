package com.junksweep.app.ui.gallery

import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.provider.Settings
import android.media.AudioManager
import android.content.Context
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.MediaPlayer
import android.util.Rational
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import com.junksweep.app.ui.theme.DeleteRed
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.MediaItem
import com.junksweep.app.gallery.ResumeMode
import kotlinx.coroutines.delay
import java.io.File

/** What the player buttons share with the video on screen. */
class VideoState {
    var view: VideoView? = null
    private var media: MediaPlayer? = null
    var position by mutableIntStateOf(0)
    var duration by mutableIntStateOf(0)
    var playing by mutableStateOf(false)
    var muted by mutableStateOf(false)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    /** Set by the play button when videos don't start by themselves. */
    var wanted by mutableStateOf(false)
    /** Paused by hand, so coming back to the app doesn't start it again. */
    var paused = false
        private set

    fun toggle() {
        val video = view
        if (video == null) {
            wanted = true
            return
        }
        if (video.isPlaying) video.pause() else video.start()
        playing = video.isPlaying
        paused = !playing
    }

    fun seek(to: Int) {
        view?.seekTo(to)
        position = to
    }

    fun toggleMute() {
        muted = !muted
        applyVolume()
    }

    fun nextSpeed() {
        speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
        applySpeed()
    }

    fun prepared(player: MediaPlayer) {
        media = player
        applyVolume()
        if (speed != 1f) applySpeed()
    }

    fun released() {
        view = null
        media = null
        position = 0
        duration = 0
        playing = false
        paused = false
    }

    /** Width over height, for the floating window. Android only accepts a limited range. */
    fun shape(): Rational? {
        val width = runCatching { media?.videoWidth }.getOrNull() ?: return null
        val height = runCatching { media?.videoHeight }.getOrNull() ?: return null
        if (width <= 0 || height <= 0) return null
        return Rational((width * 1000L / height).toInt().coerceIn(420, 2380), 1000)
    }

    private fun applyVolume() {
        val volume = if (muted) 0f else 1f
        runCatching { media?.setVolume(volume, volume) }
    }

    private fun applySpeed() {
        val player = media ?: return
        runCatching {
            val wasPlaying = player.isPlaying
            player.playbackParams = player.playbackParams.setSpeed(speed)
            // Setting the speed also starts a paused video.
            if (!wasPlaying) player.pause()
        }
    }

    private companion object {
        val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.5f)
    }
}

@Composable
fun VideoPage(vm: GalleryViewModel, item: MediaItem, active: Boolean, video: VideoState, onTap: () -> Unit) {
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    if (!active || !(settings.playInstantly || video.wanted)) {
        Box(Modifier.fillMaxSize().plainClick(onTap), Alignment.Center) {
            AsyncImage(File(item.path), item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Icon(
                Icons.Filled.PlayCircle,
                "Play",
                Modifier.size(72.dp).clip(CircleShape).clickable { video.wanted = true },
                tint = Color.White,
            )
        }
        return
    }

    val saved = remember(item.path) { vm.prefs.videoPosition(item.path) }
    // Null while we are still asking whether to resume.
    var startAt by remember(item.path) {
        mutableStateOf(
            when {
                saved <= 0 || settings.resume == ResumeMode.NEVER -> 0
                settings.resume == ResumeMode.ALWAYS -> saved
                else -> null
            }
        )
    }
    val from = startAt
    if (from == null) {
        AlertDialog(
            onDismissRequest = { startAt = 0 },
            title = { Text("Resume playback?") },
            text = { Text("Continue from ${clock(saved)}?") },
            confirmButton = { TextButton(onClick = { startAt = saved }) { Text("Resume") } },
            dismissButton = { TextButton(onClick = { startAt = 0 }) { Text("Start over") } },
        )
        return
    }

    key(item.path) {
        // Where we are, kept so that coming back to the app carries on from the same place.
        val last = remember { intArrayOf(from) }
        DisposableEffect(Unit) {
            onDispose {
                video.view?.let {
                    val position = it.currentPosition
                    // Don't remember a position at the very end.
                    vm.prefs.saveVideoPosition(item.path, if (position < it.duration - 3000) position else 0)
                    it.stopPlayback()
                }
                video.released()
            }
        }
        LaunchedEffect(Unit) {
            while (true) {
                video.view?.let {
                    val position = it.currentPosition
                    if (position > 0) {
                        video.position = position
                        last[0] = position
                    }
                    video.duration = it.duration.coerceAtLeast(0)
                    video.playing = it.isPlaying
                }
                delay(250)
            }
        }
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
                val player = VideoView(context).apply {
                    setVideoPath(item.path)
                    setOnPreparedListener {
                        video.prepared(it)
                        if (last[0] > 0) seekTo(last[0])
                        if (!video.paused) start()
                    }
                    video.view = this
                }
                // Left to itself VideoView takes the video's own pixel size, so small videos look tiny.
                // Filling a frame makes it scale to the screen, keeping its shape, in the middle.
                FrameLayout(context).apply {
                    addView(player, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
                }
            })
            Box(Modifier.fillMaxSize().plainClick(onTap))
        }
    }
}

/** The round buttons over the video. */
@Composable
fun VideoTools(
    video: VideoState,
    modifier: Modifier,
    onLock: () -> Unit,
    onSnapshot: (() -> Unit)?,
    onFloat: (() -> Unit)?,
) {
    Row(modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton(Icons.Filled.LockOpen, "Lock the screen", onClick = onLock)
        RoundButton(
            if (video.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            if (video.muted) "Turn sound on" else "Mute",
            highlight = video.muted,
            onClick = video::toggleMute,
        )
        onSnapshot?.let { RoundButton(Icons.Filled.PhotoCamera, "Save this frame as a photo", onClick = it) }
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(Shade).clickable(onClick = video::nextSpeed),
            Alignment.Center,
        ) {
            Text(
                "${if (video.speed % 1f == 0f) video.speed.toInt().toString() else video.speed.toString()}x",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        onFloat?.let { RoundButton(Icons.Filled.PictureInPictureAlt, "Play in a small window", onClick = it) }
    }
}

/** Seek bar, then playlist, previous, play, next and rotate. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoControls(
    video: VideoState,
    modifier: Modifier,
    onPlaylist: () -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onRotate: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onWhatsApp: (() -> Unit)? = null,
) {
    // While the thumb is held, show where it is rather than where the video is.
    var dragged by remember { mutableStateOf<Float?>(null) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(clock(dragged?.toInt() ?: video.position), color = Color.White, style = MaterialTheme.typography.labelMedium)
            Slider(
                value = dragged ?: video.position.toFloat(),
                onValueChange = { dragged = it },
                onValueChangeFinished = {
                    dragged?.let { video.seek(it.toInt()) }
                    dragged = null
                },
                valueRange = 0f..video.duration.coerceAtLeast(1).toFloat(),
                // A thin line and a round thumb, in place of the thick standard bar.
                thumb = { Box(Modifier.size(18.dp).background(Color.White, CircleShape)) },
                track = {
                    val played = (dragged ?: video.position.toFloat()) / video.duration.coerceAtLeast(1)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x66FFFFFF))) {
                        Box(
                            Modifier.fillMaxWidth(played.coerceIn(0f, 1f)).fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                },
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            Text(clock(video.duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlButton(Icons.AutoMirrored.Filled.PlaylistPlay, "Playlist", onPlaylist)
            ControlButton(Icons.Filled.SkipPrevious, "Previous video", onPrevious)
            ControlButton(
                if (video.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (video.playing) "Pause" else "Play",
                video::toggle,
                size = 40,
            )
            ControlButton(Icons.Filled.SkipNext, "Next video", onNext)
            if (onWhatsApp != null) ControlButton(WhatsAppIcon, "Share on WhatsApp", onWhatsApp, tint = WhatsAppGreen)
            if (onDelete != null) ControlButton(Icons.Outlined.Delete, "Delete", onDelete, tint = DeleteRed)
            ControlButton(Icons.Filled.ScreenRotation, "Rotate", onRotate)
        }
    }
}

@Composable
fun RoundButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier.size(48.dp).clip(CircleShape)
            .background(if (highlight) MaterialTheme.colorScheme.primary else Shade)
            .clickable(onClick = onClick),
        Alignment.Center,
    ) { Icon(icon, label, tint = Color.White) }
}

@Composable
private fun ControlButton(icon: ImageVector, label: String, onClick: (() -> Unit)?, size: Int = 30, tint: Color = Color.White) {
    IconButton(onClick = { onClick?.invoke() }, enabled = onClick != null, modifier = Modifier.size(56.dp)) {
        Icon(icon, label, Modifier.size(size.dp), tint = if (icon === WhatsAppIcon) Color.Unspecified else if (onClick != null) tint else Color(0x55FFFFFF))
    }
}

private val Shade = Color(0x88000000)

/** A click without the ripple, for large areas. */
@Composable
private fun Modifier.plainClick(onClick: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)

private fun clock(ms: Int): String {
    val seconds = ms / 1000
    val tail = "%02d:%02d".format(seconds / 60 % 60, seconds % 60)
    return if (seconds >= 3600) "${seconds / 3600}:$tail" else tail
}

/** True while the app is shown as a small floating window. */
@Composable
fun rememberInPip(): Boolean {
    val activity = LocalContext.current as ComponentActivity
    var inPip by remember { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}

fun floatVideo(activity: Activity, video: VideoState) {
    val params = PictureInPictureParams.Builder().apply { video.shape()?.let(::setAspectRatio) }.build()
    val entered = runCatching { activity.enterPictureInPictureMode(params) }.getOrDefault(false)
    if (!entered) {
        Toast.makeText(activity, "Allow picture-in-picture for Gallery Hub in phone settings", Toast.LENGTH_LONG).show()
    }
}

fun rotateScreen(activity: Activity) {
    val sideways = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    activity.requestedOrientation =
        if (sideways) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}

/** How much of each side of a video is for brightness (left) and volume (right). */
const val SIDE = 0.3f

/** A level being changed by a side swipe, from 0 to 1. */
data class Level(val volume: Boolean, val value: Float)

/**
 * Swipe up or down at the left of a video for brightness, at the right for volume.
 * A full swipe over most of the height covers the whole range.
 */
fun Modifier.sideSwipes(
    activity: Activity,
    enabled: () -> Boolean,
    onVolume: () -> Unit,
    onChange: (Level?) -> Unit,
): Modifier = pointerInput(Unit) {
    val audio = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val start = down.position
        val x = start.x / size.width
        // The very top is left alone: dragging down from there opens notifications.
        if (!enabled() || (x > SIDE && x < 1f - SIDE) || start.y < size.height * 0.08f) return@awaitEachGesture
        val volume = x > 0.5f
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val from = if (volume) {
            audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
        } else {
            brightness(activity)
        }
        var dragging = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) break
            val change = event.changes.first()
            val moved = change.position - start
            if (!dragging && moved.getDistance() > viewConfiguration.touchSlop) {
                // Sideways is for moving to the next video.
                if (abs(moved.x) > abs(moved.y)) break
                dragging = true
                if (volume) onVolume()
            }
            if (dragging) {
                change.consume()
                val value = (from - moved.y / (size.height * 0.6f)).coerceIn(0f, 1f)
                if (volume) {
                    // Refused while Do Not Disturb is on.
                    runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * max).roundToInt(), 0) }
                } else {
                    activity.window.attributes = activity.window.attributes.apply {
                        screenBrightness = value.coerceAtLeast(0.01f)
                    }
                }
                onChange(Level(volume, value))
            }
            if (!change.pressed) break
        }
        if (dragging) onChange(null)
    }
}

/** The window's own brightness if it has been set, otherwise the phone's. */
private fun brightness(activity: Activity): Float {
    val own = activity.window.attributes.screenBrightness
    if (own >= 0f) return own
    val system = Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    return (system / 255f).coerceIn(0f, 1f)
}

/** The percentage shown in the middle while swiping. */
@Composable
fun LevelBadge(level: Level, modifier: Modifier) {
    Row(
        modifier.clip(CircleShape).background(Shade).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            if (level.volume) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.BrightnessMedium,
            if (level.volume) "Volume" else "Brightness",
            tint = Color.White,
        )
        Text("${(level.value * 100).roundToInt()}%", color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}
