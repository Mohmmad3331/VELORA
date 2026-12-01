package com.velora.musicplayer.core.data

import com.velora.musicplayer.core.common.AlbumSummary
import com.velora.musicplayer.core.common.ArtistSummary
import com.velora.musicplayer.core.common.FolderSummary
import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.database.AlbumRow
import com.velora.musicplayer.core.database.ArtistRow
import com.velora.musicplayer.core.database.FolderRow
import com.velora.musicplayer.core.database.PlaylistRow
import com.velora.musicplayer.core.database.TrackEntity

internal fun TrackEntity.toTrack() = Track(id, title, artist, album, albumId, durationMs, folder, dateAddedSec, mimeType, displayName, trackNumber)
internal fun Track.toEntity() = TrackEntity(id, title, artist, album, albumId, durationMs, folder, dateAddedSec, mimeType, displayName, trackNumber)
internal fun AlbumRow.toSummary() = AlbumSummary(albumId, name, artist, trackCount, artTrackId)
internal fun ArtistRow.toSummary() = ArtistSummary(name, trackCount, albumCount, artTrackId)
internal fun FolderRow.toSummary() = FolderSummary(path, trackCount, artTrackId)
internal fun PlaylistRow.toSummary() = PlaylistSummary(id, name, trackCount, totalDurationMs, artTrackId)
