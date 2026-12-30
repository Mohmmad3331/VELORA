package com.velora.musicplayer.core.lyricsai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioPrepTest {
    @Test fun removesConstantOffset() {
        val x = FloatArray(16_000) { 0.5f }
        AudioPrep.enhance(x)
        assertTrue(abs(x.last()) < 0.01f)
    }

    @Test fun raisesQuietAudioToTargetPeak() {
        val x = FloatArray(16_000) { 0.1f * sin(2 * PI * 1000 * it / 16000).toFloat() }
        AudioPrep.enhance(x)
        assertEquals(0.95f, x.maxOf { abs(it) }, 0.03f)
    }

    @Test fun leavesSilenceAlone() {
        val x = FloatArray(1000)
        AudioPrep.enhance(x)
        assertTrue(x.all { it == 0f })
    }
}
