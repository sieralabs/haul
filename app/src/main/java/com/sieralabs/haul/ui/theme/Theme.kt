package com.sieralabs.haul.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SeekerDarkColorScheme = darkColorScheme(
    primary = SolanaEmerald,
    onPrimary = SolanaEmeraldOn,
    primaryContainer = TitaniumElevated,
    onPrimaryContainer = TextPrimary,
    secondary = WarmAmber,
    onSecondary = WarmAmberOn,
    secondaryContainer = TitaniumHighlight,
    onSecondaryContainer = TextPrimary,
    tertiary = TitaniumSky,
    onTertiary = ObsidianCarbon,
    background = ObsidianCarbon,
    onBackground = TextPrimary,
    surface = TitaniumBase,
    onSurface = TextPrimary,
    surfaceVariant = TitaniumElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = TitaniumBase,
    surfaceContainer = TitaniumElevated,
    surfaceContainerHigh = TitaniumHighlight,
    error = CoralCrimson,
    onError = CoralCrimsonOn,
    outline = MetallicBorder,
    outlineVariant = MetallicBorderSubtle,
)

private val SeekerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HaulTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SeekerDarkColorScheme,
        typography = Typography,
        shapes = SeekerShapes,
        content = content,
    )
}
