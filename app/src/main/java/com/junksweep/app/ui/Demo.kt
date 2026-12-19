package com.junksweep.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junksweep.app.ui.theme.Accent
import com.junksweep.app.ui.theme.tileBrush
import kotlinx.coroutines.launch

private class Card(val title: String, val text: String, val picture: @Composable (Float) -> Unit)

private val cards = listOf(
    Card("Your photos stay on your phone", "Reading text in photos, smart groups and editing all happen on this phone. Nothing is uploaded.") {
        Icon(Icons.Filled.Lock, null, Modifier.size(120.dp), tint = Accent.Teal)
    },
    Card("Search inside photos", "Type a word in search and find photos with that word written in them. Receipts, Documents, Forwards and Copies are sorted for you on the Albums page.") {
        Icon(Icons.Filled.PhotoLibrary, null, Modifier.size(120.dp), tint = Accent.Teal)
    },
    Card("Swipe down to delete", "On an open photo, pull it down. You have 5 seconds to undo.") { DeletePicture(it) },
    Card("Swipe sideways", "Slide between your Albums and All files.") { SwipePicture(it) },
    Card("Everything in Menu", "Private, Clean, Recent, Bin, Favorites and Settings are one tap away.") { MenuPicture(it) },
    Card("Long press to select", "Press and hold the bottom bar to choose up to 3 folders for it.") { TabsPicture(it) },
    Card("One-hand mode", "Inside a folder, tap the arrow button to bring the screen down. Tap it again to move back.") {
        OneHandPicture(it)
    },
    Card("Press and hold", "Hold a photo to select many. Hold an album to hide it or change its cover.") { HoldPicture(it) },
)

/** Shown on first use, and again from Settings, to point out what is not obvious. */
@Composable
fun Demo(onDone: () -> Unit) {
    val pager = rememberPagerState { cards.size }
    val scope = rememberCoroutineScope()
    // Runs from 0 to 1 again and again; every picture is drawn from it.
    val time by rememberInfiniteTransition(label = "demo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "time",
    )
    BackHandler {
        if (pager.currentPage == 0) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    // A surface also keeps touches from reaching the gallery underneath.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDone) { Text("Skip") }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                val card = cards[page]
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(260.dp), Alignment.Center) { card.picture(time) }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        card.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(card.text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(cards.size) {
                    val on = it == pager.currentPage
                    Box(
                        Modifier.size(if (on) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(
                            if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        )
                    )
                }
            }
            val last = pager.currentPage == cards.lastIndex
            Button(
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (last) "Start" else "Next") }
        }
    }
}

@Composable
private fun Tile(color: Color, icon: ImageVector, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(tileBrush(color), RoundedCornerShape(size / 5)), Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size / 2))
    }
}

@Composable
private fun Finger(modifier: Modifier) {
    Icon(Icons.Filled.TouchApp, null, tint = MaterialTheme.colorScheme.onBackground, modifier = modifier.size(52.dp))
}

@Composable
private fun DeletePicture(time: Float) {
    val move = (time * 1.4f).coerceAtMost(1f)
    Tile(Accent.Red, Icons.Filled.Delete, 56.dp, Modifier.offset(y = 100.dp))
    Tile(
        Accent.Teal, Icons.Filled.Image, 120.dp,
        Modifier.offset(y = (-60 + 140 * move).dp).alpha(1f - move * 0.8f),
    )
    Finger(Modifier.offset(x = 30.dp, y = (-20 + 110 * move).dp))
}

@Composable
private fun SwipePicture(time: Float) {
    // Across and back again.
    val move = if (time < 0.5f) time * 2 else 2 - time * 2
    Tile(Accent.Purple, Icons.Filled.PhotoLibrary, 120.dp, Modifier.offset(x = (-150 * move).dp).alpha(1f - move))
    Tile(Accent.Blue, Icons.Filled.Image, 120.dp, Modifier.offset(x = (150 * (1 - move)).dp).alpha(move))
    Finger(Modifier.offset(x = (70 - 140 * move).dp, y = 70.dp))
}

@Composable
private fun MenuPicture(time: Float) {
    val entries = listOf(
        Accent.Pink to Icons.Filled.Settings,
        Accent.Purple to Icons.Filled.Lock,
        Accent.Red to Icons.Filled.Favorite,
    )
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        entries.forEachIndexed { i, (color, icon) ->
            // They appear one after another, the lowest first.
            val there = time > 0.15f * (entries.size - i)
            Tile(color, icon, 48.dp, Modifier.alpha(if (there) 1f else 0f))
        }
        Tile(Accent.Teal, Icons.Filled.Menu, 62.dp)
    }
}

@Composable
private fun TabsPicture(time: Float) {
    // The finger holds the bar, then the folders appear one by one.
    Row(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(22.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tile(Accent.Teal, Icons.Filled.PhotoLibrary, 38.dp)
        Tile(Accent.Amber, Icons.Filled.Folder, 38.dp, Modifier.alpha(if (time > 0.45f) 1f else 0.15f))
        Tile(Accent.Green, Icons.Filled.Folder, 38.dp, Modifier.alpha(if (time > 0.6f) 1f else 0.15f))
        Tile(Accent.Blue, Icons.Filled.Folder, 38.dp, Modifier.alpha(if (time > 0.75f) 1f else 0.15f))
        Tile(Accent.Purple, Icons.Filled.Menu, 38.dp)
    }
    // A ring that grows while the finger stays down.
    val held = (time / 0.4f).coerceAtMost(1f)
    Box(
        Modifier.offset(y = 6.dp).size((24 + 56 * held).dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f * (1f - held * 0.5f)), CircleShape),
    )
    Finger(Modifier.offset(x = 8.dp, y = 34.dp))
}

@Composable
private fun HoldPicture(time: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { column ->
                    Box {
                        Tile(Accent.Blue, Icons.Filled.Image, 68.dp)
                        if (time > 0.2f + 0.12f * (row * 3 + column)) {
                            Icon(
                                Icons.Filled.CheckCircle, null, tint = Color.White,
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    Finger(Modifier.offset(x = (-60 + 140 * time).dp, y = 60.dp).width(52.dp))
}

@Composable
private fun OneHandPicture(time: Float) {
    // Tapped a third of the way through; the screen slides down and stays there.
    val move = ((time - 0.35f) * 4).coerceIn(0f, 1f)
    Box(
        Modifier.size(150.dp, 250.dp).clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Row(
            Modifier.align(Alignment.TopCenter).offset(y = (14 + 100 * move).dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(2) { Tile(Accent.Blue, Icons.Filled.Image, 56.dp) }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(12.dp).size(42.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            Alignment.Center,
        ) {
            Icon(
                if (move > 0.5f) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown,
                null,
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
    Finger(Modifier.offset(x = 46.dp, y = if (time in 0.25f..0.45f) 110.dp else 124.dp))
}
