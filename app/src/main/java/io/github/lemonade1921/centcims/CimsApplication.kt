package io.github.lemonade1921.centcims

import android.app.Application
import android.content.pm.PackageManager
import io.github.lemonade1921.centcims.data.AscentStore
import io.github.lemonade1921.centcims.data.SettingsStore
import io.github.lemonade1921.centcims.data.Summit
import io.github.lemonade1921.centcims.data.loadSummits
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.maps.renderer.RenderingEngine
import java.util.Locale

/** The app is in Catalan whatever the language of the phone. */
val CATALAN: Locale = Locale.forLanguageTag("ca-ES")

private const val VULKAN_1_1 = 0x401000

class CimsApplication : Application() {
    val summits: List<Summit> by lazy { loadSummits(this) }
    val ascents: AscentStore by lazy { AscentStore(this) }
    val settings: SettingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        Locale.setDefault(CATALAN)
        // Vulkan 1.0 drivers are old and often slower than OpenGL ES, and some phones have no Vulkan at all.
        val vulkan = packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, VULKAN_1_1)
        MapLibre.getInstance(
            this, null, WellKnownTileServer.MapLibre,
            if (vulkan) RenderingEngine.Type.VULKAN else RenderingEngine.Type.OPENGL,
        )
        // Tell MapLibre we are offline, so it never queries the network state (we hold no such permission).
        MapLibre.setConnected(false)
    }
}
