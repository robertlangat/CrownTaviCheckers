package com.crowntave.checkers.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.crowntave.checkers.core.view.ThemePalette
import com.crowntave.checkers.core.view.Themes

val LocalPalette = staticCompositionLocalOf { Themes.LIGHT }

fun Long.toColor() = Color(this)

@Composable
fun CrownTaveTheme(palette: ThemePalette, content: @Composable () -> Unit) {
    val accent = palette.accent.toColor()
    val onAccent = if (Themes.contrast(palette.accent, 0xFFFFFFFF) >= 3.0) Color.White else Color.Black
    val scheme = if (palette.isDark) {
        darkColorScheme(
            primary = accent, onPrimary = onAccent,
            secondary = palette.frame.toColor(), onSecondary = palette.onSurface.toColor(),
            background = palette.background.toColor(), onBackground = palette.onSurface.toColor(),
            surface = palette.surface.toColor(), onSurface = palette.onSurface.toColor(),
            surfaceVariant = palette.frame.toColor(), onSurfaceVariant = palette.onSurface.toColor(),
            primaryContainer = palette.frame.toColor(), onPrimaryContainer = palette.onSurface.toColor(),
            secondaryContainer = palette.frame.toColor(), onSecondaryContainer = palette.onSurface.toColor(),
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onAccent,
            secondary = palette.frame.toColor(), onSecondary = Color.White,
            background = palette.background.toColor(), onBackground = palette.onSurface.toColor(),
            surface = palette.surface.toColor(), onSurface = palette.onSurface.toColor(),
            surfaceVariant = palette.squareLight.toColor(), onSurfaceVariant = palette.onSurface.toColor(),
            primaryContainer = palette.squareLight.toColor(), onPrimaryContainer = palette.onSurface.toColor(),
            secondaryContainer = palette.squareLight.toColor(), onSecondaryContainer = palette.onSurface.toColor(),
        )
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
