package com.junksweep.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Color(0xFF00897B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2DFDB),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635F),
    background = Color(0xFFF7FAF9),
    surface = Color(0xFFF7FAF9),
    secondaryContainer = Color(0xFFCCE8E3),
    onSecondaryContainer = Color(0xFF05201C),
    surfaceVariant = Color(0xFFDAE5E2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F6F4),
    surfaceContainer = Color(0xFFEBF2F0),
    surfaceContainerHigh = Color(0xFFE5EDEB),
    surfaceContainerHighest = Color(0xFFDFE8E6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF14DCC0),
    onPrimary = Color(0xFF00221D),
    primaryContainer = Color(0xFF0B4F48),
    onPrimaryContainer = Color(0xFFBDF5EA),
    secondary = Color(0xFF9FD3CA),
    background = Color(0xFF031113),
    onBackground = Color(0xFFEAF4F3),
    surface = Color(0xFF031113),
    onSurface = Color(0xFFEAF4F3),
    onSurfaceVariant = Color(0xFFA9BEBC),
    secondaryContainer = Color(0xFF0F3B37),
    onSecondaryContainer = Color(0xFFD5F7F0),
    surfaceVariant = Color(0xFF1B3336),
    outline = Color(0xFF557376),
    outlineVariant = Color(0xFF1F3C3F),
    surfaceContainerLowest = Color(0xFF020B0C),
    surfaceContainerLow = Color(0xFF071A1C),
    surfaceContainer = Color(0xFF0B2022),
    surfaceContainerHigh = Color(0xFF122A2D),
    surfaceContainerHighest = Color(0xFF1A3538),
)

@Composable
fun JunkSweepTheme(darkMode: Boolean? = null, content: @Composable () -> Unit) {
    // The design is a dark one, so that is how the app starts. Settings can turn it off.
    val dark = darkMode ?: true
    // Keep the status and navigation bar icons readable when the app overrides the phone.
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content,
    )
}
