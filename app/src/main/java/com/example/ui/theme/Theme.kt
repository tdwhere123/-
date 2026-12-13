package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode {
    EMBER,
    GROVE,
    OCEAN,
    DARK,
    SYSTEM;

    companion object {
        fun fromStored(raw: String?): ThemeMode {
            if (raw.isNullOrBlank()) return EMBER
            if (raw == "LIGHT") return EMBER
            return runCatching { valueOf(raw) }.getOrDefault(EMBER)
        }
    }
}

// Concentric curvature ladder: 16dp outer -> 12dp nested tray -> 10dp inner field -> 9999px pill
val ZenShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

private fun ZenPalette.toMaterialColorScheme() = if (isDark) {
    darkColorScheme(
        primary = actionBg,
        onPrimary = actionFg,
        primaryContainer = surfaceSubtle,
        onPrimaryContainer = text,
        secondary = accent,
        onSecondary = canvas,
        secondaryContainer = accentSoft,
        onSecondaryContainer = text,
        tertiary = accent,
        onTertiary = canvas,
        background = canvas,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceSubtle,
        onSurfaceVariant = textMuted,
        outline = hairlineBorder,
        outlineVariant = hairlineBorder,
        error = error
    )
} else {
    lightColorScheme(
        primary = actionBg,
        onPrimary = actionFg,
        primaryContainer = surfaceSubtle,
        onPrimaryContainer = text,
        secondary = accent,
        onSecondary = surface,
        secondaryContainer = accentSoft,
        onSecondaryContainer = text,
        tertiary = accent,
        onTertiary = surface,
        background = canvas,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceSubtle,
        onSurfaceVariant = textMuted,
        outline = hairlineBorder,
        outlineVariant = hairlineBorder,
        error = error
    )
}

@Composable
fun ZenMeditationTheme(
    themeMode: ThemeMode = ThemeMode.EMBER,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val palette = when (themeMode) {
        ThemeMode.EMBER -> EmberPalette
        ThemeMode.GROVE -> GrovePalette
        ThemeMode.OCEAN -> OceanPalette
        ThemeMode.DARK -> PureDarkPalette
        ThemeMode.SYSTEM -> if (systemDark) PureDarkPalette else EmberPalette
    }

    val colorScheme = palette.toMaterialColorScheme()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !palette.isDark
                    isAppearanceLightNavigationBars = !palette.isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalZenPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ZenShapes,
            content = content
        )
    }
}

object ZenTheme {
    val palette: ZenPalette
        @Composable
        get() = LocalZenPalette.current
}
