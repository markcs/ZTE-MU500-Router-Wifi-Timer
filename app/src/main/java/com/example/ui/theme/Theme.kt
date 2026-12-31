package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepCyanInk,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanOnContainerDark,
    secondary = SignalAmber,
    onSecondary = DeepAmberInk,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberOnContainerDark,
    tertiary = StatusEmerald,
    onTertiary = DeepEmeraldInk,
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = EmeraldOnContainerDark,
    error = AlertCoral,
    onError = DeepCoralInk,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainerDark,
    background = MidnightCanvas,
    onBackground = CrispIceText,
    surface = DeepSlateSurface,
    onSurface = CrispIceText,
    surfaceVariant = ElevatedSlateSurface,
    onSurfaceVariant = MutedSteelText,
    surfaceContainerLowest = MidnightCanvas,
    surfaceContainerLow = DeepSlateSurface,
    surfaceContainer = ElevatedSlateSurface,
    surfaceContainerHigh = HighSlateSurface,
    outline = SlateBorder,
    outlineVariant = SubtleSlateBorder,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = OceanCyan,
    onPrimary = PureCardSurface,
    primaryContainer = OceanContainerLight,
    onPrimaryContainer = OceanOnContainerLight,
    secondary = WarmAmberLight,
    onSecondary = PureCardSurface,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = AmberOnContainerLight,
    tertiary = ForestEmeraldLight,
    onTertiary = PureCardSurface,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = EmeraldOnContainerLight,
    error = CrimsonErrorLight,
    onError = PureCardSurface,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = CrimsonOnContainerLight,
    background = AlabasterCanvas,
    onBackground = InkNavyText,
    surface = PureCardSurface,
    onSurface = InkNavyText,
    surfaceVariant = SoftCoolSurface,
    onSurfaceVariant = SlateSecondaryText,
    surfaceContainerLowest = PureCardSurface,
    surfaceContainerLow = AlabasterCanvas,
    surfaceContainer = SoftCoolSurface,
    surfaceContainerHigh = SoftCoolSurface,
    outline = LightBorder,
    outlineVariant = LightSubtleBorder,
  )

val RouterTimerShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun RouterWifiTimerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = RouterTimerShapes,
    content = content,
  )
}
