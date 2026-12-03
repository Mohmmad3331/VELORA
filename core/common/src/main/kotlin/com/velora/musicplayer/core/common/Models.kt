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

enum class SongSort { Title, Artist, DateAdded, Album, Duration }

enum class ThemeMode(val key: String) {
    Dark("dark"), Light("light"), System("system");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: Dark
    }
}

/**
 * Accent colour themes. Colours are stored as ARGB longs so :core:common stays free of Compose.
 * [primary] = accent on dark, [lightPrimary] = accent on light, [bloom]/[violet]/[glow] = aurora lights.
 */
enum class AccentTheme(
    val key: String,
    val primary: Long,
    val lightPrimary: Long,
    val secondary: Long,
    val bloom: Long,
    val violet: Long,
    val glow: Long,
) {
    Gold("gold", 0xFFE8C468, 0xFF8A6A1F, 0xFFB8A0FF, 0xFF7C3AED, 0xFF3B1D8F, 0xFFD9A441),
    Rose("rose", 0xFFF48FB1, 0xFFB0345F, 0xFFFFB4D1, 0xFFC2185B, 0xFF6A1040, 0xFFFF7EB6),
    Ocean("ocean", 0xFF64B5F6, 0xFF1F5FA8, 0xFF80DEEA, 0xFF1E66D0, 0xFF0B2E6B, 0xFF22A6C9),
    Emerald("emerald", 0xFF5FD6A0, 0xFF1D7A52, 0xFFA5E8C8, 0xFF0E9F6E, 0xFF064E3B, 0xFF34D399),
    Crimson("crimson", 0xFFFF7A7A, 0xFFB3261E, 0xFFFFB4A8, 0xFFD32F2F, 0xFF7F1D1D, 0xFFF97316),
    Violet("violet", 0xFFC4A7FF, 0xFF6B3FD1, 0xFFF0A8FF, 0xFF8B5CF6, 0xFF4C1D95, 0xFFE879F9),
    Teal("teal", 0xFF4DD0C8, 0xFF0F766E, 0xFF9BE7E0, 0xFF0D9488, 0xFF134E4A, 0xFF2DD4BF),
    Sunset("sunset", 0xFFFFA45C, 0xFFB45309, 0xFFFFC9A0, 0xFFEA580C, 0xFF7C2D12, 0xFFFB923C),
    Fuchsia("fuchsia", 0xFFE88CF0, 0xFF9D2BAA, 0xFFF5B8FA, 0xFFC026D3, 0xFF701A75, 0xFFF472B6),
    Mint("mint", 0xFF9BE8B8, 0xFF2F7D4F, 0xFFC8F2D8, 0xFF16A34A, 0xFF14532D, 0xFF86EFAC),
    Indigo("indigo", 0xFF8FA3FF, 0xFF3F4FB5, 0xFFB8C4FF, 0xFF4F46E5, 0xFF1E1B6B, 0xFF818CF8),
    Silver("silver", 0xFFCBD5E1, 0xFF475569, 0xFFE2E8F0, 0xFF64748B, 0xFF1E293B, 0xFF94A3B8);

    companion object {
        fun fromKey(key: String?): AccentTheme = entries.firstOrNull { it.key == key } ?: Gold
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

/** Whole-app visual language (Settings > Appearance). Accent colours apply on top of every style. */
enum class UiStyle(val key: String) {
    Glass("glass"), Liquid("liquid"), Pixel("pixel"), Neon("neon"), Classic("classic1900"), Art("art");

    companion object {
        fun fromKey(key: String?): UiStyle = entries.firstOrNull { it.key == key } ?: Glass
    }
}
