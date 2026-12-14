package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PotsDarkColorScheme = darkColorScheme(
    primary = ActiveRangeCyan,
    onPrimary = Color(0xFF04131E),
    primaryContainer = Color(0xFF0C3654),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = TriggerGold,
    onSecondary = Color(0xFF1A1400),
    secondaryContainer = Color(0xFF3E3104),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = WeatherTeal,
    onTertiary = Color(0xFF04201E),
    background = ObsidianBg,
    onBackground = CrispWhiteText,
    surface = MidnightSurface,
    onSurface = CrispWhiteText,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = SoftSlateText,
    outline = SurfaceStroke,
    outlineVariant = Color(0xFF1E293B),
    error = CardiacCoral,
    onError = Color(0xFF2B0707)
)

@Composable
fun PotsPodLabTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PotsDarkColorScheme,
        typography = PotsTypography,
        content = content
    )
}
