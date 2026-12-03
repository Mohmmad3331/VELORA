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

    override suspend fun get(songKey: String): Lyrics? = synchronized(this) { lyrics[songKey] }

    override suspend fun put(songKey: String, lyrics: Lyrics) {
        synchronized(this) {
            this.lyrics[songKey] = lyrics
            checkedAt[songKey] = System.currentTimeMillis()
        }
    }

    override suspend fun markNotFound(songKey: String, checkedAtMillis: Long) {
        synchronized(this) {
            lyrics.remove(songKey)
            checkedAt[songKey] = checkedAtMillis
        }
    }

    override suspend fun wasRecentlyChecked(songKey: String, withinMillis: Long): Boolean = synchronized(this) {
        val t = checkedAt[songKey] ?: return@synchronized false
        System.currentTimeMillis() - t < withinMillis
    }
}
