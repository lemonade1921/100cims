package io.github.lemonade1921.centcims.ui

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.lemonade1921.centcims.R

// Pine for what is climbed, sunrise orange for what is essential. The map uses the same two colours.
private val Light = lightColorScheme(
    primary = Color(0xFF1F6B4F), onPrimary = Color.White,
    primaryContainer = Color(0xFFB4EFD0), onPrimaryContainer = Color(0xFF00402B),
    secondary = Color(0xFF50655A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2E8DA), onSecondaryContainer = Color(0xFF1B3126),
    tertiary = Color(0xFF9C4510), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBC8), onTertiaryContainer = Color(0xFF6B2A00),
    background = Color(0xFFF7F8F0), onBackground = Color(0xFF191D18),
    surface = Color(0xFFF7F8F0), onSurface = Color(0xFF191D18),
    surfaceVariant = Color(0xFFDCE5DB), onSurfaceVariant = Color(0xFF414942),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F3EA),
    surfaceContainer = Color(0xFFEBEEE4), surfaceContainerHigh = Color(0xFFE5E9DF),
    surfaceContainerHighest = Color(0xFFDFE4D9),
    outline = Color(0xFF717971), outlineVariant = Color(0xFFC0C9BF),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8FD8B2), onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF0B5239), onPrimaryContainer = Color(0xFFB4EFD0),
    secondary = Color(0xFFB7CCBF), onSecondary = Color(0xFF23352B),
    secondaryContainer = Color(0xFF394C41), onSecondaryContainer = Color(0xFFD2E8DA),
    tertiary = Color(0xFFFFB68D), onTertiary = Color(0xFF552000),
    tertiaryContainer = Color(0xFF783200), onTertiaryContainer = Color(0xFFFFDBC8),
    background = Color(0xFF10150F), onBackground = Color(0xFFE0E4DA),
    surface = Color(0xFF10150F), onSurface = Color(0xFFE0E4DA),
    surfaceVariant = Color(0xFF414942), onSurfaceVariant = Color(0xFFC0C9BF),
    surfaceContainerLowest = Color(0xFF0B0F0A), surfaceContainerLow = Color(0xFF181D17),
    surfaceContainer = Color(0xFF1C211B), surfaceContainerHigh = Color(0xFF272B25),
    surfaceContainerHighest = Color(0xFF313630),
    outline = Color(0xFF8A938A), outlineVariant = Color(0xFF414942),
)

/** Whether the app is showing its dark theme, which may differ from the phone's. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** Android offers colours taken from the wallpaper from version 12 on. */
val hasWallpaperColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

private fun ColorScheme.onBlack() = copy(
    background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0E0C), surfaceContainer = Color(0xFF121512),
    surfaceContainerHigh = Color(0xFF1B1F1B), surfaceContainerHighest = Color(0xFF252A25),
)

@OptIn(ExperimentalTextApi::class)
private fun bricolage(weight: Int) = Font(
    R.font.bricolage_grotesque, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)
private val Display = FontFamily(bricolage(500), bricolage(700), bricolage(800))

private val Type = Typography().run {
    fun TextStyle.display(weight: Int) = copy(fontFamily = Display, fontWeight = FontWeight(weight))
    copy(
        displayLarge = displayLarge.display(800), displayMedium = displayMedium.display(800),
        displaySmall = displaySmall.display(800), headlineLarge = headlineLarge.display(700),
        headlineMedium = headlineMedium.display(700), headlineSmall = headlineSmall.display(700),
        titleLarge = titleLarge.display(700),
    )
}

@Composable
fun CentCimsTheme(dark: Boolean, black: Boolean, wallpaperColors: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = remember(context, dark, black, wallpaperColors) {
        val base = when {
            !wallpaperColors || !hasWallpaperColors -> if (dark) Dark else Light
            dark -> dynamicDarkColorScheme(context)
            else -> dynamicLightColorScheme(context)
        }
        if (dark && black) base.onBlack() else base
    }
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
            typography = Type,
            content = content,
        )
    }
}
