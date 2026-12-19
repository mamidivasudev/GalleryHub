package com.junksweep.app.ui.gallery

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PhotoFilter
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.junksweep.app.gallery.CropBox
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.Label
import com.junksweep.app.gallery.PhotoEditor
import com.junksweep.app.gallery.Snap
import com.junksweep.app.gallery.Stroke
import com.junksweep.app.gallery.Tune
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private enum class Tool(val title: String) {
    Crop("Crop"), Rotate("Rotate"), Adjust("Adjust"), Filters("Filters"), Draw("Draw"), Text("Text")
}

private val Ink = Color(0xFF111111)
private val Panel = Color(0xFF1E1E1E)
private val Soft = Color(0xFFB8B8B8)
private val Accent = Color(0xFF7CB7FF)

private val PALETTE = listOf(
    Color.White, Color.Black, Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFFACC15),
    Color(0xFF22C55E), Color(0xFF06B6D4), Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFFEC4899),
)

private data class Ratio(val name: String, val value: Float?)

private val RATIOS = listOf(
    Ratio("Free", null), Ratio("1:1", 1f), Ratio("4:3", 4f / 3), Ratio("3:4", 3f / 4),
    Ratio("16:9", 16f / 9), Ratio("9:16", 9f / 16),
)

private const val MIN_CROP = 48f
private const val MAX_STEPS = 6

/** Our own photo editor: crop, rotate, colour, filters, drawing and text. */
@Composable
fun EditorScreen(vm: GalleryViewModel, path: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var snap by remember { mutableStateOf<Snap?>(null) }
    val undo = remember { mutableStateListOf<Snap>() }
    val redo = remember { mutableStateListOf<Snap>() }
    var tool by remember { mutableStateOf(Tool.Adjust) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var saving by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var askText by remember { mutableStateOf<Int?>(null) } // -1 = new text, otherwise the one being changed

    var crop by remember { mutableStateOf<CropBox?>(null) }
    var ratio by remember { mutableStateOf<Float?>(null) }
    var ratioName by remember { mutableStateOf("Free") }
    var angle by remember { mutableFloatStateOf(0f) }
    var color by remember { mutableIntStateOf(Color.White.toArgb()) }
    var brush by remember { mutableFloatStateOf(0.3f) }
    var selected by remember { mutableIntStateOf(-1) }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var sliderStart by remember { mutableStateOf<Snap?>(null) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun push(next: Snap) {
        snap?.let { undo.add(it) }
        while (undo.size > MAX_STEPS) undo.removeAt(0)
        redo.clear()
        snap = next
    }

    /** For sliders: one undo step per drag, not per movement. */
    fun live(next: Snap) {
        if (sliderStart == null) sliderStart = snap
        snap = next
    }

    fun liveDone() {
        val start = sliderStart ?: return
        sliderStart = null
        undo.add(start)
        while (undo.size > MAX_STEPS) undo.removeAt(0)
        redo.clear()
    }

    fun stepBack() {
        val prev = undo.removeLastOrNull() ?: return
        snap?.let { redo.add(it) }
        snap = prev
        selected = -1
    }

    fun stepForward() {
        val next = redo.removeLastOrNull() ?: return
        snap?.let { undo.add(it) }
        snap = next
        selected = -1
    }

    /** Cuts, turns or flips the picture. Pen lines and text become part of it first. */
    fun reshape(change: (Bitmap) -> Bitmap) {
        val s = snap ?: return
        scope.launch {
            val next = withContext(Dispatchers.Default) { runCatching { change(PhotoEditor.bake(s)) }.getOrNull() }
            if (next == null) {
                toast("Not enough memory for that")
            } else {
                push(s.copy(bitmap = next, strokes = emptyList(), labels = emptyList()))
                selected = -1
            }
        }
    }

    LaunchedEffect(path) {
        val loaded = withContext(Dispatchers.IO) { runCatching { PhotoEditor.load(path) }.getOrNull() }
        if (loaded == null) {
            toast("This photo can't be edited")
            vm.back()
        } else {
            snap = Snap(loaded)
        }
    }
    // A new shape means a new crop area.
    LaunchedEffect(snap?.bitmap) {
        val b = snap?.bitmap ?: return@LaunchedEffect
        crop = CropBox(0f, 0f, b.width.toFloat(), b.height.toFloat())
        ratio = null
        ratioName = "Free"
        angle = 0f
    }

    fun leave() {
        if (undo.isEmpty()) vm.back() else askLeave = true
    }
    BackHandler { leave() }

    fun save(replace: Boolean) {
        val s = snap ?: return
        askSave = false
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { PhotoEditor.save(context, path, s, replace) } }
            saving = false
            result.onSuccess {
                context.imageLoader.memoryCache?.clear()
                context.imageLoader.diskCache?.clear()
                toast(if (replace) "Photo replaced" else "Saved as ${it.name}")
                vm.refresh()
                vm.back()
            }.onFailure { toast("Couldn't save: ${it.message ?: "not enough memory"}") }
        }
    }

    Column(Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding()) {
        // Top bar.
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton({ leave() }) { Icon(Icons.Outlined.Close, "Close", tint = Color.White) }
            Text("Edit", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton({ stepBack() }, enabled = undo.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Outlined.Undo, "Undo", tint = if (undo.isNotEmpty()) Color.White else Color(0xFF555555))
            }
            IconButton({ stepForward() }, enabled = redo.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Outlined.Redo, "Redo", tint = if (redo.isNotEmpty()) Color.White else Color(0xFF555555))
            }
            TextButton({ askSave = true }, enabled = snap != null && !saving) {
                Text("Save", color = Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }

        // The picture.
        val s = snap
        Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { size = it }) {
            if (s == null || size.width == 0) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            } else {
                val bw = s.bitmap.width.toFloat()
                val bh = s.bitmap.height.toFloat()
                val margin = with(density) { 12.dp.toPx() }
                val scale = min((size.width - 2 * margin) / bw, (size.height - 2 * margin) / bh)
                val ox = (size.width - bw * scale) / 2
                val oy = (size.height - bh * scale) / 2
                val paint = remember(s.tune) { PhotoEditor.paintFor(s.tune) }
                val grab = with(density) { 36.dp.toPx() }
                val level = if (tool == Tool.Rotate) angle else 0f
                val box = crop

                fun toBitmap(p: Offset) = Offset((p.x - ox) / scale, (p.y - oy) / scale)

                Canvas(
                    Modifier.fillMaxSize()
                        .pointerInput(tool, size, s.bitmap) {
                            when (tool) {
                                Tool.Crop -> {
                                    var handle = -1
                                    var at = Offset.Zero
                                    detectDragGestures(
                                        onDragStart = { p ->
                                            at = p
                                            val b = crop ?: return@detectDragGestures
                                            handle = hitCrop(b, p, ox, oy, scale, grab, ratio != null)
                                        },
                                        onDrag = { change, drag ->
                                            change.consume()
                                            at += drag
                                            val b = crop ?: return@detectDragGestures
                                            if (handle >= 0) {
                                                crop = dragCrop(
                                                    b, handle, drag / scale, toBitmap(at), ratio, bw, bh,
                                                )
                                            }
                                        },
                                    )
                                }

                                Tool.Draw -> detectDragGestures(
                                    onDragStart = { p -> current = listOf(toBitmap(p)) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        current = current + toBitmap(change.position)
                                    },
                                    onDragEnd = {
                                        val now = snap
                                        if (now != null && current.isNotEmpty()) {
                                            val width = min(bw, bh) * (0.004f + brush * 0.03f)
                                            push(now.copy(strokes = now.strokes + Stroke(current, color, width)))
                                        }
                                        current = emptyList()
                                    },
                                    onDragCancel = { current = emptyList() },
                                )

                                Tool.Text -> detectDragGestures(
                                    onDragStart = { p ->
                                        val now = snap ?: return@detectDragGestures
                                        val hit = labelAt(now.labels, toBitmap(p))
                                        selected = hit
                                        // One undo step for the whole move.
                                        if (hit >= 0) push(now)
                                    },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        val now = snap ?: return@detectDragGestures
                                        val i = selected
                                        if (i in now.labels.indices) {
                                            val l = now.labels[i]
                                            val moved = l.copy(
                                                x = (l.x + drag.x / scale).coerceIn(0f, bw),
                                                y = (l.y + drag.y / scale).coerceIn(0f, bh),
                                            )
                                            snap = now.copy(labels = now.labels.toMutableList().also { it[i] = moved })
                                        }
                                    },
                                )

                                // Twist with two fingers to turn the photo, as with the slider below.
                                Tool.Rotate -> detectTransformGestures { _, _, _, twist ->
                                    angle = (angle + twist).coerceIn(-45f, 45f)
                                }

                                else -> {}
                            }
                        }
                        .pointerInput(tool, size, s.bitmap) {
                            if (tool == Tool.Text) {
                                detectTapGestures { p ->
                                    selected = labelAt(snap?.labels.orEmpty(), toBitmap(p))
                                }
                            }
                        },
                ) {
                    drawIntoCanvas { c ->
                        val n: AndroidCanvas = c.nativeCanvas
                        n.save()
                        n.translate(ox, oy)
                        n.scale(scale, scale)
                        n.clipRect(0f, 0f, bw, bh)
                        if (level != 0f) {
                            val k = PhotoEditor.levelScale(s.bitmap.width, s.bitmap.height, level)
                            n.rotate(level, bw / 2, bh / 2)
                            n.scale(1 / k, 1 / k, bw / 2, bh / 2)
                        }
                        n.drawBitmap(s.bitmap, 0f, 0f, paint)
                        val drawing = if (current.size > 0) {
                            s.strokes + Stroke(current, color, min(bw, bh) * (0.004f + brush * 0.03f))
                        } else s.strokes
                        PhotoEditor.drawOverlay(n, drawing, s.labels)
                        n.restore()
                    }

                    // Frame round the chosen text.
                    if (tool == Tool.Text && selected in s.labels.indices) {
                        val b = PhotoEditor.labelBounds(s.labels[selected])
                        drawRect(
                            Accent,
                            Offset(ox + b.left * scale - 6, oy + b.top * scale - 6),
                            Size(b.width() * scale + 12, b.height() * scale + 12),
                            style = DrawStroke(2f),
                        )
                    }

                    if (tool == Tool.Crop && box != null) {
                        val l = ox + box.l * scale
                        val t = oy + box.t * scale
                        val r = ox + box.r * scale
                        val b = oy + box.b * scale
                        val shade = Color.Black.copy(alpha = 0.6f)
                        drawRect(shade, Offset(ox, oy), Size(bw * scale, t - oy))
                        drawRect(shade, Offset(ox, b), Size(bw * scale, oy + bh * scale - b))
                        drawRect(shade, Offset(ox, t), Size(l - ox, b - t))
                        drawRect(shade, Offset(r, t), Size(ox + bw * scale - r, b - t))
                        val line = Color.White.copy(alpha = 0.5f)
                        for (i in 1..2) {
                            val x = l + (r - l) * i / 3
                            val y = t + (b - t) * i / 3
                            drawLine(line, Offset(x, t), Offset(x, b), 1f)
                            drawLine(line, Offset(l, y), Offset(r, y), 1f)
                        }
                        drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = DrawStroke(3f))
                        for (cx in listOf(l, r)) for (cy in listOf(t, b)) drawCircle(Color.White, 11f, Offset(cx, cy))
                    }
                }
            }
            if (saving) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(enabled = false) {}, Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
                        Text("Saving…", color = Color.White, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            }
        }

        // Options of the chosen tool.
        Box(Modifier.fillMaxWidth().height(150.dp).background(Panel).padding(horizontal = 14.dp, vertical = 8.dp)) {
            if (s != null) when (tool) {
                Tool.Crop -> Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RATIOS) { r ->
                            Chip(r.name, ratioName == r.name) {
                                ratioName = r.name
                                ratio = r.value
                                val b = s.bitmap
                                val w = b.width.toFloat()
                                val h = b.height.toFloat()
                                crop = if (r.value == null) CropBox(0f, 0f, w, h) else {
                                    val cw = min(w, h * r.value)
                                    val ch = cw / r.value
                                    CropBox((w - cw) / 2, (h - ch) / 2, (w + cw) / 2, (h + ch) / 2)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.End) {
                        val full = crop?.let { it.l <= 0f && it.t <= 0f && it.r >= s.bitmap.width && it.b >= s.bitmap.height } != false
                        TextButton({
                            crop?.let { box -> reshape { PhotoEditor.crop(it, box) } }
                        }, enabled = !full) { Text("Apply crop", color = if (full) Color(0xFF666666) else Accent, fontWeight = FontWeight.Bold) }
                    }
                }

                Tool.Rotate -> Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                        ToolIcon("Left", Icons.Outlined.RotateLeft) { reshape { PhotoEditor.rotate(it, -90f) } }
                        ToolIcon("Right", Icons.Outlined.RotateRight) { reshape { PhotoEditor.rotate(it, 90f) } }
                        ToolIcon("Mirror", Icons.Outlined.Flip) { reshape { PhotoEditor.flip(it, true) } }
                        ToolIcon("Upside", Icons.Outlined.Flip, flipped = true) { reshape { PhotoEditor.flip(it, false) } }
                    }
                    Text("Twist the photo with two fingers, or use the slider", color = Soft, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Level", color = Soft, fontSize = 13.sp, modifier = Modifier.width(48.dp))
                        Slider(angle, { angle = it }, Modifier.weight(1f), valueRange = -45f..45f)
                        Text(
                            "${"%.0f".format(angle)}°", color = Color.White, fontSize = 13.sp,
                            modifier = Modifier.width(40.dp),
                        )
                        TextButton({ val a = angle; reshape { PhotoEditor.level(it, a) } }, enabled = abs(angle) >= 0.5f) {
                            Text("Apply", color = if (abs(angle) >= 0.5f) Accent else Color(0xFF666666), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Tool.Adjust -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    val t = s.tune
                    Param("Light", t.brightness, { live(s.copy(tune = t.copy(brightness = it))) }, ::liveDone)
                    Param("Contrast", t.contrast, { live(s.copy(tune = t.copy(contrast = it))) }, ::liveDone)
                    Param("Colour", t.saturation, { live(s.copy(tune = t.copy(saturation = it))) }, ::liveDone)
                    Param("Warmth", t.warmth, { live(s.copy(tune = t.copy(warmth = it))) }, ::liveDone)
                    TextButton(
                        { push(s.copy(tune = Tune(filter = s.tune.filter))) },
                        enabled = t.copy(filter = 0) != Tune(),
                    ) { Text("Reset", color = Accent) }
                }

                Tool.Filters -> {
                    val small = remember(s.bitmap) {
                        val k = 120f / max(s.bitmap.width, s.bitmap.height)
                        Bitmap.createScaledBitmap(
                            s.bitmap, (s.bitmap.width * k).toInt().coerceAtLeast(1), (s.bitmap.height * k).toInt().coerceAtLeast(1), true,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                        items(PhotoEditor.FILTERS.indices.toList()) { i ->
                            val chosen = s.tune.filter == i
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                if (!chosen) push(s.copy(tune = s.tune.copy(filter = i)))
                            }) {
                                val p = remember(i) { PhotoEditor.paintFor(Tune(filter = i)) }
                                Canvas(
                                    Modifier.size(78.dp).clip(RoundedCornerShape(10.dp))
                                        .border(if (chosen) 3.dp else 0.dp, if (chosen) Accent else Color.Transparent, RoundedCornerShape(10.dp)),
                                ) {
                                    drawIntoCanvas { c ->
                                        val n = c.nativeCanvas
                                        // Fills the square, cutting off what sticks out.
                                        val k = max(this.size.width / small.width, this.size.height / small.height)
                                        n.translate((this.size.width - small.width * k) / 2, (this.size.height - small.height * k) / 2)
                                        n.scale(k, k)
                                        n.drawBitmap(small, 0f, 0f, p)
                                    }
                                }
                                Text(PhotoEditor.FILTERS[i], color = if (chosen) Accent else Soft, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }

                Tool.Draw -> Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
                    Text("Draw on the photo with your finger", color = Soft, fontSize = 13.sp)
                    Colors(color) { color = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", color = Soft, fontSize = 13.sp, modifier = Modifier.width(48.dp))
                        Slider(brush, { brush = it }, Modifier.weight(1f))
                    }
                }

                Tool.Text -> Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
                    val label = s.labels.getOrNull(selected)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ askText = -1 }) { Text("Add text", color = Accent, fontWeight = FontWeight.Bold) }
                        if (label != null) {
                            TextButton({ askText = selected }) { Text("Change", color = Accent) }
                            IconButton({
                                push(s.copy(labels = s.labels.filterIndexed { i, _ -> i != selected }))
                                selected = -1
                            }) { Icon(Icons.Outlined.Delete, "Remove", tint = Color(0xFFFF6B6B)) }
                        } else {
                            Text("Drag the text to move it", color = Soft, fontSize = 13.sp)
                        }
                    }
                    if (label != null) {
                        Colors(label.color) { c ->
                            push(s.copy(labels = s.labels.toMutableList().also { it[selected] = label.copy(color = c) }))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Size", color = Soft, fontSize = 13.sp, modifier = Modifier.width(48.dp))
                            val short = min(s.bitmap.width, s.bitmap.height)
                            Slider(
                                label.size / short,
                                { v ->
                                    live(s.copy(labels = s.labels.toMutableList().also { it[selected] = label.copy(size = short * v) }))
                                },
                                Modifier.weight(1f),
                                valueRange = 0.03f..0.3f,
                                onValueChangeFinished = ::liveDone,
                            )
                        }
                    }
                }
            }
        }

        // Tools.
        Row(Modifier.fillMaxWidth().background(Ink).padding(vertical = 6.dp), Arrangement.SpaceEvenly) {
            for (t in Tool.entries) {
                val icon = when (t) {
                    Tool.Crop -> Icons.Outlined.Crop
                    Tool.Rotate -> Icons.Outlined.RotateRight
                    Tool.Adjust -> Icons.Outlined.Tune
                    Tool.Filters -> Icons.Outlined.PhotoFilter
                    Tool.Draw -> Icons.Outlined.Brush
                    Tool.Text -> Icons.Outlined.TextFields
                }
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        tool = t
                        angle = 0f
                        selected = -1
                    }.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, t.title, tint = if (tool == t) Accent else Soft)
                    Text(t.title, color = if (tool == t) Accent else Soft, fontSize = 11.sp)
                }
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
                    if (PhotoEditor.canReplace(path)) {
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
            text = { Text("Your changes will be lost.") },
            confirmButton = { TextButton({ askLeave = false; vm.back() }) { Text("Discard") } },
            dismissButton = { TextButton({ askLeave = false }) { Text("Keep editing") } },
        )
    }

    askText?.let { index ->
        val s = snap
        var text by remember(index) { mutableStateOf(if (index >= 0) s?.labels?.getOrNull(index)?.text.orEmpty() else "") }
        AlertDialog(
            onDismissRequest = { askText = null },
            title = { Text(if (index < 0) "Add text" else "Change text") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = {
                TextButton({
                    val now = snap
                    if (now != null && text.isNotBlank()) {
                        val short = min(now.bitmap.width, now.bitmap.height).toFloat()
                        if (index < 0) {
                            push(
                                now.copy(
                                    labels = now.labels + Label(
                                        text.trim(), now.bitmap.width / 2f, now.bitmap.height / 2f, short * 0.1f, color,
                                    ),
                                ),
                            )
                            selected = now.labels.size
                        } else if (index in now.labels.indices) {
                            push(now.copy(labels = now.labels.toMutableList().also { it[index] = it[index].copy(text = text.trim()) }))
                        }
                    }
                    askText = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ askText = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (on) Accent else Color(0xFF333333))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(text, color = if (on) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun ToolIcon(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, flipped: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = Color.White, modifier = if (flipped) Modifier.rotate(90f) else Modifier)
        Text(label, color = Soft, fontSize = 11.sp)
    }
}

@Composable
private fun Param(label: String, value: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(36.dp)) {
        Text(label, color = Soft, fontSize = 13.sp, modifier = Modifier.width(64.dp))
        Slider(
            value.toFloat(), { onChange(it.toInt()) }, Modifier.weight(1f),
            valueRange = -100f..100f, onValueChangeFinished = onDone,
        )
        Text("$value", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(36.dp))
    }
}

@Composable
private fun Colors(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        for (c in PALETTE) {
            val on = c.toArgb() == selected
            Box(
                Modifier.size(if (on) 30.dp else 26.dp).clip(CircleShape).background(c)
                    .border(if (on) 3.dp else 1.dp, if (on) Accent else Color(0xFF666666), CircleShape)
                    .clickable { onPick(c.toArgb()) },
            )
        }
    }
}

private fun labelAt(labels: List<Label>, at: Offset): Int {
    // The last one is drawn on top, so it is tried first.
    for (i in labels.indices.reversed()) {
        val b = PhotoEditor.labelBounds(labels[i])
        val pad = labels[i].size * 0.4f
        if (at.x in (b.left - pad)..(b.right + pad) && at.y in (b.top - pad)..(b.bottom + pad)) return i
    }
    return -1
}

/** Which part of the crop area is under the finger: 0-3 corners, 4-7 sides, 8 inside, -1 none. */
private fun hitCrop(b: CropBox, p: Offset, ox: Float, oy: Float, scale: Float, grab: Float, locked: Boolean): Int {
    val l = ox + b.l * scale
    val t = oy + b.t * scale
    val r = ox + b.r * scale
    val bo = oy + b.b * scale
    val corners = listOf(Offset(l, t), Offset(r, t), Offset(l, bo), Offset(r, bo))
    var best = -1
    var bestDistance = grab
    corners.forEachIndexed { i, c ->
        val d = hypot(p.x - c.x, p.y - c.y)
        if (d < bestDistance) { best = i; bestDistance = d }
    }
    if (best >= 0) return best
    if (!locked) {
        if (p.y in t..bo) {
            if (abs(p.x - l) < grab) return 4
            if (abs(p.x - r) < grab) return 6
        }
        if (p.x in l..r) {
            if (abs(p.y - t) < grab) return 5
            if (abs(p.y - bo) < grab) return 7
        }
    }
    return if (p.x in l..r && p.y in t..bo) 8 else -1
}

private fun dragCrop(b: CropBox, handle: Int, move: Offset, at: Offset, ratio: Float?, bw: Float, bh: Float): CropBox {
    when (handle) {
        8 -> {
            val dx = move.x.coerceIn(-b.l, bw - b.r)
            val dy = move.y.coerceIn(-b.t, bh - b.b)
            return CropBox(b.l + dx, b.t + dy, b.r + dx, b.b + dy)
        }
        4 -> return b.copy(l = (b.l + move.x).coerceIn(0f, b.r - MIN_CROP))
        6 -> return b.copy(r = (b.r + move.x).coerceIn(b.l + MIN_CROP, bw))
        5 -> return b.copy(t = (b.t + move.y).coerceIn(0f, b.b - MIN_CROP))
        7 -> return b.copy(b = (b.b + move.y).coerceIn(b.t + MIN_CROP, bh))
    }
    // A corner: the opposite one stays where it is.
    val left = handle == 0 || handle == 2
    val top = handle < 2
    val ax = if (left) b.r else b.l
    val ay = if (top) b.b else b.t
    val dirX = if (left) -1f else 1f
    val dirY = if (top) -1f else 1f
    var nx = at.x.coerceIn(0f, bw)
    var ny = at.y.coerceIn(0f, bh)
    if (ratio != null) {
        var w = max(abs(nx - ax), abs(ny - ay) * ratio)
        val availW = if (left) ax else bw - ax
        val availH = if (top) ay else bh - ay
        w = min(w, min(availW, availH * ratio)).coerceAtLeast(MIN_CROP)
        nx = ax + dirX * w
        ny = ay + dirY * (w / ratio)
    } else {
        if (abs(nx - ax) < MIN_CROP) nx = ax + dirX * MIN_CROP
        if (abs(ny - ay) < MIN_CROP) ny = ay + dirY * MIN_CROP
    }
    return CropBox(min(ax, nx).coerceAtLeast(0f), min(ay, ny).coerceAtLeast(0f), max(ax, nx).coerceAtMost(bw), max(ay, ny).coerceAtMost(bh))
}
