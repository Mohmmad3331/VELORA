package com.velora.musicplayer.core.media

import android.content.Context
import android.provider.MediaStore
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.common.UNKNOWN
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Reads the device audio library from MediaStore. Never modifies any file. */
class MediaStoreScanner(private val context: Context) {

    /** Throws [SecurityException] when audio access is not granted. Cancellable. */
    suspend fun queryAll(): List<Track> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.RELATIVE_PATH,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val result = ArrayList<Track>()
        context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDuration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iMime = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val iPath = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            var n = 0
            while (c.moveToNext()) {
                if (++n % 200 == 0) ensureActive()
                val displayName = c.getString(iName).orEmpty()
                val title = c.getString(iTitle)?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.')
                result += Track(
                    id = c.getLong(iId),
                    title = title,
                    artist = c.getString(iArtist)?.takeIf { it.isNotBlank() } ?: UNKNOWN,
                    album = c.getString(iAlbum)?.takeIf { it.isNotBlank() } ?: UNKNOWN,
                    albumId = c.getLong(iAlbumId),
                    durationMs = c.getLong(iDuration),
                    folder = c.getString(iPath)?.takeIf { it.isNotBlank() } ?: "/",
                    dateAddedSec = c.getLong(iAdded),
                    mimeType = c.getString(iMime).orEmpty(),
                    displayName = displayName,
                    trackNumber = c.getInt(iTrack) % 1000,
                )
            }
        }
        result
    }
}
