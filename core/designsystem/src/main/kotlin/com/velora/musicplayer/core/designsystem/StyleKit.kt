package com.velora.musicplayer.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.velora.musicplayer.core.common.AccentTheme
import com.velora.musicplayer.core.common.UiStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal enum class Bg {
    Plain, Checker, Cyber, Orbs, Sun, Holo, Grain, Columns, Skyline, Plate, Grid, Arches, Chrome, Stars,
    Blueprint, Iso, Leather, Memphis, Fans, Terminal, Cells, Y2K, Aurora, AuroraWaves, PixelSky,
}
internal enum class PanelKind { Frosted, Flat, Hard, Soft, Neon, Bevel, Chrome, Holo, Double }
internal enum class Sh { Round, Cut, Pixel, Square, Leaf }

/** Data-driven description of a style: base colours, shape language, panel construction, background and type. */
internal class StyleSpec(
    val dark: Boolean?,          // forced scheme, null = follows the Theme setting
    val bg: Color, val bg2: Color, val panel: Color, val ink: Color, val inkDim: Color,
    val sh: Sh, val radius: Dp, val panelKind: PanelKind, val border: Dp, val bgKind: Bg,
    val font: FontFamily = FontFamily.Default, val italicHeads: Boolean = false, val lineInk: Boolean = false,
)

private fun c(v: Long) = Color(v)

internal fun specFor(style: UiStyle): StyleSpec? = when (style) {
    UiStyle.PixelArt -> StyleSpec(true, c(0xFF1B1038), c(0xFF2A1A5E), c(0xFF2B1F5C), c(0xFFFFF4D6), c(0xFFC9B8F5), Sh.Pixel, 4.dp, PanelKind.Bevel, 3.dp, Bg.Checker, FontFamily.Monospace)
    UiStyle.Cyberpunk -> StyleSpec(true, c(0xFF07070F), c(0xFF140A1F), c(0xFF0E0C1A), c(0xFFF2F7FF), c(0xFF8FB2C9), Sh.Cut, 10.dp, PanelKind.Neon, 1.5.dp, Bg.Cyber, FontFamily.SansSerif)
    UiStyle.MinimalLuxury -> StyleSpec(true, c(0xFF0A0A0B), c(0xFF111113), c(0xFF121214), c(0xFFF3EEE4), c(0xFF9B968A), Sh.Square, 2.dp, PanelKind.Flat, 0.6.dp, Bg.Plain, FontFamily.Serif)
    UiStyle.Glassmorphism -> StyleSpec(null, c(0xFF0B0A1A), c(0xFF1B1038), c(0xFF1B1630), c(0xFFFFFFFF), c(0xFFC8C4DC), Sh.Round, 30.dp, PanelKind.Frosted, 0.dp, Bg.Orbs)
    UiStyle.Synthwave -> StyleSpec(true, c(0xFF12052B), c(0xFF2B0B4D), c(0xFF1C0A3A), c(0xFFFFE8FF), c(0xFFC79AE8), Sh.Round, 14.dp, PanelKind.Neon, 1.5.dp, Bg.Sun, FontFamily.SansSerif, true)
    UiStyle.Neumorphism -> StyleSpec(false, c(0xFFE0E5EC), c(0xFFE0E5EC), c(0xFFE0E5EC), c(0xFF3D4656), c(0xFF7A8496), Sh.Round, 26.dp, PanelKind.Soft, 0.dp, Bg.Plain)
    UiStyle.Editorial -> StyleSpec(false, c(0xFFF4F0E8), c(0xFFF4F0E8), c(0xFFFBF8F2), c(0xFF141414), c(0xFF5F5A52), Sh.Square, 0.dp, PanelKind.Flat, 1.dp, Bg.Columns, FontFamily.Serif, true, true)
    UiStyle.Holographic -> StyleSpec(true, c(0xFF0A0C16), c(0xFF161A2E), c(0xFF161A2C), c(0xFFF6F8FF), c(0xFFB5BEDC), Sh.Round, 24.dp, PanelKind.Holo, 0.dp, Bg.Holo)
    UiStyle.RetroAnalog -> StyleSpec(true, c(0xFF211812), c(0xFF33241A), c(0xFF3A2B20), c(0xFFF0E1C4), c(0xFFBFA987), Sh.Round, 12.dp, PanelKind.Bevel, 2.dp, Bg.Grain, FontFamily.Serif)
    UiStyle.Fluid -> StyleSpec(null, c(0xFF0B0A1A), c(0xFF1B1038), c(0xFF1B1630), c(0xFFFFFFFF), c(0xFFC8C4DC), Sh.Leaf, 40.dp, PanelKind.Frosted, 0.dp, Bg.AuroraWaves)
    UiStyle.PixelModern -> StyleSpec(true, c(0xFF0A0E1C), c(0xFF141A33), c(0xFF161C36), c(0xFFEAF0FF), c(0xFF9AA6CC), Sh.Pixel, 2.dp, PanelKind.Frosted, 1.dp, Bg.PixelSky, FontFamily.SansSerif)
    UiStyle.LuxuryGlass -> StyleSpec(true, c(0xFF0B0906), c(0xFF17120A), c(0xFF191510), c(0xFFF7EFDC), c(0xFFB3A78A), Sh.Round, 22.dp, PanelKind.Frosted, 0.8.dp, Bg.Aurora, FontFamily.Serif)
    UiStyle.CyberFluid -> StyleSpec(true, c(0xFF06081A), c(0xFF120A2E), c(0xFF0F0C26), c(0xFFEFF6FF), c(0xFF93B4D8), Sh.Leaf, 34.dp, PanelKind.Neon, 1.4.dp, Bg.AuroraWaves, FontFamily.SansSerif)
    UiStyle.Brutalism -> StyleSpec(false, c(0xFFF1EEE3), c(0xFFF1EEE3), c(0xFFFFFFFF), c(0xFF0A0A0A), c(0xFF454545), Sh.Square, 0.dp, PanelKind.Hard, 3.dp, Bg.Grid, FontFamily.Monospace, false, true)
    UiStyle.Y2K -> StyleSpec(false, c(0xFFDCEBFF), c(0xFFF3D7FF), c(0xFFF4F8FF), c(0xFF1C2350), c(0xFF5A6498), Sh.Round, 28.dp, PanelKind.Chrome, 2.dp, Bg.Y2K, FontFamily.SansSerif)
    UiStyle.CityPop -> StyleSpec(true, c(0xFF1A0B33), c(0xFF4A1450), c(0xFF2A1148), c(0xFFFFEAF6), c(0xFFE6A8D0), Sh.Round, 18.dp, PanelKind.Flat, 1.6.dp, Bg.Skyline, FontFamily.SansSerif)
    UiStyle.Industrial -> StyleSpec(true, c(0xFF1A1B1D), c(0xFF26282B), c(0xFF2C2E31), c(0xFFE8E8E4), c(0xFFA0A29E), Sh.Square, 3.dp, PanelKind.Bevel, 2.dp, Bg.Plate, FontFamily.SansSerif)
    UiStyle.Swiss -> StyleSpec(false, c(0xFFFAFAF7), c(0xFFFAFAF7), c(0xFFFFFFFF), c(0xFF0D0D0D), c(0xFF55554F), Sh.Square, 0.dp, PanelKind.Flat, 1.dp, Bg.Grid, FontFamily.SansSerif, false, true)
    UiStyle.Gothic -> StyleSpec(true, c(0xFF0B080A), c(0xFF1A0D14), c(0xFF171014), c(0xFFEADFD6), c(0xFF9C8A86), Sh.Cut, 8.dp, PanelKind.Double, 1.6.dp, Bg.Arches, FontFamily.Serif, true)
    UiStyle.LiquidChrome -> StyleSpec(true, c(0xFF0B0D14), c(0xFF1B2030), c(0xFF222838), c(0xFFF2F5FA), c(0xFFAEB7C9), Sh.Round, 26.dp, PanelKind.Chrome, 0.dp, Bg.Chrome, FontFamily.SansSerif)
    UiStyle.Cosmic -> StyleSpec(true, c(0xFF05060F), c(0xFF140A2E), c(0xFF120F26), c(0xFFF1F0FF), c(0xFFA9A6D6), Sh.Round, 24.dp, PanelKind.Frosted, 0.dp, Bg.Stars)
    UiStyle.Blueprint -> StyleSpec(true, c(0xFF0B2A4A), c(0xFF0E3560), c(0xFF0F3258), c(0xFFE6F3FF), c(0xFF9CC4E6), Sh.Square, 2.dp, PanelKind.Flat, 1.4.dp, Bg.Blueprint, FontFamily.Monospace, false, true)
    UiStyle.Voxel -> StyleSpec(true, c(0xFF10131C), c(0xFF1A2030), c(0xFF242C42), c(0xFFEDF1FF), c(0xFF9AA5C6), Sh.Cut, 5.dp, PanelKind.Bevel, 2.dp, Bg.Iso, FontFamily.Monospace)
    UiStyle.Skeuomorphic -> StyleSpec(true, c(0xFF2A1D16), c(0xFF3B2A20), c(0xFF4A372A), c(0xFFF4E6D2), c(0xFFC4AD92), Sh.Round, 16.dp, PanelKind.Bevel, 2.dp, Bg.Leather, FontFamily.Serif)
    UiStyle.Memphis -> StyleSpec(false, c(0xFFFFF3D4), c(0xFFFFF3D4), c(0xFFFFFFFF), c(0xFF1A1A2E), c(0xFF55557A), Sh.Round, 18.dp, PanelKind.Hard, 3.dp, Bg.Memphis, FontFamily.SansSerif, false, true)
    UiStyle.ArtDeco -> StyleSpec(true, c(0xFF0A0A12), c(0xFF14142A), c(0xFF14141F), c(0xFFF5E9C8), c(0xFFB9A978), Sh.Cut, 14.dp, PanelKind.Double, 1.8.dp, Bg.Fans, FontFamily.Serif)
    UiStyle.Terminal -> StyleSpec(true, c(0xFF020702), c(0xFF031003), c(0xFF061406), c(0xFFB8FFB8), c(0xFF5FB35F), Sh.Square, 0.dp, PanelKind.Flat, 1.dp, Bg.Terminal, FontFamily.Monospace)
    UiStyle.Biomorphic -> StyleSpec(true, c(0xFF07130F), c(0xFF0F2A22), c(0xFF10261F), c(0xFFE8FFF4), c(0xFF9BC9B8), Sh.Leaf, 46.dp, PanelKind.Frosted, 0.dp, Bg.Cells)
    else -> null
}

/** Scheme the app must use for [style] regardless of the Theme switch (null = user's choice). */
fun UiStyle.forcedDark(): Boolean? = when (this) {
    UiStyle.Classic -> false
    UiStyle.Pixel, UiStyle.Neon -> true
    UiStyle.Glass, UiStyle.Liquid, UiStyle.Art -> null
    else -> specFor(this)?.dark
}

internal fun specColors(spec: StyleSpec, a: AccentTheme, darkTheme: Boolean): ColorScheme {
    val dark = spec.dark ?: darkTheme
    val base = if (dark) darkColors(a) else lightColors(a)
    if (spec.dark == null) return base
    val p = spec.panel
    val tint = if (dark) Color.White else Color.Black
    return base.copy(
        background = spec.bg, onBackground = spec.ink, onSurface = spec.ink, onSurfaceVariant = spec.inkDim,
        outline = spec.inkDim, outlineVariant = spec.inkDim.copy(alpha = 0.35f),
        surfaceContainerLowest = spec.bg, surfaceContainerLow = p, surfaceContainer = p,
        surfaceContainerHigh = lerp(p, tint, 0.06f), surfaceContainerHighest = lerp(p, tint, 0.10f),
    )
}

internal fun specTypography(spec: StyleSpec): Typography = Typography().family(spec.font, spec.italicHeads)

internal fun specShapes(spec: StyleSpec): Shapes {
    fun s(f: Float): Shape = specShape(spec, RoundedCornerShape(0.dp), f)
    return Shapes(s(0.35f) as androidx.compose.foundation.shape.CornerBasedShape, s(0.55f) as androidx.compose.foundation.shape.CornerBasedShape, s(0.8f) as androidx.compose.foundation.shape.CornerBasedShape, s(1f) as androidx.compose.foundation.shape.CornerBasedShape, s(1.3f) as androidx.compose.foundation.shape.CornerBasedShape)
}

/** Corner language of the spec; [factor] scales the radius for the Material size classes. */
internal fun specShape(spec: StyleSpec, original: Shape, factor: Float = 1f): Shape {
    val r = (spec.radius.value * factor).dp
    return when (spec.sh) {
        Sh.Round -> RoundedCornerShape(r)
        Sh.Cut -> CutCornerShape(r)
        Sh.Pixel -> if (factor > 0f) CutCornerShape((spec.radius.value * factor + 1f).dp) else original
        Sh.Square -> RoundedCornerShape((spec.radius.value * factor).dp)
        Sh.Leaf -> RoundedCornerShape(topStart = r, topEnd = (r.value / 3f).dp, bottomEnd = r, bottomStart = (r.value / 3f).dp)
    }
}

// ---------------------------------------------------------------------------------------------
// Panels
// ---------------------------------------------------------------------------------------------

@Composable
internal fun Modifier.specPanel(spec: StyleSpec, shape: Shape, blur: Dp, tint: Color, borderAlpha: Float): Modifier {
    val a = LocalAccent.current
    val dark = spec.dark ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val acc = if (dark) Color(a.primary) else Color(a.lightPrimary)
    val line = if (spec.lineInk) spec.ink else acc
    val glow = Color(a.glow)
    return when (spec.panelKind) {
        PanelKind.Frosted -> frostedGlass(shape, blur, tint, borderAlpha).let { if (spec.border > 0.dp) it.border(spec.border, line.copy(alpha = 0.75f), shape) else it }
        PanelKind.Holo -> frostedGlass(shape, blur, tint, borderAlpha).border(
            1.6.dp,
            Brush.linearGradient(listOf(Color(0xFFFF9AD5), Color(0xFFFFE08A), Color(0xFF8AFFC8), Color(0xFF8AC8FF), Color(0xFFD59AFF))),
            shape,
        )
        PanelKind.Flat -> clip(shape).background(spec.panel.copy(alpha = 0.94f), shape).border(spec.border, line, shape)
        PanelKind.Hard -> drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            val off = 5.dp.toPx()
            translate(off, off) { drawOutline(outline, spec.ink) }
        }.clip(shape).background(spec.panel, shape).border(spec.border, spec.ink, shape)
        PanelKind.Soft -> drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            val d = 1.5.dp.toPx()
            for (i in 1..5) {
                translate(-i * d, -i * d) { drawOutline(outline, Color.White.copy(alpha = 0.30f)) }
                translate(i * d, i * d) { drawOutline(outline, Color(0xFF8E9AB0).copy(alpha = 0.16f)) }
            }
        }.background(spec.panel, shape)
        PanelKind.Neon -> clip(shape).drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, spec.panel.copy(alpha = 0.88f))
            drawOutline(outline, line.copy(alpha = 0.07f), style = Stroke(width = 12.dp.toPx()))
            drawOutline(outline, line.copy(alpha = 0.14f), style = Stroke(width = 7.dp.toPx()))
            drawOutline(outline, line.copy(alpha = 0.32f), style = Stroke(width = 4.dp.toPx()))
            drawOutline(outline, lerp(line, Color.White, 0.35f), style = Stroke(width = spec.border.toPx()))
            drawRect(Brush.verticalGradient(listOf(glow.copy(alpha = 0.10f), Color.Transparent)), size = Size(size.width, size.height * 0.5f))
        }
        PanelKind.Bevel -> clip(shape).drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, Brush.verticalGradient(listOf(lerp(spec.panel, Color.White, 0.12f), spec.panel, lerp(spec.panel, Color.Black, 0.28f))))
            drawRect(Color.White.copy(alpha = 0.20f), Offset.Zero, Size(size.width, 2.dp.toPx()))
            drawRect(Color.Black.copy(alpha = 0.38f), Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx()))
            drawOutline(outline, Color.Black.copy(alpha = 0.55f), style = Stroke(width = spec.border.toPx()))
        }
        PanelKind.Chrome -> clip(shape).drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            if (dark) {
                drawOutline(outline, Brush.verticalGradient(listOf(Color(0xFF59627A), Color(0xFF232836), Color(0xFF3C4560), Color(0xFF1A1E2A))))
                drawRect(Color.White.copy(alpha = 0.10f), Offset.Zero, Size(size.width, size.height * 0.35f))
            } else {
                drawOutline(outline, Brush.verticalGradient(listOf(Color.White, Color(0xFFDCE6F7), Color(0xFFF7FAFF), Color(0xFFC8D6EE))))
                drawRect(Color.White.copy(alpha = 0.55f), Offset.Zero, Size(size.width, size.height * 0.4f))
            }
            drawOutline(
                outline,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color(0x55FFFFFF), Color(0x80FFFFFF))),
                style = Stroke(width = 1.8.dp.toPx()),
            )
        }
        PanelKind.Double -> clip(shape).drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, spec.panel.copy(alpha = 0.95f))
            drawOutline(outline, line, style = Stroke(width = spec.border.toPx()))
            val inset = 5.dp.toPx()
            if (size.width > inset * 4 && size.height > inset * 4) {
                drawRect(line.copy(alpha = 0.55f), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = Stroke(0.8.dp.toPx()))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Backgrounds
// ---------------------------------------------------------------------------------------------

private class Rng(var s: Int) {
    fun next(): Float { s = (s * 1103515245 + 12345) and 0x7fffffff; return (s % 10000) / 10000f }
}

@Composable
internal fun SpecBackground(modifier: Modifier, spec: StyleSpec, dark: Boolean, accent: AccentTheme) {
    when (spec.bgKind) {
        Bg.Aurora -> { GlassAurora(modifier, dark = true, accent = accent); return }
        Bg.AuroraWaves -> { GlassAurora(modifier, dark = spec.dark ?: dark, accent = accent, waves = true); return }
        Bg.PixelSky -> { PixelSky(modifier, accent); return }
        else -> Unit
    }
    val t = rememberInfiniteTransition(label = "spec")
    val phase = t.animateFloat(0f, 1f, infiniteRepeatable(tween(40_000, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val ac = Color(accent.primary)
    val glow = Color(accent.glow)
    val bloom = Color(accent.bloom)
    val violet = Color(accent.violet)
    val second = Color(accent.secondary)
    val base = if (spec.dark == null) (if (dark) spec.bg else Color(0xFFEDEAFB)) else spec.bg
    val base2 = if (spec.dark == null) (if (dark) spec.bg2 else Color(0xFFFBE9F6)) else spec.bg2
    Box(
        modifier.drawBehind {
            drawRect(Brush.verticalGradient(listOf(base, base2)))
            when (spec.bgKind) {
                Bg.Checker -> drawChecker(ac, glow, phase.value)
                Bg.Cyber -> drawCyber(ac, glow, phase.value)
                Bg.Orbs -> drawOrbs(listOf(bloom, glow, second, violet, ac), phase.value, dark)
                Bg.Sun -> drawSun(ac, glow, bloom, phase.value)
                Bg.Holo -> drawHolo(phase.value)
                Bg.Grain -> drawGrain()
                Bg.Columns -> drawColumns(spec.ink)
                Bg.Skyline -> drawSkyline(ac, glow)
                Bg.Plate -> drawPlate()
                Bg.Grid -> drawSwiss(spec.ink, ac)
                Bg.Arches -> drawArches(ac, glow, phase.value)
                Bg.Chrome -> drawChrome(phase.value)
                Bg.Stars -> drawStars(bloom, violet, phase.value)
                Bg.Blueprint -> drawBlueprint()
                Bg.Iso -> drawIso(ac)
                Bg.Leather -> drawLeather(second)
                Bg.Memphis -> drawMemphis(Color(accent.lightPrimary), phase.value)
                Bg.Fans -> drawFans(ac)
                Bg.Terminal -> drawTerminal(spec.ink, phase.value)
                Bg.Cells -> drawCells(ac, bloom, phase.value)
                Bg.Y2K -> drawY2k(phase.value)
                else -> Unit
            }
        },
    )
}

private fun DrawScope.drawChecker(a: Color, b: Color, p: Float) {
    val cell = 34.dp.toPx()
    val shift = p * cell * 2
    var row = 0
    var y = -cell
    while (y < size.height + cell) {
        var col = 0
        var x = -cell * 2 + shift % (cell * 2)
        while (x < size.width + cell) {
            if ((row + col) % 2 == 0) drawRect((if (row % 3 == 0) b else a).copy(alpha = 0.09f), Offset(x, y), Size(cell, cell))
            x += cell; col++
        }
        y += cell; row++
    }
    val r = Rng(7)
    repeat(26) {
        val sx = (r.next() * size.width / 12.dp.toPx()).toInt() * 12.dp.toPx()
        val sy = (r.next() * size.height / 12.dp.toPx()).toInt() * 12.dp.toPx()
        drawRect(Color.White.copy(alpha = 0.55f), Offset(sx, sy), Size(6.dp.toPx(), 6.dp.toPx()))
    }
}

private fun DrawScope.drawCyber(a: Color, b: Color, p: Float) {
    val g = 34.dp.toPx()
    var x = 0f
    while (x < size.width) { drawLine(a.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, size.height), 1f); x += g }
    var y = 0f
    while (y < size.height) { drawLine(a.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y), 1f); y += g }
    val step = 4.dp.toPx()
    y = 0f
    while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.16f), Offset(0f, y), Size(size.width, 1.5f)); y += step }
    val seed = (p * 24).toInt()
    val r = Rng(seed * 31 + 5)
    repeat(3) {
        val by = r.next() * size.height
        val bw = size.width * (0.2f + r.next() * 0.5f)
        val bx = r.next() * (size.width - bw)
        drawRect((if (it == 1) b else a).copy(alpha = 0.16f), Offset(bx, by), Size(bw, 3.dp.toPx()))
    }
    val m = 14.dp.toPx(); val l = 26.dp.toPx(); val w = 2.dp.toPx()
    drawLine(a, Offset(m, m), Offset(m + l, m), w); drawLine(a, Offset(m, m), Offset(m, m + l), w)
    drawLine(b, Offset(size.width - m, size.height - m), Offset(size.width - m - l, size.height - m), w)
    drawLine(b, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - l), w)
}

private fun DrawScope.drawOrbs(cols: List<Color>, p: Float, dark: Boolean) {
    val tau = 6.2831855f
    for (i in cols.indices) {
        val ang = p * tau * (if (i % 2 == 0) 1 else -1) + i * 1.4f
        val c = Offset(size.width * (0.5f + 0.38f * cos(ang)), size.height * (0.5f + 0.40f * sin(ang * 0.8f + i)))
        val r = size.maxDimension * (0.22f + 0.05f * (i % 3))
        drawCircle(Brush.radialGradient(listOf(cols[i].copy(alpha = if (dark) 0.62f else 0.55f), cols[i].copy(alpha = 0.12f), Color.Transparent), c, r), r, c)
    }
}

private fun DrawScope.drawSun(a: Color, b: Color, c: Color, p: Float) {
    val w = size.width; val h = size.height
    val horizon = h * 0.58f
    drawRect(Brush.verticalGradient(listOf(c.copy(alpha = 0.35f), Color.Transparent), 0f, horizon), size = Size(w, horizon))
    val r = w * 0.34f
    val center = Offset(w / 2, horizon - r * 0.35f)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFF4F9A), b), center.y - r, center.y + r), r, center)
    // stripes cut out of the sun, thicker towards the bottom
    var y = center.y + r * 0.05f
    var th = 2.dp.toPx()
    while (y < center.y + r) { drawRect(Color(0xFF12052B), Offset(center.x - r, y), Size(2 * r, th)); y += th + 7.dp.toPx(); th += 1.4.dp.toPx() }
    drawRect(Color(0xFF12052B), Offset(0f, horizon), Size(w, h - horizon))
    drawRect(Brush.verticalGradient(listOf(b.copy(alpha = 0.22f), Color.Transparent), horizon, h), Offset(0f, horizon), Size(w, h - horizon))
    for (k in -10..10) drawLine(a.copy(alpha = 0.40f), Offset(w / 2, horizon), Offset(w / 2 + k * w * 0.22f, h), 1.3.dp.toPx())
    val rows = 9
    for (j in 0 until rows) {
        val u = (j + p * rows % 1f) / rows
        val y2 = horizon + (h - horizon) * (u * u * u)
        drawLine(a.copy(alpha = (0.15f + 0.5f * u).coerceAtMost(0.7f)), Offset(0f, y2), Offset(w, y2), (1f + 1.5f * u).dp.toPx())
    }
    drawLine(b, Offset(0f, horizon), Offset(w, horizon), 2.dp.toPx())
}

private fun DrawScope.drawHolo(p: Float) {
    val cols = listOf(Color(0xFFFF7AD5), Color(0xFFFFE08A), Color(0xFF7AFFC8), Color(0xFF7AC8FF), Color(0xFFB57AFF), Color(0xFFFF7AD5)).map { it.copy(alpha = 0.34f) }
    rotate(p * 360f, Offset(size.width / 2, size.height / 2)) {
        drawCircle(Brush.sweepGradient(cols, Offset(size.width / 2, size.height / 2)), size.maxDimension, Offset(size.width / 2, size.height / 2))
    }
    drawRect(Color(0xFF0A0C16).copy(alpha = 0.62f))
    drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.White.copy(alpha = 0.07f)), Offset.Zero, Offset(size.width, size.height)))
}

private fun DrawScope.drawGrain() {
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0x88000000)), Offset(size.width / 2, size.height / 2), size.maxDimension * 0.75f))
    val r = Rng(99)
    repeat(900) {
        val x = r.next() * size.width; val y = r.next() * size.height
        drawCircle((if (it % 2 == 0) Color.White else Color.Black).copy(alpha = 0.06f), 1.3f, Offset(x, y))
    }
    val bars = listOf(0xFFB5483A, 0xFFD99A3E, 0xFFC9B84A, 0xFF5E9A5B, 0xFF3F7F9A, 0xFF6C5A9A, 0xFF9A4F7A)
    val bw = size.width / bars.size
    bars.forEachIndexed { i, col -> drawRect(Color(col).copy(alpha = 0.34f), Offset(i * bw, 0f), Size(bw, 5.dp.toPx())) }
}

private fun DrawScope.drawColumns(ink: Color) {
    val cols = 4
    for (i in 1 until cols) drawLine(ink.copy(alpha = 0.08f), Offset(size.width * i / cols, 0f), Offset(size.width * i / cols, size.height), 1f)
    drawRect(ink.copy(alpha = 0.7f), Offset(0f, 0f), Size(size.width, 4.dp.toPx()))
    drawRect(ink.copy(alpha = 0.35f), Offset(0f, 8.dp.toPx()), Size(size.width, 1.dp.toPx()))
}

private fun DrawScope.drawSkyline(a: Color, b: Color) {
    val w = size.width; val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1A0B33), Color(0xFF6A1B6E), Color(0xFFFF6FA8), Color(0xFFFFB36B)), 0f, h * 0.72f), size = Size(w, h * 0.72f))
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFE9A8), Color(0xFFFF7FB0)), h * 0.36f, h * 0.6f), w * 0.22f, Offset(w * 0.68f, h * 0.48f))
    drawRect(Color(0xFF130822), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
    val r = Rng(31)
    var x = 0f
    while (x < w) {
        val bw = (16 + r.next() * 30).dp.toPx(); val bh = (50 + r.next() * 150).dp.toPx()
        drawRect(Color(0xFF1C0C33), Offset(x, h * 0.72f - bh), Size(bw, bh + 4))
        var wy = h * 0.72f - bh + 8.dp.toPx()
        while (wy < h * 0.72f - 6.dp.toPx()) {
            var wx = x + 4.dp.toPx()
            while (wx < x + bw - 6.dp.toPx()) { if (r.next() > 0.62f) drawRect((if (r.next() > 0.5f) a else b).copy(alpha = 0.7f), Offset(wx, wy), Size(3.dp.toPx(), 4.dp.toPx())); wx += 8.dp.toPx() }
            wy += 11.dp.toPx()
        }
        x += bw + 2.dp.toPx()
    }
    drawRect(Brush.verticalGradient(listOf(b.copy(alpha = 0.18f), Color.Transparent), h * 0.72f, h), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
}

private fun DrawScope.drawPlate() {
    val g = 26.dp.toPx(); val s = 7.dp.toPx()
    var y = 0f; var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) 0f else g / 2
        while (x < size.width) {
            drawLine(Color.White.copy(alpha = 0.06f), Offset(x, y), Offset(x + s, y + s), 2.dp.toPx())
            drawLine(Color.Black.copy(alpha = 0.18f), Offset(x + s, y), Offset(x, y + s), 2.dp.toPx())
            x += g
        }
        y += g * 0.6f; row++
    }
    val stripe = 14.dp.toPx(); var sx = -stripe
    while (sx < size.width + stripe) {
        val p = Path().apply { moveTo(sx, 0f); lineTo(sx + stripe, 0f); lineTo(sx + stripe * 0.5f, 7.dp.toPx()); lineTo(sx - stripe * 0.5f, 7.dp.toPx()); close() }
        drawPath(p, Color(0xFFE8B923).copy(alpha = 0.7f)); sx += stripe * 2
    }
}

private fun DrawScope.drawSwiss(ink: Color, accent: Color) {
    val cols = 6
    for (i in 0..cols) drawLine(ink.copy(alpha = 0.06f), Offset(size.width * i / cols, 0f), Offset(size.width * i / cols, size.height), 1f)
    var y = 0f
    while (y < size.height) { drawLine(ink.copy(alpha = 0.06f), Offset(0f, y), Offset(size.width, y), 1f); y += size.width / cols }
    drawRect(accent, Offset(size.width - 44.dp.toPx(), 0f), Size(44.dp.toPx(), 44.dp.toPx()))
}

private fun DrawScope.drawArches(a: Color, b: Color, p: Float) {
    val w = size.width; val h = size.height
    val aw = 90.dp.toPx(); val ah = 160.dp.toPx()
    var x = 0f
    while (x < w) {
        val path = Path().apply {
            moveTo(x, h); lineTo(x, h - ah * 0.55f)
            quadraticBezierTo(x, h - ah * 0.95f, x + aw / 2, h - ah)
            quadraticBezierTo(x + aw, h - ah * 0.95f, x + aw, h - ah * 0.55f)
            lineTo(x + aw, h)
        }
        drawPath(path, a.copy(alpha = 0.16f), style = Stroke(1.4.dp.toPx()))
        x += aw
    }
    val flick = 0.85f + 0.15f * sin(p * 6.2831855f * 9f)
    drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.30f * flick), Color.Transparent), Offset(w / 2, h), w * 0.8f), w * 0.8f, Offset(w / 2, h))
}

private fun DrawScope.drawChrome(p: Float) {
    val w = size.width; val h = size.height
    val tau = 6.2831855f
    for (i in 0 until 4) {
        val c = Offset(w * (0.5f + 0.4f * cos(p * tau + i * 1.6f)), h * (0.5f + 0.4f * sin(p * tau * 0.8f + i)))
        val r = w * (0.35f + 0.05f * i)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color(0xFF8FA0C0).copy(alpha = 0.10f), Color.Transparent), c, r), r, c)
    }
    val x = (p * (w + h) * 1.4f) - h
    drawLine(Color.White.copy(alpha = 0.07f), Offset(x, 0f), Offset(x - h * 0.5f, h), 90.dp.toPx())
}

private fun DrawScope.drawStars(a: Color, b: Color, p: Float) {
    drawCircle(Brush.radialGradient(listOf(a.copy(alpha = 0.30f), Color.Transparent), Offset(size.width * 0.2f, size.height * 0.25f), size.maxDimension * 0.5f), size.maxDimension * 0.5f, Offset(size.width * 0.2f, size.height * 0.25f))
    drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.40f), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.7f), size.maxDimension * 0.55f), size.maxDimension * 0.55f, Offset(size.width * 0.85f, size.height * 0.7f))
    val r = Rng(2024)
    repeat(140) { i ->
        val x = r.next() * size.width; val y = r.next() * size.height; val sz = 0.6f + r.next() * 1.8f
        val tw = 0.35f + 0.65f * abs(sin(p * 6.2831855f * (1 + i % 5) + i))
        drawCircle(Color.White.copy(alpha = tw), sz.dp.toPx() * 0.7f, Offset(x, y))
    }
}

private fun DrawScope.drawBlueprint() {
    val minor = 16.dp.toPx()
    var x = 0f; var i = 0
    while (x < size.width) { drawLine(Color.White.copy(alpha = if (i % 5 == 0) 0.16f else 0.055f), Offset(x, 0f), Offset(x, size.height), 1f); x += minor; i++ }
    var y = 0f; i = 0
    while (y < size.height) { drawLine(Color.White.copy(alpha = if (i % 5 == 0) 0.16f else 0.055f), Offset(0f, y), Offset(size.width, y), 1f); y += minor; i++ }
    val m = 12.dp.toPx(); val l = 18.dp.toPx(); val c = Color.White.copy(alpha = 0.55f)
    listOf(Offset(m, m), Offset(size.width - m, m), Offset(m, size.height - m), Offset(size.width - m, size.height - m)).forEach {
        drawLine(c, Offset(it.x - l, it.y), Offset(it.x + l, it.y), 1.2f); drawLine(c, Offset(it.x, it.y - l), Offset(it.x, it.y + l), 1.2f)
    }
}

private fun DrawScope.drawIso(a: Color) {
    val s = 40.dp.toPx(); val hh = s * 0.5f; val dy = s * 0.75f
    var row = 0; var y = 0f
    val top = Path(); val left = Path(); val right = Path()
    while (y < size.height + s) {
        var x = if (row % 2 == 0) 0f else s * 0.5f
        while (x < size.width + s) {
            val tone = ((row * 7 + (x / s).toInt() * 13) % 5) / 5f
            top.reset(); left.reset(); right.reset()
            top.moveTo(x, y); top.lineTo(x + s / 2, y + hh / 2); top.lineTo(x, y + hh); top.lineTo(x - s / 2, y + hh / 2); top.close()
            left.moveTo(x - s / 2, y + hh / 2); left.lineTo(x, y + hh); left.lineTo(x, y + hh + hh); left.lineTo(x - s / 2, y + hh + hh / 2); left.close()
            right.moveTo(x + s / 2, y + hh / 2); right.lineTo(x, y + hh); right.lineTo(x, y + hh + hh); right.lineTo(x + s / 2, y + hh + hh / 2); right.close()
            drawPath(top, a.copy(alpha = 0.06f + 0.08f * tone)); drawPath(left, Color.White.copy(alpha = 0.025f + 0.02f * tone)); drawPath(right, Color.Black.copy(alpha = 0.16f))
            x += s
        }
        y += dy; row++
    }
}

private fun DrawScope.drawLeather(stitch: Color) {
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0x88000000)), Offset(size.width / 2, size.height / 2), size.maxDimension * 0.8f))
    val r = Rng(55)
    repeat(1100) {
        val x = r.next() * size.width; val y = r.next() * size.height
        drawCircle((if (it % 2 == 0) Color.Black else Color(0xFFCDA27A)).copy(alpha = 0.07f), 1.4f, Offset(x, y))
    }
    val m = 10.dp.toPx()
    drawRect(stitch.copy(alpha = 0.55f), Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m), style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))))
}

private fun DrawScope.drawMemphis(accent: Color, p: Float) {
    val pal = listOf(accent, Color(0xFF00B3A4), Color(0xFFFF4F9A), Color(0xFFFFD23F), Color(0xFF2B2D8C))
    val r = Rng(404)
    val drift = sin(p * 6.2831855f) * 6.dp.toPx()
    repeat(34) { i ->
        val col = pal[i % pal.size].copy(alpha = 0.55f)
        val x = r.next() * size.width + drift; val y = r.next() * size.height - drift
        val sz = (10 + r.next() * 22).dp.toPx()
        when (i % 4) {
            0 -> drawCircle(col, sz / 2, Offset(x, y))
            1 -> { val t = Path().apply { moveTo(x, y); lineTo(x + sz, y); lineTo(x + sz / 2, y - sz) ; close() }; drawPath(t, col) }
            2 -> { val z = Path().apply { moveTo(x, y); var k = 0; while (k < 5) { lineTo(x + (k + 1) * sz / 4, y + (if (k % 2 == 0) -sz / 3 else 0f)); k++ } }; drawPath(z, col, style = Stroke(3.dp.toPx())) }
            else -> drawRect(col, Offset(x, y), Size(sz * 0.6f, sz * 0.6f), style = Stroke(3.dp.toPx()))
        }
    }
}

private fun DrawScope.drawFans(a: Color) {
    val c = Offset(size.width / 2, size.height)
    val len = size.maxDimension
    var ang = 180f
    while (ang <= 360f) {
        val rad = Math.toRadians(ang.toDouble())
        drawLine(a.copy(alpha = 0.10f), c, Offset(c.x + (len * cos(rad)).toFloat(), c.y + (len * sin(rad)).toFloat()), 1.2f)
        ang += 7.5f
    }
    for (k in 1..7) drawCircle(a.copy(alpha = 0.10f), size.width * 0.14f * k, c, style = Stroke(1.2f))
    val m = 8.dp.toPx()
    drawRect(a.copy(alpha = 0.40f), Offset(m, m), Size(size.width - 2 * m, size.height - 2 * m), style = Stroke(1.2.dp.toPx()))
}

private fun DrawScope.drawTerminal(ink: Color, p: Float) {
    val paint = android.graphics.Paint().apply { color = android.graphics.Color.argb(26, 120, 255, 120); textSize = 12.dp.toPx(); typeface = android.graphics.Typeface.MONOSPACE; isAntiAlias = true }
    val r = Rng(8)
    val cw = 14.dp.toPx(); val chars = "01<>/{}=;$#"
    val cols = (size.width / cw).toInt()
    val canvas = drawContext.canvas.nativeCanvas
    for (c in 0 until cols step 2) {
        var y = 20.dp.toPx() + (r.next() * 200).dp.toPx()
        var n = 0
        while (y < size.height && n < 9) { canvas.drawText(chars[(r.next() * chars.length).toInt() % chars.length].toString(), c * cw, y, paint); y += 22.dp.toPx() + r.next() * 60.dp.toPx(); n++ }
    }
    val y = size.height * ((p * 3f) % 1f)
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, ink.copy(alpha = 0.07f), Color.Transparent), y - 40.dp.toPx(), y + 40.dp.toPx()), Offset(0f, y - 40.dp.toPx()), Size(size.width, 80.dp.toPx()))
    if ((p * 40f).toInt() % 2 == 0) drawRect(ink.copy(alpha = 0.8f), Offset(16.dp.toPx(), size.height - 28.dp.toPx()), Size(9.dp.toPx(), 15.dp.toPx()))
    var sy = 0f
    while (sy < size.height) { drawRect(Color.Black.copy(alpha = 0.14f), Offset(0f, sy), Size(size.width, 1.5f)); sy += 4.dp.toPx() }
}

private fun DrawScope.drawCells(a: Color, b: Color, p: Float) {
    val r = Rng(11)
    val tau = 6.2831855f
    repeat(14) { i ->
        val bx = r.next(); val by = r.next(); val rad = (34 + r.next() * 70).dp.toPx()
        val c = Offset(size.width * bx + 14.dp.toPx() * sin(p * tau + i), size.height * by + 14.dp.toPx() * cos(p * tau * 0.7f + i * 2))
        val col = if (i % 2 == 0) a else b
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.05f), col.copy(alpha = 0.22f)), c, rad), rad, c)
        drawCircle(col.copy(alpha = 0.38f), rad, c, style = Stroke(1.6.dp.toPx()))
        drawCircle(col.copy(alpha = 0.34f), rad * 0.28f, Offset(c.x + rad * 0.15f, c.y - rad * 0.1f))
    }
}

private fun DrawScope.drawY2k(p: Float) {
    drawRect(Brush.linearGradient(listOf(Color(0xFFCFE6FF), Color(0xFFF1D4FF), Color(0xFFD6FFF2)), Offset.Zero, Offset(size.width, size.height)))
    val r = Rng(77)
    repeat(9) { i ->
        val rad = (22 + r.next() * 60).dp.toPx()
        val c = Offset(r.next() * size.width, (r.next() * size.height + p * size.height * (0.2f + 0.1f * (i % 3))) % (size.height + rad) )
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Color(0xFFBFD8FF).copy(alpha = 0.35f), Color(0xFFE9C9FF).copy(alpha = 0.25f)), c - Offset(rad * 0.3f, rad * 0.3f), rad * 1.2f), rad, c)
        drawCircle(Color.White.copy(alpha = 0.8f), rad, c, style = Stroke(1.2.dp.toPx()))
    }
    repeat(10) {
        val c = Offset(r.next() * size.width, r.next() * size.height); val s = (6 + r.next() * 10).dp.toPx()
        val star = Path().apply { moveTo(c.x, c.y - s); quadraticBezierTo(c.x, c.y, c.x + s, c.y); quadraticBezierTo(c.x, c.y, c.x, c.y + s); quadraticBezierTo(c.x, c.y, c.x - s, c.y); quadraticBezierTo(c.x, c.y, c.x, c.y - s); close() }
        drawPath(star, Color.White.copy(alpha = 0.95f))
    }
}
