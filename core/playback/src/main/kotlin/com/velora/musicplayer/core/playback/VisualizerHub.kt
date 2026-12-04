package com.velora.musicplayer.core.playback

import android.media.audiofx.Visualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

/**
 * Live spectrum of what the player is outputting, from the platform [Visualizer]. Android only
 * allows this with the RECORD_AUDIO permission (it taps the output mix), so the UI must ask for it
 * and only then call [start]. Nothing is recorded or stored: just FFT magnitudes for drawing bars.
 */
object VisualizerHub {
    const val BANDS = 24

    private val _bands = MutableStateFlow(List(BANDS) { 0f })
    val bands: StateFlow<List<Float>> = _bands.asStateFlow()

    private var sessionId = 0
    private var visualizer: Visualizer? = null
    private var wanted = false

    fun setSession(id: Int) {
        sessionId = id
        if (wanted) start()
    }

    fun start() {
        wanted = true
        stopInternal()
        if (sessionId == 0) return
        try {
            val v = Visualizer(sessionId)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vis: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit
                override fun onFftDataCapture(vis: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft != null) _bands.value = compute(fft, _bands.value)
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true)
            v.enabled = true
            visualizer = v
        } catch (e: Exception) {
            // Missing permission or unsupported device: the UI simply shows flat bars.
            visualizer = null
        }
    }

    fun stop() {
        wanted = false
        stopInternal()
        _bands.value = List(BANDS) { 0f }
    }

    private fun stopInternal() {
        try { visualizer?.enabled = false; visualizer?.release() } catch (_: Exception) {}
        visualizer = null
    }

    /** Log-spaced bands over the FFT bins with fast attack / slow decay. */
    private fun compute(fft: ByteArray, previous: List<Float>): List<Float> {
        val bins = fft.size / 2 - 1
        if (bins < BANDS) return previous
        val out = ArrayList<Float>(BANDS)
        for (b in 0 until BANDS) {
            val lo = 1 + (bins.toFloat().pow(b / BANDS.toFloat()) - 1f).toInt()
            val hi = (1 + (bins.toFloat().pow((b + 1) / BANDS.toFloat()) - 1f).toInt()).coerceAtLeast(lo + 1).coerceAtMost(bins)
            var peak = 0f
            for (k in lo until hi) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                peak = maxOf(peak, hypot(re, im))
            }
            val target = (ln(1f + peak) / ln(1f + 181f)).coerceIn(0f, 1f)
            out += maxOf(target, previous.getOrElse(b) { 0f } * 0.82f)
        }
        return out
    }
}
