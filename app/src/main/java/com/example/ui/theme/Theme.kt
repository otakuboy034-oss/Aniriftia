package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AniTrackDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF04222B),
    primaryContainer = Color(0xFF0D3B4C),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = NeonMagenta,
    onSecondary = Color(0xFF3B0722),
    secondaryContainer = Color(0xFF4A1332),
    onSecondaryContainer = Color(0xFFFCE7F3),
    tertiary = MythicGold,
    onTertiary = Color(0xFF332000),
    tertiaryContainer = Color(0xFF473005),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = MidnightOutline,
    error = CrimsonDanger,
    onError = Color.White
)

private val AniTrackLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF500724),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = Color(0xFF0F172A),
    surface = LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = CrimsonDanger,
    onError = Color.White
)

private val AniTrackShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AniTrackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AniTrackDarkColorScheme else AniTrackLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AniTrackTypography,
        shapes = AniTrackShapes,
        content = content
    )
}
