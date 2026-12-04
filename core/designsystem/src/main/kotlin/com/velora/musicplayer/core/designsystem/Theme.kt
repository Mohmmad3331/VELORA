package com.velora.musicplayer.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.velora.musicplayer.core.common.AccentTheme
import com.velora.musicplayer.core.common.UiStyle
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

/** Currently selected accent theme (read by the aurora background and glass rim). */
val LocalAccent = staticCompositionLocalOf { AccentTheme.Gold }

internal fun darkColors(a: AccentTheme) = darkColorScheme(
    primary = Color(a.primary),
    onPrimary = VeloraPalette.Night,
    primaryContainer = Color(a.primary).copy(alpha = 0.2f),
    onPrimaryContainer = Color(a.primary),
    secondary = Color(a.secondary),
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

internal fun lightColors(a: AccentTheme) = lightColorScheme(
    primary = Color(a.lightPrimary),
    onPrimary = Color.White,
    primaryContainer = Color(a.lightPrimary).copy(alpha = 0.18f),
    onPrimaryContainer = Color(a.lightPrimary),
    secondary = Color(a.lightPrimary).copy(alpha = 0.85f),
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

/** Classic 1900: always a paper scheme (dark ink on parchment), whatever the dark/light setting. */
private fun paperColors(a: AccentTheme): androidx.compose.material3.ColorScheme {
    val ink = Color(0xFF2B2118)
    val primary = androidx.compose.ui.graphics.lerp(Color(a.lightPrimary), ink, 0.45f)
    return lightColorScheme(
        primary = primary, onPrimary = Color(0xFFF7EFD9),
        primaryContainer = primary.copy(alpha = 0.18f), onPrimaryContainer = primary,
        secondary = primary.copy(alpha = 0.8f), onSecondary = Color(0xFFF7EFD9),
        background = Color(0xFFE9DCBC), onBackground = ink,
        surface = Color(0x33FFFFFF), onSurface = ink,
        surfaceVariant = Color(0x40FFFFFF), onSurfaceVariant = Color(0xFF6B5A44),
        outline = Color(0xFF8A7658), outlineVariant = Color(0x558A7658),
        error = Color(0xFF8B1A1A),
        surfaceContainerLowest = Color(0xFFF7EFD9), surfaceContainerLow = Color(0xFFF2E8CF),
        surfaceContainer = Color(0xFFF2E8CF), surfaceContainerHigh = Color(0xFFEBDFC2), surfaceContainerHighest = Color(0xFFE3D5B2),
    )
}

/** Pixel / Neon: dark scheme with their own near-black backgrounds. */
private fun styledDark(a: AccentTheme, style: UiStyle): androidx.compose.material3.ColorScheme {
    val bg = if (style == UiStyle.Neon) Color(0xFF05030A) else Color(0xFF0A0E1C)
    val panel = if (style == UiStyle.Neon) Color(0xFF0D0818) else Color(0xFF141A33)
    return darkColors(a).copy(
        background = bg,
        surfaceContainerLowest = bg, surfaceContainerLow = panel, surfaceContainer = panel,
        surfaceContainerHigh = androidx.compose.ui.graphics.lerp(panel, Color.White, 0.05f),
        surfaceContainerHighest = androidx.compose.ui.graphics.lerp(panel, Color.White, 0.09f),
    )
}

@Composable
fun VeloraTheme(
    darkTheme: Boolean = true,
    accent: AccentTheme = AccentTheme.Gold,
    style: UiStyle = UiStyle.Glass,
    content: @Composable () -> Unit,
) {
    val spec = specFor(style)
    val base = when {
        style == UiStyle.Classic -> paperColors(accent)
        style == UiStyle.Pixel || style == UiStyle.Neon -> styledDark(accent, style)
        spec != null -> specColors(spec, accent, darkTheme)
        else -> if (darkTheme) darkColors(accent) else lightColors(accent)
    }
    val frostedScheme = style == UiStyle.Glass || style == UiStyle.Liquid || spec?.panelKind == PanelKind.Frosted || spec?.panelKind == PanelKind.Holo
    // Menus, dialogs, sheets and the drawer take these container roles: let the aurora show through on the frosted styles.
    val scheme = if (frostedScheme) base.copy(
        surfaceContainerLow = base.surfaceContainerLow.copy(alpha = 0.90f),
        surfaceContainer = base.surfaceContainer.copy(alpha = 0.90f),
        surfaceContainerHigh = base.surfaceContainerHigh.copy(alpha = 0.92f),
        surfaceContainerHighest = base.surfaceContainerHighest.copy(alpha = 0.94f),
    ) else base
    CompositionLocalProvider(LocalAccent provides accent, LocalUiStyle provides style) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typographyFor(style),
            shapes = shapesFor(style),
            content = content,
        )
    }
}
