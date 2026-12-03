package com.velora.musicplayer.api.lyrics

/**
 * Metadata of a track that is already in the VELORA library. Only this text is ever sent to
 * LRCLIB; the audio file is never uploaded.
 */
data class SongInfo(
    val trackName: String,
    val artistName: String,
    val albumName: String? = null,
    val durationSeconds: Int? = null,
)

data class Lyrics(
    val id: Long?,
    val trackName: String,
    val artistName: String,
    val albumName: String?,
    val durationSeconds: Double?,
    val plainLyrics: String?,
    val syncedLyrics: String?,
    val instrumental: Boolean = false,
) {
    val hasLyrics: Boolean
        get() = !plainLyrics.isNullOrBlank() || !syncedLyrics.isNullOrBlank()

    val isSynced: Boolean
        get() = !syncedLyrics.isNullOrBlank()

    /** Prefer time-synced lyrics (LRC), then fall back to plain text. */
    val displayText: String?
        get() = syncedLyrics?.takeIf { it.isNotBlank() } ?: plainLyrics?.takeIf { it.isNotBlank() }
}

sealed interface LyricsResult {
    data class Found(val lyrics: Lyrics, val fromCache: Boolean = false) : LyricsResult
    data object NotFound : LyricsResult
    /** No internet / DNS / timeout. Worth retrying later. */
    data object Offline : LyricsResult
    /** LRCLIB asked us to slow down. */
    data class RateLimited(val retryAfterMs: Long) : LyricsResult
    data class Error(val message: String, val cause: Throwable? = null) : LyricsResult
}
