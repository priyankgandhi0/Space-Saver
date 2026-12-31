package com.app.spacesaver

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.widget.WidgetUpdater
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import com.app.spacesaver.ads.AdsManager
import com.app.spacesaver.data.AppPreferences
import com.app.spacesaver.data.ThemeMode
import com.app.spacesaver.navigation.AppNavHost
import com.app.spacesaver.ui.onboarding.SplashScreen
import com.app.spacesaver.ui.theme.SpaceSaverTheme
import android.graphics.Color

class MainActivity : ComponentActivity() {
    private var widgetRoute by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetRoute = Routes.fromOutside(intent.getStringExtra(EXTRA_ROUTE))
    }

    /** Leaving the app: bring the widgets up to date with whatever was just cleaned or changed. */
    override fun onStop() {
        super.onStop()
        WidgetUpdater.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not after a rotation: the intent was already followed.
        if (savedInstanceState == null) widgetRoute = Routes.fromOutside(intent.getStringExtra(EXTRA_ROUTE))
        enableEdgeToEdge()
        AdsManager.start(this)
        setContent {
            // Follow the system font size, capped at 130% so layouts keep fitting.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = density.fontScale.coerceAtMost(1.3f))) {
                val prefs = remember { AppPreferences(applicationContext) }
                val mode by prefs.themeMode.collectAsState(initial = ThemeMode.System)
                val dark = when (mode) {
                    ThemeMode.System -> isSystemInDarkTheme()
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
                // Home screen widgets use the app's theme too.
                LaunchedEffect(mode) { WidgetUpdater.refresh(applicationContext) }
                // Bar icons follow the app's theme, not the phone's: white in dark, black in light.
                DisposableEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(
                            Color.TRANSPARENT,
                            Color.TRANSPARENT,
                            detectDarkMode = { dark },
                        ),
                        navigationBarStyle = SystemBarStyle.auto(
                            Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                            Color.argb(0x80, 0x1b, 0x1b, 0x1b),
                            detectDarkMode = { dark },
                        ),
                    )
                    onDispose {}
                }
                SpaceSaverTheme(darkTheme = dark) {
                    // Sets the default text colour to onBackground for every screen.
                    Surface(color = MaterialTheme.colorScheme.background) {
                        // On a fresh start the splash stays up while the launch ad loads and shows.
                        var launching by remember { mutableStateOf(!AdsManager.launchAdDone) }
                        if (launching) {
                            SplashScreen()
                            LaunchedEffect(Unit) {
                                AdsManager.showLaunchAd(this@MainActivity)
                                launching = false
                            }
                        } else {
                            AppNavHost(widgetRoute = widgetRoute, onWidgetRouteHandled = { widgetRoute = null })
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
    }
}
