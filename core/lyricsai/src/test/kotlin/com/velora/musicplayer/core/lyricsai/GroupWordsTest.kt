package com.velora.musicplayer.core.lyricsai

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupWordsTest {
    private fun w(text: String, s: Long, e: Long) = TinyPiece(s, e, text)

    @Test fun splitsOnPause() {
        val lines = groupWordsIntoLines(listOf(w("a", 1000, 1300), w("b", 1400, 1700), w("c", 3000, 3300)))
        assertEquals(listOf("1000\u0001a b", "3000\u0001c"), lines.toList())
    }

    @Test fun splitsAfterSentenceEnd() {
        val lines = groupWordsIntoLines(listOf(w("برو.", 0, 300), w("نرو", 400, 700)))
        assertEquals(2, lines.size)
    }

    @Test fun limitsLineLength() {
        val words = (0 until 15).map { w("w$it", it * 400L, it * 400L + 300) }
        val lines = groupWordsIntoLines(words)
        assertEquals(3, lines.size)
        assertEquals(true, lines.all { it.substringAfter('\u0001').split(' ').size <= 7 })
    }
}
