package com.velora.musicplayer.api.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * LRCLIB search + persistent cache. Requests are serialised and spaced out so that scanning a
 * whole library never floods the public API; a 429 pauses all requests for the server-given time.
 */
class OnlineLyricsRepository(
    private val api: LrcLibApi,
    private val cache: LyricsCache,
    private val notFoundTtlMillis: Long = 3L * 24 * 60 * 60 * 1000,
    private val minGapMillis: Long = 600,
) {
    private val gate = Mutex()
    @Volatile private var lastRequestAt = 0L
    @Volatile private var blockedUntil = 0L

    fun keyOf(song: SongInfo): String = LyricsMatcher.songKey(song)

    suspend fun cached(song: SongInfo): Lyrics? = cache.get(keyOf(song))

    /** True when this song was already answered (found, or "not found" within the TTL). */
    suspend fun isResolved(song: SongInfo): Boolean {
        val key = keyOf(song)
        return cache.get(key) != null || cache.wasRecentlyChecked(key, notFoundTtlMillis)
    }

    suspend fun findLyrics(song: SongInfo, forceRefresh: Boolean = false): LyricsResult {
        if (song.trackName.isBlank()) return LyricsResult.Error("Track name is required.")
        val key = keyOf(song)
        if (!forceRefresh) {
            cache.get(key)?.let { return LyricsResult.Found(it, fromCache = true) }
            if (cache.wasRecentlyChecked(key, notFoundTtlMillis)) return LyricsResult.NotFound
        }
        return gate.withLock {
            val now = System.currentTimeMillis()
            if (now < blockedUntil) return@withLock LyricsResult.RateLimited(blockedUntil - now)
            try {
                withContext(Dispatchers.IO) {
                    spacing()
                    var best = LyricsMatcher.pick(song, api.search(song, includeAlbum = true))
                    if (best == null && !song.albumName.isNullOrBlank()) {
                        spacing()
                        best = LyricsMatcher.pick(song, api.search(song, includeAlbum = false))
                    }
                    if (best == null) {
                        cache.markNotFound(key, System.currentTimeMillis())
                        LyricsResult.NotFound
                    } else {
                        cache.put(key, best)
                        LyricsResult.Found(best)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LrcLibRateLimitException) {
                blockedUntil = System.currentTimeMillis() + e.retryAfterMs
                LyricsResult.RateLimited(e.retryAfterMs)
            } catch (e: UnknownHostException) {
                LyricsResult.Offline
            } catch (e: ConnectException) {
                LyricsResult.Offline
            } catch (e: SocketTimeoutException) {
                LyricsResult.Offline
            } catch (e: IOException) {
                LyricsResult.Error(e.message ?: "Unable to contact LRCLIB.", e)
            } catch (e: Exception) {
                LyricsResult.Error(e.message ?: "Unexpected lyrics error.", e)
            }
        }
    }

    private suspend fun spacing() {
        val wait = lastRequestAt + minGapMillis - System.currentTimeMillis()
        if (wait > 0) delay(wait)
        lastRequestAt = System.currentTimeMillis()
    }
}
