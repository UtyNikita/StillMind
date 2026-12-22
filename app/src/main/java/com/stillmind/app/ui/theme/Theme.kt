package com.stillmind.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Sage,
    onPrimary = Color.White,
    primaryContainer = SageSoft,
    onPrimaryContainer = Ink,
    secondary = Stone,
    onSecondary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = PaperSurface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEFEBE4),
    onSurfaceVariant = Stone,
    outline = Line,
    error = Clay,
)

private val DarkColors = darkColorScheme(
    primary = SageNight,
    onPrimary = Color(0xFF1A2420),
    primaryContainer = Color(0xFF2A3B35),
    onPrimaryContainer = NightInk,
    secondary = NightStone,
    onSecondary = Night,
    background = Night,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF2A2724),
    onSurfaceVariant = NightStone,
    outline = NightLine,
    error = Color(0xFFD7A08A),
)

@Composable
fun StillMindTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
