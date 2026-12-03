package com.velora.musicplayer.core.designsystem

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Frosted-glass system.
 *
 * Technique (same idea as the "backdrop" / liquid-glass libraries on GitHub): the animated
 * background is recorded once into a [GraphicsLayer]. Every glass surface then re-draws *its own
 * slice* of that layer, blurs it with a RenderEffect (API 31+), boosts saturation ("vibrancy"),
 * adds a tint, a top-left specular border and a soft inner sheen. On Android 10/11 there is no
 * blur, so the surface falls back to a slightly denser tint over the (already soft) background.
 */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Marks this composable as the picture that glass surfaces blur (usually the full-screen background). */
fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInWindow() }
    .drawWithContent {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w > 0 && h > 0) {
            backdrop.layer.record(this, layoutDirection, IntSize(w, h)) {
                this@drawWithContent.drawContent()
            }
            drawLayer(backdrop.layer)
        } else {
            drawContent()
        }
    }

private val BlurSupported: Boolean get() = Build.VERSION.SDK_INT >= 31

private val Vibrancy: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.55f) })

/**
 * Frosted glass surface. Draws behind the content and clips content + ripples to [shape].
 * Falls back to a translucent tint when no backdrop is provided or blur is unsupported.
 */
@Composable
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    blur: Dp = 26.dp,
    tint: Color = Color.Unspecified,
    borderAlpha: Float = 1f,
): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val layer = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val canBlur = BlurSupported && backdrop != null
    val base = if (tint != Color.Unspecified) tint else if (dark) Color.White.copy(alpha = 0.075f) else Color.White.copy(alpha = 0.50f)
    val extra = if (canBlur) 0f else if (dark) 0.07f else 0.2f
    val gold = Color(LocalAccent.current.primary)

    return this
        .onGloballyPositioned { origin = it.positionInWindow() }
        .clip(shape)
        .drawBehind {
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (w <= 0 || h <= 0) return@drawBehind

            // Explicit clip: some GPUs ignore the outline clip on layers that carry a RenderEffect,
            // which showed up as a dark rectangle around rounded glass surfaces.
            val outline = shape.createOutline(size, layoutDirection, this)
            val clip = Path()
            when (outline) {
                is Outline.Rectangle -> clip.addRect(outline.rect)
                is Outline.Rounded -> clip.addRoundRect(outline.roundRect)
                is Outline.Generic -> clip.addPath(outline.path)
            }
            clipPath(clip) {
                if (canBlur && backdrop != null) {
                    val r = blur.toPx()
                    layer.clip = true
                    layer.renderEffect = BlurEffect(r, r, TileMode.Clamp)
                    layer.colorFilter = Vibrancy
                    val dx = backdrop.origin.x - origin.x
                    val dy = backdrop.origin.y - origin.y
                    layer.record(this, layoutDirection, IntSize(w, h)) {
                        translate(left = dx, top = dy) { drawLayer(backdrop.layer) }
                    }
                    drawLayer(layer)
                }

                // Body tint: lighter at the top (light falls from above), denser at the bottom.
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            base.copy(alpha = (base.alpha * 1.45f + extra).coerceAtMost(0.9f)),
                            base.copy(alpha = (base.alpha * 0.8f + extra).coerceAtMost(0.9f)),
                        ),
                    ),
                )
                // Soft inner sheen across the top third.
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (dark) 0.10f else 0.35f),
                        0.35f to Color.Transparent,
                        endY = size.height,
                    ),
                )
                // Specular rim: bright top-left, faint bottom-right, a hint of gold at the far corner.
                drawOutline(
                    outline,
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (if (dark) 0.50f else 0.9f) * borderAlpha),
                            Color.White.copy(alpha = 0.06f * borderAlpha),
                            gold.copy(alpha = 0.30f * borderAlpha),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
}

/** Animated aurora: slow-moving purple / gold light behind everything. Cheap (3 radial gradients). */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, dark: Boolean = true, accent: com.velora.musicplayer.core.common.AccentTheme = com.velora.musicplayer.core.common.AccentTheme.Gold) {
    val t = rememberInfiniteTransition(label = "aurora")
    val a = t.animateFloat(0f, 1f, infiniteRepeatable(tween(23000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b = t.animateFloat(0f, 1f, infiniteRepeatable(tween(31000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c = t.animateFloat(0f, 1f, infiniteRepeatable(tween(37000, easing = LinearEasing), RepeatMode.Reverse), label = "c")

    val base = if (dark) Color(0xFF07060D) else Color(0xFFF3EEFB)
    val isDefault = accent == com.velora.musicplayer.core.common.AccentTheme.Gold
    val purple = if (dark) Color(accent.bloom) else if (isDefault) Color(0xFFB69CFF) else androidx.compose.ui.graphics.lerp(Color(accent.bloom), Color.White, 0.5f)
    val violet = if (dark) Color(accent.violet) else if (isDefault) Color(0xFFD7C8FF) else androidx.compose.ui.graphics.lerp(Color(accent.violet), Color.White, 0.75f)
    val goldC = if (dark) Color(accent.glow) else if (isDefault) Color(0xFFF2D58A) else androidx.compose.ui.graphics.lerp(Color(accent.glow), Color.White, 0.5f)

    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            val s = maxOf(w, h)
            drawRect(base)
            // purple bloom, upper left, drifting
            drawCircle(
                Brush.radialGradient(
                    listOf(purple.copy(alpha = if (dark) 0.62f else 0.55f), Color.Transparent),
                    center = Offset(w * (0.18f + 0.30f * a.value), h * (0.14f + 0.10f * sin(a.value * 3.14f))),
                    radius = s * 0.62f,
                ),
                radius = s * 0.62f,
                center = Offset(w * (0.18f + 0.30f * a.value), h * (0.14f + 0.10f * sin(a.value * 3.14f))),
            )
            // gold glow, right side
            drawCircle(
                Brush.radialGradient(
                    listOf(goldC.copy(alpha = if (dark) 0.34f else 0.45f), Color.Transparent),
                    center = Offset(w * (0.92f - 0.25f * b.value), h * (0.40f + 0.18f * b.value)),
                    radius = s * 0.50f,
                ),
                radius = s * 0.50f,
                center = Offset(w * (0.92f - 0.25f * b.value), h * (0.40f + 0.18f * b.value)),
            )
            // deep violet, bottom
            drawCircle(
                Brush.radialGradient(
                    listOf(violet.copy(alpha = if (dark) 0.75f else 0.6f), Color.Transparent),
                    center = Offset(w * (0.30f + 0.40f * c.value), h * (0.92f - 0.12f * cos(c.value * 3.14f))),
                    radius = s * 0.70f,
                ),
                radius = s * 0.70f,
                center = Offset(w * (0.30f + 0.40f * c.value), h * (0.92f - 0.12f * cos(c.value * 3.14f))),
            )
        },
    )
}
