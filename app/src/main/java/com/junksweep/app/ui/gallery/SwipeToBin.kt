package com.junksweep.app.ui.gallery

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * A drag straight down throws the item away.
 * It looks at events before the pager does, and only takes over once the drag is clearly
 * downward, so ordinary sideways swipes still change photos.
 */
fun Modifier.swipeToBin(
    /** Asked with where the finger landed, as a fraction of the width. */
    enabled: (x: Float) -> Boolean,
    onDrag: (moved: Offset, armed: Boolean) -> Unit,
    onDelete: (from: Offset) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val start = down.position
        // The very top is left alone: dragging down from there opens notifications.
        if (!enabled(start.x / size.width) || start.y < size.height * 0.08f) {
            return@awaitEachGesture
        }
        var dragging = false
        var armed = false
        var last = Offset.Zero
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            // A second finger means zooming, not throwing away.
            if (event.changes.size > 1) {
                armed = false
                break
            }
            val change = event.changes.first()
            val moved = change.position - start
            if (!dragging && moved.getDistance() > viewConfiguration.touchSlop * 0.75f) {
                if (!moved.isDownward()) break
                dragging = true
            }
            if (dragging) {
                change.consume()
                armed = moved.isDownward() && moved.y > size.height * 0.18f
                last = moved
                onDrag(moved, armed)
            }
            if (!change.pressed) break
        }
        // When deleting, the picture stays where it is so it can fly into the bin from there.
        if (armed) onDelete(last) else onDrag(Offset.Zero, false)
    }
}

/** Within about 30 degrees of straight down. */
private fun Offset.isDownward(): Boolean = y > 0 && abs(x) < y * 0.6f

@Composable
fun UndoBar(text: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFF2E3446),
        shadowElevation = 6.dp,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), color = Color.White)
            TextButton(onClick = onUndo) { Text("UNDO", color = Color(0xFF5DE0CF)) }
        }
    }
}
