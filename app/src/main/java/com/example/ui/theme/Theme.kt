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
data class StatusTone(
  val foreground: Color,
  val background: Color
)

@Immutable
data class DoseStatusPalette(
  val overdue: StatusTone,
  val due: StatusTone,
  val upcoming: StatusTone,
  val snoozed: StatusTone,
  val paused: StatusTone,
  val given: StatusTone,
  val mutedText: Color,
  val cardBorder: Color
)

private val LightDoseStatusPalette = DoseStatusPalette(
  overdue = StatusTone(StatusOverdueFgLight, StatusOverdueBgLight),
  due = StatusTone(StatusDueFgLight, StatusDueBgLight),
  upcoming = StatusTone(StatusUpcomingFgLight, StatusUpcomingBgLight),
  snoozed = StatusTone(StatusSnoozedFgLight, StatusSnoozedBgLight),
  paused = StatusTone(StatusPausedFgLight, StatusPausedBgLight),
  given = StatusTone(StatusGivenFgLight, StatusGivenBgLight),
  mutedText = OnSurfaceMuted,
  cardBorder = OutlineSubtle
)

private val DarkDoseStatusPalette = DoseStatusPalette(
  overdue = StatusTone(StatusOverdueFgDark, StatusOverdueBgDark),
  due = StatusTone(StatusDueFgDark, StatusDueBgDark),
  upcoming = StatusTone(StatusUpcomingFgDark, StatusUpcomingBgDark),
  snoozed = StatusTone(StatusSnoozedFgDark, StatusSnoozedBgDark),
  paused = StatusTone(StatusPausedFgDark, StatusPausedBgDark),
  given = StatusTone(StatusGivenFgDark, StatusGivenBgDark),
  mutedText = OnSurfaceDarkMuted,
  cardBorder = OutlineDarkSubtle
)

val LocalDoseStatusPalette = staticCompositionLocalOf { LightDoseStatusPalette }

val DoseTimerStatus: DoseStatusPalette
  @Composable get() = LocalDoseStatusPalette.current

private val LightColorScheme = lightColorScheme(
  primary = TealPrimary,
  onPrimary = OnTealPrimary,
  primaryContainer = TealPrimaryContainer,
  onPrimaryContainer = OnTealPrimaryContainer,
  secondary = SageSecondary,
  onSecondary = OnSageSecondary,
  secondaryContainer = SageSecondaryContainer,
  onSecondaryContainer = OnSageSecondaryContainer,
  tertiary = WarmAmberTertiary,
  onTertiary = OnWarmAmberTertiary,
  tertiaryContainer = WarmAmberContainer,
  onTertiaryContainer = OnWarmAmberContainer,
  background = LinenBackground,
  onBackground = OnLinenBackground,
  surface = SurfacePure,
  onSurface = OnLinenBackground,
  surfaceVariant = SurfaceSubtle,
  onSurfaceVariant = OnSurfaceMuted,
  surfaceContainerLowest = SurfacePure,
  surfaceContainerLow = SurfacePure,
  surfaceContainer = SurfaceSubtle,
  surfaceContainerHigh = SurfaceElevated,
  surfaceContainerHighest = SurfaceElevated,
  outline = OutlineStrong,
  outlineVariant = OutlineSubtle,
  error = ErrorCrimson,
  onError = Color.White,
  errorContainer = ErrorContainerLight,
  onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
  primary = TealPrimaryDark,
  onPrimary = OnTealPrimaryDark,
  primaryContainer = TealPrimaryContainerDark,
  onPrimaryContainer = OnTealPrimaryContainerDark,
  secondary = SageSecondaryDark,
  onSecondary = OnSageSecondaryDark,
  secondaryContainer = SageSecondaryContainerDark,
  onSecondaryContainer = OnSageSecondaryContainerDark,
  tertiary = WarmAmberTertiaryDark,
  onTertiary = OnWarmAmberTertiaryDark,
  tertiaryContainer = WarmAmberContainerDark,
  onTertiaryContainer = OnWarmAmberContainerDark,
  background = DeepSlateBackground,
  onBackground = OnDeepSlateBackground,
  surface = SurfaceDarkCard,
  onSurface = OnDeepSlateBackground,
  surfaceVariant = SurfaceDarkSubtle,
  onSurfaceVariant = OnSurfaceDarkMuted,
  surfaceContainerLowest = DeepSlateBackground,
  surfaceContainerLow = SurfaceDarkCard,
  surfaceContainer = SurfaceDarkSubtle,
  surfaceContainerHigh = SurfaceDarkElevated,
  surfaceContainerHighest = SurfaceDarkElevated,
  outline = OutlineDarkStrong,
  outlineVariant = OutlineDarkSubtle,
  error = ErrorCrimsonDark,
  onError = ErrorContainerDark,
  errorContainer = ErrorContainerDark,
  onErrorContainer = OnErrorContainerDark
)

val DoseTimerShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DoseTimerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val statusPalette = if (darkTheme) DarkDoseStatusPalette else LightDoseStatusPalette

  CompositionLocalProvider(LocalDoseStatusPalette provides statusPalette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = DoseTimerTypography,
      shapes = DoseTimerShapes,
      content = content
    )
  }
}
