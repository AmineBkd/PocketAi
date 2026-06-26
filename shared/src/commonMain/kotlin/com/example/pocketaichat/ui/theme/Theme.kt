package com.example.pocketaichat.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryCyan,
    onPrimary = DarkBackground,
    primaryContainer = PrimaryCyanDark,
    onPrimaryContainer = TextPrimaryDark,
    secondary = SecondaryTeal,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = AccentAmber,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkSurfaceElevated,
    onTertiaryContainer = TextPrimaryDark,
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHighest = DarkSurfaceElevated,
    surfaceContainerHigh = DarkCard,
    surfaceContainer = DarkSurface,
    surfaceContainerLow = DarkBackground,
    error = ErrorRed,
    onError = DarkBackground,
    outline = TextTertiaryDark,
    outlineVariant = Divider,
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryCyanLight,
    onPrimary = LightBackground,
    primaryContainer = PrimaryCyanDark,
    onPrimaryContainer = TextPrimaryLight,
    secondary = SecondaryTeal,
    onSecondary = LightBackground,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = AccentAmber,
    onTertiary = LightBackground,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerHighest = LightSurfaceElevated,
    surfaceContainerHigh = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerLow = LightBackground,
    error = ErrorRed,
    onError = LightBackground,
    outline = TextSecondaryLight,
    outlineVariant = LightSurfaceElevated,
)

@Composable
fun PocketAiChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
