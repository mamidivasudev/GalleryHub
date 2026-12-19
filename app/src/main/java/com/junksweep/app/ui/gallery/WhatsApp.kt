package com.junksweep.app.ui.gallery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.junksweep.app.gallery.MediaItem

val WhatsAppGreen = Color(0xFF25D366)

/** A green speech bubble with a white phone in it. The colours are its own, so it is drawn untinted. */
val WhatsAppIcon: ImageVector = ImageVector.Builder("WhatsApp", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        pathData = addPathNodes(
            "M12,2 C6.48,2 2,6.48 2,12 c0,1.85 0.5,3.58 1.38,5.07 L2,22 l5.07,-1.35 C8.5,21.5 10.2,22 12,22 " +
                "c5.52,0 10,-4.48 10,-10 S17.52,2 12,2z"
        ),
        fill = androidx.compose.ui.graphics.SolidColor(WhatsAppGreen),
    )
    addPath(
        pathData = addPathNodes(
            "M9.31,11.395 c0.72,1.415 1.88,2.57 3.295,3.295 l1.1,-1.1 c0.135,-0.135 0.335,-0.18 0.51,-0.12 " +
                "0.56,0.185 1.165,0.285 1.785,0.285 0.275,0 0.5,0.225 0.5,0.5 V16 c0,0.275 -0.225,0.5 -0.5,0.5 " +
                "-4.695,0 -8.5,-3.805 -8.5,-8.5 0,-0.275 0.225,-0.5 0.5,-0.5 h1.75 c0.275,0 0.5,0.225 0.5,0.5 " +
                "0,0.625 0.1,1.225 0.285,1.785 0.055,0.175 0.015,0.37 -0.125,0.51 l-1.1,1.1z"
        ),
        fill = androidx.compose.ui.graphics.SolidColor(Color.White),
    )
}.build()

/** Sends the files straight to WhatsApp (or WhatsApp Business), skipping the share list. */
fun shareToWhatsApp(context: Context, items: List<MediaItem>) {
    val uris = ArrayList(items.mapNotNull { it.uri })
    if (uris.isEmpty()) return
    val type = if (items.all { it.isVideo }) "video/*" else if (items.none { it.isVideo }) "image/*" else "*/*"
    for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) {
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.setType(type).setPackage(app).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            // Try the next one.
        } catch (e: Exception) {
            Toast.makeText(context, "Couldn't open WhatsApp", Toast.LENGTH_SHORT).show()
            return
        }
    }
    Toast.makeText(context, "WhatsApp is not installed", Toast.LENGTH_SHORT).show()
}
