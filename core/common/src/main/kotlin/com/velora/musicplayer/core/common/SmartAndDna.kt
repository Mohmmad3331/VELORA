package com.velora.musicplayer.core.common

data class SmartRules(
    val artistContains: String = "",
    val albumContains: String = "",
    val onlyFavorites: Boolean = false,
    val minPlayCount: Int = 0,
    val addedWithinDays: Int = 0,
    val minDurationSec: Int = 0,
    val maxDurationSec: Int = 0,
    val limit: Int = 0,
) {
    fun matches(track: Track, isFavorite: Boolean, playCount: Int, nowSec: Long): Boolean {
        if (artistContains.isNotBlank() && !track.artist.contains(artistContains.trim(), ignoreCase = true)) return false
        if (albumContains.isNotBlank() && !track.album.contains(albumContains.trim(), ignoreCase = true)) return false
        if (onlyFavorites && !isFavorite) return false
        if (playCount < minPlayCount) return false
        if (addedWithinDays > 0 && track.dateAddedSec < nowSec - addedWithinDays * 86_400L) return false
        if (minDurationSec > 0 && track.durationMs < minDurationSec * 1000L) return false
        if (maxDurationSec > 0 && track.durationMs > maxDurationSec * 1000L) return false
        return true
    }
}

data class SmartPlaylistInfo(val id: Long, val name: String, val rules: SmartRules)

data class NameCount(val name: String, val count: Int)
data class Recommendation(val track: Track, val reasonArtist: String)

data class MusicDna(
    val totalPlays: Int = 0,
    val playedTracks: Int = 0,
    val favoriteCount: Int = 0,
    val estimatedMinutes: Long = 0,
    val topArtists: List<NameCount> = emptyList(),
    val topAlbums: List<NameCount> = emptyList(),
    val recommendations: List<Recommendation> = emptyList(),
) {
    /** Recommendations need a minimum amount of listening history to be honest. */
    val enoughData: Boolean get() = totalPlays >= MIN_PLAYS_FOR_DNA

    companion object { const val MIN_PLAYS_FOR_DNA = 5 }
}
