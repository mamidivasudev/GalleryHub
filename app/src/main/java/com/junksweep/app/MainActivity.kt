package com.junksweep.app

import androidx.compose.foundation.isSystemInDarkTheme
import com.junksweep.app.ui.theme.appBackground
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junksweep.app.gallery.GalleryPrefs
import com.junksweep.app.ui.AppLock
import com.junksweep.app.ui.AppLockScreen
import com.junksweep.app.ui.JunkSweepApp
import com.junksweep.app.ui.theme.JunkSweepTheme

class MainActivity : FragmentActivity() {

    private val prefs by lazy { GalleryPrefs.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by prefs.settings.collectAsStateWithLifecycle()
            // Keep the photos out of the recent-apps preview while the lock is on.
            LaunchedEffect(settings.appLock) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!settings.appLock)
                }
            }
            JunkSweepTheme(if (settings.followSystem) isSystemInDarkTheme() else settings.darkMode) {
                Surface(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).appBackground(),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    // The app is not drawn at all while locked, but remembers where it was.
                    val holder = rememberSaveableStateHolder()
                    if (settings.appLock && AppLock.locked) AppLockScreen()
                    else holder.SaveableStateProvider("app") { JunkSweepApp() }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onReturn(prefs.settings.value.appLock)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.onLeave(prefs.settings.value.appLock)
    }

    @Deprecated("Deprecated in Java")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        AppLock.onOpeningSomething()
        super.startActivityForResult(intent, requestCode, options)
    }
}
