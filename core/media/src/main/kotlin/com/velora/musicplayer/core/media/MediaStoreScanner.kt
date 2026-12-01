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
        val a = MediaStore.Audio.Media
        val projection = arrayOf(
            a._ID, a.TITLE, a.ARTIST, a.ALBUM, a.ALBUM_ID, a.DURATION,
            a.DATE_ADDED, a.MIME_TYPE, a.DISPLAY_NAME, a.TRACK, a.RELATIVE_PATH,
        )
        val selection = "${a.IS_MUSIC} != 0 AND ${a.DURATION} > 0"
        val result = ArrayList<Track>()
        context.contentResolver.query(a.EXTERNAL_CONTENT_URI, projection, selection, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(a._ID)
            val iTitle = c.getColumnIndexOrThrow(a.TITLE)
            val iArtist = c.getColumnIndexOrThrow(a.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(a.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(a.ALBUM_ID)
            val iDuration = c.getColumnIndexOrThrow(a.DURATION)
            val iAdded = c.getColumnIndexOrThrow(a.DATE_ADDED)
            val iMime = c.getColumnIndexOrThrow(a.MIME_TYPE)
            val iName = c.getColumnIndexOrThrow(a.DISPLAY_NAME)
            val iTrack = c.getColumnIndexOrThrow(a.TRACK)
            val iPath = c.getColumnIndexOrThrow(a.RELATIVE_PATH)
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
