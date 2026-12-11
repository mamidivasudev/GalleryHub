package com.junksweep.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import com.junksweep.app.ui.theme.DeleteRed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.MainViewModel
import com.junksweep.app.data.JunkCategory
import com.junksweep.app.data.JunkItem
import com.junksweep.app.util.displayPath
import com.junksweep.app.util.formatBytes
import java.io.File

private const val MAX_ROWS_PER_CATEGORY = 300

@Composable
fun CleanerScreen(vm: MainViewModel) {
    val state by vm.cleaner.collectAsStateWithLifecycle()
    var showConfirm by remember { mutableStateOf(false) }
    val selectedCount = state.selectedCount
    val selectedBytes = state.selectedBytes
    val busy = state.scanning || state.cleaning

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Text(
                    "Gallery Hub",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            item(key = "storage") { StorageCard(state.storageTotal, state.storageFree) }

            state.lastCleanMessage?.let { msg -> item(key = "message") { MessageCard(msg) } }

            when {
                state.scanning -> item(key = "scanning") { ProgressCard(state.progress) }
                state.cleaning -> item(key = "cleaning") { ProgressCard("Cleaning…") }
                !state.hasScanned -> item(key = "intro") { IntroCard() }
                else -> {
                    item(key = "summary") {
                        Text(
                            "Found ${formatBytes(state.totalJunkBytes)} to review",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    JunkCategory.entries.forEach { category ->
                        val items = state.results[category].orEmpty()
                        val expanded = category in state.expanded
                        item(key = "cat_${category.name}") {
                            CategoryCard(
                                category = category,
                                items = items,
                                selected = state.selected,
                                expanded = expanded,
                                onToggleAll = { vm.toggleCategory(category) },
                                onToggleExpand = { vm.toggleExpanded(category) },
                            )
                        }
                        if (expanded) {
                            items(items.take(MAX_ROWS_PER_CATEGORY), key = { it.id }) { item ->
                                JunkRow(
                                    item = item,
                                    checked = item.path in state.selected,
                                    onToggle = { vm.toggleItem(item) },
                                )
                            }
                            if (items.size > MAX_ROWS_PER_CATEGORY) {
                                item(key = "more_${category.name}") {
                                    Text(
                                        "…and ${items.size - MAX_ROWS_PER_CATEGORY} more. " +
                                            "Use the category checkbox to include them all.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 24.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.hasScanned && selectedCount > 0) {
                    OutlinedButton(
                        onClick = vm::scan,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) { Text("Rescan") }
                    Button(
                        onClick = { showConfirm = true },
                        enabled = !busy,
                        modifier = Modifier.weight(2f),
                        colors = ButtonDefaults.buttonColors(containerColor = DeleteRed, contentColor = Color.White),
                    ) {
                        Text(
                            if (selectedBytes > 0) "Clean ${formatBytes(selectedBytes)}"
                            else "Clean $selectedCount items"
                        )
                    }
                } else {
                    Button(
                        onClick = vm::scan,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (state.hasScanned) "Scan again" else "Scan for junk") }
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Delete selected items?") },
            text = {
                Text(
                    "$selectedCount item(s), ${formatBytes(selectedBytes)}, will be permanently " +
                        "deleted. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    vm.clean()
                }) { Text("Delete", color = DeleteRed) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StorageCard(total: Long, free: Long) {
    val used = (total - free).coerceAtLeast(0)
    val fraction = if (total > 0) used.toFloat() / total else 0f
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Internal storage", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${formatBytes(used)} used of ${formatBytes(total)} · ${formatBytes(free)} free",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProgressCard(text: String) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(16.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun IntroCard() {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Ready to scan", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Gallery Hub looks for app leftovers, empty folders, temp files, old APKs, " +
                    "WhatsApp media, duplicates and large files. You review everything before " +
                    "anything is deleted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MessageCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Text(text, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CategoryCard(
    category: JunkCategory,
    items: List<JunkItem>,
    selected: Set<String>,
    expanded: Boolean,
    onToggleAll: () -> Unit,
    onToggleExpand: () -> Unit,
) {
    val total = items.sumOf { it.size }
    val selectedCount = items.count { it.path in selected }
    val checkState = when {
        selectedCount == 0 -> ToggleableState.Off
        selectedCount == items.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = items.isNotEmpty(), onClick = onToggleExpand)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriStateCheckbox(
                state = checkState,
                onClick = onToggleAll,
                enabled = items.isNotEmpty(),
            )
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(category.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    category.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (items.isEmpty()) "Nothing found"
                    else "${items.size} item(s) · ${formatBytes(total)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (items.isNotEmpty()) {
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                )
            }
        }
    }
}

@Composable
private fun JunkRow(item: JunkItem, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                File(item.path).name.ifEmpty { item.path },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.note ?: displayPath(item.path),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            if (item.isDirectory && item.size == 0L) "empty" else formatBytes(item.size),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
