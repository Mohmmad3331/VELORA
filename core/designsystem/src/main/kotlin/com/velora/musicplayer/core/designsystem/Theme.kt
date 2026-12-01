package com.velora.musicplayer.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object VeloraPalette {
    val Night = Color(0xFF0B0B10)
    val Panel = Color(0xFF171720)
    val Panel2 = Color(0xFF20202B)
    val Panel3 = Color(0xFF2A2A37)
    val Gold = Color(0xFFE0BD70)
    val Lilac = Color(0xFFB7A2E8)
    val Muted = Color(0xFFAAA7B5)
    val Ivory = Color(0xFFF7F5FA)
}

private val DarkColors = darkColorScheme(
    primary = VeloraPalette.Gold,
    onPrimary = VeloraPalette.Night,
    primaryContainer = Color(0xFF3A3020),
    onPrimaryContainer = VeloraPalette.Gold,
    secondary = VeloraPalette.Lilac,
    onSecondary = VeloraPalette.Night,
    background = VeloraPalette.Night,
    onBackground = VeloraPalette.Ivory,
    surface = VeloraPalette.Panel,
    onSurface = VeloraPalette.Ivory,
    surfaceVariant = VeloraPalette.Panel2,
    onSurfaceVariant = VeloraPalette.Muted,
    outline = Color(0xFF3A3947),
    outlineVariant = Color(0xFF2A2A37),
    error = Color(0xFFFF8A80),
    surfaceContainerLowest = VeloraPalette.Night,
    surfaceContainerLow = VeloraPalette.Panel,
    surfaceContainer = VeloraPalette.Panel,
    surfaceContainerHigh = VeloraPalette.Panel2,
    surfaceContainerHighest = VeloraPalette.Panel3,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A6A1F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E4BC),
    onPrimaryContainer = Color(0xFF3A2C05),
    secondary = Color(0xFF6B55B0),
    onSecondary = Color.White,
    background = Color(0xFFF7F5FA),
    onBackground = Color(0xFF1B1A22),
    surface = Color.White,
    onSurface = Color(0xFF1B1A22),
    surfaceVariant = Color(0xFFEDEAF2),
    onSurfaceVariant = Color(0xFF5F5C6B),
    outline = Color(0xFFC9C6D2),
    outlineVariant = Color(0xFFDDDAE6),
    error = Color(0xFFB3261E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1EFF6),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDEAF2),
    surfaceContainerHighest = Color(0xFFE5E2EC),
)

@Composable
fun VeloraTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
