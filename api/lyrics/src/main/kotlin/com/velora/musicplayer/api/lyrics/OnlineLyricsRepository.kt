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
 * Multi-source lyrics lookup + persistent cache. Sources are tried in order (LRCLIB, NetEase, Kugou, lyrics.ovh);
 * the first time-synced result wins, otherwise the best plain-text one is kept. Requests are serialised and spaced
 * out so scanning a library never floods public APIs; a 429 pauses only the source that sent it.
 */
class OnlineLyricsRepository(
    private val providers: List<LyricsProvider>,
    private val cache: LyricsCache,
    private val notFoundTtlMillis: Long = 3L * 24 * 60 * 60 * 1000,
    private val minGapMillis: Long = 600,
) {
    constructor(api: LrcLibApi, cache: LyricsCache) : this(
        listOf(api, NeteaseProvider(), KugouProvider(), LyricsOvhProvider()), cache,
    )

    private val gate = Mutex()
    @Volatile private var lastRequestAt = 0L
    private val blockedUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Plain-only cache hits get one background attempt per session to find a synced version. */
    private val upgradeTried = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun keyOf(song: SongInfo): String = LyricsMatcher.songKey(song)

    suspend fun cached(song: SongInfo): Lyrics? = cache.get(keyOf(song))

    /** True when this song was already answered (found, or "not found" within the TTL). */
    suspend fun isResolved(song: SongInfo): Boolean {
        val key = keyOf(song)
        return cache.get(key) != null || cache.wasRecentlyChecked(key, notFoundTtlMillis)
    }

    /**
     * [query] lets the user search with a corrected title/artist; the result is still stored under [song]'s key.
     */
    suspend fun findLyrics(song: SongInfo, forceRefresh: Boolean = false, query: SongInfo? = null): LyricsResult {
        val q = query ?: song
        if (q.trackName.isBlank()) return LyricsResult.Error("Track name is required.")
        val key = keyOf(song)
        var fallback: Lyrics? = null
        if (!forceRefresh) {
            val hit = cache.get(key)
            if (hit != null) {
                if (hit.isSynced || !upgradeTried.add(key)) return LyricsResult.Found(hit, fromCache = true)
                fallback = hit // plain text only: look once for a synced version
            } else if (cache.wasRecentlyChecked(key, notFoundTtlMillis)) return LyricsResult.NotFound
        }
        return gate.withLock {
            try {
                withContext(Dispatchers.IO) {
                    var best: Lyrics? = null
                    var offline = 0; var limited = 0; var failed = 0; var answered = 0
                    var retryMs = 0L
                    for (p in providers) {
                        val now = System.currentTimeMillis()
                        val until = blockedUntil[p.name] ?: 0L
                        if (now < until) { limited++; retryMs = maxOf(retryMs, until - now); continue }
                        try {
                            spacing()
                            val pick = LyricsMatcher.pick(q, p.search(q))
                            answered++
                            if (pick != null) {
                                if (best == null || (pick.isSynced && !best.isSynced)) best = pick
                                if (best.isSynced) break
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: LrcLibRateLimitException) {
                            blockedUntil[p.name] = System.currentTimeMillis() + e.retryAfterMs
                            limited++; retryMs = maxOf(retryMs, e.retryAfterMs)
                        } catch (e: UnknownHostException) { offline++ }
                        catch (e: ConnectException) { offline++ }
                        catch (e: SocketTimeoutException) { offline++ }
                        catch (e: IOException) { failed++ }
                        catch (e: Exception) { failed++ }
                    }
                    val result = best ?: fallback
                    when {
                        result != null -> {
                            if (result !== fallback) cache.put(key, result)
                            LyricsResult.Found(result)
                        }
                        answered > 0 && offline == 0 && failed == 0 && limited == 0 -> {
                            cache.markNotFound(key, System.currentTimeMillis()); LyricsResult.NotFound
                        }
                        answered > 0 -> LyricsResult.NotFound // some sources answered "no"; others failed: retry later, don't cache
                        offline > 0 && limited == 0 && failed == 0 -> LyricsResult.Offline
                        limited > 0 && offline == 0 && failed == 0 -> LyricsResult.RateLimited(retryMs)
                        offline > 0 -> LyricsResult.Offline
                        else -> LyricsResult.Error("Unable to reach the lyrics sources.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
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
