package com.velora.musicplayer.core.common

import android.graphics.Bitmap

/** Value MediaStore uses for missing artist/album tags. UI maps it to a localized label. */
const val UNKNOWN = "<unknown>"

data class Track(
    val id: Long,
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

data class AlbumSummary(
    val albumId: Long,
    val name: String,
    val artist: String,
    val trackCount: Int,
    val artTrackId: Long,
)

data class ArtistSummary(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val artTrackId: Long,
)

data class FolderSummary(
    val path: String,
    val trackCount: Int,
    val artTrackId: Long,
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val artTrackId: Long?,
)

enum class SongSort { Title, Artist, DateAdded }

enum class ThemeMode(val key: String) {
    Dark("dark"), Light("light"), System("system");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: Dark
    }
}

/** Identifiers of the track collections that can be opened as a list. */
object CollectionKind {
    const val FAVORITES = "favorites"
    const val RECENTLY_PLAYED = "recent"
    const val MOST_PLAYED = "most"
    const val RECENTLY_ADDED = "added"
    const val ALBUM = "album"
    const val ARTIST = "artist"
    const val FOLDER = "folder"
}

sealed interface ScanState {
    data object Idle : ScanState
    data object Scanning : ScanState
    data class Done(val count: Int) : ScanState
    data object PermissionDenied : ScanState
    data class Failed(val message: String?) : ScanState
}

/** Loads album art for a track. Implemented in :core:media, consumed by the design system. */
interface ArtworkSource {
    suspend fun load(trackId: Long, sizePx: Int): Bitmap?
}
