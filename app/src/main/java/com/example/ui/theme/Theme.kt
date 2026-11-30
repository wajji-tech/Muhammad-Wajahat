package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FormeviaLightColorScheme = lightColorScheme(
  primary = ObsidianPrimary,
  onPrimary = PureWhiteOnPrimary,
  primaryContainer = VoltTintContainer,
  onPrimaryContainer = DeepObsidianOnContainer,
  secondary = CobaltSecondary,
  onSecondary = PureWhiteOnPrimary,
  secondaryContainer = SkyContainer,
  onSecondaryContainer = DeepCobaltText,
  tertiary = AthleticAmberTertiary,
  onTertiary = PureWhiteOnPrimary,
  tertiaryContainer = AmberContainer,
  onTertiaryContainer = DeepAmberText,
  background = CrispOffWhiteBg,
  onBackground = InkCharcoalText,
  surface = SoftCoolSurface,
  onSurface = InkCharcoalText,
  surfaceVariant = CoolSlateVariant,
  onSurfaceVariant = SlateMutedText,
  surfaceContainerLowest = PureCardSurface,
  surfaceContainerLow = SoftCoolSurface,
  surfaceContainer = CoolSlateVariant,
  outline = CrispHairline,
  outlineVariant = CrispHairline,
)

private val FormeviaDarkColorScheme = darkColorScheme(
  primary = ElectricVoltPrimary,
  onPrimary = DarkOnVolt,
  primaryContainer = DarkVoltContainer,
  onPrimaryContainer = ElectricVoltPrimary,
  secondary = DarkSkySecondary,
  onSecondary = DarkObsidianBg,
  secondaryContainer = DarkSecondaryContainer,
  onSecondaryContainer = DarkSkySecondary,
  tertiary = DarkAmberTertiary,
  onTertiary = DarkObsidianBg,
  tertiaryContainer = DarkTertiaryContainer,
  onTertiaryContainer = DarkAmberTertiary,
  background = DarkObsidianBg,
  onBackground = DarkTextPrimary,
  surface = DarkCharcoalSurface,
  onSurface = DarkTextPrimary,
  surfaceVariant = DarkElevatedCard,
  onSurfaceVariant = DarkTextSecondary,
  surfaceContainerLowest = DarkCharcoalSurface,
  surfaceContainerLow = DarkElevatedCard,
  surfaceContainer = DarkElevatedCard,
  outline = DarkOutline,
  outlineVariant = DarkOutline,
)

val FormeviaShapes = Shapes(
  extraSmall = RoundedCornerShape(8.dp),
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FormeviaTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) FormeviaDarkColorScheme else FormeviaLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = FormeviaTypography,
    shapes = FormeviaShapes,
    content = content,
  )
}
