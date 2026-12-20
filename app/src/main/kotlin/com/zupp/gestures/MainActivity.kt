package com.zupp.gestures

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zupp.gestures.data.SettingsRepository
import com.zupp.gestures.ui.app.AppRoot
import com.zupp.gestures.ui.theme.ZuppTheme

/**
 * Zupp's home screen activity. Declared with HOME + DEFAULT + LAUNCHER categories so it can
 * be selected as the device's default launcher and receives raw home-screen touches.
 */
class MainActivity : ComponentActivity() {

    /** Set by AppRoot; invoked when Home is pressed while Zupp is already the foreground home. */
    var onHomePress: (() -> Unit)? = null

    /**
     * True from onStop until the next onResume. When a HOME intent reaches onNewIntent while
     * this is true, the system is returning us from the background (another app); when it is
     * false, Home was pressed while Zupp was already the foreground home screen.
     */
    private var wasStopped = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        // A launcher must consume Back at its root. Compose BackHandlers registered later
        // (overlays, settings, onboarding) take priority whenever they are enabled.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent {
            val settings = SettingsRepository.get(this)
            val wallpaperColors by settings.wallpaperColors.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val dynamicAccent = remember(wallpaperColors) {
                if (wallpaperColors) dynamicDarkColorScheme(context).primary else null
            }
            ZuppTheme(dynamicAccent = dynamicAccent) {
                AppRoot(settings = settings)
            }
        }
    }

    override fun onStop() {
        wasStopped = true
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        wasStopped = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val isHome = intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)
        if (!isHome) return
        // Returning from another app delivers HOME after onStop (before or around onStart),
        // while pressing Home on the home screen arrives without ever stopping the activity.
        if (!wasStopped) {
            onHomePress?.invoke()
        }
    }
}
