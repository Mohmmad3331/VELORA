package com.velora.musicplayer.core.data

import com.velora.musicplayer.api.lyrics.LrcLibApi
import com.velora.musicplayer.api.lyrics.Lyrics
import com.velora.musicplayer.api.lyrics.LyricsCache
import com.velora.musicplayer.api.lyrics.LyricsResult
import com.velora.musicplayer.api.lyrics.OnlineLyricsRepository
import com.velora.musicplayer.api.lyrics.SongInfo
import com.velora.musicplayer.core.database.OnlineLyricsEntity
import com.velora.musicplayer.core.database.TrackEntity
import com.velora.musicplayer.core.database.VeloraDatabase
import com.velora.musicplayer.core.datastore.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** Room-backed [LyricsCache] for the LRCLIB engine. */
class RoomLyricsCache(private val database: VeloraDatabase) : LyricsCache {
    private val dao get() = database.onlineLyricsDao()

    override suspend fun get(songKey: String): Lyrics? = dao.get(songKey)?.takeIf { it.found }?.toLyrics()

    override suspend fun put(songKey: String, lyrics: Lyrics) {
        dao.upsert(
            OnlineLyricsEntity(
                songKey, true, lyrics.id, lyrics.trackName, lyrics.artistName, lyrics.albumName,
                lyrics.durationSeconds, lyrics.plainLyrics, lyrics.syncedLyrics, lyrics.instrumental,
                System.currentTimeMillis(),
            )
        )
    }

    override suspend fun markNotFound(songKey: String, checkedAtMillis: Long) {
        if (dao.get(songKey)?.found == true) return // never wipe a good result because a refresh found nothing
        dao.upsert(OnlineLyricsEntity(songKey, false, null, "", "", null, null, null, null, false, checkedAtMillis))
    }

    override suspend fun wasRecentlyChecked(songKey: String, withinMillis: Long): Boolean {
        val at = dao.checkedAt(songKey) ?: return false
        return System.currentTimeMillis() - at < withinMillis
    }
}

internal fun OnlineLyricsEntity.toLyrics() = Lyrics(
    lrclibId, trackName, artistName, albumName, durationSec, plainLyrics, syncedLyrics, instrumental,
)

private fun TrackEntity.toSongInfo() = SongInfo(
    trackName = title,
    artistName = artist,
    albumName = album.takeIf { it.isNotBlank() },
    durationSeconds = (durationMs / 1000L).toInt().takeIf { it > 0 },
)

data class LyricsScanProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val found: Int = 0,
    /** Why the queue stopped early (null while healthy). */
    val pause: Pause? = null,
) {
    enum class Pause { Offline, RateLimited, Error }
}

/**
 * Connects the LRCLIB engine to the player: scans the library (and new songs) through a throttled
 * queue, answers on-demand lookups for the lyrics screen, and lets the user keep lyrics offline
 * by copying them into the regular local lyrics store.
 */
class OnlineLyricsService(
    private val database: VeloraDatabase,
    private val local: LyricsRepository,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val repo: OnlineLyricsRepository = OnlineLyricsRepository(LrcLibApi(), RoomLyricsCache(database)),
) {
    private val trackDao get() = database.trackDao()
    private val onlineDao get() = database.onlineLyricsDao()

    private val _progress = MutableStateFlow(LyricsScanProgress())
    val progress: StateFlow<LyricsScanProgress> = _progress.asStateFlow()

    val enabled: Flow<Boolean> get() = settings.lyricsOnline
    val foundCount: Flow<Int> get() = onlineDao.observeFoundCount()

    private val running = AtomicBoolean(false)
    @Volatile private var rerun = false

    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch(Dispatchers.IO) {
            // Fires on app start, when the toggle is switched on, and whenever the library size
            // changes (first scan, newly added or removed songs).
            combine(settings.lyricsOnline, trackDao.observeCount()) { on, count -> on && count > 0 }
                .filter { it }
                .debounce(3_000)
                .collect { kick() }
        }
    }

    /** Starts (or re-runs) the library queue. Safe to call often. */
    fun kick() {
        if (!running.compareAndSet(false, true)) { rerun = true; return }
        scope.launch(Dispatchers.IO) {
            try {
                do {
                    rerun = false
                    scanOnce()
                } while (rerun && settings.lyricsOnline.first())
            } finally {
                running.set(false)
                _progress.value = _progress.value.copy(running = false)
            }
        }
    }

    private suspend fun scanOnce() {
        if (!settings.lyricsOnline.first()) return
        val haveLocal = database.lyricsDao().allTrackIds().toHashSet()
        val seen = HashSet<String>()
        val pending = ArrayList<SongInfo>()
        for (t in trackDao.getAll()) {
            if (t.id in haveLocal) continue
            val info = t.toSongInfo()
            if (seen.add(repo.keyOf(info)) && !repo.isResolved(info)) pending += info
        }
        var done = 0
        var found = 0
        _progress.value = LyricsScanProgress(running = true, total = pending.size)
        if (pending.isEmpty()) return
        var strikes = 0
        var index = 0
        while (index < pending.size) {
            if (!settings.lyricsOnline.first()) break
            when (val r = repo.findLyrics(pending[index])) {
                is LyricsResult.Found -> { found++; strikes = 0; index++; done++ }
                LyricsResult.NotFound -> { strikes = 0; index++; done++ }
                LyricsResult.Offline -> {
                    _progress.value = LyricsScanProgress(false, done, pending.size, found, LyricsScanProgress.Pause.Offline)
                    return // retried at the next kick (app start / library change / toggle)
                }
                is LyricsResult.RateLimited -> {
                    if (++strikes > 3) {
                        _progress.value = LyricsScanProgress(false, done, pending.size, found, LyricsScanProgress.Pause.RateLimited)
                        return
                    }
                    _progress.value = LyricsScanProgress(true, done, pending.size, found, LyricsScanProgress.Pause.RateLimited)
                    delay(r.retryAfterMs.coerceIn(5_000L, 5L * 60_000L))
                }
                is LyricsResult.Error -> {
                    if (++strikes > 5) {
                        _progress.value = LyricsScanProgress(false, done, pending.size, found, LyricsScanProgress.Pause.Error)
                        return
                    }
                    index++; done++ // skip this one; it stays unresolved and is retried next run
                }
            }
            _progress.value = LyricsScanProgress(true, done, pending.size, found)
        }
        _progress.value = LyricsScanProgress(false, done, pending.size, found)
    }

    /** Cached LRCLIB lyrics for [trackId] (updates live when a lookup stores something). */
    fun observeOnline(trackId: Long): Flow<Lyrics?> = flow {
        val track = trackDao.getByIds(listOf(trackId)).firstOrNull()
        if (track == null) emit(null)
        else emitAll(onlineDao.observe(repo.keyOf(track.toSongInfo())).map { e -> e?.takeIf { it.found }?.toLyrics() })
    }

    /** On-demand lookup for one song (cache first unless [force]). */
    suspend fun fetch(trackId: Long, force: Boolean = false, title: String? = null, artist: String? = null): LyricsResult {
        val track = trackDao.getByIds(listOf(trackId)).firstOrNull() ?: return LyricsResult.NotFound
        val info = track.toSongInfo()
        // A hand-typed title/artist searches with that text (no album), but the result is stored for this track.
        val query = if (!title.isNullOrBlank()) SongInfo(title.trim(), artist?.trim().orEmpty(), null, info.durationSeconds) else null
        return repo.findLyrics(info, forceRefresh = force || query != null, query = query)
    }

    /** Keeps the lyrics for offline use: copies them into the local, editable lyrics store. */
    suspend fun saveOffline(trackId: Long): Boolean {
        val track = trackDao.getByIds(listOf(trackId)).firstOrNull() ?: return false
        val text = repo.cached(track.toSongInfo())?.displayText ?: return false
        local.save(trackId, text)
        return true
    }

    /** Saves every cached result for songs that have no local lyrics yet. Returns how many were saved. */
    suspend fun saveAllOffline(): Int = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val haveLocal = database.lyricsDao().allTrackIds().toHashSet()
        var saved = 0
        for (t in trackDao.getAll()) {
            if (t.id in haveLocal) continue
            val text = repo.cached(t.toSongInfo())?.displayText ?: continue
            local.save(t.id, text)
            saved++
        }
        saved
    }
}
