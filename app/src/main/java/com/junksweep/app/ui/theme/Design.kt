package com.junksweep.app.ui.theme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

/** The accent colours of the icon tiles. */
object Accent {
    val Teal = Color(0xFF0E8F84)
    val Purple = Color(0xFF5E48C0)
    val Pink = Color(0xFFC62F66)
    val Amber = Color(0xFFC98312)
    val Green = Color(0xFF1E9150)
    val Blue = Color(0xFF1477C9)
    val Red = Color(0xFFC63B47)
}

/** A tile colour fading to a darker shade of itself. */
fun tileBrush(color: Color): Brush = Brush.linearGradient(listOf(color, lerp(color, Color.Black, 0.35f)))

/** The page behind every screen: a soft teal glow at the top fading into the base colour. */
fun Modifier.appBackground(): Modifier = composed {
    val base = MaterialTheme.colorScheme.background
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f).compositeOver(base)
    background(Brush.verticalGradient(0f to glow, 0.3f to base, 1f to base))
}

/** The see-through rounded panel used for cards and rows. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column(content = content) }
}

@Composable
fun IconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(tileBrush(color)), Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.54f))
    }
}

/** A small button that is filled when chosen, as in a row of choices. */
@Composable
fun Choice(label: String, selected: Boolean, icon: ImageVector? = null, caption: String? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimary else colors.onSurface
    Row(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primary else colors.surfaceContainerHigh)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Icon(it, null, tint = content, modifier = Modifier.size(18.dp)) }
        Column {
            Text(label, color = content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            caption?.let {
                Text(it, color = content.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp))
            }
        }
    }
}

/** [dot] puts a small coloured dot on the icon, to mark the tabs the user chose. */
class BarEntry(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val dot: Color? = null,
    /** A colour for the icon's own tile; without it the icon is plain. */
    val color: Color? = null,
    val onClick: () -> Unit,
)

/** The floating bottom bar, with the current tab sitting in a pill. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomBar(entries: List<BarEntry>, onHold: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    GlassCard(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
            entries.forEach { entry ->
                val tint = if (entry.selected) colors.onSurface else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (entry.selected) colors.secondaryContainer else Color.Transparent)
                        .combinedClickable(onLongClick = onHold, onClick = entry.onClick)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        if (entry.color != null) {
                            Box(
                                Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                                    .background(Brush.verticalGradient(listOf(entry.color.copy(alpha = 0.75f), entry.color))),
                                Alignment.Center,
                            ) { Icon(entry.icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                        } else {
                            Icon(entry.icon, null, tint = if (entry.selected) colors.primary else tint)
                        }
                        entry.dot?.let {
                            Box(
                                Modifier.align(Alignment.TopEnd).size(8.dp)
                                    .background(it, CircleShape)
                                    .border(1.dp, colors.surface, CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        entry.label,
                        color = tint,
                        // Small, so that a folder name like "Screenshots" fits with five tabs.
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 0.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The leaf in the top corner of the design. Only decoration. */
@Composable
fun Leaf(modifier: Modifier = Modifier) {
    val colour = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val blade = Path().apply {
            moveTo(0f, h)
            cubicTo(w * 0.05f, h * 0.3f, w * 0.45f, 0f, w, 0f)
            cubicTo(w * 0.9f, h * 0.6f, w * 0.5f, h, 0f, h)
            close()
        }
        drawPath(blade, Brush.linearGradient(listOf(colour.copy(alpha = 0.05f), colour.copy(alpha = 0.3f))))
        drawLine(colour.copy(alpha = 0.25f), start = androidx.compose.ui.geometry.Offset(0f, h),
            end = androidx.compose.ui.geometry.Offset(w * 0.85f, h * 0.12f), strokeWidth = 2f)
    }
}

private val APPS = mapOf(
    "whatsapp" to "com.whatsapp",
    "chatgpt" to "com.openai.chatgpt",
    "insta" to "com.instagram.android",
)

/** The package of the app a folder belongs to, going by its name. */
fun folderApp(name: String): String? = APPS.entries.firstOrNull { name.contains(it.key, ignoreCase = true) }?.value

/** The icon of the app a folder came from if it is installed, otherwise one for its kind. */
@Composable
fun FolderIcon(name: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface) {
    val context = LocalContext.current
    val app = remember(name) {
        folderApp(name)?.let { pkg ->
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    if (app != null) {
        Image(app, null, modifier)
        return
    }
    val lower = name.lowercase()
    val icon = when {
        "camera" in lower -> Icons.Outlined.PhotoCamera
        "screenshot" in lower -> Icons.Outlined.Smartphone
        lower == "download" || lower == "downloads" -> Icons.Outlined.Download
        lower == "pictures" -> Icons.Outlined.Image
        "movie" in lower -> Icons.Outlined.Movie
        "ringtone" in lower || "music" in lower -> Icons.Outlined.MusicNote
        "electronic" in lower -> Icons.Outlined.Memory
        else -> Icons.Outlined.Folder
    }
    Icon(icon, null, modifier, tint = tint)
}

/** Every button that deletes something. */
val DeleteRed = Color(0xFFFF4D4F)
