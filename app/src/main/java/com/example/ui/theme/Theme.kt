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
    primary = ElectricCyan,
    onPrimary = DeepSpaceNavy,
    primaryContainer = Color(0xFF163554),
    onPrimaryContainer = CyanBright,
    secondary = LuminaViolet,
    onSecondary = DeepSpaceNavy,
    secondaryContainer = Color(0xFF282D5C),
    onSecondaryContainer = IndigoSoft,
    tertiary = WarmAmber,
    onTertiary = DeepSpaceNavy,
    tertiaryContainer = Color(0xFF422F0B),
    onTertiaryContainer = AmberSoft,
    background = DeepSpaceNavy,
    onBackground = Color(0xFFEFF4FF),
    surface = MidnightIndigo,
    onSurface = Color(0xFFEFF4FF),
    surfaceVariant = ElevatedIndigo,
    onSurfaceVariant = Color(0xFFB4C0E0),
    surfaceContainerLow = Color(0xFF10162D),
    surfaceContainer = SurfaceCardDark,
    surfaceContainerHigh = ElevatedIndigo,
    outline = OutlineDark,
    error = RoseError,
    onError = PureWhite
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoAccent,
    onPrimary = PureWhite,
    primaryContainer = IndigoSoft,
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = DeepCyan,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFFD97706),
    onTertiary = PureWhite,
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = Color(0xFF78350F),
    background = CrispPorcelain,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = PureWhite,
    surfaceContainerHigh = SoftSlateSurface,
    outline = OutlineLight,
    error = Color(0xFFE11D48),
    onError = PureWhite
)

val UsupShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UsupAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = UsupTypography,
        shapes = UsupShapes,
        content = content
    )
}
