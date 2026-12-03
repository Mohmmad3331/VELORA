package com.velora.musicplayer.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object VeloraPalette {
    val Night = Color(0xFF07060D)
    val Panel = Color(0xFF14111F)
    val Panel2 = Color(0xFF1C1830)
    val Panel3 = Color(0xFF262040)
    val Gold = Color(0xFFE8C468)
    val Lilac = Color(0xFFB8A0FF)
    val Muted = Color(0xFFAAA7B5)
    val Ivory = Color(0xFFF7F5FA)
    val Purple = Color(0xFF8B5CF6)
}

private val DarkColors = darkColorScheme(
    primary = VeloraPalette.Gold,
    onPrimary = VeloraPalette.Night,
    primaryContainer = Color(0x33E8C468),
    onPrimaryContainer = VeloraPalette.Gold,
    secondary = VeloraPalette.Lilac,
    onSecondary = VeloraPalette.Night,
    background = VeloraPalette.Night,
    onBackground = VeloraPalette.Ivory,
    // surface / surfaceVariant are translucent glass tints (drawn over the aurora background);
    // the surfaceContainer* roles stay opaque for dialogs, menus and sheets.
    surface = Color(0x1AFFFFFF),
    onSurface = VeloraPalette.Ivory,
    surfaceVariant = Color(0x29FFFFFF),
    onSurfaceVariant = VeloraPalette.Muted,
    outline = Color(0x40FFFFFF),
    outlineVariant = Color(0x26FFFFFF),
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
