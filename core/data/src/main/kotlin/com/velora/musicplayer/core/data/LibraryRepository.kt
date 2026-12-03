package com.velora.musicplayer.core.data

import com.velora.musicplayer.core.common.AlbumSummary
import com.velora.musicplayer.core.common.ArtistSummary
import com.velora.musicplayer.core.common.CollectionKind
import com.velora.musicplayer.core.common.FolderSummary
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.SongSort
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.common.escapeLike
import com.velora.musicplayer.core.database.TrackDao
import com.velora.musicplayer.core.database.VeloraDatabase
import com.velora.musicplayer.core.datastore.SettingsRepository
import com.velora.musicplayer.core.media.MediaStoreScanner
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Single source of truth for the local library (Room), fed by MediaStore scans. */
class LibraryRepository(
    private val database: VeloraDatabase,
    private val scanner: MediaStoreScanner,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val favorites: FavoritesRepository,
    private val stats: StatsRepository,
) {
    private val dao: TrackDao get() = database.trackDao()
    private val mutex = Mutex()
    private var scanJob: Job? = null
    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    // ---- observation ----
    fun observeCount(): Flow<Int> = dao.observeCount()

    fun observeSongs(sort: SongSort): Flow<List<Track>> = when (sort) {
        SongSort.Title -> dao.observeByTitle()
        SongSort.Artist -> dao.observeByArtist()
        SongSort.DateAdded -> dao.observeByDateAdded()
        SongSort.Album, SongSort.Duration -> dao.observeByTitle()
    }.map { rows ->
        val tracks = rows.map { it.toTrack() }
        when (sort) {
            SongSort.Album -> tracks.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }))
            SongSort.Duration -> tracks.sortedBy { it.durationMs }
            else -> tracks
        }
    }.flowOn(Dispatchers.Default)

    fun observeRecentlyAdded(limit: Int): Flow<List<Track>> =
        dao.observeRecentlyAdded(limit).map { rows -> rows.map { it.toTrack() } }

    fun observeAlbums(): Flow<List<AlbumSummary>> = dao.observeAlbums().map { r -> r.map { it.toSummary() } }
    fun observeArtists(): Flow<List<ArtistSummary>> = dao.observeArtists().map { r -> r.map { it.toSummary() } }
    fun observeFolders(): Flow<List<FolderSummary>> = dao.observeFolders().map { r -> r.map { it.toSummary() } }

    /** Tracks of a named collection; see [CollectionKind]. */
    fun observeCollection(kind: String, arg: String): Flow<List<Track>> = when (kind) {
        CollectionKind.FAVORITES -> favorites.observeTracks()
        CollectionKind.RECENTLY_PLAYED -> stats.observeRecentlyPlayed(100)
        CollectionKind.MOST_PLAYED -> stats.observeMostPlayed(100)
        CollectionKind.RECENTLY_ADDED -> observeRecentlyAdded(100)
        CollectionKind.ALBUM -> dao.observeByAlbum(arg.toLongOrNull() ?: -1L).map { r -> r.map { it.toTrack() } }
        CollectionKind.ARTIST -> dao.observeByArtistName(arg).map { r -> r.map { it.toTrack() } }
        CollectionKind.FOLDER -> dao.observeByFolder(arg).map { r -> r.map { it.toTrack() } }
        else -> kotlinx.coroutines.flow.flowOf(emptyList())
    }

    fun searchTracks(query: String): Flow<List<Track>> =
        dao.searchTracks(escapeLike(query)).map { r -> r.map { it.toTrack() } }
    fun searchAlbums(query: String): Flow<List<AlbumSummary>> =
        dao.searchAlbums(escapeLike(query)).map { r -> r.map { it.toSummary() } }
    fun searchArtists(query: String): Flow<List<ArtistSummary>> =
        dao.searchArtists(escapeLike(query)).map { r -> r.map { it.toSummary() } }

    /** Resolves ids to tracks, preserving the given order and skipping missing ones. */
    suspend fun getTracksByIds(ids: List<Long>): List<Track> {
        val found = HashMap<Long, Track>()
        ids.distinct().chunked(500).forEach { chunk ->
            dao.getByIds(chunk).forEach { found[it.id] = it.toTrack() }
        }
        return ids.mapNotNull { found[it] }
    }

    // ---- excluded folders ----
    fun observeIgnoredFolders(): Flow<Set<String>> = database.ignoredFolderDao().observeAll().map { it.toSet() }

    /** Excluding a folder hides its songs from the library; the files themselves are untouched. */
    suspend fun setFolderIgnored(path: String, ignored: Boolean) {
        if (ignored) database.ignoredFolderDao().add(com.velora.musicplayer.core.database.IgnoredFolderEntity(path))
        else database.ignoredFolderDao().remove(path)
        startScan()
    }

    // ---- scanning ----
    /** Starts a scan unless one is already running. */
    fun startScan() {
        if (scanJob?.isActive == true) return
        scanJob = scope.launch(Dispatchers.IO) { runScan() }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        if (_scanState.value == ScanState.Scanning) _scanState.value = ScanState.Idle
    }

    private suspend fun runScan() = mutex.withLock {
        _scanState.value = ScanState.Scanning
        try {
            val ignored = database.ignoredFolderDao().getAll()
            val found = scanner.queryAll().filter { t -> ignored.none { t.folder.startsWith(it) } }
            database.withTransaction {
                val existing = dao.allIds()
                dao.upsertAll(found.map { it.toEntity() })
                val foundIds = found.mapTo(HashSet()) { it.id }
                existing.filter { it !in foundIds }.chunked(500).forEach { dao.deleteByIds(it) }
            }
            settings.setLastScan(found.size, System.currentTimeMillis())
            _scanState.value = ScanState.Done(found.size)
        } catch (e: CancellationException) {
            _scanState.value = ScanState.Idle
            throw e
        } catch (e: SecurityException) {
            _scanState.value = ScanState.PermissionDenied
        } catch (e: Exception) {
            _scanState.value = ScanState.Failed(e.message)
        }
        Unit
    }
}
