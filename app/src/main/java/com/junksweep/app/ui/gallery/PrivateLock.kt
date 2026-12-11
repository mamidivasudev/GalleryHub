package com.junksweep.app.ui.gallery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.junksweep.app.gallery.GalleryViewModel
import com.junksweep.app.ui.AppLock
import com.junksweep.app.ui.theme.GlassCard

private const val MIN_PIN = 4
private const val MAX_PIN = 8

/** Asks for the fingerprint or the PIN, whichever was chosen in Settings, before showing the private folder. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LockScreen(vm: GalleryViewModel, onUnlocked: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    // Also turned on by "Reset PIN"; the old PIN stays until the new one has been typed twice.
    // With fingerprint chosen no PIN is needed: the fingerprint alone opens Private.
    val fingerFirst = remember { vm.prefs.settings.value.fingerFirst }
    val noPin = remember { !vm.prefs.hasPin }
    var creating by remember { mutableStateOf(noPin && !(fingerFirst && AppLock.hasBiometric(activity))) }
    var resetting by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    fun submit() {
        if (pin.length < MIN_PIN) return
        when {
            !creating -> if (vm.prefs.checkPin(pin)) onUnlocked() else error = "Wrong PIN"
            first == null -> first = pin
            first == pin -> {
                vm.prefs.setPin(pin)
                onUnlocked()
            }
            else -> {
                first = null
                error = "The PINs didn't match. Start again."
            }
        }
        pin = ""
    }

    fun showKeypad() {
        focus.requestFocus()
        keyboard?.show()
    }

    // A fingerprint or face stands in for a PIN that already exists; the phone's own screen lock doesn't.
    val biometric = !creating && AppLock.hasBiometric(activity)
    // With fingerprint chosen, the PIN boxes stay away until it is cancelled or "Use PIN" is tapped.
    var usePin by remember { mutableStateOf(!(fingerFirst && biometric)) }
    fun useBiometric() {
        keyboard?.hide()
        AppLock.authenticateBiometric(
            activity,
            "Open Private",
            negative = if (noPin) "Cancel" else "Use PIN",
            onFail = { code ->
                // Closing the box leaves the fingerprint button; only "Use PIN" or an error brings the keypad.
                // With no PIN there is no keypad to fall back to.
                if (!noPin && code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED) {
                    usePin = true
                }
            },
            onSuccess = onUnlocked,
        )
    }
    var asked by remember { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    // Some phones cancel a fingerprint box that opens before the screen has focus, so wait for it.
    LaunchedEffect(focused) {
        if (focused && !usePin && !asked) {
            asked = true
            useBiometric()
        }
    }
    // The keypad can't open while the fingerprint box is up, so this runs again once it has gone.
    LaunchedEffect(focused, usePin) { if (focused && usePin) showKeypad() }
    fun resetPin() {
        keyboard?.hide()
        val title = if (noPin) "Add a PIN" else "Reset PIN"
        AppLock.authenticateBiometric(activity, title, negative = "Cancel") {
            creating = true
            resetting = true
            first = null
            pin = ""
            error = ""
            usePin = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        Waves()
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth()) {
                Column {
                    TopRow("Private", vm::back)
                    Text(
                        "Your hidden photos & videos",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 56.dp),
                    )
                }
            }
            val typing = WindowInsets.isImeVisible
            Column(
                Modifier.fillMaxSize()
                    .consumeWindowInsets(WindowInsets.navigationBars)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Smaller while the keypad is up, so the boxes and button stay in view.
                Art(if (typing) 110.dp else 190.dp)
                Text(
                    when {
                        !usePin -> "Use your fingerprint"
                        !creating -> "Enter your PIN"
                        first != null -> if (resetting) "Enter the new PIN again" else "Enter the PIN again"
                        resetting -> "Enter a new PIN"
                        else -> "Create a PIN"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (creating) {
                    Text(
                        "$MIN_PIN to $MAX_PIN digits. Once it is set, your fingerprint works too.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (usePin) {
                    BasicTextField(
                        value = pin,
                        onValueChange = { value ->
                            pin = value.filter { it.isDigit() }.take(MAX_PIN)
                            error = ""
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.focusRequester(focus),
                        // The digits are never drawn: only a dot in a box for each one.
                        decorationBox = {
                            val boxes = maxOf(MIN_PIN, pin.length)
                            val side = if (boxes > 6) 32.dp else if (boxes > 4) 40.dp else 54.dp
                            Row(horizontalArrangement = Arrangement.spacedBy(if (boxes > 6) 6.dp else 10.dp)) {
                                repeat(boxes) { index ->
                                    Box(
                                        Modifier.size(side)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.surfaceContainer)
                                            .border(
                                                1.5.dp,
                                                if (index == pin.length) colors.primary else colors.primary.copy(alpha = 0.4f),
                                                RoundedCornerShape(12.dp),
                                            )
                                            .clickable { showKeypad() },
                                        Alignment.Center,
                                    ) {
                                        if (index < pin.length) Box(Modifier.size(12.dp).background(colors.onSurface, CircleShape))
                                    }
                                }
                            }
                        },
                    )
                    if (error.isNotEmpty()) Text(error, color = colors.error)
                    Button(
                        onClick = { submit() },
                        enabled = pin.length >= MIN_PIN,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(Icons.Outlined.Lock, null)
                        Spacer(Modifier.width(10.dp))
                        Text(if (creating) "OK" else "Unlock", style = MaterialTheme.typography.titleMedium)
                    }
                }
                // One thing at a time: the fingerprint, or the PIN with the fingerprint as a small link.
                if (biometric && !usePin) {
                    Method("Touch to use fingerprint", Icons.Outlined.Fingerprint, ::useBiometric)
                    // A new PIN asks for the fingerprint first, so nobody else can make one and walk in.
                    if (noPin) TextButton(onClick = ::resetPin) { Text("Add a backup PIN") }
                    else TextButton(onClick = { usePin = true }) { Text("Use PIN instead") }
                }
                if (biometric && usePin) {
                    TextButton(onClick = ::useBiometric) {
                        Icon(Icons.Outlined.Fingerprint, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Use fingerprint")
                    }
                    TextButton(onClick = ::resetPin) { Text("Forgot PIN?") }
                }
                if (creating) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, null, tint = colors.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "Private files are hidden from the gallery and other apps' photo pickers. " +
                                    "They are not encrypted, so a file manager can still find them.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Method(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GlassCard(Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)) {
            Icon(icon, label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(14.dp).size(34.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A shield with a padlock, over a photo and a film frame, inside two faint rings. */
@Composable
private fun Art(size: Dp) {
    val teal = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2
            drawCircle(teal.copy(alpha = 0.07f), radius)
            drawCircle(teal.copy(alpha = 0.10f), radius * 0.78f)
            drawCircle(teal.copy(alpha = 0.25f), radius, style = Stroke(1.5f))
        }
        Icon(Icons.Filled.Shield, null, Modifier.size(size * 0.7f).offset(y = -size * 0.07f), tint = teal.copy(alpha = 0.85f))
        Icon(Icons.Filled.Lock, null, Modifier.size(size * 0.3f).offset(y = -size * 0.1f), tint = Color(0xFF04332E))
        Frame(Icons.Filled.Image, size * 0.3f, Modifier.offset(x = -size * 0.17f, y = size * 0.26f).rotate(-9f))
        Frame(Icons.Filled.Movie, size * 0.27f, Modifier.offset(x = size * 0.18f, y = size * 0.27f).rotate(9f))
    }
}

@Composable
private fun Frame(icon: ImageVector, size: Dp, modifier: Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0E8F84))
            .border(2.dp, Color(0xFFBDF5EA), RoundedCornerShape(8.dp)),
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(size * 0.7f), tint = Color.White) }
}

/** The soft curves in the top corner and along the bottom. */
@Composable
private fun Waves() {
    val teal = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val top = Path().apply {
            moveTo(w * 0.5f, 0f)
            cubicTo(w * 0.7f, h * 0.14f, w * 0.85f, h * 0.08f, w, h * 0.19f)
            lineTo(w, 0f)
            close()
        }
        val bottom = Path().apply {
            moveTo(0f, h * 0.93f)
            cubicTo(w * 0.3f, h * 0.87f, w * 0.55f, h, w, h * 0.94f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(top, teal.copy(alpha = 0.09f))
        drawPath(bottom, teal.copy(alpha = 0.09f))
    }
}
