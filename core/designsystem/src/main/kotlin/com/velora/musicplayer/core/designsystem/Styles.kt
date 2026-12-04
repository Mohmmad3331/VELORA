package com.velora.musicplayer.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.velora.musicplayer.core.common.AccentTheme
import com.velora.musicplayer.core.common.UiStyle
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

val LocalUiStyle = staticCompositionLocalOf { UiStyle.Glass }

/** Staircase corners, like a low-resolution sprite. */
class PixelShape(private val step: Dp = 4.dp, private val notches: Int = 2) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { step.toPx() }
        val n = notches.coerceAtMost((minOf(size.width, size.height) / (2f * s)).toInt()).coerceAtLeast(0)
        val w = size.width
        val h = size.height
        val p = Path()
        p.moveTo(n * s, 0f)
        p.lineTo(w - n * s, 0f)
        for (i in 1..n) { p.lineTo(w - (n - i) * s, (i - 1) * s); p.lineTo(w - (n - i) * s, i * s) }
        p.lineTo(w, h - n * s)
        for (i in 1..n) { p.lineTo(w - (i - 1) * s, h - (n - i) * s); p.lineTo(w - i * s, h - (n - i) * s) }
        p.lineTo(n * s, h)
        for (i in 1..n) { p.lineTo(n * s - (i - 1) * s, h - i * s); p.lineTo(n * s - i * s, h - i * s) }
        p.lineTo(0f, n * s)
        for (i in 1..n) { p.lineTo((i - 1) * s, n * s - i * s); p.lineTo(i * s, n * s - i * s) }
        p.close()
        return Outline.Generic(p)
    }
}

// ---------------------------------------------------------------------------------------------
// Typography & shapes
// ---------------------------------------------------------------------------------------------

internal fun Typography.family(f: FontFamily, headingItalic: Boolean = false): Typography {
    fun TextStyle.f() = copy(fontFamily = f)
    fun TextStyle.h() = if (headingItalic) copy(fontFamily = f, fontStyle = FontStyle.Italic) else copy(fontFamily = f)
    return Typography(
        displayLarge = displayLarge.h(), displayMedium = displayMedium.h(), displaySmall = displaySmall.h(),
        headlineLarge = headlineLarge.h(), headlineMedium = headlineMedium.h(), headlineSmall = headlineSmall.h(),
        titleLarge = titleLarge.h(), titleMedium = titleMedium.f(), titleSmall = titleSmall.f(),
        bodyLarge = bodyLarge.f(), bodyMedium = bodyMedium.f(), bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(), labelMedium = labelMedium.f(), labelSmall = labelSmall.f(),
    )
}

internal fun typographyFor(style: UiStyle): Typography {
    val base = Typography()
    return when (style) {
        UiStyle.Pixel -> base.family(FontFamily.Monospace)
        UiStyle.Classic -> base.family(FontFamily.Serif)
        UiStyle.Art -> base.family(FontFamily.Serif, headingItalic = true)
        UiStyle.Neon -> base.family(FontFamily.SansSerif)
        UiStyle.Liquid, UiStyle.Glass -> base
        else -> specFor(style)?.let(::specTypography) ?: base
    }
}

internal fun shapesFor(style: UiStyle): Shapes = specFor(style)?.let(::specShapes) ?: when (style) {
    UiStyle.Glass -> Shapes()
    UiStyle.Liquid -> Shapes(RoundedCornerShape(14.dp), RoundedCornerShape(20.dp), RoundedCornerShape(28.dp), RoundedCornerShape(34.dp), RoundedCornerShape(44.dp))
    UiStyle.Pixel -> Shapes(CutCornerShape(3.dp), CutCornerShape(5.dp), CutCornerShape(8.dp), CutCornerShape(10.dp), CutCornerShape(14.dp))
    UiStyle.Neon -> Shapes(RoundedCornerShape(4.dp), RoundedCornerShape(8.dp), RoundedCornerShape(12.dp), RoundedCornerShape(16.dp), RoundedCornerShape(22.dp))
    UiStyle.Classic -> Shapes(RoundedCornerShape(1.dp), RoundedCornerShape(2.dp), RoundedCornerShape(3.dp), RoundedCornerShape(4.dp), RoundedCornerShape(6.dp))
    UiStyle.Art -> Shapes(
        RoundedCornerShape(10.dp, 4.dp, 10.dp, 4.dp), RoundedCornerShape(16.dp, 6.dp, 16.dp, 6.dp),
        RoundedCornerShape(24.dp, 8.dp, 24.dp, 8.dp), RoundedCornerShape(30.dp, 10.dp, 30.dp, 10.dp), RoundedCornerShape(40.dp, 12.dp, 40.dp, 12.dp),
    )
    else -> Shapes()
}

// ---------------------------------------------------------------------------------------------
// Panels: Modifier.glass() routes here for every style except Glass / Liquid (which are frosted)
// ---------------------------------------------------------------------------------------------

private val Ink = Color(0xFF2B2118)
private val Paper = Color(0xFFF2E8CF)

private fun styledShape(style: UiStyle, shape: Shape): Shape {
    // Keep circles and custom outlines (dock, pills made of Generic paths); restyle plain rounded rects.
    if (shape == CircleShape || shape !is RoundedCornerShape) return shape
    specFor(style)?.let { return specShape(it, shape) }
    return when (style) {
        UiStyle.Pixel -> PixelShape(4.dp, 2)
        UiStyle.Neon -> RoundedCornerShape(10.dp)
        UiStyle.Classic -> RoundedCornerShape(2.dp)
        UiStyle.Art -> RoundedCornerShape(26.dp, 8.dp, 26.dp, 8.dp)
        UiStyle.Liquid -> RoundedCornerShape(32.dp)
        UiStyle.Glass -> shape
    }
}

@Composable
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    blur: Dp = 26.dp,
    tint: Color = Color.Unspecified,
    borderAlpha: Float = 1f,
): Modifier {
    val style = LocalUiStyle.current
    val eff = styledShape(style, shape)
    return when (style) {
        UiStyle.Glass -> frostedGlass(eff, blur, tint, borderAlpha)
        UiStyle.Liquid -> frostedGlass(eff, blur * 1.35f, tint, borderAlpha, liquid = true)
        else -> {
            val spec = specFor(style)
            if (spec != null) specPanel(spec, eff, blur, tint, borderAlpha) else flatPanel(style, eff)
        }
    }
}

@Composable
private fun Modifier.flatPanel(style: UiStyle, shape: Shape): Modifier {
    val a = LocalAccent.current
    val accent = Color(a.primary)
    val glow = Color(a.glow)
    val second = Color(a.secondary)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return this
        .clip(shape)
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            when (style) {
                UiStyle.Pixel -> {
                    drawOutline(outline, lerp(Color(0xFF141A33), accent, 0.07f).copy(alpha = 0.94f))
                    // chunky bevel: light top edge, dark bottom edge, then a hard border
                    drawRect(Color.White.copy(alpha = 0.10f), Offset(0f, 0f), Size(size.width, 3.dp.toPx()))
                    drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
                    drawOutline(outline, accent, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Miter))
                }
                UiStyle.Neon -> {
                    val tube = lerp(accent, Color.White, 0.35f)
                    drawOutline(outline, Color(0xFF07040F).copy(alpha = 0.80f))
                    drawOutline(outline, accent.copy(alpha = 0.06f), style = Stroke(width = 12.dp.toPx()))
                    drawOutline(outline, accent.copy(alpha = 0.12f), style = Stroke(width = 7.dp.toPx()))
                    drawOutline(outline, accent.copy(alpha = 0.30f), style = Stroke(width = 4.dp.toPx()))
                    drawOutline(outline, tube, style = Stroke(width = 1.6.dp.toPx()))
                }
                UiStyle.Classic -> {
                    drawOutline(outline, Paper.copy(alpha = 0.95f))
                    drawOutline(outline, Brush.verticalGradient(listOf(Color(0x14000000), Color.Transparent, Color(0x1F6B4A1F))))
                    drawOutline(outline, Ink, style = Stroke(width = 2.dp.toPx()))
                    // inner rule + corner studs, like a printed certificate
                    val inset = 5.dp.toPx()
                    if (size.width > inset * 4 && size.height > inset * 4) {
                        drawRect(Ink.copy(alpha = 0.65f), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = Stroke(0.8.dp.toPx()))
                        val d = 2.5.dp.toPx()
                        listOf(Offset(inset, inset), Offset(size.width - inset, inset), Offset(inset, size.height - inset), Offset(size.width - inset, size.height - inset)).forEach {
                            drawRect(Ink, Offset(it.x - d / 2, it.y - d / 2), Size(d, d))
                        }
                    }
                }
                UiStyle.Art -> {
                    drawOutline(outline, if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.6f))
                    drawOutline(outline, Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), glow.copy(alpha = 0.20f), second.copy(alpha = 0.28f)), Offset.Zero, Offset(size.width, size.height)))
                    drawRect(
                        Brush.radialGradient(listOf(glow.copy(alpha = 0.28f), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.9f), size.maxDimension * 0.6f),
                    )
                    drawOutline(outline, accent.copy(alpha = 0.85f), style = Stroke(width = 2.dp.toPx()))
                    // second, offset pencil line gives the hand-drawn look
                    drawContext.canvas.save()
                    drawContext.canvas.translate(2.5.dp.toPx(), 2.dp.toPx())
                    drawOutline(outline, accent.copy(alpha = 0.35f), style = Stroke(width = 1.dp.toPx()))
                    drawContext.canvas.restore()
                }
                else -> Unit
            }
        }
}

// ---------------------------------------------------------------------------------------------
// Backgrounds
// ---------------------------------------------------------------------------------------------

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    dark: Boolean = true,
    accent: AccentTheme = AccentTheme.Gold,
    style: UiStyle = UiStyle.Glass,
) {
    when (style) {
        UiStyle.Glass -> GlassAurora(modifier, dark, accent)
        UiStyle.Liquid -> GlassAurora(modifier, dark, accent, waves = true)
        UiStyle.Pixel -> PixelSky(modifier, accent)
        UiStyle.Neon -> NeonGrid(modifier, accent)
        UiStyle.Classic -> PaperBackground(modifier)
        UiStyle.Art -> WatercolorBackground(modifier, dark, accent)
        else -> specFor(style)?.let { SpecBackground(modifier, it, dark, accent) } ?: GlassAurora(modifier, dark, accent)
    }
}

/** Dithered pixel nebula: drifting blobs quantised to four brightness levels on a 14dp grid. */
@Composable
internal fun PixelSky(modifier: Modifier, accent: AccentTheme) {
    val t = rememberInfiniteTransition(label = "pixel")
    val phase = t.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val base = Color(0xFF0A0E1C)
    val c1 = Color(accent.bloom)
    val c2 = Color(accent.glow)
    Box(
        modifier.drawBehind {
            drawRect(base)
            val cell = 14.dp.toPx()
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            val tau = 6.2831855f
            val ph = phase.value * tau
            val bx = floatArrayOf(0.25f + 0.15f * cos(ph), 0.75f + 0.12f * sin(ph), 0.5f + 0.2f * sin(ph + 2f))
            val by = floatArrayOf(0.2f + 0.1f * sin(ph), 0.5f + 0.15f * cos(ph + 1f), 0.85f + 0.08f * cos(ph))
            for (r in 0 until rows) for (c in 0 until cols) {
                val x = (c + 0.5f) / cols
                val y = (r + 0.5f) / rows
                var f1 = 0f
                var f2 = 0f
                for (k in 0 until 3) {
                    val dx = (x - bx[k]) * (size.width / size.height)
                    val dy = y - by[k]
                    val v = exp(-(dx * dx + dy * dy) / 0.07f)
                    if (k == 1) f2 += v else f1 += v
                }
                val f = (f1 + f2) / 1.4f
                val dither = ((c + r) and 1) * 0.07f   // checkerboard dithering between levels
                val level = ((f + dither) * 4f).toInt().coerceIn(0, 3)
                if (level > 0) {
                    val col = if (f2 > f1) c2 else c1
                    drawRect(col.copy(alpha = 0.09f * level), Offset(c * cell, r * cell), Size(cell - 1f, cell - 1f))
                }
            }
            // a few fixed "stars"
            var seed = 12345
            repeat(40) {
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val sx = (seed % 1000) / 1000f * size.width
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val sy = (seed % 1000) / 1000f * size.height
                drawRect(Color.White.copy(alpha = 0.5f), Offset((sx / cell).toInt() * cell + 5f, (sy / cell).toInt() * cell + 5f), Size(4f, 4f))
            }
        },
    )
}

/** Synthwave: glowing horizon, perspective grid rolling towards you. */
@Composable
private fun NeonGrid(modifier: Modifier, accent: AccentTheme) {
    val t = rememberInfiniteTransition(label = "neon")
    val roll = t.animateFloat(0f, 1f, infiniteRepeatable(tween(7_000, easing = LinearEasing), RepeatMode.Restart), label = "r")
    val pulse = t.animateFloat(0f, 1f, infiniteRepeatable(tween(5_000, easing = LinearEasing), RepeatMode.Reverse), label = "u")
    val line = Color(accent.primary)
    val hot = Color(accent.glow)
    val cool = Color(accent.bloom)
    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            drawRect(Color(0xFF05030A))
            val horizon = h * 0.60f
            drawRect(Brush.verticalGradient(listOf(cool.copy(alpha = 0.30f), Color.Transparent), 0f, horizon * 0.9f), size = Size(w, horizon))
            // sun / glow on the horizon
            drawCircle(
                Brush.radialGradient(listOf(hot.copy(alpha = 0.55f + 0.1f * pulse.value), Color.Transparent), Offset(w / 2, horizon), w * 0.7f),
                radius = w * 0.7f, center = Offset(w / 2, horizon),
            )
            // floor
            drawRect(Brush.verticalGradient(listOf(hot.copy(alpha = 0.16f), Color(0xFF05030A)), horizon, h), Offset(0f, horizon), Size(w, h - horizon))
            val vx = w / 2f
            for (k in -12..12) {
                val xb = vx + k * w * 0.22f
                drawLine(line.copy(alpha = 0.42f), Offset(vx, horizon), Offset(xb, h), strokeWidth = 1.4.dp.toPx())
            }
            val rows = 9
            for (j in 0 until rows) {
                val u = ((j + roll.value) / rows)
                val y = horizon + (h - horizon) * (u * u * u)
                drawLine(line.copy(alpha = (0.15f + 0.5f * u).coerceAtMost(0.7f)), Offset(0f, y), Offset(w, y), strokeWidth = (1f + 1.5f * u).dp.toPx())
            }
            drawLine(hot, Offset(0f, horizon), Offset(w, horizon), strokeWidth = 2.dp.toPx())
        },
    )
}

/** 1900 print: warm paper, soft vignette, faint ruling and a double-line page frame. */
@Composable
private fun PaperBackground(modifier: Modifier) {
    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            drawRect(Color(0xFFE9DCBC))
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0x55704F2A)), Offset(w / 2, h / 2), maxOf(w, h) * 0.75f))
            val gap = 26.dp.toPx()
            var y = gap
            while (y < h) { drawLine(Ink.copy(alpha = 0.05f), Offset(0f, y), Offset(w, y), 1f); y += gap }
            val m = 8.dp.toPx()
            drawRect(Ink.copy(alpha = 0.40f), Offset(m, m), Size(w - 2 * m, h - 2 * m), style = Stroke(1.4.dp.toPx()))
            val m2 = 13.dp.toPx()
            drawRect(Ink.copy(alpha = 0.25f), Offset(m2, m2), Size(w - 2 * m2, h - 2 * m2), style = Stroke(0.7.dp.toPx()))
        },
    )
}

/** Watercolour: overlapping translucent washes of the accent colours on grainy paper. */
@Composable
private fun WatercolorBackground(modifier: Modifier, dark: Boolean, accent: AccentTheme) {
    val t = rememberInfiniteTransition(label = "art")
    val phase = t.animateFloat(0f, 1f, infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val base = if (dark) Color(0xFF100B16) else Color(0xFFF8F2E6)
    val colors = listOf(Color(accent.bloom), Color(accent.glow), Color(accent.violet), Color(accent.secondary), Color(accent.primary), Color(accent.bloom))
    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            val tau = 6.2831855f
            drawRect(base)
            for (i in colors.indices) {
                val a = phase.value * tau * (if (i % 2 == 0) 1 else -1) + i * 1.3f
                val c = Offset(w * (0.5f + 0.38f * cos(a + i)), h * (0.5f + 0.40f * sin(a * 0.8f + i * 0.7f)))
                val r = maxOf(w, h) * (0.30f + 0.06f * (i % 3))
                drawCircle(
                    Brush.radialGradient(listOf(colors[i].copy(alpha = if (dark) 0.40f else 0.42f), colors[i].copy(alpha = 0.10f), Color.Transparent), c, r),
                    radius = r, center = c,
                )
            }
            // paper grain
            var seed = 987
            val grain = if (dark) Color.White else Color(0xFF5A4630)
            repeat(420) {
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val gx = (seed % 10000) / 10000f * w
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val gy = (seed % 10000) / 10000f * h
                drawCircle(grain.copy(alpha = 0.06f), 1.2f, Offset(gx, gy))
            }
        },
    )
}

/** Height of the floating bottom bars (mini player + dock). Scrollables add it to their bottom content padding so lists flow under the glass instead of being cut flat. */
val LocalBottomBarInset = androidx.compose.runtime.compositionLocalOf { androidx.compose.ui.unit.Dp.Hairline }

/**
 * Glass for surfaces that sit on top of scrolling content (mini player, dock, drawer): the same frosted look, plus an
 * opaque-ish body so list text underneath can't show through and clutter the controls.
 */
@Composable
fun Modifier.frostedBar(shape: Shape, blur: Dp = 26.dp, opacity: Float = 0.86f): Modifier {
    val style = LocalUiStyle.current
    val body = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 1f)
    val g = glass(shape, blur)
    val spec = specFor(style)
    val frosted = style == UiStyle.Glass || style == UiStyle.Liquid || spec?.panelKind == PanelKind.Frosted || spec?.panelKind == PanelKind.Holo
    return if (frosted) g.background(body.copy(alpha = opacity), styledShape(style, shape)) else g
}
