package com.junksweep.app.ui.gallery

import com.junksweep.app.gallery.folderName
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.data.StorageInfo
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source
import com.junksweep.app.gallery.isScreenshot
import com.junksweep.app.util.formatBytes
import java.io.File

private class Part(val name: String, val size: Long, val color: Color)

/** What is using the phone's storage, by kind and then by folder. */
@Composable
fun StorageScreen(vm: GalleryViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val info = remember(state.items, state.trash, state.hidden) { StorageInfo.read() }
    val used = (info.total - info.free).coerceAtLeast(0)
    val parts = remember(state.items, state.trash, state.hidden, info) {
        val screenshots = state.items.filter { it.isScreenshot() }.sumOf { it.size }
        val photos = state.images.sumOf { it.size } - screenshots
        val videos = state.items.filter { it.isVideo }.sumOf { it.size }
        val bin = state.trash.sumOf { it.size }
        val private = state.hidden.sumOf { it.size }
        val other = (used - photos - screenshots - videos - bin - private).coerceAtLeast(0)
        listOf(
            Part("Photos", photos, Color(0xFF2979FF)),
            Part("Screenshots", screenshots, Color(0xFFFF9100)),
            Part("Videos", videos, Color(0xFF00C853)),
            Part("Recycle bin", bin, Color(0xFFFF3B3B)),
            Part("Private", private, Color(0xFF9C5CFF)),
            Part("Apps and other files", other, Color(0xFF8C9AB8)),
        )
    }
    val folders = remember(state.items) {
        state.items.groupBy { it.folder }
            .map { (path, items) -> Triple(path, items.size, items.sumOf { it.size }) }
            .sortedByDescending { it.third }
    }
    val biggest = folders.firstOrNull()?.third?.coerceAtLeast(1) ?: 1

    Column(Modifier.fillMaxSize()) {
        TopRow("Storage breakdown", vm::back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            item {
                Text(
                    "${formatBytes(used)} used of ${formatBytes(info.total)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text("${formatBytes(info.free)} free", color = MaterialTheme.colorScheme.onSurfaceVariant)
                // The coloured stretches share the bar in proportion to the whole storage.
                Row(
                    Modifier.padding(vertical = 12.dp).fillMaxWidth().height(14.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    parts.filter { it.size > 0 }.forEach {
                        Box(Modifier.weight(it.size.toFloat()).height(14.dp).background(it.color))
                    }
                    if (info.free > 0) Spacer(Modifier.weight(info.free.toFloat()))
                }
                parts.forEach {
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(it.color, CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(it.name, Modifier.weight(1f))
                        Text(formatBytes(it.size), fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "Folders with photos and videos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
                )
            }
            items(folders, key = { it.first }) { (path, count, size) ->
                Column(
                    Modifier.fillMaxWidth().clickable { vm.open(Route.Grid(Source.Pinned(path))) }.padding(vertical = 8.dp),
                ) {
                    Row {
                        Text(folderName(path), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatBytes(size), fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "$count item(s) · ${placeOf(path)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(
                        progress = { size.toFloat() / biggest },
                        modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
                    )
                }
            }
        }
    }
}
