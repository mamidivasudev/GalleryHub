package com.junksweep.app.ui.gallery

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

private class Drag(val anchor: Int, val before: Set<String>, val adding: Boolean)

/**
 * Long-press a picture and slide the finger to select everything from there to where it is now.
 * Starting on one that is already selected clears the range instead. Holding near the top or
 * bottom edge scrolls the grid.
 *
 * The items must not handle long presses themselves.
 */
@Composable
fun Modifier.dragToSelect(
    grid: LazyGridState,
    paths: List<String>,
    chosen: Set<String>,
    onChange: (Set<String>) -> Unit,
): Modifier {
    val view = LocalView.current
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val currentPaths by rememberUpdatedState(paths)
    val currentChosen by rememberUpdatedState(chosen)
    val change by rememberUpdatedState(onChange)
    var drag by remember { mutableStateOf<Drag?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var height by remember { mutableStateOf(0) }

    fun indexAt(point: Offset): Int? {
        // Item positions are measured from after the top padding.
        val y = point.y + grid.layoutInfo.viewportStartOffset
        val key = grid.layoutInfo.visibleItemsInfo.firstOrNull {
            point.x >= it.offset.x && point.x < it.offset.x + it.size.width &&
                y >= it.offset.y && y < it.offset.y + it.size.height
        }?.key
        // Looked up by key, as date headings also take up places in the grid.
        return currentPaths.indexOf(key).takeIf { it >= 0 }
    }

    fun extend() {
        val now = drag ?: return
        val index = indexAt(finger) ?: return
        val all = currentPaths
        if (now.anchor > all.lastIndex || index > all.lastIndex) return
        val range = all.subList(minOf(now.anchor, index), maxOf(now.anchor, index) + 1).toSet()
        change(if (now.adding) now.before + range else now.before - range)
    }

    LaunchedEffect(drag) {
        while (drag != null) {
            val speed = when {
                finger.y < edge -> -(edge - finger.y)
                finger.y > height - edge -> finger.y - (height - edge)
                else -> 0f
            }
            if (speed != 0f) {
                grid.scrollBy(speed * 0.25f)
                extend()
            }
            withFrameNanos { }
        }
    }

    return pointerInput(Unit) {
        awaitEachGesture {
            // Looking before the items do, so that once selecting they don't also see a tap.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Null means the finger stayed put for the whole of the long-press time.
            val moved = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val finger1 = event.changes.firstOrNull { it.id == down.id }
                    if (finger1 == null || !finger1.pressed || event.changes.size > 1 ||
                        (finger1.position - down.position).getDistance() > viewConfiguration.touchSlop
                    ) break
                }
                true
            }
            if (moved != null) return@awaitEachGesture
            val anchor = indexAt(down.position) ?: return@awaitEachGesture
            val path = currentPaths.getOrNull(anchor) ?: return@awaitEachGesture
            height = size.height
            finger = down.position
            val started = Drag(anchor, currentChosen, adding = path !in currentChosen)
            drag = started
            extend()
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    val moving = event.changes.firstOrNull { it.id == down.id }
                    if (moving == null || !moving.pressed) break
                    finger = moving.position
                    extend()
                }
            } finally {
                drag = null
            }
        }
    }
}
