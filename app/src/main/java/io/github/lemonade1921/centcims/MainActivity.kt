package io.github.lemonade1921.centcims

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lemonade1921.centcims.data.ThemeMode
import io.github.lemonade1921.centcims.ui.CentCimsApp
import io.github.lemonade1921.centcims.ui.CentCimsTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        // Only the locale is set here, so font size, night mode and the rest still follow the phone.
        // It also covers texts from the libraries, such as the calendar.
        applyOverrideConfiguration(Configuration().apply { setLocale(CATALAN) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = (application as CimsApplication).settings
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            // The icons of the status bar follow the theme of the app, not the one of the phone.
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            CentCimsTheme(dark, settings.black, settings.wallpaperColors) { CentCimsApp() }
        }
    }
}
