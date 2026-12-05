package com.velora.musicplayer.core.data

import androidx.room.withTransaction
import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.database.FavoriteEntity
import com.velora.musicplayer.core.database.PlayStatEntity
import com.velora.musicplayer.core.database.PlaylistEntity
import com.velora.musicplayer.core.database.PlaylistTrackEntity
import com.velora.musicplayer.core.database.VeloraDatabase
import com.velora.musicplayer.core.datastore.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FavoritesRepository(private val database: VeloraDatabase) {
    private val dao get() = database.favoriteDao()
    fun observeIds(): Flow<Set<Long>> = dao.observeIds().map { it.toSet() }
    fun observeTracks(): Flow<List<Track>> = dao.observeTracks().map { r -> r.map { it.toTrack() } }
    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun toggle(trackId: Long) {
        if (dao.isFavorite(trackId)) dao.remove(trackId)
        else dao.add(FavoriteEntity(trackId, System.currentTimeMillis()))
    }
}

class StatsRepository(
    private val database: VeloraDatabase,
    private val settings: SettingsRepository,
) {
    private val dao get() = database.statsDao()
    fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> = dao.observeRecentlyPlayed(limit).map { r -> r.map { it.toTrack() } }
    fun observeMostPlayed(limit: Int): Flow<List<Track>> = dao.observeMostPlayed(limit).map { r -> r.map { it.toTrack() } }
    fun observeRecentlyPlayedCount(): Flow<Int> = dao.observeRecentlyPlayedCount()

    /** No-op when the user turned listening history off. */
    suspend fun recordPlay(trackId: Long) {
        if (trackId < 0 || !settings.collectStatsNow()) return // negative ids are streamed online songs
        database.withTransaction {
            dao.ensure(PlayStatEntity(trackId, 0, 0))
            dao.bump(trackId, System.currentTimeMillis())
        }
    }

    suspend fun clear() = dao.clear()
}

class PlaylistRepository(private val database: VeloraDatabase) {
    private val dao get() = database.playlistDao()

    fun observeSummaries(): Flow<List<PlaylistSummary>> = dao.observeSummaries().map { r -> r.map { it.toSummary() } }
    fun observeName(id: Long): Flow<String?> = dao.observePlaylist(id).map { it?.name }
    fun observeTracks(id: Long): Flow<List<Track>> = dao.observeTracks(id).map { r -> r.map { it.toTrack() } }

    suspend fun create(name: String): Long =
        dao.insert(PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis()))

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())
    suspend fun delete(id: Long) = dao.delete(id) // only the playlist; music files are untouched

    /** Duplicates are ignored (a track appears once per playlist). */
    suspend fun addTrack(playlistId: Long, trackId: Long) = database.withTransaction {
        dao.addTrack(PlaylistTrackEntity(playlistId, trackId, dao.maxPosition(playlistId) + 1, System.currentTimeMillis()))
    }

    suspend fun removeTrack(playlistId: Long, trackId: Long) = dao.removeTrack(playlistId, trackId)

    /** Persists a drag-and-drop order: [orderedTrackIds] is the new top-to-bottom order. */
    suspend fun reorder(playlistId: Long, orderedTrackIds: List<Long>) = database.withTransaction {
        orderedTrackIds.forEachIndexed { index, id -> dao.setPosition(playlistId, id, index) }
    }

    suspend fun setCover(playlistId: Long, trackId: Long?) = dao.setCover(playlistId, trackId)
}
