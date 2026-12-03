package com.velora.musicplayer.api.lyrics

import kotlin.math.abs

/** Pure matching logic (unit-tested): decides whether an LRCLIB candidate is the same recording. */
object LyricsMatcher {
    const val MIN_SCORE = 9

    private val brackets = Regex("""\([^)]*\)|\[[^\]]*]""")
    private val nonWord = Regex("""[^\p{L}\p{N}]""")
    private val spaces = Regex("""\s+""")
    private val unknownArtists = setOf("", "unknown", "unknown artist", "various artists", "نامشخص")

    fun normalize(value: String): String =
        value.lowercase()
            .replace(brackets, " ")
            .replace(nonWord, " ")
            .replace(spaces, " ")
            .trim()

    fun isUnknownArtist(artist: String): Boolean = normalize(artist) in unknownArtists

    fun songKey(song: SongInfo): String = listOf(
        normalize(song.trackName),
        normalize(song.artistName),
        normalize(song.albumName.orEmpty()),
    ).joinToString("|")

    private fun related(a: String, b: String): Boolean =
        a.length >= 3 && b.length >= 3 && (a.contains(b) || b.contains(a))

    fun score(song: SongInfo, candidate: Lyrics): Int {
        var score = 0
        val title = normalize(song.trackName)
        val candTitle = normalize(candidate.trackName)
        score += when {
            title.isNotEmpty() && title == candTitle -> 6
            related(title, candTitle) -> 3
            else -> return Int.MIN_VALUE // a different song title is never acceptable
        }
        if (!isUnknownArtist(song.artistName)) {
            val artist = normalize(song.artistName)
            val candArtist = normalize(candidate.artistName)
            score += when {
                artist == candArtist -> 5
                related(artist, candArtist) -> 3
                else -> -4
            }
        }
        if (!song.albumName.isNullOrBlank() && normalize(song.albumName) == normalize(candidate.albumName.orEmpty())) score += 2
        val d1 = song.durationSeconds
        val d2 = candidate.durationSeconds
        if (d1 != null && d1 > 0 && d2 != null) {
            val diff = abs(d1 - d2)
            score += when {
                diff <= 3 -> 3
                diff <= 8 -> 2
                diff <= 15 -> 0
                else -> -3
            }
        }
        return score
    }

    /** Best candidate that has lyrics and clears [MIN_SCORE]; synced versions win ties. */
    fun pick(song: SongInfo, candidates: List<Lyrics>): Lyrics? =
        candidates
            .filter { it.hasLyrics }
            .map { it to score(song, it) }
            .filter { it.second >= MIN_SCORE }
            .maxWithOrNull(compareBy<Pair<Lyrics, Int>> { it.second }.thenBy { if (it.first.isSynced) 1 else 0 })
            ?.first
}
