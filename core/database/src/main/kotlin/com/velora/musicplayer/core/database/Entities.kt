package com.velora.musicplayer.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tracks", indices = [Index("albumId"), Index("artist"), Index("folder")])
data class TrackEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val folder: String,
    val dateAddedSec: Long,
    val mimeType: String,
    val displayName: String,
    val trackNumber: Int,
)

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val trackId: Long, val addedAt: Long)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    /** Track whose artwork is the playlist cover; null = first track. */
    val coverTrackId: Long? = null,
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index("trackId")],
    foreignKeys = [ForeignKey(
        entity = PlaylistEntity::class,
        parentColumns = ["id"],
        childColumns = ["playlistId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
    val addedAt: Long,
)

@Entity(tableName = "play_stats")
data class PlayStatEntity(
    @PrimaryKey val trackId: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
)

data class AlbumRow(val albumId: Long, val name: String, val artist: String, val trackCount: Int, val artTrackId: Long)
data class ArtistRow(val name: String, val trackCount: Int, val albumCount: Int, val artTrackId: Long)
data class FolderRow(val path: String, val trackCount: Int, val artTrackId: Long)
data class PlaylistRow(val id: Long, val name: String, val trackCount: Int, val totalDurationMs: Long, val artTrackId: Long?)

@Entity(tableName = "lyrics")
data class LyricsEntity(@PrimaryKey val trackId: Long, val text: String, val offsetMs: Long)

@Entity(tableName = "smart_playlists")
data class SmartPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rulesJson: String,
    val createdAt: Long,
)

@Entity(tableName = "ignored_folders")
data class IgnoredFolderEntity(@PrimaryKey val path: String)

/** Cached LRCLIB answer for one song (keyed by normalised title|artist|album). found=false => "not found" at checkedAt. */
@Entity(tableName = "online_lyrics")
data class OnlineLyricsEntity(
    @PrimaryKey val songKey: String,
    val found: Boolean,
    val lrclibId: Long?,
    val trackName: String,
    val artistName: String,
    val albumName: String?,
    val durationSec: Double?,
    val plainLyrics: String?,
    val syncedLyrics: String?,
    val instrumental: Boolean,
    val checkedAt: Long,
)
