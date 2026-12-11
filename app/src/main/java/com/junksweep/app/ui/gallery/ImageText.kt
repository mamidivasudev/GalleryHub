package com.junksweep.app.ui.gallery

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.junksweep.app.gallery.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The words in a photo, read on the phone. Only Latin letters (English and the like) are recognised. */
private suspend fun readText(context: Context, path: String): String {
    val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, Uri.fromFile(File(path))) }
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    return try {
        suspendCancellableCoroutine { waiting ->
            reader.process(image)
                .addOnSuccessListener { waiting.resume(it.text) }
                .addOnFailureListener { waiting.resumeWithException(it) }
        }
    } finally {
        reader.close()
    }
}

@Composable
fun ExtractTextDialog(path: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    // Null while still reading.
    val result by produceState<Result<String>?>(null, path) { value = runCatching { readText(context, path) } }
    val text = result?.getOrNull().orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text in this photo") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                when {
                    result == null -> Text("Reading text…")
                    result?.isFailure == true -> Text("Couldn't read this photo.")
                    text.isBlank() -> Text("No text found in this photo.")
                    // Part of it can be picked out with a long press.
                    else -> SelectionContainer { Text(text) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(text))
                    Toast.makeText(context, "Text copied", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                enabled = text.isNotBlank(),
            ) { Text("Copy all") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Hands the photo to Google Lens, which is part of the Google app on most phones. */
fun lens(context: Context, item: MediaItem) {
    val uri = item.uri ?: return
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/*")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val manager = context.packageManager
    // The Google app has a share entry that goes straight to Lens; the older Lens app takes shares itself.
    val target = manager.queryIntentActivities(Intent(send).setPackage("com.google.android.googlequicksearchbox"), 0)
        .firstOrNull { it.activityInfo.name.contains("lens", ignoreCase = true) }
        ?: manager.queryIntentActivities(Intent(send).setPackage("com.google.ar.lens"), 0).firstOrNull()
    try {
        checkNotNull(target)
        context.startActivity(send.setClassName(target.activityInfo.packageName, target.activityInfo.name))
    } catch (e: Exception) {
        Toast.makeText(context, "Install or update the Google app to use Lens", Toast.LENGTH_LONG).show()
    }
}
