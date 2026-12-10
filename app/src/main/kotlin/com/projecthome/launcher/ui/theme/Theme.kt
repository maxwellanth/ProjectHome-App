package com.projecthome.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ProjectHomeMonoScheme = darkColorScheme(
  primary = Color(0xFFEAEAEA),
  onPrimary = Color(0xFF101010),
  secondary = Color(0xFFB5B5B5),
  onSecondary = Color(0xFF121212),
  background = Color(0xFF0E0E0E),
  onBackground = Color(0xFFF2F2F2),
  surface = Color(0xFF171717),
  onSurface = Color(0xFFF2F2F2),
  surfaceVariant = Color(0xFF222222),
  onSurfaceVariant = Color(0xFFB0B0B0),
  outline = Color(0xFF3A3A3A)
)

@Composable
fun ProjectHomeTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = ProjectHomeMonoScheme,
    typography = ProjectHomeTypography,
    content = content
  )
}
