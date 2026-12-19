package com.junksweep.app.ui.gallery

import com.junksweep.app.gallery.folderName
import com.junksweep.app.ui.theme.DeleteRed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.junksweep.app.gallery.MediaItem
import com.junksweep.app.gallery.Source
import java.io.File

@Composable
fun TopRow(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            // Not an IconButton, which would trim the square's corners into a circle.
            Box(
                Modifier.padding(start = 8.dp, end = 4.dp).size(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = onBack),
                Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        actions()
    }
}

/** Square thumbnail; videos get a play badge. */
@Composable
fun Thumbnail(item: MediaItem, modifier: Modifier = Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
        AsyncImage(
            model = File(item.path),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        if (item.isVideo) {
            Icon(Icons.Filled.PlayCircle, null, tint = Color.White, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancel: String = "Cancel",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirm, color = if (confirm == "Delete") DeleteRed else Color.Unspecified)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancel) } },
    )
}

/** A grid of an album's pictures to pick its cover from. */
@Composable
fun CoverDialog(items: List<MediaItem>, onPick: (MediaItem) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a cover") },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.heightIn(max = 360.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(items, key = { it.path }) { item ->
                    Thumbnail(item, Modifier.aspectRatio(1f).clickable { onDismiss(); onPick(item) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Asked before anything is moved into Private. */
@Composable
fun LockDialog(count: Int, onYes: () -> Unit, onDismiss: () -> Unit) {
    val one = count == 1
    ConfirmDialog(
        title = if (one) "Do you want to lock this file?" else "Do you want to lock $count files?",
        text = (if (one) "It moves" else "They move") + " to Private and will not show in your gallery.",
        confirm = "Yes",
        onConfirm = onYes,
        onDismiss = onDismiss,
        cancel = "No",
    )
}

@Composable
fun NameDialog(title: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Album name") }) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onDone(name) }, enabled = name.isNotBlank()) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A short list to pick one entry from. */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    label: (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Text(
                        label(option),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onPick(option) }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The name of the folder that [path] sits in, shown to tell apart albums with the same name. */
fun placeOf(path: String): String {
    val parent = File(path).parentFile
    // The storage itself sits in no folder worth naming.
    if (File(path) == Environment.getExternalStorageDirectory()) return "Phone"
    return parent?.let { folderName(it.path) }.orEmpty()
}

fun titleOf(source: Source): String = when (source) {
    Source.All -> "All files"
    Source.Videos -> "Videos"
    Source.Recent -> "Last 30 days"
    Source.Favorites -> "Favorites"
    Source.LargeVideos -> "Large videos"
    Source.Screenshots -> "Screenshots"
    Source.Receipts -> "Receipts and bills"
    Source.Documents -> "Documents"
    Source.Forwards -> "WhatsApp forwards"
    Source.Copies -> "Exact copies"
    Source.Poor -> "Blurry and dark"
    Source.Trash -> "Recycle bin"
    Source.Private -> "Private"
    is Source.Folder -> folderName(source.path)
    is Source.Pinned -> folderName(source.path)
}

fun share(context: Context, items: List<MediaItem>) {
    val uris = ArrayList(items.mapNotNull { it.uri })
    if (uris.isEmpty()) return
    val type = if (items.all { it.isVideo }) "video/*" else if (items.none { it.isVideo }) "image/*" else "*/*"
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    intent.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(intent, "Share"))
    } catch (e: Exception) {
        Toast.makeText(context, "Couldn't share these files", Toast.LENGTH_SHORT).show()
    }
}

/** Opens the photo in whichever editor the phone has. */
fun edit(context: Context, item: MediaItem) {
    val uri = item.uri ?: return
    val intent = Intent(Intent.ACTION_EDIT)
        .setDataAndType(uri, if (item.isVideo) "video/*" else "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(intent, "Edit with"))
    } catch (e: Exception) {
        Toast.makeText(context, "No editor app found", Toast.LENGTH_SHORT).show()
    }
}
