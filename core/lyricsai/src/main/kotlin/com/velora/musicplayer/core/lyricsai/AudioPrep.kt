package com.velora.musicplayer.core.lyricsai

import kotlin.math.abs
import kotlin.math.min

/** Cleans 16 kHz mono audio before recognition: drops rumble below ~100 Hz (kick and bass), then evens out the level. */
internal object AudioPrep {
    private const val HIGH_PASS = 0.9622f  // first-order filter, about 100 Hz at 16 kHz
    private const val TARGET_PEAK = 0.95f
    private const val MAX_GAIN = 10f

    fun enhance(samples: FloatArray) {
        var prevIn = 0f
        var prevOut = 0f
        var peak = 0f
        for (i in samples.indices) {
            val x = samples[i]
            val y = HIGH_PASS * (prevOut + x - prevIn)
            prevIn = x
            prevOut = y
            samples[i] = y
            val a = abs(y)
            if (a > peak) peak = a
        }
        if (peak < 1e-4f) return
        val gain = min(TARGET_PEAK / peak, MAX_GAIN)
        if (abs(gain - 1f) < 0.05f) return
        for (i in samples.indices) samples[i] *= gain
    }
}
