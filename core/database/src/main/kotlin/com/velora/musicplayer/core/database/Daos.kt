package com.velora.musicplayer.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC, id ASC")
    fun observeByTitle(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY artist COLLATE NOCASE ASC, album COLLATE NOCASE ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeByArtist(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY dateAddedSec DESC, id DESC")
    fun observeByDateAdded(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY dateAddedSec DESC, id DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks")
    fun observeCount(): Flow<Int>

    @Query("SELECT id FROM tracks")
    suspend fun allIds(): List<Long>

    @Query("SELECT * FROM tracks ORDER BY dateAddedSec DESC, id DESC")
    suspend fun getAll(): List<TrackEntity>

    @Upsert
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<TrackEntity>

    @Query("SELECT albumId AS albumId, album AS name, MIN(artist) AS artist, COUNT(*) AS trackCount, MIN(id) AS artTrackId FROM tracks GROUP BY albumId ORDER BY album COLLATE NOCASE ASC")
    fun observeAlbums(): Flow<List<AlbumRow>>

    @Query("SELECT artist AS name, COUNT(*) AS trackCount, COUNT(DISTINCT albumId) AS albumCount, MIN(id) AS artTrackId FROM tracks GROUP BY artist ORDER BY artist COLLATE NOCASE ASC")
    fun observeArtists(): Flow<List<ArtistRow>>

    @Query("SELECT folder AS path, COUNT(*) AS trackCount, MIN(id) AS artTrackId FROM tracks GROUP BY folder ORDER BY folder COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<FolderRow>>

    @Query("SELECT * FROM tracks WHERE albumId = :albumId ORDER BY trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeByAlbum(albumId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE artist = :artist ORDER BY album COLLATE NOCASE ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeByArtistName(artist: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE folder = :folder ORDER BY title COLLATE NOCASE ASC")
    fun observeByFolder(folder: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE title LIKE '%' || :q || '%' ESCAPE '\\' OR artist LIKE '%' || :q || '%' ESCAPE '\\' OR album LIKE '%' || :q || '%' ESCAPE '\\' OR displayName LIKE '%' || :q || '%' ESCAPE '\\' ORDER BY title COLLATE NOCASE ASC LIMIT 100")
    fun searchTracks(q: String): Flow<List<TrackEntity>>

    @Query("SELECT albumId AS albumId, album AS name, MIN(artist) AS artist, COUNT(*) AS trackCount, MIN(id) AS artTrackId FROM tracks WHERE album LIKE '%' || :q || '%' ESCAPE '\\' GROUP BY albumId ORDER BY album COLLATE NOCASE ASC LIMIT 20")
    fun searchAlbums(q: String): Flow<List<AlbumRow>>

    @Query("SELECT artist AS name, COUNT(*) AS trackCount, COUNT(DISTINCT albumId) AS albumCount, MIN(id) AS artTrackId FROM tracks WHERE artist LIKE '%' || :q || '%' ESCAPE '\\' GROUP BY artist ORDER BY artist COLLATE NOCASE ASC LIMIT 20")
    fun searchArtists(q: String): Flow<List<ArtistRow>>
}

@Dao
interface FavoriteDao {
    @Query("SELECT trackId FROM favorites")
    fun observeIds(): Flow<List<Long>>

    @Query("SELECT t.* FROM tracks t INNER JOIN favorites f ON f.trackId = t.id ORDER BY f.addedAt DESC")
    fun observeTracks(): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM favorites f INNER JOIN tracks t ON t.id = f.trackId")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun remove(trackId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    suspend fun isFavorite(trackId: Long): Boolean
}

@Dao
interface StatsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensure(stat: PlayStatEntity)

    @Query("UPDATE play_stats SET playCount = playCount + 1, lastPlayedAt = :now WHERE trackId = :trackId")
    suspend fun bump(trackId: Long, now: Long)

    @Query("SELECT t.* FROM tracks t INNER JOIN play_stats s ON s.trackId = t.id WHERE s.lastPlayedAt > 0 ORDER BY s.lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int): Flow<List<TrackEntity>>

    @Query("SELECT t.* FROM tracks t INNER JOIN play_stats s ON s.trackId = t.id WHERE s.playCount > 0 ORDER BY s.playCount DESC, s.lastPlayedAt DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM play_stats s INNER JOIN tracks t ON t.id = s.trackId WHERE s.lastPlayedAt > 0")
    fun observeRecentlyPlayedCount(): Flow<Int>

    @Query("DELETE FROM play_stats")
    suspend fun clear()
}

@Dao
interface PlaylistDao {
    @Insert
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        "SELECT p.id AS id, p.name AS name, COUNT(t.id) AS trackCount, COALESCE(SUM(t.durationMs), 0) AS totalDurationMs, " +
            "COALESCE((SELECT id FROM tracks WHERE id = p.coverTrackId), (SELECT pt2.trackId FROM playlist_tracks pt2 INNER JOIN tracks t2 ON t2.id = pt2.trackId WHERE pt2.playlistId = p.id ORDER BY pt2.position ASC LIMIT 1)) AS artTrackId " +
            "FROM playlists p LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id LEFT JOIN tracks t ON t.id = pt.trackId " +
            "GROUP BY p.id ORDER BY p.createdAt DESC"
    )
    fun observeSummaries(): Flow<List<PlaylistRow>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun observePlaylist(id: Long): Flow<PlaylistEntity?>

    @Query("SELECT t.* FROM playlist_tracks pt INNER JOIN tracks t ON t.id = pt.trackId WHERE pt.playlistId = :id ORDER BY pt.position ASC")
    fun observeTracks(id: Long): Flow<List<TrackEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrack(item: PlaylistTrackEntity)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :id")
    suspend fun maxPosition(id: Long): Int

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id AND trackId = :trackId")
    suspend fun removeTrack(id: Long, trackId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :id AND trackId = :trackId")
    suspend fun setPosition(id: Long, trackId: Long, position: Int)

    @Query("UPDATE playlists SET coverTrackId = :trackId WHERE id = :id")
    suspend fun setCover(id: Long, trackId: Long?)
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics WHERE trackId = :trackId")
    fun observe(trackId: Long): Flow<LyricsEntity?>

    @Upsert
    suspend fun upsert(entity: LyricsEntity)

    @Query("DELETE FROM lyrics WHERE trackId = :trackId")
    suspend fun delete(trackId: Long)

    @Query("SELECT * FROM lyrics")
    suspend fun getAll(): List<LyricsEntity>

    @Query("SELECT * FROM lyrics WHERE trackId = :trackId")
    suspend fun get(trackId: Long): LyricsEntity?

    @Query("SELECT trackId FROM lyrics")
    suspend fun allTrackIds(): List<Long>
}

@Dao
interface OnlineLyricsDao {
    @Query("SELECT * FROM online_lyrics WHERE songKey = :key")
    suspend fun get(key: String): OnlineLyricsEntity?

    @Query("SELECT * FROM online_lyrics WHERE songKey = :key")
    fun observe(key: String): Flow<OnlineLyricsEntity?>

    @Upsert
    suspend fun upsert(entity: OnlineLyricsEntity)

    @Query("SELECT checkedAt FROM online_lyrics WHERE songKey = :key")
    suspend fun checkedAt(key: String): Long?

    @Query("SELECT COUNT(*) FROM online_lyrics WHERE found = 1")
    fun observeFoundCount(): Flow<Int>
}

@Dao
interface SmartPlaylistDao {
    @Insert
    suspend fun insert(entity: SmartPlaylistEntity): Long

    @Upsert
    suspend fun upsert(entity: SmartPlaylistEntity)

    @Query("DELETE FROM smart_playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM smart_playlists ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SmartPlaylistEntity>>

    @Query("SELECT * FROM smart_playlists")
    suspend fun getAll(): List<SmartPlaylistEntity>
}

@Dao
interface IgnoredFolderDao {
    @Query("SELECT path FROM ignored_folders")
    fun observeAll(): Flow<List<String>>

    @Query("SELECT path FROM ignored_folders")
    suspend fun getAll(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(entity: IgnoredFolderEntity)

    @Query("DELETE FROM ignored_folders WHERE path = :path")
    suspend fun remove(path: String)
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM tracks")
    suspend fun allTracks(): List<TrackEntity>

    @Query("SELECT * FROM favorites")
    suspend fun allFavorites(): List<FavoriteEntity>

    @Query("SELECT * FROM play_stats")
    suspend fun allStats(): List<PlayStatEntity>

    @Query("SELECT * FROM playlists")
    suspend fun allPlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    suspend fun allPlaylistItems(): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putStat(stat: PlayStatEntity)

    @Query("SELECT * FROM play_stats WHERE trackId = :trackId")
    suspend fun stat(trackId: Long): PlayStatEntity?
}

@Dao
interface InsightsDao {
    @Query("SELECT * FROM play_stats")
    fun observeStats(): Flow<List<PlayStatEntity>>
}
