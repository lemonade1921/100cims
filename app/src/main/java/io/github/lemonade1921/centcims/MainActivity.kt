package io.github.lemonade1921.centcims

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
        setContent { CentCimsTheme { CentCimsApp() } }
    }
}
