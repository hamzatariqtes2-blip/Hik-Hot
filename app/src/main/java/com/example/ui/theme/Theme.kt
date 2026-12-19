package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val HikHotDarkColorScheme = darkColorScheme(
    primary = FlameCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A101E),
    onPrimaryContainer = Color(0xFFFFB2C1),
    secondary = ElectricCyan,
    onSecondary = Color(0xFF002026),
    secondaryContainer = Color(0xFF0A2F36),
    onSecondaryContainer = Color(0xFF8EF4FF),
    tertiary = SolarAmber,
    onTertiary = Color(0xFF2B1600),
    background = ObsidianBg,
    onBackground = DarkTextPrimary,
    surface = ObsidianSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF222230),
    error = DangerRed,
    onError = Color.White
)

private val HikHotLightColorScheme = lightColorScheme(
    primary = FlameCoralDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5EC),
    onPrimaryContainer = Color(0xFF6B0622),
    secondary = DeepCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F7FB),
    onSecondaryContainer = Color(0xFF00363E),
    tertiary = Color(0xFFD96B00),
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = LightTextPrimary,
    surface = DaylightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = DaylightBorder,
    outlineVariant = Color(0xFFE6E9F2),
    error = DangerRed,
    onError = Color.White
)

val HikHotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun HikHotTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) HikHotDarkColorScheme else HikHotLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = HikHotShapes,
        content = content
    )
}
