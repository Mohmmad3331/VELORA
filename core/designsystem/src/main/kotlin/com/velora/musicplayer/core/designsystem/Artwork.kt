package com.velora.musicplayer.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.velora.musicplayer.core.common.ArtworkSource

val LocalArtworkSource = staticCompositionLocalOf<ArtworkSource?> { null }

/**
 * Real embedded/album artwork for a track. While loading or when the file has no art, a
 * deterministic gradient derived from [seed] (album/title) is shown. This is a placeholder,
 * not demo data.
 */
@Composable
fun TrackArtwork(
    trackId: Long?,
    seed: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    sizePx: Int = 256,
    contentDescription: String? = null,
) {
    val source = LocalArtworkSource.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, trackId, sizePx, source) {
        value = null
        value = if (trackId != null && source != null) source.load(trackId, sizePx)?.asImageBitmap() else null
    }
    Box(
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(placeholderBrush(seed)),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.fillMaxSize(0.42f),
            )
        }
    }
}

private fun placeholderBrush(seed: String): Brush {
    val h = seed.hashCode().toLong() and 0x7fffffffL
    val hue1 = (h % 360).toFloat()
    val hue2 = ((h / 360) % 360).toFloat()
    return Brush.linearGradient(
        listOf(Color.hsv(hue1, 0.55f, 0.42f), Color.hsv(hue2, 0.5f, 0.55f))
    )
}
