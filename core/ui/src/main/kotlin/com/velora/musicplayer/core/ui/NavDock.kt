package com.velora.musicplayer.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate as rotateDraw
import com.velora.musicplayer.core.designsystem.TrackArtwork
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.velora.musicplayer.core.designsystem.glass
import com.velora.musicplayer.core.designsystem.frostedBar

/**
 * Liquid-glass outline: a rounded bar with a smooth bulge in the middle of its top edge, so the
 * handle and the bar read as one piece of glass.
 */
private class DockShape(private val bumpHalfBase: Dp, private val bumpHalfTop: Dp, private val bumpHeight: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val bh = with(density) { bumpHeight.toPx() }.coerceAtMost(h)
        val r = with(density) { corner.toPx() }
        val cx = w / 2f
        val xs = cx - with(density) { bumpHalfBase.toPx() }
        val xe = cx + with(density) { bumpHalfBase.toPx() }
        val xl = cx - with(density) { bumpHalfTop.toPx() }
        val xr = cx + with(density) { bumpHalfTop.toPx() }
        val k = (xl - xs) * 0.65f
        val top = Path().apply {
            moveTo(0f, h)
            lineTo(0f, bh + r)
            quadraticTo(0f, bh, r, bh)
            lineTo(xs, bh)
            cubicTo(xs + k, bh, xl - k, 0f, xl, 0f)
            lineTo(xr, 0f)
            cubicTo(xr + k, 0f, xe - k, bh, xe, bh)
            lineTo(w - r, bh)
            quadraticTo(w, bh, w, bh + r)
            lineTo(w, h)
            close()
        }
        return Outline.Generic(top)
    }
}

/**
 * Bottom navigation dock. The bulge on top is a handle: tap it to slide the bar away (only the small
 * handle stays) and tap again to bring it back. The handle also shows when music is playing.
 */
@Composable
fun NavDock(
    expanded: Boolean,
    onToggle: () -> Unit,
    isPlaying: Boolean,
    hasMedia: Boolean,
    currentTrackId: Long? = null,
    artSeed: String = "",
    modifier: Modifier = Modifier,
    navigation: @Composable () -> Unit,
) {
    AnimatedContent(
        targetState = expanded,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(260))) togetherWith
                (slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)))
        },
        label = "navDock",
    ) { isExpanded ->
        if (isExpanded) {
            val dockShape = remember { DockShape(64.dp, 36.dp, 26.dp, 28.dp) }
            Column(Modifier.fillMaxWidth().frostedBar(dockShape, blur = 30.dp).clip(dockShape)) {
                Handle(true, isPlaying, hasMedia, onToggle, Modifier.align(Alignment.CenterHorizontally))
                navigation()
            }
        } else {
            // Collapsed: the mini player hides as a spinning record tucked behind the handle.
            Box(
                Modifier.fillMaxWidth().navigationBarsPadding().height(if (hasMedia) 58.dp else 26.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (hasMedia) {
                    VinylDisc(isPlaying, currentTrackId, artSeed, Modifier.align(Alignment.TopCenter).clickable(onClick = onToggle))
                }
                Handle(false, isPlaying, hasMedia, onToggle, Modifier.frostedBar(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), blur = 24.dp))
            }
        }
    }
}

@Composable
private fun Handle(expanded: Boolean, isPlaying: Boolean, hasMedia: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val rotation by animateFloatAsState(if (expanded) 0f else 180f, tween(300), label = "chevron")
    Row(
        modifier
            .width(76.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.KeyboardDoubleArrowDown, null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp).rotate(rotation),
        )
        if (hasMedia) {
            Spacer(Modifier.width(6.dp))
            PlayingBars(isPlaying)
        }
    }
}

/** Three tiny bars that dance while a song is playing and rest flat when paused. */
@Composable
private fun PlayingBars(playing: Boolean) {
    val t = rememberInfiniteTransition(label = "bars")
    val a = t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b = t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(760, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c = t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(640, easing = LinearEasing), RepeatMode.Reverse), label = "c")
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(width = 14.dp, height = 12.dp).drawBehind {
            val barW = size.width / 5f
            val values = if (playing) listOf(a.value, b.value, c.value) else listOf(0.25f, 0.25f, 0.25f)
            values.forEachIndexed { i, v ->
                val bh = size.height * v
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * barW * 2f, size.height - bh),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(barW / 2f),
                )
            }
        },
    )
}

/**
 * A tiny turntable record. It spins while music plays and keeps its angle when paused, so it never
 * jumps. The label is the current cover.
 */
@Composable
private fun VinylDisc(playing: Boolean, trackId: Long?, seed: String, modifier: Modifier = Modifier) {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanosCompat()
        while (true) {
            val now = withFrameNanosCompat()
            angle = (angle + (now - last) / 1_000_000_000f * 72f) % 360f // one turn per 5 s
            last = now
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(56.dp).graphicsLayer { rotationZ = angle }.drawBehind {
                val r = size.minDimension / 2f
                drawCircle(Color(0xFF0E0E13), r)
                var g = r * 0.42f
                while (g < r - 1f) {
                    drawCircle(Color.White.copy(alpha = 0.07f), g, style = Stroke(0.8f))
                    g += r * 0.085f
                }
                // light streaks make the rotation readable
                drawArc(Color.White.copy(alpha = 0.16f), -30f, 26f, true, size = Size(size.width, size.height))
                drawArc(Color.White.copy(alpha = 0.16f), 150f, 26f, true, size = Size(size.width, size.height))
                drawCircle(accent.copy(alpha = 0.55f), r, style = Stroke(1.5f))
            },
        )
        Box(Modifier.size(22.dp).graphicsLayer { rotationZ = angle }.clip(CircleShape)) {
            TrackArtwork(trackId, seed, Modifier.fillMaxSize(), cornerRadius = 11.dp, sizePx = 64)
        }
        Box(Modifier.size(4.dp).clip(CircleShape).drawBehind { drawCircle(Color(0xFF0E0E13)) })
    }
}

private suspend fun withFrameNanosCompat(): Long = androidx.compose.runtime.withFrameNanos { it }
