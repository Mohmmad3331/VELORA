package com.velora.musicplayer.api.lyrics

/**
 * Persistence contract. VELORA implements it with Room (core:data, `RoomLyricsCache`).
 * The in-memory version below is for tests/previews only.
 */
interface LyricsCache {
    suspend fun get(songKey: String): Lyrics?
    suspend fun put(songKey: String, lyrics: Lyrics)
    suspend fun markNotFound(songKey: String, checkedAtMillis: Long)
    suspend fun wasRecentlyChecked(songKey: String, withinMillis: Long): Boolean
}

class InMemoryLyricsCache : LyricsCache {
    private val lyrics = HashMap<String, Lyrics>()
    private val checkedAt = HashMap<String, Long>()

    @Synchronized override suspend fun get(songKey: String): Lyrics? = lyrics[songKey]

    @Synchronized override suspend fun put(songKey: String, lyrics: Lyrics) {
        this.lyrics[songKey] = lyrics
        checkedAt[songKey] = System.currentTimeMillis()
    }

    @Synchronized override suspend fun markNotFound(songKey: String, checkedAtMillis: Long) {
        lyrics.remove(songKey)
        checkedAt[songKey] = checkedAtMillis
    }

    @Synchronized override suspend fun wasRecentlyChecked(songKey: String, withinMillis: Long): Boolean {
        val t = checkedAt[songKey] ?: return false
        return System.currentTimeMillis() - t < withinMillis
    }
}
