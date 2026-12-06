package com.gatobolso.cronicledroid.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Cronicle-Edge Brand Palette (#3f7ed5, #5890db, #7cafda, #9ccffa)
val CronicleBlue = Color(0xFF3F7ED5)
val CronicleBlueLight = Color(0xFF5890DB)
val CronicleBlueSoft = Color(0xFF9CCFFA)
val CronicleBlueDark = Color(0xFF2858A0)

val StatusSuccess = Color(0xFF2E9E5B)
val StatusWarning = Color(0xFFD97706)
val StatusError = Color(0xFFDC2626)
val StatusInfo = Color(0xFF3F7ED5)

private val LightColors = lightColorScheme(
    primary = CronicleBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9FA),
    onPrimaryContainer = Color(0xFF0E2F62),
    secondary = CronicleBlueLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EEF9),
    onSecondaryContainer = Color(0xFF1A365D),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF1E242D),
    surface = Color.White,
    onSurface = Color(0xFF1E242D),
    surfaceVariant = Color(0xFFEBEEF5),
    onSurfaceVariant = Color(0xFF5A6475),
    outline = Color(0xFFD0D7E2),
    error = StatusError,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = CronicleBlueLight,
    onPrimary = Color(0xFF071B36),
    primaryContainer = Color(0xFF1D3B6B),
    onPrimaryContainer = Color(0xFFDCE9FA),
    secondary = CronicleBlueSoft,
    onSecondary = Color(0xFF0D2340),
    secondaryContainer = Color(0xFF202A3A),
    onSecondaryContainer = Color(0xFFDCE9FA),
    background = Color(0xFF111418),
    onBackground = Color(0xFFE5EAF2),
    surface = Color(0xFF1A1F26),
    onSurface = Color(0xFFE5EAF2),
    surfaceVariant = Color(0xFF242B35),
    onSurfaceVariant = Color(0xFF9BA6B8),
    outline = Color(0xFF343D4B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

fun categoryAccentColor(colorName: String?): Color? = when (colorName?.lowercase()) {
    "red" -> Color(0xFFEF4444)
    "green" -> Color(0xFF22C55E)
    "blue" -> Color(0xFF3B82F6)
    "skyblue" -> Color(0xFF38BDF8)
    "yellow" -> Color(0xFFEAB308)
    "orange" -> Color(0xFFF97316)
    "purple" -> Color(0xFFA855F7)
    "gray", "grey" -> Color(0xFF6B7280)
    else -> null
}

@Composable
fun CronicleDroidTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        content = content
    )
}
