package com.velora.musicplayer.core.lyricsai

import org.junit.Assert.assertEquals
import org.junit.Test

class ToLrcTest {
    @Test fun formatsTimestampsAndSkipsSoundTags() {
        val lrc = LyricsGenerator.toLrc(arrayOf("0\u0001[Music]", "12340\u0001 hello world", "65500\u0001second"))
        assertEquals("[00:12.34]hello world\n[01:05.50]second", lrc)
    }

    @Test fun dropsRunawayRepeats() {
        val seg = Array(5) { "${it * 1000}\u0001la la" }
        assertEquals(2, LyricsGenerator.toLrc(seg).lines().size)
    }
}
