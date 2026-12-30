package com.velora.musicplayer.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.playback.PlayerController
import kotlin.math.cos
import kotlin.math.sin

/**
 * The turntable angle in degrees. It keeps turning while [playing] and stops where it is when paused, so the
 * record does not jump back. Read the state inside a graphicsLayer so spinning never recomposes anything.
 */
@Composable
fun rememberRecordAngle(playing: Boolean): State<Float> {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (playing) {
            while (true) {
                angle.animateTo(angle.value + 360f, tween(5_000, easing = LinearEasing))
                angle.snapTo(angle.value % 360f)
            }
        }
    }
    return remember { object : State<Float> { override val value: Float get() = angle.value } }
}

/** A black vinyl record with grooves and a sheen; the cover art is its label. */
@Composable
fun VinylRecord(trackId: Long?, album: String, angle: State<Float>, modifier: Modifier = Modifier, artSizePx: Int = 400) {
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value }) { drawVinyl() }
        // The label takes about 38% of the record and turns with it.
        Box(Modifier.fillMaxSize(0.38f).graphicsLayer { rotationZ = angle.value }) {
            TrackArtwork(trackId, album, Modifier.fillMaxSize().clip(CircleShape), cornerRadius = 500.dp, sizePx = artSizePx)
        }
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            drawCircle(Color(0xFF0B0B0D), radius = size.minDimension * 0.022f, center = c)
            drawCircle(Color.White.copy(alpha = 0.35f), radius = size.minDimension * 0.022f, center = c, style = Stroke(size.minDimension * 0.004f))
        }
    }
}

private fun DrawScope.drawVinyl() {
    val r = size.minDimension / 2f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF26262B), Color(0xFF0C0C0E)), center = center, radius = r), radius = r)
    var g = 0.42f
    while (g < 0.97f) {
        drawCircle(Color.White.copy(alpha = if ((g * 100).toInt() % 2 == 0) 0.055f else 0.03f), radius = g * r, style = Stroke(size.minDimension * 0.0025f))
        g += 0.028f
    }
    // Two light wedges that make the turning visible.
    drawCircle(
        Brush.sweepGradient(
            0.00f to Color.Transparent, 0.06f to Color.White.copy(alpha = 0.16f), 0.12f to Color.Transparent,
            0.50f to Color.Transparent, 0.56f to Color.White.copy(alpha = 0.16f), 0.62f to Color.Transparent,
            1.00f to Color.Transparent,
            center = center,
        ),
        radius = r,
    )
    drawCircle(Color.White.copy(alpha = 0.14f), radius = r, style = Stroke(size.minDimension * 0.006f))
}

/**
 * A gramophone for the Now Playing page: the record turns while music plays and the tonearm swings onto it,
 * then lifts off again on pause.
 */
@Composable
fun Gramophone(trackId: Long?, album: String, playing: Boolean, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val angle = rememberRecordAngle(playing)
    val arm by animateFloatAsState(if (playing) 35f else 2f, spring(dampingRatio = 0.75f, stiffness = 60f), label = "tonearm")
    // Drawing is absolute (arm on the right), so the layout direction must not mirror it.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier.aspectRatio(1f).then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)) {
            VinylRecord(
                trackId, album, angle,
                Modifier.fillMaxSize(0.82f).align(Alignment.BottomStart).shadow(18.dp, CircleShape),
            )
            Canvas(Modifier.fillMaxSize()) { drawTonearm(arm) }
        }
    }
}

private fun DrawScope.drawTonearm(angleDeg: Float) {
    val s = size.minDimension
    val pivot = Offset(s * 0.92f, s * 0.10f)
    val len = s * 0.51f
    val rad = Math.toRadians(angleDeg.toDouble())
    val dir = Offset((-sin(rad)).toFloat(), cos(rad).toFloat())
    val tip = pivot + dir * len
    val back = pivot - dir * (s * 0.09f)
    val metal = Brush.linearGradient(listOf(Color(0xFFE6E6EA), Color(0xFF9A9AA2)), start = pivot, end = tip)
    // Counterweight, arm tube, headshell, then the pivot on top.
    drawLine(Color(0xFF55555C), pivot, back, strokeWidth = s * 0.05f, cap = StrokeCap.Round)
    drawLine(metal, pivot, tip - dir * (s * 0.07f), strokeWidth = s * 0.016f, cap = StrokeCap.Round)
    drawLine(Color(0xFF2A2A2F), tip - dir * (s * 0.07f), tip, strokeWidth = s * 0.034f, cap = StrokeCap.Round)
    drawCircle(Color(0xFF1C1C20), radius = s * 0.05f, center = pivot)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFEDEDF0), Color(0xFF8C8C94)), center = pivot, radius = s * 0.035f), radius = s * 0.035f, center = pivot)
}

/** The small turning record that replaces the mini player: tap it to open the gramophone page. */
@Composable
fun PlayerRecordButton(player: PlayerController, onOpen: () -> Unit, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val state by player.state.collectAsStateWithLifecycle()
    if (!state.hasMedia) return
    val angle = rememberRecordAngle(state.isPlaying)
    val label = stringResource(R.string.now_playing)
    VinylRecord(
        state.currentTrackId, state.album, angle,
        modifier.size(size).shadow(10.dp, CircleShape).clip(CircleShape).clickable(onClick = onOpen).semantics { contentDescription = label },
        artSizePx = 192,
    )
}
