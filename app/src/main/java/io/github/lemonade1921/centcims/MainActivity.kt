package io.github.lemonade1921.centcims

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.lemonade1921.centcims.ui.CentCimsApp
import io.github.lemonade1921.centcims.ui.CentCimsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { CentCimsTheme { CentCimsApp() } }
    }
}
