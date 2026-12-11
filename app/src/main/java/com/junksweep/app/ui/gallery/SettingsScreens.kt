package com.junksweep.app.ui.gallery

import com.junksweep.app.ui.theme.OptionRow
import com.junksweep.app.ui.theme.GlassCard
import com.junksweep.app.ui.theme.Choice
import com.junksweep.app.ui.theme.Accent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import com.junksweep.app.ui.AppLock
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.gallery.ResumeMode

@Composable
fun SettingsScreen(vm: GalleryViewModel) {
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    var resumeMenu by remember { mutableStateOf(false) }
    val activity = LocalContext.current as FragmentActivity

    fun lock(on: Boolean) {
        // Both directions need a fingerprint, so nobody else can switch it off.
        if (!AppLock.isAvailable(activity)) {
            if (on) {
                Toast.makeText(activity, "Set up a screen lock on your phone first", Toast.LENGTH_LONG).show()
            } else {
                vm.prefs.save(settings.copy(appLock = false))
            }
        } else {
            AppLock.authenticate(activity, if (on) "Turn on app lock" else "Turn off app lock") {
                AppLock.unlock()
                vm.prefs.save(vm.prefs.settings.value.copy(appLock = on))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth()) {
            Icon(
                Icons.Outlined.Settings,
                null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(64.dp),
            )
            Column {
                TopRow("Settings", vm::back)
                Text(
                    "Customize your gallery experience",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 56.dp, bottom = 8.dp),
                )
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Section("Security", Icons.Outlined.Shield, MaterialTheme.colorScheme.primary)
            GlassCard(Modifier.fillMaxWidth()) {
                Toggle(
                    "App lock", "Ask for your fingerprint or screen lock to open this gallery",
                    Icons.Outlined.Lock, Accent.Purple, settings.appLock, ::lock,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OptionRow(
                    "Open Private with", "Asked first when you tap Private",
                    Icons.Outlined.Fingerprint, Accent.Teal, trailing = {},
                )
                // The choices sit under the title, as there is no room beside it.
                Row(
                    Modifier.padding(start = 72.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Choice("PIN", !settings.fingerFirst) {
                        // Leaving fingerprint asks for it, or anyone could switch and make their own PIN.
                        if (settings.fingerFirst && AppLock.hasBiometric(activity)) {
                            AppLock.authenticateBiometric(activity, "Open Private with PIN", negative = "Cancel") {
                                vm.prefs.save(vm.prefs.settings.value.copy(fingerFirst = false))
                            }
                        } else {
                            vm.prefs.save(settings.copy(fingerFirst = false))
                        }
                    }
                    Choice("Fingerprint", settings.fingerFirst) {
                        if (AppLock.hasBiometric(activity)) {
                            vm.prefs.save(settings.copy(fingerFirst = true))
                        } else {
                            Toast.makeText(activity, "Add a fingerprint in your phone's settings first", Toast.LENGTH_LONG)
                                .show()
                        }
                    }
                }
            }
            Section("Playback", Icons.Outlined.PlayCircle, MaterialTheme.colorScheme.primary)
            GlassCard(Modifier.fillMaxWidth()) {
                Toggle(
                    "Play instantly", "Videos play when opened, without tapping Play",
                    Icons.Outlined.PlayArrow, Accent.Blue, settings.playInstantly,
                ) { vm.prefs.save(settings.copy(playInstantly = it)) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OptionRow(
                    "Resume playback", "Continue where you left off",
                    Icons.Outlined.Replay, Accent.Purple, { resumeMenu = true },
                ) {
                    Box {
                        Choice(settings.resume.label + "  ▾", selected = false) { resumeMenu = true }
                        DropdownMenu(resumeMenu, { resumeMenu = false }) {
                            ResumeMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        resumeMenu = false
                                        vm.prefs.save(settings.copy(resume = mode))
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Section("Files & Delete", Icons.Outlined.Delete, Color(0xFFFF6B81))
            GlassCard(Modifier.fillMaxWidth()) {
                Toggle(
                    "Move to recycle bin instead of permanently deleting",
                    "Deleted photos can be restored until you empty the bin",
                    Icons.Outlined.Delete, Accent.Amber, settings.useRecycleBin,
                ) { vm.prefs.save(settings.copy(useRecycleBin = it)) }
            }
            Section("Appearance", Icons.Outlined.Palette, MaterialTheme.colorScheme.primary)
            GlassCard(Modifier.fillMaxWidth()) {
                Toggle(
                    "Dark mode", "Use a dark theme for a comfortable view",
                    Icons.Outlined.DarkMode, Accent.Blue, settings.darkMode ?: true,
                ) { vm.prefs.save(settings.copy(darkMode = it)) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Section(title: String, icon: ImageVector, color: Color) {
    Row(
        Modifier.padding(start = 4.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Toggle(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    OptionRow(title, subtitle, icon, color, { onChange(!checked) }) { Switch(checked, onChange) }
}
