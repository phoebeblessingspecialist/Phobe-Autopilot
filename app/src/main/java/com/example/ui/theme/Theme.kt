package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StatusPalette(
    val healthy: Color,
    val healthyContainer: Color,
    val slow: Color,
    val slowContainer: Color,
    val failed: Color,
    val failedContainer: Color,
    val isDark: Boolean,
)

private val LightStatusPalette = StatusPalette(
    healthy = StatusHealthyLight,
    healthyContainer = StatusHealthyContainerLight,
    slow = StatusSlowLight,
    slowContainer = StatusSlowContainerLight,
    failed = StatusFailedLight,
    failedContainer = StatusFailedContainerLight,
    isDark = false,
)

private val DarkStatusPalette = StatusPalette(
    healthy = StatusHealthyDark,
    healthyContainer = StatusHealthyContainerDark,
    slow = StatusSlowDark,
    slowContainer = StatusSlowContainerDark,
    failed = StatusFailedDark,
    failedContainer = StatusFailedContainerDark,
    isDark = true,
)

val LocalStatusPalette = staticCompositionLocalOf { LightStatusPalette }

private val PhobeLightColorScheme = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = IndigoPrimaryContainerLight,
    onPrimaryContainer = IndigoOnPrimaryContainerLight,
    secondary = TealAccentLight,
    onSecondary = Color.White,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = TealOnContainerLight,
    tertiary = VioletTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainerLight,
    onTertiaryContainer = VioletOnContainerLight,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusFailedLight,
    onError = Color.White,
    errorContainer = StatusFailedContainerLight,
    onErrorContainer = StatusFailedLight,
)

private val PhobeDarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = IndigoOnPrimaryDark,
    primaryContainer = IndigoPrimaryContainerDark,
    onPrimaryContainer = IndigoOnPrimaryContainerDark,
    secondary = TealAccentDark,
    onSecondary = TealOnDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = TealOnContainerDark,
    tertiary = VioletTertiaryDark,
    onTertiary = VioletOnDark,
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletOnContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StatusFailedDark,
    onError = Color(0xFF420A0D),
    errorContainer = StatusFailedContainerDark,
    onErrorContainer = Color(0xFFFECACA),
)

val PhobeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PhobeAutopilotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) PhobeDarkColorScheme else PhobeLightColorScheme
    val statusPalette = if (darkTheme) DarkStatusPalette else LightStatusPalette

    CompositionLocalProvider(LocalStatusPalette provides statusPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PhobeTypography,
            shapes = PhobeShapes,
            content = content,
        )
    }
}
