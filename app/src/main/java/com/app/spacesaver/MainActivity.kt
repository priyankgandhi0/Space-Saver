package com.app.spacesaver

import android.os.Bundle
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
import com.app.spacesaver.ui.theme.SpaceSaverTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                // Bar icons follow the app's theme, not the phone's: white in dark, black in light.
                DisposableEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                            detectDarkMode = { dark },
                        ),
                        navigationBarStyle = SystemBarStyle.auto(
                            android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                            android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b),
                            detectDarkMode = { dark },
                        ),
                    )
                    onDispose {}
                }
                SpaceSaverTheme(darkTheme = dark) {
                    // Sets the default text colour to onBackground for every screen.
                    Surface(color = MaterialTheme.colorScheme.background) {
                        AppNavHost()
                    }
                }
            }
        }
    }
}
