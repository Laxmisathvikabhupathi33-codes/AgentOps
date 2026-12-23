package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = Indigo400,
    onPrimary = Obsidian950,
    primaryContainer = Indigo900,
    onPrimaryContainer = Indigo100,
    secondary = Cyan400,
    onSecondary = Obsidian950,
    secondaryContainer = Cyan900,
    onSecondaryContainer = Cyan100,
    tertiary = Emerald400,
    onTertiary = Obsidian950,
    tertiaryContainer = Emerald900,
    onTertiaryContainer = Emerald100,
    background = Obsidian950,
    onBackground = TextSlatePrimaryDark,
    surface = Obsidian900,
    onSurface = TextSlatePrimaryDark,
    surfaceVariant = Obsidian800,
    onSurfaceVariant = TextSlateSecondaryDark,
    outline = SlateBorderDark,
    outlineVariant = Obsidian700,
    error = Rose400,
    onError = Obsidian950,
    errorContainer = Rose900,
    onErrorContainer = Rose100,
)

private val LightColorScheme = lightColorScheme(
    primary = Indigo600,
    onPrimary = Color.White,
    primaryContainer = Indigo100,
    onPrimaryContainer = Indigo900,
    secondary = Cyan500,
    onSecondary = Color.White,
    secondaryContainer = Cyan100,
    onSecondaryContainer = Cyan900,
    tertiary = Emerald500,
    onTertiary = Color.White,
    tertiaryContainer = Emerald100,
    onTertiaryContainer = Emerald900,
    background = Alabaster50,
    onBackground = TextSlatePrimaryLight,
    surface = Color.White,
    onSurface = TextSlatePrimaryLight,
    surfaceVariant = Alabaster100,
    onSurfaceVariant = TextSlateSecondaryLight,
    outline = SlateBorderLight,
    outlineVariant = Alabaster100,
    error = Rose500,
    onError = Color.White,
    errorContainer = Rose100,
    onErrorContainer = Rose900,
)

val AgentOpsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AgentOpsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AgentOpsShapes,
        content = content,
    )
}
