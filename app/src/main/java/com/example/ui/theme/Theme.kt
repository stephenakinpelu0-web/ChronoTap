package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ChronoDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = Color(0xFF002026),
    primaryContainer = SignalCyanMuted,
    onPrimaryContainer = Color(0xFFB3F7FF),
    secondary = SignalAmber,
    onSecondary = Color(0xFF281900),
    secondaryContainer = SignalAmberMuted,
    onSecondaryContainer = Color(0xFFFFE0A0),
    tertiary = SignalEmerald,
    onTertiary = Color(0xFF00210E),
    tertiaryContainer = SignalEmeraldMuted,
    onTertiaryContainer = Color(0xFFA8FFD0),
    error = SignalCoral,
    onError = Color(0xFF2F0000),
    errorContainer = SignalCoralMuted,
    onErrorContainer = Color(0xFFFFBABA),
    background = ObsidianBackground,
    onBackground = InkPrimary,
    surface = SlateSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    surfaceContainerHighest = Color(0xFF283546),
    outline = HairlineBorder,
    outlineVariant = HairlineSubtle,
)

private val ChronoLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCEBF0),
    onPrimaryContainer = Color(0xFF002025),
    secondary = Color(0xFF9C6600),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE7BA),
    onSecondaryContainer = Color(0xFF332000),
    tertiary = Color(0xFF007B43),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC5F5DA),
    onTertiaryContainer = Color(0xFF002612),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightSecondaryText,
    outline = LightOutline,
    outlineVariant = Color(0xFFDCE4EC),
)

val ChronoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun ChronoTapTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ChronoDarkColorScheme else ChronoLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ChronoTypography,
        shapes = ChronoShapes,
        content = content,
    )
}
