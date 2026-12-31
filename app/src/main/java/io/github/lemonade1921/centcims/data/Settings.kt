package io.github.lemonade1921.centcims.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.net.toUri
import io.github.lemonade1921.centcims.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(@StringRes val label: Int) {
    System(R.string.theme_system), Light(R.string.theme_light), Dark(R.string.theme_dark)
}

data class Settings(
    val theme: ThemeMode = ThemeMode.System,
    /** Pure black background when the theme is dark, for OLED screens. */
    val black: Boolean = false,
    /** Colours from the wallpaper (Android 12 and newer). */
    val wallpaperColors: Boolean = false,
    /** Relief shading on the map. */
    val relief: Boolean = true,
    /** Folder the user picked for automatic backups, or null when they are off. */
    val backupFolder: Uri? = null,
    /** When the last automatic backup was written, in epoch milliseconds. */
    val lastBackup: Long? = null,
    val backupFailed: Boolean = false,
)

/** Kept in SharedPreferences so the theme is known before the first frame. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val settings: StateFlow<Settings> = state.asStateFlow()

    /** Call from the main thread. */
    fun update(change: (Settings) -> Settings) {
        val next = change(state.value)
        prefs.edit {
            putString("theme", next.theme.name)
            putBoolean("black", next.black)
            putBoolean("wallpaperColors", next.wallpaperColors)
            putBoolean("relief", next.relief)
            putString("backupFolder", next.backupFolder?.toString())
            putLong("lastBackup", next.lastBackup ?: 0)
            putBoolean("backupFailed", next.backupFailed)
        }
        state.value = next
    }

    private fun read() = Settings(
        theme = ThemeMode.entries.find { it.name == prefs.getString("theme", null) } ?: ThemeMode.System,
        black = prefs.getBoolean("black", false),
        wallpaperColors = prefs.getBoolean("wallpaperColors", false),
        relief = prefs.getBoolean("relief", true),
        backupFolder = prefs.getString("backupFolder", null)?.toUri(),
        lastBackup = prefs.getLong("lastBackup", 0).takeIf { it > 0 },
        backupFailed = prefs.getBoolean("backupFailed", false),
    )
}
