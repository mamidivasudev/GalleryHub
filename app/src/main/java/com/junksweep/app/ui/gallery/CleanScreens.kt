package com.junksweep.app.ui.gallery

import androidx.compose.material3.ButtonDefaults
import com.junksweep.app.ui.theme.DeleteRed
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.Route
import com.junksweep.app.gallery.Source
import com.junksweep.app.util.formatBytes
import java.io.File

private val pathSet = listSaver<Set<String>, String>({ it.toList() }, { it.toSet() })

@Composable
fun CleanScreen(vm: GalleryViewModel, onRemoveJunk: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    fun total(source: Source) = formatBytes(state.itemsFor(source).sumOf { it.size })

    Column(Modifier.fillMaxSize()) {
        TopRow("Clean", vm::back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigCard(
                    "Remove junk", "Scan for junk files", Icons.Filled.CleaningServices,
                    Color(0xFFFF3B3B), Modifier.weight(1f), onRemoveJunk,
                )
                BigCard(
                    "Quick organize", "Keep or delete, one by one", Icons.Filled.Collections,
                    Color(0xFF6C4DFF), Modifier.weight(1f),
                ) { vm.open(Route.Organize) }
            }
            RowCard("Storage breakdown", "See what is using space", Icons.Filled.PieChart, Color(0xFF00ACC1)) {
                vm.open(Route.Storage)
            }
            RowCard("Similar photos", "Find look-alike shots", Icons.Filled.Image, Color(0xFF2979FF)) {
                vm.open(Route.Similar)
            }
            RowCard("Blurry and dark photos", total(Source.Poor), Icons.Filled.BlurOn, Color(0xFF8D6E63)) {
                vm.open(Route.Grid(Source.Poor))
            }
            RowCard("Exact copies", total(Source.Copies), Icons.Filled.ContentCopy, Color(0xFF7C4DFF)) {
                vm.open(Route.Grid(Source.Copies))
            }
            RowCard("WhatsApp forwards", total(Source.Forwards), Icons.Filled.Forum, Color(0xFF00BFA5)) {
                vm.open(Route.Grid(Source.Forwards))
            }
            RowCard("Large videos", total(Source.LargeVideos), Icons.Filled.Videocam, Color(0xFF00C853)) {
                vm.open(Route.Grid(Source.LargeVideos))
            }
            RowCard("Screenshots", total(Source.Screenshots), Icons.Filled.Screenshot, Color(0xFFFF9100)) {
                vm.open(Route.Grid(Source.Screenshots))
            }
            RowCard("Empty the recycle bin", total(Source.Trash), Icons.Filled.Delete, DeleteRed) {
                vm.open(Route.Grid(Source.Trash))
            }
        }
    }
}

/** The Smart tab: every group the app finds by itself, in a grid that fills the screen without scrolling. */
@Composable
fun SmartScreen(vm: GalleryViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    fun total(source: Source): String {
        val list = state.itemsFor(source)
        return if (list.isEmpty()) "Nothing found" else "${list.size} · ${formatBytes(list.sumOf { it.size })}"
    }
    class Entry(val title: String, val subtitle: String, val icon: ImageVector, val color: Color, val route: Route)
    val entries = listOf(
        Entry("Receipts", total(Source.Receipts), Icons.Filled.Receipt, Color(0xFF00ACC1), Route.Grid(Source.Receipts)),
        Entry("Documents", total(Source.Documents), Icons.Filled.Description, Color(0xFF2979FF), Route.Grid(Source.Documents)),
        Entry("Forwards", total(Source.Forwards), Icons.Filled.Forum, Color(0xFF00BFA5), Route.Grid(Source.Forwards)),
        Entry("Exact copies", total(Source.Copies), Icons.Filled.ContentCopy, Color(0xFF7C4DFF), Route.Grid(Source.Copies)),
        Entry("Similar photos", "Look-alike shots", Icons.Filled.Image, Color(0xFF5C6BC0), Route.Similar),
        Entry("Blurry and dark", total(Source.Poor), Icons.Filled.BlurOn, Color(0xFF8D6E63), Route.Grid(Source.Poor)),
        Entry("Screenshots", total(Source.Screenshots), Icons.Filled.Screenshot, Color(0xFFFF9100), Route.Grid(Source.Screenshots)),
        Entry("Large videos", total(Source.LargeVideos), Icons.Filled.Videocam, Color(0xFF00C853), Route.Grid(Source.LargeVideos)),
    )
    Column(Modifier.fillMaxSize()) {
        TopRow("Smart", null)
        // Each row takes an equal share of what is left, so nothing needs scrolling.
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            entries.chunked(2).forEach { pair ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { e ->
                        ElevatedCard(onClick = { vm.open(e.route) }, modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
                                Badge(e.icon, e.color)
                                Spacer(Modifier.height(10.dp))
                                Text(e.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    e.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Badge(icon: ImageVector, color: Color) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(color), Alignment.Center) {
        Icon(icon, null, tint = Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BigCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    ElevatedCard(onClick = onClick, modifier = modifier.fillMaxHeight()) {
        Column(Modifier.padding(16.dp)) {
            Badge(icon, color)
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowCard(title: String, subtitle: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(icon, color)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun SimilarScreen(vm: GalleryViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    var chosen by rememberSaveable(stateSaver = pathSet) { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.loading) {
        if (!state.loading && state.similar == null) vm.findSimilar()
    }

    val sets = state.similar
    val selected = sets.orEmpty().flatten().filter { it.path in chosen }
    // The best copy in each set is the biggest file.
    val smart = sets.orEmpty().flatMap { set ->
        val best = set.maxBy { it.size }
        set.filter { it.path != best.path }.map { it.path }
    }.toSet()
    val smartOn = smart.isNotEmpty() && chosen == smart

    Column(Modifier.fillMaxSize()) {
        TopRow("${selected.size} selected", vm::back) {
            TextButton(onClick = vm::findSimilar, enabled = sets != null) { Text("Rescan") }
        }
        state.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
        }
        when {
            sets == null -> Column(
                Modifier.weight(1f).fillMaxWidth(),
                Arrangement.Center,
                Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(state.similarProgress)
            }

            sets.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                Text("No similar photos found")
            }

            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
                itemsIndexed(sets, key = { _, set -> set.first().path }) { index, set ->
                    val members = set.map { it.path }.toSet()
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Set ${index + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        val all = chosen.containsAll(members)
                        TextButton(onClick = { chosen = if (all) chosen - members else chosen + members }) {
                            Text(if (all) "Deselect" else "Select")
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(set, key = { it.path }) { item ->
                            val ticked = item.path in chosen
                            Box(
                                Modifier.size(150.dp).clip(RoundedCornerShape(10.dp)).clickable {
                                    chosen = if (ticked) chosen - item.path else chosen + item.path
                                }
                            ) {
                                Thumbnail(item, Modifier.matchParentSize())
                                Text(
                                    formatBytes(item.size),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.align(Alignment.BottomStart)
                                        .background(Color(0x99000000)).padding(4.dp),
                                )
                                if (ticked) {
                                    Box(Modifier.matchParentSize().background(Color(0x66000000)))
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!sets.isNullOrEmpty()) {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Switch(smartOn, { chosen = if (it) smart else emptySet() })
                    Text("Smart choice", Modifier.padding(start = 8.dp).weight(1f))
                    Button(
                        onClick = { confirm = true },
                        enabled = selected.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = DeleteRed, contentColor = Color.White),
                    ) {
                        Text("Delete (${formatBytes(selected.sumOf { it.size })})")
                    }
                }
            }
        }
    }

    if (confirm) {
        val wholeSets = sets.orEmpty().count { set -> set.all { it.path in chosen } }
        ConfirmDialog(
            title = if (settings.useRecycleBin) "Move to recycle bin?" else "Delete permanently?",
            text = "${selected.size} photo(s), ${formatBytes(selected.sumOf { it.size })}." +
                (if (wholeSets > 0) " In $wholeSets set(s) every copy is selected, so none will be left." else "") +
                (if (settings.useRecycleBin) "" else " This can't be undone."),
            confirm = "Delete",
            onConfirm = {
                vm.delete(selected.map { it.path })
                chosen = emptySet()
            },
            onDismiss = { confirm = false },
        )
    }
}

/** Go through photos one at a time; nothing is deleted until you confirm. */
@Composable
fun OrganizeScreen(vm: GalleryViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    var reviewed by rememberSaveable(stateSaver = pathSet) { mutableStateOf(emptySet<String>()) }
    var marked by rememberSaveable(stateSaver = pathSet) { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    val images = state.items.filterNot { it.isVideo }
    val current = images.firstOrNull { it.path !in reviewed }
    val toDelete = images.filter { it.path in marked }

    Column(Modifier.fillMaxSize()) {
        TopRow("Quick organize", vm::back) {
            TextButton(onClick = { confirm = true }, enabled = toDelete.isNotEmpty()) {
                Text("Delete ${toDelete.size}", color = if (toDelete.isEmpty()) Color.Unspecified else DeleteRed)
            }
        }
        state.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (current == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Text("All photos reviewed") }
        } else {
            AsyncImage(
                model = File(current.path),
                contentDescription = current.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
            )
            Text(
                "${current.name} · ${formatBytes(current.size)} · ${images.count { it.path !in reviewed }} left",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        marked = marked + current.path
                        reviewed = reviewed + current.path
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Delete", color = DeleteRed) }
                OutlinedButton(
                    onClick = { vm.toggleFavorite(listOf(current.path)) },
                    modifier = Modifier.weight(1f),
                ) { Text(if (current.path in state.favorites) "♥" else "♡") }
                Button(onClick = { reviewed = reviewed + current.path }, modifier = Modifier.weight(1f)) {
                    Text("Keep")
                }
            }
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = if (settings.useRecycleBin) "Move to recycle bin?" else "Delete permanently?",
            text = "${toDelete.size} photo(s), ${formatBytes(toDelete.sumOf { it.size })}." +
                if (settings.useRecycleBin) "" else " This can't be undone.",
            confirm = "Delete",
            onConfirm = {
                vm.delete(toDelete.map { it.path })
                marked = emptySet()
            },
            onDismiss = { confirm = false },
        )
    }
}
