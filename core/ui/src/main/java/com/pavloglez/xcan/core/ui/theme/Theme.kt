package com.pavloglez.xcan.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TelemetryColorScheme = darkColorScheme(
    primary = Vermilion,
    onPrimary = ChassisLowest,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = ChassisLowest,
    secondary = ChalkSecondary,
    onSecondary = ChassisLowest,
    secondaryContainer = ChassisHighest,
    onSecondaryContainer = Chalk,
    tertiary = Amber,
    onTertiary = ChassisLowest,
    background = ChassisSurface,
    onBackground = Chalk,
    surface = ChassisSurface,
    onSurface = Chalk,
    surfaceVariant = ChassisLow,
    onSurfaceVariant = ChalkSecondary,
    surfaceContainerLowest = ChassisLowest,
    surfaceContainerLow = ChassisLow,
    surfaceContainer = ChassisContainer,
    surfaceContainerHigh = ChassisHigh,
    surfaceContainerHighest = ChassisHighest,
    outline = GridGray,
    outlineVariant = GridGrayBright,
    error = LedRed,
    errorContainer = ErrorContainerDark,
    onError = Chalk
)

@Composable
fun XCanTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TelemetryColorScheme,
        typography = Typography,
        content = content
    )
}
