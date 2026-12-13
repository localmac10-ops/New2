package com.recipeatlas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.recipeatlas.data.prefs.ThemeMode

// Brand: saffron + terracotta, herb green, warm paper.
private val Saffron = Color(0xFFE08A1E)
private val Terracotta = Color(0xFFB4462B)
private val Herb = Color(0xFF3F7D4E)
private val Paper = Color(0xFFFFF8F1)
private val Ink = Color(0xFF2B1D14)

private val Light = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD0),
    onPrimaryContainer = Color(0xFF3E0B00),
    secondary = Herb,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC6EDCB),
    onSecondaryContainer = Color(0xFF00210D),
    tertiary = Saffron,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB4),
    onTertiaryContainer = Color(0xFF2A1700),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF4E2D8),
    onSurfaceVariant = Color(0xFF53433C),
    surfaceContainer = Color(0xFFFBEDE3),
    surfaceContainerHigh = Color(0xFFF6E6DB),
    surfaceContainerLow = Color(0xFFFFF2EA),
    outline = Color(0xFF85736B),
    error = Color(0xFFBA1A1A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB59F),
    onPrimary = Color(0xFF5F1600),
    primaryContainer = Color(0xFF8B2F16),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFAAD1B0),
    onSecondary = Color(0xFF00391B),
    secondaryContainer = Color(0xFF26643A),
    onSecondaryContainer = Color(0xFFC6EDCB),
    tertiary = Color(0xFFFFB95D),
    onTertiary = Color(0xFF462A00),
    tertiaryContainer = Color(0xFF643F00),
    onTertiaryContainer = Color(0xFFFFDDB4),
    background = Color(0xFF1C130F),
    onBackground = Color(0xFFF1DFD7),
    surface = Color(0xFF1C130F),
    onSurface = Color(0xFFF1DFD7),
    surfaceVariant = Color(0xFF53433C),
    onSurfaceVariant = Color(0xFFD8C2B9),
    surfaceContainer = Color(0xFF291E19),
    surfaceContainerHigh = Color(0xFF342823),
    surfaceContainerLow = Color(0xFF241A15),
    outline = Color(0xFFA08D85),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun RecipeAtlasTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = AppShapes, content = content)
}
