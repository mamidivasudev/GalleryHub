package com.junksweep.app.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.junksweep.app.gallery.GroupBy
import com.junksweep.app.gallery.MediaItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

/** One place in a photo grid: a picture, or the date heading above a run of them. */
sealed interface Timeline {
    val key: String

    data class Heading(val label: String, override val key: String) : Timeline

    data class Photo(val item: MediaItem) : Timeline {
        override val key: String get() = item.path
    }
}

private fun dayOfDate(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

/** Expects [items] newest first. */
fun timeline(items: List<MediaItem>, by: GroupBy): List<Timeline> {
    if (by == GroupBy.NONE) return items.map { Timeline.Photo(it) }
    val today = LocalDate.now()
    val thisYear = DateTimeFormatter.ofPattern("EEE, d MMMM")
    val otherYear = DateTimeFormatter.ofPattern("d MMMM yyyy")
    val month = DateTimeFormatter.ofPattern("MMMM yyyy")
    val out = ArrayList<Timeline>(items.size + 32)
    var last: String? = null
    items.forEach { item ->
        val day = dayOfDate(item.date)
        val label = when (by) {
            GroupBy.DAY -> when (day) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> day.format(if (day.year == today.year) thisYear else otherYear)
            }

            GroupBy.MONTH -> day.format(month)
            else -> day.year.toString()
        }
        if (label != last) {
            // The position keeps the key unique even if the list is not perfectly in order.
            out += Timeline.Heading(label, "heading:${out.size}:$label")
            last = label
        }
        out += Timeline.Photo(item)
    }
    return out
}

@Composable
fun DateHeading(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp),
    )
}

/**
 * Adds a handle on the right edge that can be dragged to jump through a long grid,
 * showing the month and year it has reached. It shows while the grid is moving.
 */
@Composable
fun FastScroll(
    grid: LazyGridState,
    rows: List<Timeline>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    /** Space at the bottom that something else covers; the handle stays above it. */
    bottomInset: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val thumb = with(density) { 48.dp.toPx() }
    val reach = with(density) { 44.dp.toPx() }
    var height by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragAt by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Only worth having once there are several screens to get through.
    val long by remember(grid) {
        derivedStateOf {
            val info = grid.layoutInfo
            info.visibleItemsInfo.isNotEmpty() && info.totalItemsCount > info.visibleItemsInfo.size * 3
        }
    }
    val fraction by remember(grid) {
        derivedStateOf {
            val info = grid.layoutInfo
            val last = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
            (grid.firstVisibleItemIndex.toFloat() / last).coerceIn(0f, 1f)
        }
    }
    val usable = enabled && long
    val at = if (dragging) dragAt else fraction
    val inset = with(density) { bottomInset.toPx() }
    val top = at * (height - inset - thumb).coerceAtLeast(0f)

    LaunchedEffect(grid.isScrollInProgress, dragging) {
        if (grid.isScrollInProgress || dragging) {
            shown = true
        } else {
            delay(1500)
            shown = false
        }
    }

    val canGrab by rememberUpdatedState(usable && shown)
    val thumbTop by rememberUpdatedState(top)
    val covered by rememberUpdatedState(inset)

    Box(
        modifier.onSizeChanged { height = it.height }.pointerInput(grid) {
            awaitEachGesture {
                // Looks first, so the pictures under the handle don't take the touch.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val onThumb = canGrab && down.position.x > size.width - reach &&
                    abs(down.position.y - (thumbTop + thumb / 2)) < thumb * 0.75f
                if (!onThumb) return@awaitEachGesture
                down.consume()
                val grip = down.position.y - thumbTop
                dragAt = thumbTop / (size.height - covered - thumb).coerceAtLeast(1f)
                dragging = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                        val finger = event.changes.firstOrNull { it.id == down.id }
                        if (finger == null || !finger.pressed) break
                        dragAt = ((finger.position.y - grip) / (size.height - covered - thumb).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val info = grid.layoutInfo
                        val last = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(0)
                        val target = (dragAt * last).roundToInt()
                        scope.launch { grid.scrollToItem(target) }
                    }
                } finally {
                    dragging = false
                }
            }
        },
    ) {
        content()
        if (usable && shown) {
            Box(
                Modifier.align(Alignment.TopEnd).offset { IntOffset(0, top.roundToInt()) }
                    .padding(end = 4.dp).size(32.dp, 48.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                Alignment.Center,
            ) { Icon(Icons.Filled.UnfoldMore, "Drag to scroll quickly", tint = MaterialTheme.colorScheme.onPrimary) }

            if (dragging) {
                val byKey = remember(rows) { rows.filterIsInstance<Timeline.Photo>().associateBy { it.key } }
                val label by remember(grid, byKey) {
                    derivedStateOf {
                        grid.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { byKey[it.key] }
                            ?.let { dayOfDate(it.item.date).format(DateTimeFormatter.ofPattern("MMM yyyy")) }
                    }
                }
                label?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(0, top.roundToInt()) }
                            .padding(end = 48.dp).height(48.dp).width(120.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}
