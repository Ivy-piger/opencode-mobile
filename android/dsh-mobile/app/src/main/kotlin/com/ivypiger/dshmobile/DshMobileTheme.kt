package com.ivypiger.dshmobile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DshColors = darkColorScheme(
    primary = Color(0xFF65D6C4),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF11443F),
    onPrimaryContainer = Color(0xFF8FF4E2),
    background = Color(0xFF0B0D10),
    onBackground = Color(0xFFE6EAF0),
    surface = Color(0xFF11151A),
    onSurface = Color(0xFFE6EAF0),
    surfaceVariant = Color(0xFF1A2027),
    onSurfaceVariant = Color(0xFFA7B0BC),
    outline = Color(0xFF3A424C),
    error = Color(0xFFFFB4AB),
)

@Composable
fun DshMobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DshColors, content = content)
}
