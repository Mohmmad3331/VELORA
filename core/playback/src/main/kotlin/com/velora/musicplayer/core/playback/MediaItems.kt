package com.velora.musicplayer.core.playback

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.velora.musicplayer.core.common.OnlineRegistry
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.common.UNKNOWN

private val AlbumArtBase: Uri = Uri.parse("content://media/external/audio/albumart")

internal fun Track.toMediaItem(): MediaItem {
    OnlineRegistry.get(id)?.let { online ->
        val md = MediaMetadata.Builder()
            .setTitle(online.title).setArtist(online.artist.ifBlank { null }).setAlbumTitle(online.album.ifBlank { null })
            .setArtworkUri(online.artworkUrl?.let(Uri::parse)).setDurationMs(online.durationMs)
            .setIsPlayable(true).setIsBrowsable(false).build()
        return MediaItem.Builder().setMediaId(id.toString()).setUri(online.streamUrl).setMediaMetadata(md).build()
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist.takeUnless { it == UNKNOWN })
        .setAlbumTitle(album.takeUnless { it == UNKNOWN })
        .setArtworkUri(ContentUris.withAppendedId(AlbumArtBase, albumId))
        .setDurationMs(durationMs)
        .setIsPlayable(true)
        .setIsBrowsable(false)
        .build()
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
        .setMediaMetadata(metadata)
        .build()
}
