package com.sieralabs.haul.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Mint400,
    onPrimary = Ink950,
    primaryContainer = Ink800,
    onPrimaryContainer = TextPrimary,
    secondary = Gold400,
    onSecondary = Ink950,
    tertiary = Sky400,
    background = Ink950,
    onBackground = TextPrimary,
    surface = Ink900,
    onSurface = TextPrimary,
    surfaceVariant = Ink850,
    onSurfaceVariant = TextSecondary,
    error = Coral400,
    onError = Ink950,
    outline = Color(0xFF2A384C),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF007A5B),
    secondary = Color(0xFF8A6417),
    tertiary = Color(0xFF276EA8),
    background = Color(0xFFF6F8FB),
    surface = Color.White,
    surfaceVariant = Color(0xFFEAF0F5),
)

@Composable
fun HaulTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content,
    )
}
