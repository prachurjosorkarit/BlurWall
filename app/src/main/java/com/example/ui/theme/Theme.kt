package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val displayName: String) {
    AMOLED_DARK("AMOLED Pure Black"),
    MIDNIGHT_GLASS("Midnight Liquid Glass"),
    LIGHT_GLASS("Frosted Light")
}

private val AmoledDarkColorScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = ObsidianBlack,
    primaryContainer = BlueAccent.copy(alpha = 0.22f),
    onPrimaryContainer = CyanAccent,
    secondary = BlueAccent,
    onSecondary = TextPrimary,
    secondaryContainer = CardElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = CyanAccent,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = SecondaryDark,
    onSurface = TextPrimary,
    surfaceVariant = CardDark,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = SecondaryDark,
    surfaceContainer = CardDark,
    surfaceContainerHigh = CardElevated,
    outline = GlassBorder,
    outlineVariant = GlassBorderSubtle,
    error = ErrorRed,
    onError = TextPrimary,
)

private val MidnightGlassColorScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = ObsidianBlack,
    primaryContainer = BlueAccent.copy(alpha = 0.28f),
    onPrimaryContainer = CyanAccent,
    secondary = BlueAccent,
    onSecondary = TextPrimary,
    secondaryContainer = MidnightCard,
    onSecondaryContainer = TextPrimary,
    tertiary = CyanAccent,
    background = MidnightBackground,
    onBackground = TextPrimary,
    surface = MidnightSecondary,
    onSurface = TextPrimary,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = MidnightBackground,
    surfaceContainerLow = MidnightSecondary,
    surfaceContainer = MidnightCard,
    surfaceContainerHigh = CardElevated,
    outline = GlassBorder,
    outlineVariant = GlassBorderSubtle,
    error = ErrorRed,
    onError = TextPrimary,
)

private val LightGlassColorScheme = lightColorScheme(
    primary = BlueAccent,
    onPrimary = TextPrimary,
    primaryContainer = CyanAccent.copy(alpha = 0.18f),
    onPrimaryContainer = BlueAccent,
    secondary = CyanAccent,
    onSecondary = ObsidianBlack,
    background = LightGlassBackground,
    onBackground = LightGlassTextPrimary,
    surface = LightGlassSecondary,
    onSurface = LightGlassTextPrimary,
    surfaceVariant = LightGlassCard,
    onSurfaceVariant = LightGlassTextSecondary,
    surfaceContainer = LightGlassCard,
    surfaceContainerLow = LightGlassSecondary,
    outline = LightGlassTextSecondary.copy(alpha = 0.25f),
    outlineVariant = LightGlassTextSecondary.copy(alpha = 0.12f),
    error = ErrorRed,
    onError = TextPrimary,
)

val BlurWallShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BlurWallTheme(
    themeMode: AppThemeMode = AppThemeMode.AMOLED_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.AMOLED_DARK -> AmoledDarkColorScheme
        AppThemeMode.MIDNIGHT_GLASS -> MidnightGlassColorScheme
        AppThemeMode.LIGHT_GLASS -> LightGlassColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BlurWallTypography,
        shapes = BlurWallShapes,
        content = content
    )
}
