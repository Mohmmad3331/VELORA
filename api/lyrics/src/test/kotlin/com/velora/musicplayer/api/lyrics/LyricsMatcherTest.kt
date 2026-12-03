package com.velora.musicplayer.api.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMatcherTest {
    private fun cand(title: String, artist: String, dur: Double? = 200.0, synced: String? = "[00:01.00] hi", plain: String? = "hi") =
        Lyrics(1, title, artist, null, dur, plain, synced)

    @Test fun normalizeStripsBracketsAndPunctuation() {
        assertEquals("in shaba", LyricsMatcher.normalize("In Shaba (Official Video) [HD]!"))
        assertEquals("سلام دنیا", LyricsMatcher.normalize("  سلام،  دنیا "))
    }

    @Test fun exactMatchIsAccepted() {
        val song = SongInfo("In Shaba", "Dekamond", null, 200)
        assertNotNull(LyricsMatcher.pick(song, listOf(cand("In Shaba", "Dekamond"))))
    }

    @Test fun differentTitleIsRejected() {
        val song = SongInfo("In Shaba", "Dekamond", null, 200)
        assertNull(LyricsMatcher.pick(song, listOf(cand("Another Song", "Dekamond"))))
    }

    @Test fun wrongDurationIsRejected() {
        val song = SongInfo("Circe", "Zak Azoury", null, 132)
        assertNull(LyricsMatcher.pick(song, listOf(cand("Circe", "Zak Azoury", dur = 400.0))))
    }

    @Test fun featuredArtistStillMatches() {
        val song = SongInfo("Hey Raft", "Raawdi, Cnjim", null, 175)
        assertNotNull(LyricsMatcher.pick(song, listOf(cand("Hey Raft", "Raawdi", dur = 176.0))))
    }

    @Test fun candidatesWithoutLyricsAreSkipped() {
        val song = SongInfo("Saeghe", "Araz", null, 174)
        assertNull(LyricsMatcher.pick(song, listOf(cand("Saeghe", "Araz", dur = 174.0, synced = null, plain = null))))
    }

    @Test fun syncedWinsTie() {
        val song = SongInfo("Saeghe", "Araz", null, 174)
        val plainOnly = cand("Saeghe", "Araz", dur = 174.0, synced = null)
        val synced = cand("Saeghe", "Araz", dur = 174.0)
        assertTrue(LyricsMatcher.pick(song, listOf(plainOnly, synced))!!.isSynced)
    }

    @Test fun unknownArtistNeedsCloseDuration() {
        val song = SongInfo("Track", "<unknown>", null, 200)
        assertNotNull(LyricsMatcher.pick(song, listOf(cand("Track", "Someone", dur = 201.0))))
        assertNull(LyricsMatcher.pick(song, listOf(cand("Track", "Someone", dur = 220.0))))
    }

    @Test fun songKeyIgnoresCaseAndDecorations() {
        assertEquals(
            LyricsMatcher.songKey(SongInfo("Hey Raft (Remix)", "RAAWDI")),
            LyricsMatcher.songKey(SongInfo("hey raft", "raawdi")),
        )
    }
}
