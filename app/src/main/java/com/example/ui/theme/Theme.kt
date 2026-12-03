package com.example.ui.theme

import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF1C1B1F),
    onBackground = Color(0xFFE6E1E9),
    surface = Color(0xFF2B2930),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF49454F),
    outlineVariant = Color(0xFF79747E),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
  )

private val LowLightHighContrastColorScheme =
  darkColorScheme(
    primary = Color(0xFF00FF66), // Flourescent lime green for superior contrast
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF003311),
    onPrimaryContainer = Color(0xFFE0FFE0),
    secondary = Color(0xFF00FFFF), // Electric cyan
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF003333),
    onSecondaryContainer = Color(0xFFE0FFFF),
    tertiary = Color(0xFFFFCC00), // Vibrant amber
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF332200),
    onTertiaryContainer = Color(0xFFFFF0B3),
    background = Color(0xFF000000), // Pure pitch-black OLED background
    onBackground = Color(0xFFFFFFFF), // Crisp high-contrast white text
    surface = Color(0xFF0D0D0D), // Ultra-dark surface backgrounds
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFFFFFFF),
    outline = Color(0xFF404040),
    outlineVariant = Color(0xFF606060),
    error = Color(0xFFFF5252),
    onError = Color(0xFF000000)
  )

private val LightColorScheme = DarkColorScheme

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false,
  useLowLightMode: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (useLowLightMode) {
      LowLightHighContrastColorScheme
  } else {
      DarkColorScheme
  }
  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
