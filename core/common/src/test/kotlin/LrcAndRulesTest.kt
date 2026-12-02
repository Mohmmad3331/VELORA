import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.common.SmartRules
import com.velora.musicplayer.core.common.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcAndRulesTest {
    @Test fun parsesTimedLinesAndSkipsMeta() {
        val p = LrcParser.parse("[ar:X]\n[00:01.50]one\n[00:03.5][00:10.00]two\n")
        assertTrue(p.synced)
        assertEquals(listOf(1500L, 3500L, 10000L), p.lines.map { it.timeMs })
        assertEquals("two", p.lines[1].text)
    }
    @Test fun offsetTagShiftsTimes() {
        val p = LrcParser.parse("[offset:+500]\n[00:02.00]a")
        assertEquals(1500L, p.lines.single().timeMs)
    }
    @Test fun plainTextIsUnsynced() {
        val p = LrcParser.parse("line a\nline b")
        assertFalse(p.synced); assertEquals(2, p.lines.size)
    }
    @Test fun activeIndexBinarySearch() {
        val p = LrcParser.parse("[00:01.00]a\n[00:05.00]b\n[00:09.00]c")
        assertEquals(-1, LrcParser.activeIndex(p.lines, 500))
        assertEquals(1, LrcParser.activeIndex(p.lines, 5000))
        assertEquals(2, LrcParser.activeIndex(p.lines, 99_000))
    }
    private fun track(artist: String, added: Long, dur: Long) =
        Track(1, "t", artist, "al", 1, dur, "/", added, "", "t.mp3", 1)
    @Test fun rulesMatch() {
        val now = 1_000_000L
        val r = SmartRules(artistContains = "kit", minPlayCount = 2, addedWithinDays = 10, onlyFavorites = true)
        assertTrue(r.matches(track("Mr.Kitty", now - 86_400, 200_000), true, 3, now))
        assertFalse(r.matches(track("Mr.Kitty", now - 86_400, 200_000), false, 3, now))
        assertFalse(r.matches(track("Mr.Kitty", now - 86_400 * 30, 200_000), true, 3, now))
        assertFalse(r.matches(track("Other", now, 200_000), true, 3, now))
    }
}
