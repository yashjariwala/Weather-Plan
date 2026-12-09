package com.weatherplan.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// tertiaryContainer is the "hero" surface (the best-pick card); tertiary is its gold accent.
private val LightColors = lightColorScheme(
    primary = Navy, onPrimary = IvoryText,
    secondary = GoldDeep, onSecondary = Color.White,
    tertiary = Gold, onTertiary = Navy,
    tertiaryContainer = Navy, onTertiaryContainer = IvoryText,
    background = Ivory, onBackground = Navy,
    surface = Ivory, onSurface = Navy,
    surfaceVariant = Sand, onSurfaceVariant = Slate,
    surfaceContainer = Sand, surfaceContainerHigh = Sand,
    outline = Color(0xFFC9C2B3), outlineVariant = SandLine
)

private val DarkColors = darkColorScheme(
    primary = Gold, onPrimary = Navy,
    secondary = Gold, onSecondary = Navy,
    tertiary = Gold, onTertiary = Navy,
    tertiaryContainer = NavyCard, onTertiaryContainer = IvoryText,
    background = NavyNight, onBackground = IvoryText,
    surface = NavyNight, onSurface = IvoryText,
    surfaceVariant = NavyRaised, onSurfaceVariant = SlateNight,
    surfaceContainer = NavyRaised, surfaceContainerHigh = NavyRaised,
    outline = Color(0xFF2A3550), outlineVariant = NavyLine
)

/** Fixed brand colours (no dynamic colour), designed for light and dark together. */
@Composable
fun WeatherPlanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
