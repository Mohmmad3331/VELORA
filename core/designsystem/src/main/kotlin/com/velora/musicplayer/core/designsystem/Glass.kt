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
import androidx.compose.ui.graphics.drawscope.rotate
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
internal fun Modifier.frostedGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    blur: Dp = 26.dp,
    tint: Color = Color.Unspecified,
    borderAlpha: Float = 1f,
    liquid: Boolean = false,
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
                if (liquid) {
                    // Wet highlight: a bright bead of light in the top-left and a faint reflection at the bottom.
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = if (dark) 0.22f else 0.5f), Color.Transparent),
                            center = Offset(size.width * 0.22f, size.height * 0.12f),
                            radius = size.maxDimension * 0.55f,
                        ),
                    )
                    drawRect(
                        Brush.verticalGradient(
                            0.7f to Color.Transparent,
                            1f to Color.White.copy(alpha = if (dark) 0.10f else 0.25f),
                        ),
                    )
                }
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

/**
 * Calm liquid background: soft blobs of the accent colour orbit slowly like water in a basin, a
 * faint conic sweep turns underneath (one lap ≈ 2 min) and gentle ripples spread from the middle.
 * Everything is drawn from three infinite transitions read inside the draw phase, so it costs no
 * recomposition.
 */
@Composable
internal fun GlassAurora(modifier: Modifier = Modifier, dark: Boolean = true, accent: com.velora.musicplayer.core.common.AccentTheme = com.velora.musicplayer.core.common.AccentTheme.Gold, waves: Boolean = false) {
    val t = rememberInfiniteTransition(label = "liquid")
    val spin = t.animateFloat(0f, 1f, infiniteRepeatable(tween(120_000, easing = LinearEasing), RepeatMode.Restart), label = "spin")
    val counter = t.animateFloat(0f, 1f, infiniteRepeatable(tween(75_000, easing = LinearEasing), RepeatMode.Restart), label = "counter")
    val ripple = t.animateFloat(0f, 1f, infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart), label = "ripple")

    val base = if (dark) Color(0xFF07060D) else Color(0xFFF3EEFB)
    val isDefault = accent == com.velora.musicplayer.core.common.AccentTheme.Gold
    val purple = if (dark) Color(accent.bloom) else if (isDefault) Color(0xFFB69CFF) else androidx.compose.ui.graphics.lerp(Color(accent.bloom), Color.White, 0.5f)
    val violet = if (dark) Color(accent.violet) else if (isDefault) Color(0xFFD7C8FF) else androidx.compose.ui.graphics.lerp(Color(accent.violet), Color.White, 0.75f)
    val goldC = if (dark) Color(accent.glow) else if (isDefault) Color(0xFFF2D58A) else androidx.compose.ui.graphics.lerp(Color(accent.glow), Color.White, 0.5f)
    val tints = listOf(purple, goldC, violet, purple)
    val strength = if (dark) 1f else 0.85f

    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            val s = maxOf(w, h)
            val tau = 6.2831855f
            val center = Offset(w / 2f, h / 2f)
            drawRect(base)

            // conic sweep: the whole pool slowly turning
            rotate(spin.value * 360f, center) {
                drawCircle(
                    Brush.sweepGradient(
                        listOf(
                            purple.copy(alpha = 0.34f * strength), Color.Transparent,
                            goldC.copy(alpha = 0.24f * strength), Color.Transparent,
                            violet.copy(alpha = 0.40f * strength), Color.Transparent,
                            purple.copy(alpha = 0.34f * strength),
                        ),
                        center,
                    ),
                    radius = s,
                    center = center,
                )
            }

            // four large blobs orbiting clockwise, breathing in and out like water
            for (i in 0 until 4) {
                val ang = spin.value * tau + i * tau / 4f
                val wob = sin(counter.value * tau + i * 1.7f)
                val c = Offset(
                    center.x + cos(ang) * w * 0.40f * (1f + 0.10f * wob),
                    center.y + sin(ang) * h * 0.36f * (1f + 0.10f * wob),
                )
                val r = s * (0.52f + 0.06f * wob)
                drawCircle(
                    Brush.radialGradient(listOf(tints[i].copy(alpha = (if (dark) 0.52f else 0.46f)), Color.Transparent), center = c, radius = r),
                    radius = r, center = c,
                )
            }
            // two smaller blobs drifting the other way for a liquid, un-mechanical feel
            for (i in 0 until 2) {
                val ang = -counter.value * tau + i * tau / 2f
                val c = Offset(center.x + cos(ang) * w * 0.22f, center.y + sin(ang * 1.0f) * h * 0.20f)
                val r = s * 0.34f
                drawCircle(
                    Brush.radialGradient(listOf(tints[i + 1].copy(alpha = 0.30f * strength), Color.Transparent), center = c, radius = r),
                    radius = r, center = c,
                )
            }

            if (waves) {
                // water surface: three slow sine bands drifting sideways
                for (k in 0 until 3) {
                    val yBase = h * (0.55f + 0.17f * k)
                    val amp = h * (0.018f + 0.006f * k)
                    val phase = (spin.value * 6f * (k + 1) + k * 0.33f) * tau
                    val path = androidx.compose.ui.graphics.Path()
                    path.moveTo(0f, h)
                    var x = 0f
                    while (x <= w + 12f) {
                        path.lineTo(x, yBase + sin(x / w * tau * (1.4f + 0.5f * k) + phase) * amp)
                        x += 12f
                    }
                    path.lineTo(w, h)
                    path.close()
                    drawPath(path, Brush.verticalGradient(listOf(tints[k].copy(alpha = 0.16f * strength), Color.Transparent), startY = yBase - amp, endY = h))
                }
            }

            // two ripples spreading from the middle
            for (k in 0 until 2) {
                val p = (ripple.value + k * 0.5f) % 1f
                val outer = s * (0.18f + p * 0.80f)
                val fade = (1f - p) * (1f - p)
                drawCircle(
                    Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.62f to Color.Transparent,
                        0.82f to goldC.copy(alpha = 0.11f * fade * strength),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = outer,
                    ),
                    radius = outer,
                    center = center,
                )
            }
        },
    )
}
