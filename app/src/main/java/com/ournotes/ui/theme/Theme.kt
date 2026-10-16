package com.ournotes.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = RosePrimaryDark,
    onPrimary = RoseOnPrimaryDark,
    primaryContainer = RosePrimaryContainerDark,
    onPrimaryContainer = RoseOnPrimaryContainerDark,
    inversePrimary = RosePrimaryLight,
    secondary = RoseSecondaryDark,
    onSecondary = Color(0xFF422B24),
    secondaryContainer = RoseSecondaryContainerDark,
    onSecondaryContainer = RoseOnSecondaryContainerDark,
    tertiary = RoseTertiaryDark,
    onTertiary = Color(0xFF41294B),
    tertiaryContainer = RoseTertiaryContainerDark,
    onTertiaryContainer = RoseOnTertiaryContainerDark,
    background = RoseBackgroundDark,
    onBackground = RoseOnSurfaceDark,
    surface = RoseSurfaceDark,
    onSurface = RoseOnSurfaceDark,
    surfaceVariant = RoseSurfaceVariantDark,
    onSurfaceVariant = RoseOnSurfaceVariantDark,
    surfaceTint = RosePrimaryDark,
    inverseSurface = RoseOnSurfaceDark,
    inverseOnSurface = Color(0xFF3A2E30),
    errorContainer = RoseErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD6),
    outline = RoseOutlineDark,
    outlineVariant = RoseOutlineVariantDark,
    surfaceBright = Color(0xFF3D3336),
    surfaceDim = RoseBackgroundDark,
    surfaceContainerLowest = Color(0xFF110B0D),
    surfaceContainerLow = Color(0xFF1E1719),
    surfaceContainer = Color(0xFF231B1D),
    surfaceContainerHigh = Color(0xFF2D2427),
    surfaceContainerHighest = Color(0xFF382E31),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = RosePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = RosePrimaryContainerLight,
    onPrimaryContainer = RoseOnPrimaryContainerLight,
    inversePrimary = RosePrimaryDark,
    secondary = RoseSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = RoseSecondaryContainerLight,
    onSecondaryContainer = RoseOnSecondaryContainerLight,
    tertiary = RoseTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = RoseTertiaryContainerLight,
    onTertiaryContainer = RoseOnTertiaryContainerLight,
    background = RoseBackgroundLight,
    onBackground = RoseOnSurfaceLight,
    surface = RoseSurfaceLight,
    onSurface = RoseOnSurfaceLight,
    surfaceVariant = RoseSurfaceVariantLight,
    onSurfaceVariant = RoseOnSurfaceVariantLight,
    surfaceTint = RosePrimaryLight,
    inverseSurface = Color(0xFF3A2E30),
    inverseOnSurface = Color(0xFFFBEEEE),
    errorContainer = RoseErrorContainerLight,
    onErrorContainer = Color(0xFF410E0B),
    outline = RoseOutlineLight,
    outlineVariant = RoseOutlineVariantLight,
    surfaceBright = RoseSurfaceLight,
    surfaceDim = Color(0xFFE8DCDA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF3F2),
    surfaceContainer = Color(0xFFF7EDEC),
    surfaceContainerHigh = Color(0xFFF3E7E6),
    surfaceContainerHighest = Color(0xFFEEE1E0),
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is disabled by default to preserve custom romantic palette
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = Shapes, content = content)
}
