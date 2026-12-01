package com.example.gallery

import android.graphics.Color as AColor
import android.os.Bundle
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.example.gallery.data.lock.AppLockRepository
import com.example.gallery.ui.lock.LockScreen
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallery.data.repo.GalleryRepository
import com.example.gallery.data.settings.SettingsRepository
import com.example.gallery.data.settings.ThemeMode
import com.example.gallery.ui.GalleryRoot
import com.example.gallery.ui.SplashOverlay
import com.example.gallery.ui.permission.MediaPermissions
import com.example.gallery.ui.theme.GalleryTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var repository: GalleryRepository

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    lateinit var appLock: AppLockRepository

    @Volatile
    private var overlayDrawn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        // Animated splash only on a cold start: first launch of this process, not a recreate.
        val coldStart = savedInstanceState == null && !splashShownThisProcess
        splashShownThisProcess = true
        // System splash stays only until the identical Compose splash has drawn its first frame.
        splash.setKeepOnScreenCondition { coldStart && !overlayDrawn }
        // Remove the system splash instantly; the Compose layer underneath looks the same.
        splash.setOnExitAnimationListener { it.remove() }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Secure from the very first frame if we start locked.
        applySecure(appLock.locked.value || appLock.config.value.let { it.enabled && it.hideInRecents })
        setContent {
            val mode by settings.themeMode.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Edge-to-edge with status/nav bar icons matching the app theme (not just the system).
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(AColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val locked by appLock.locked.collectAsStateWithLifecycle()
            val lockConfig by appLock.config.collectAsStateWithLifecycle()
            // FLAG_SECURE on the lock screen, and on every screen with "Hide in recent apps".
            LaunchedEffect(locked, lockConfig.enabled, lockConfig.hideInRecents) {
                applySecure(locked || (lockConfig.enabled && lockConfig.hideInRecents))
            }
            GalleryTheme(darkTheme = dark) {
                var showSplash by remember { mutableStateOf(coldStart) }
                // App content is not composed at all while locked; its saved UI state (navigation,
                // scroll) is restored after unlock.
                val holder = rememberSaveableStateHolder()
                Box(Modifier.fillMaxSize()) {
                    if (locked) {
                        LockScreen(appLock, lockConfig)
                    } else {
                        holder.SaveableStateProvider("app") { GalleryRoot() }
                    }
                    if (showSplash) {
                        SplashOverlay(
                            isReady = { locked || !MediaPermissions.hasAccess(this@MainActivity) || repository.allMedia.value != null },
                            onFirstFrame = { overlayDrawn = true },
                            onFinished = { showSplash = false },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLock.onForeground()
    }

    override fun onStop() {
        super.onStop()
        // Rotation is handled in-place (configChanges); never start the lock clock for a recreate.
        if (!isChangingConfigurations) appLock.onBackground()
    }

    private fun applySecure(secure: Boolean) {
        if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private companion object {
        var splashShownThisProcess = false
    }
}
