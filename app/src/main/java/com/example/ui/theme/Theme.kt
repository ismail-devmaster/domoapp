package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DomoluxDarkColorScheme =
  darkColorScheme(
    primary = DomoluxGold,
    onPrimary = DomoluxObsidian,
    primaryContainer = DomoluxGoldMuted,
    onPrimaryContainer = DomoluxGoldSoft,
    secondary = DomoluxTextSecondary,
    onSecondary = DomoluxObsidian,
    secondaryContainer = DomoluxSurfaceElevated,
    onSecondaryContainer = DomoluxTextPrimary,
    tertiary = DomoluxSuccess,
    onTertiary = DomoluxObsidian,
    background = DomoluxObsidian,
    onBackground = DomoluxTextPrimary,
    surface = DomoluxSurface,
    onSurface = DomoluxTextPrimary,
    surfaceVariant = DomoluxSurfaceElevated,
    onSurfaceVariant = DomoluxTextSecondary,
    outline = DomoluxBorder,
    outlineVariant = DomoluxBorderSubtle,
    error = DomoluxError,
    onError = DomoluxObsidian,
    errorContainer = DomoluxErrorContainer,
    onErrorContainer = DomoluxTextPrimary,
  )

private val DomoluxShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun DomoluxSmartPanelTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = DomoluxDarkColorScheme,
    typography = DomoluxTypography,
    shapes = DomoluxShapes,
    content = content,
  )
}
