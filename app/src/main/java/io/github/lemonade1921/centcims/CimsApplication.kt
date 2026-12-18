package io.github.lemonade1921.centcims

import android.app.Application
import io.github.lemonade1921.centcims.data.AscentStore
import io.github.lemonade1921.centcims.data.Summit
import io.github.lemonade1921.centcims.data.loadSummits
import org.maplibre.android.MapLibre
import java.util.Locale

/** The app is in Catalan whatever the language of the phone. */
val CATALAN: Locale = Locale.forLanguageTag("ca-ES")

class CimsApplication : Application() {
    val summits: List<Summit> by lazy { loadSummits(this) }
    val ascents: AscentStore by lazy { AscentStore(this) }

    override fun onCreate() {
        super.onCreate()
        Locale.setDefault(CATALAN)
        MapLibre.getInstance(this)
        // Tell MapLibre we are offline, so it never queries the network state (we hold no such permission).
        MapLibre.setConnected(false)
    }
}
