package com.junksweep.app.ui

import android.os.SystemClock
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** Whether the app is locked right now. Lives as long as the process, so rotating doesn't relock. */
object AppLock {
    // After opening another app from here (share, edit, camera…), coming straight back stays unlocked.
    private const val RETURN_GRACE_MS = 2 * 60 * 1000L
    private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    var locked by mutableStateOf(true)
        private set

    private var authenticating = false
    private var openedSomething = false
    private var leftAt = 0L

    /** Call when this app itself starts another screen. */
    fun onOpeningSomething() {
        openedSomething = true
    }

    fun onLeave(enabled: Boolean) {
        if (!enabled) {
            // Switching the lock on later must not lock the app on the spot.
            locked = false
            return
        }
        if (authenticating) return
        leftAt = SystemClock.elapsedRealtime()
        if (!openedSomething) locked = true
    }

    fun onReturn(enabled: Boolean) {
        if (enabled && openedSomething && leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > RETURN_GRACE_MS) {
            locked = true
        }
        openedSomething = false
        leftAt = 0
    }

    fun unlock() {
        locked = false
    }

    /** False when the phone has no fingerprint, PIN, pattern or password set up. */
    fun isAvailable(activity: FragmentActivity): Boolean =
        BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    /** A fingerprint or face the phone can check, not counting its screen-lock PIN. */
    fun hasBiometric(activity: FragmentActivity): Boolean =
        BiometricManager.from(activity).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    fun authenticate(activity: FragmentActivity, title: String, onSuccess: () -> Unit) {
        show(
            activity,
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle("Use your fingerprint or screen lock")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build(),
            onSuccess,
        )
    }

    /** Fingerprint or face only, so the phone's screen-lock PIN can't stand in for the app's own PIN. */
    fun authenticateBiometric(
        activity: FragmentActivity,
        title: String,
        /** Told why, when the box closes without a match. */
        onFail: (Int) -> Unit = {},
        negative: String = "Use PIN",
        onSuccess: () -> Unit,
    ) {
        show(
            activity,
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setAllowedAuthenticators(BIOMETRIC_WEAK)
                .setNegativeButtonText(negative)
                // A face match opens straight away, without a second tap.
                .setConfirmationRequired(false)
                .build(),
            onSuccess,
            onFail,
        )
    }

    private fun show(
        activity: FragmentActivity,
        prompt: BiometricPrompt.PromptInfo,
        onSuccess: () -> Unit,
        onFail: (Int) -> Unit = {},
    ) {
        // Android silently drops a request made now, which would leave the app waiting for ever.
        if (activity.supportFragmentManager.isStateSaved) return
        authenticating = true
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authenticating = false
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                authenticating = false
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                if (!cancelled) Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show()
                onFail(errorCode)
            }
        }
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(prompt)
    }
}

@Composable
fun AppLockScreen() {
    val activity = LocalContext.current as FragmentActivity
    // Ask once by itself each time the screen is shown; after a cancel the button asks again.
    var asked by remember { mutableStateOf(false) }

    fun ask() {
        // If every screen lock was removed from the phone there is nothing to check against.
        if (!AppLock.isAvailable(activity)) AppLock.unlock()
        else AppLock.authenticate(activity, "Unlock Gallery Hub", AppLock::unlock)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!asked) {
            asked = true
            ask()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { asked = false }

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.Fingerprint,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text("Gallery Hub is locked", style = MaterialTheme.typography.titleLarge)
        Button(onClick = ::ask) { Text("Unlock") }
    }
}
