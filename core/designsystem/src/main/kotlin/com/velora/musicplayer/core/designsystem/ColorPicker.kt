package com.velora.musicplayer.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class PickMode(val label: String) { Wheel("HSB"), Rgb("RGB"), Cmyk("CMYK"), Grey("Grey") }

/**
 * Custom accent colour picker: a hue/saturation wheel with brightness, and the classic colour models
 * (HSB, RGB, CMYK, Grey scale) as sliders, plus a hex field.
 */
@Composable
fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onConfirm: (Color) -> Unit) {
    var h by remember { mutableFloatStateOf(0f) }
    var s by remember { mutableFloatStateOf(0f) }
    var v by remember { mutableFloatStateOf(1f) }
    var mode by remember { mutableStateOf(PickMode.Wheel) }
    var hexText by remember { mutableStateOf("") }
    var hexDirty by remember { mutableStateOf(false) }
    var init by remember { mutableIntStateOf(0) }
    if (init == 0) {
        val hsv = toHsv(initial)
        h = hsv[0]; s = hsv[1]; v = hsv[2]
        init = 1
    }
    val color = Color.hsv(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    val hex = "%02X%02X%02X".format((color.red * 255f).roundToInt(), (color.green * 255f).roundToInt(), (color.blue * 255f).roundToInt())

    fun setRgb(r: Float, g: Float, b: Float) {
        val hsv = toHsv(Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f)))
        if (hsv[1] > 0.001f) h = hsv[0]
        s = hsv[1]; v = hsv[2]
        hexDirty = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(color).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                    OutlinedTextField(
                        value = if (hexDirty) hexText else hex,
                        onValueChange = { t ->
                            val clean = t.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                            hexText = clean; hexDirty = true
                            if (clean.length == 6) {
                                val n = clean.toLong(16)
                                setRgb(((n shr 16) and 0xFF) / 255f, ((n shr 8) and 0xFF) / 255f, (n and 0xFF) / 255f)
                                hexDirty = true
                            }
                        },
                        prefix = { Text("#") },
                        singleLine = true,
                        label = { Text(stringResource(R.string.picker_hex)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PickMode.entries.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(if (m == PickMode.Grey) stringResource(R.string.picker_grey) else m.label) })
                    }
                }
                when (mode) {
                    PickMode.Wheel -> {
                        Wheel(h, s, v) { nh, ns -> h = nh; s = ns; hexDirty = false }
                        Channel(stringResource(R.string.picker_brightness), v, 1f, "${(v * 100).roundToInt()}%") { v = it; hexDirty = false }
                    }
                    PickMode.Rgb -> {
                        Channel("R", color.red, 1f, "${(color.red * 255).roundToInt()}") { setRgb(it, color.green, color.blue) }
                        Channel("G", color.green, 1f, "${(color.green * 255).roundToInt()}") { setRgb(color.red, it, color.blue) }
                        Channel("B", color.blue, 1f, "${(color.blue * 255).roundToInt()}") { setRgb(color.red, color.green, it) }
                    }
                    PickMode.Cmyk -> {
                        val k = 1f - max(color.red, max(color.green, color.blue))
                        val d = if (k >= 0.999f) 1f else 1f - k
                        val c = (1f - color.red - k) / d
                        val m = (1f - color.green - k) / d
                        val y = (1f - color.blue - k) / d
                        fun apply(cc: Float, mm: Float, yy: Float, kk: Float) = setRgb((1f - cc) * (1f - kk), (1f - mm) * (1f - kk), (1f - yy) * (1f - kk))
                        Channel("C", c, 1f, "${(c * 100).roundToInt()}%") { apply(it, m, y, k) }
                        Channel("M", m, 1f, "${(m * 100).roundToInt()}%") { apply(c, it, y, k) }
                        Channel("Y", y, 1f, "${(y * 100).roundToInt()}%") { apply(c, m, it, k) }
                        Channel("K", k, 1f, "${(k * 100).roundToInt()}%") { apply(c, m, y, it) }
                    }
                    PickMode.Grey -> {
                        val g = (color.red + color.green + color.blue) / 3f
                        Channel(stringResource(R.string.picker_grey), g, 1f, "${(g * 100).roundToInt()}%") { setRgb(it, it, it) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(color) }) { Text(stringResource(R.string.picker_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.picker_cancel)) } },
    )
}

@Composable
private fun Channel(label: String, value: Float, max: Float, shown: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(52.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Slider(value = value.coerceIn(0f, max), onValueChange = onChange, valueRange = 0f..max, modifier = Modifier.weight(1f))
        Text(shown, Modifier.width(44.dp), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Wheel(h: Float, s: Float, v: Float, onPick: (Float, Float) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    fun pick(p: Offset) {
        val r = min(size.width, size.height) / 2f
        if (r <= 0f) return
        val dx = p.x - size.width / 2f
        val dy = p.y - size.height / 2f
        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (deg < 0f) deg += 360f
        onPick(deg, (hypot(dx, dy) / r).coerceIn(0f, 1f))
    }
    Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(220.dp).onSizeChanged { size = it }
                .pointerInput(Unit) { detectTapGestures { pick(it) } }
                .pointerInput(Unit) { detectDragGestures(onDragStart = { pick(it) }, onDrag = { c, _ -> pick(c.position) }) },
        ) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val hues = (0..12).map { Color.hsv((it * 30f) % 360f, 1f, 1f) }
            drawCircle(Brush.sweepGradient(hues, center), r, center)
            drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center, r), r, center)
            drawCircle(Color.Black.copy(alpha = 1f - v.coerceIn(0f, 1f)), r, center)
            val rad = Math.toRadians(h.toDouble())
            val p = Offset(center.x + (cos(rad) * s * r).toFloat(), center.y + (sin(rad) * s * r).toFloat())
            drawCircle(Color.White, 11.dp.toPx(), p, style = Stroke(3.dp.toPx()))
            drawCircle(Color.Black.copy(alpha = 0.5f), 12.5.dp.toPx(), p, style = Stroke(1.dp.toPx()))
        }
    }
}

private fun toHsv(c: Color): FloatArray {
    val mx = max(c.red, max(c.green, c.blue))
    val mn = min(c.red, min(c.green, c.blue))
    val d = mx - mn
    var hh = when {
        d == 0f -> 0f
        mx == c.red -> 60f * (((c.green - c.blue) / d) % 6f)
        mx == c.green -> 60f * ((c.blue - c.red) / d + 2f)
        else -> 60f * ((c.red - c.green) / d + 4f)
    }
    if (hh < 0f) hh += 360f
    return floatArrayOf(hh, if (mx == 0f) 0f else d / mx, mx)
}

/** Rainbow dot used as the "custom colour" entry next to the preset swatches. */
@Composable
fun RainbowDot(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawCircle(Brush.sweepGradient((0..12).map { Color.hsv((it * 30f) % 360f, 0.85f, 1f) }, center), size.minDimension / 2f, center)
        drawCircle(Color.White, size.minDimension * 0.18f, center)
    }
}
