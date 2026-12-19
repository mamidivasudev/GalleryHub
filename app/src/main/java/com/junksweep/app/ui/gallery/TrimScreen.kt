package com.junksweep.app.ui.gallery

import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.imageLoader
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.VideoTrimmer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MIN_LENGTH = 500L

private fun clock(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d.%d".format(s / 60, s % 60, (ms % 1000) / 100)
}

/** Cut the start and the end off a video. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrimScreen(vm: GalleryViewModel, path: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var total by remember { mutableStateOf(0L) }
    var range by remember { mutableStateOf(0f..1f) }
    var playing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<VideoView?>(null) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    LaunchedEffect(path) {
        val length = withContext(Dispatchers.IO) { runCatching { VideoTrimmer.durationMs(path) }.getOrDefault(0L) }
        if (length <= MIN_LENGTH) {
            toast("This video can't be trimmed")
            vm.back()
        } else {
            total = length
            range = 0f..length.toFloat()
        }
    }

    val start = range.start.toLong()
    val end = range.endInclusive.toLong()
    val changed = total > 0 && (start > 0 || end < total)

    // Plays the chosen piece only, then returns to its start.
    LaunchedEffect(playing) {
        val v = view ?: return@LaunchedEffect
        if (!playing) { v.pause(); return@LaunchedEffect }
        if (v.currentPosition < start || v.currentPosition >= end) v.seekTo(start.toInt())
        v.start()
        while (playing) {
            if (v.currentPosition >= end) {
                v.pause()
                v.seekTo(start.toInt())
                playing = false
            }
            delay(40)
        }
    }

    fun leave() { if (changed) askLeave = true else vm.back() }
    BackHandler { leave() }

    fun save(replace: Boolean) {
        askSave = false
        saving = true
        playing = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { VideoTrimmer.save(context, path, start, end, replace) }
            }
            saving = false
            result.onSuccess {
                context.imageLoader.memoryCache?.clear()
                toast(if (replace) "Video replaced" else "Saved as ${it.name}")
                vm.refresh()
                vm.back()
            }.onFailure { toast("Couldn't trim: ${it.message ?: "this video isn't supported"}") }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF111111)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ leave() }) { Icon(Icons.Outlined.Close, "Close", tint = Color.White) }
            Text("Trim video", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton({ askSave = true }, enabled = changed && !saving) {
                Text("Save", color = if (changed) Color(0xFF7CB7FF) else Color(0xFF666666), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.fromFile(java.io.File(path)))
                        setOnPreparedListener { seekTo(1) }
                        view = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (saving) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(enabled = false) {}, Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
                        Text("Saving…", color = Color.White, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            }
        }
        if (total > 0) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF1E1E1E)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text("Start ${clock(start)}", color = Color.White, fontSize = 13.sp)
                    Text("Length ${clock(end - start)}", color = Color(0xFF7CB7FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("End ${clock(end)}", color = Color.White, fontSize = 13.sp)
                }
                RangeSlider(
                    value = range,
                    onValueChange = { next ->
                        playing = false
                        var s = next.start
                        var e = next.endInclusive
                        if (e - s < MIN_LENGTH) {
                            if (s != range.start) s = e - MIN_LENGTH else e = s + MIN_LENGTH
                        }
                        s = s.coerceAtLeast(0f)
                        e = e.coerceAtMost(total.toFloat())
                        // Shows the frame under the thumb that moved.
                        view?.seekTo((if (s != range.start) s else e).toInt())
                        range = s..e
                    },
                    valueRange = 0f..total.toFloat(),
                )
                Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                    IconButton({ playing = !playing }) {
                        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play", tint = Color.White)
                    }
                }
                Text(
                    "Cuts without re-encoding. The start may move back to the nearest key frame.",
                    color = Color(0xFFB8B8B8), fontSize = 12.sp,
                )
            }
        }
    }

    if (askSave) {
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text("Save") },
            text = {
                Column {
                    TextButton({ save(false) }, Modifier.fillMaxWidth()) { Text("Save as a copy (keeps the original)") }
                    if (VideoTrimmer.canReplace(path)) {
                        TextButton({ save(true) }, Modifier.fillMaxWidth()) { Text("Replace the original") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ askSave = false }) { Text("Cancel") } },
        )
    }
    if (askLeave) {
        AlertDialog(
            onDismissRequest = { askLeave = false },
            title = { Text("Leave without saving?") },
            text = { Text("Your trim will be lost.") },
            confirmButton = { TextButton({ askLeave = false; vm.back() }) { Text("Discard") } },
            dismissButton = { TextButton({ askLeave = false }) { Text("Keep editing") } },
        )
    }
}
