package com.velora.musicplayer.core.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Accent colour taken from the track's real artwork (falls back to [fallback] when there is no
 * artwork). Saturation/brightness are clamped so it stays legible on the dark or light surface.
 */
@Composable
fun rememberArtworkAccent(trackId: Long?, fallback: Color): Color {
    val source = LocalArtworkSource.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent by produceState(fallback, trackId, source, fallback, dark) {
        value = fallback
        val bmp = if (trackId != null && source != null) source.load(trackId, 128) else null
        if (bmp != null) value = withContext(Dispatchers.Default) { pickAccent(bmp, dark) } ?: fallback
    }
    return accent
}

private fun pickAccent(bitmap: Bitmap, dark: Boolean): Color? {
    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
    val rgb = (palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch)?.rgb
        ?: return null
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(rgb, hsv)
    hsv[1] = hsv[1].coerceIn(0.35f, 0.9f)
    hsv[2] = if (dark) hsv[2].coerceIn(0.78f, 1f) else hsv[2].coerceIn(0.45f, 0.7f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Readable content colour for text/icons drawn on [accent]. */
fun onAccent(accent: Color): Color = if (accent.luminance() > 0.45f) Color(0xFF14110A) else Color.White

/** Frosted-glass panel: translucent fill with a hairline light border. */
fun Modifier.glassPanel(radius: Dp = 28.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(Color.White.copy(alpha = 0.08f), shape)
        .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
}
