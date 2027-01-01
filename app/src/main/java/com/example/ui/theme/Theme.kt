package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val WorkshopDarkColorScheme = darkColorScheme(
    primary = HondaCrimson,
    onPrimary = Color.White,
    primaryContainer = HondaCrimsonContainer,
    onPrimaryContainer = OnHondaCrimsonContainer,
    secondary = SignalAmber,
    onSecondary = Color(0xFF1A1200),
    secondaryContainer = SignalAmberContainer,
    onSecondaryContainer = OnSignalAmberContainer,
    tertiary = TechCyan,
    onTertiary = Color(0xFF002026),
    tertiaryContainer = TechCyanContainer,
    onTertiaryContainer = OnTechCyanContainer,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color(0xFF0A0E13),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF313B49),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineMuted,
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0606),
)

private val WorkshopLightColorScheme = lightColorScheme(
    primary = HondaCrimsonDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF410006),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF164E63),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun HondaEepTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) WorkshopDarkColorScheme else WorkshopLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = HondaEepTypography,
        shapes = AppShapes,
        content = content,
    )
}
