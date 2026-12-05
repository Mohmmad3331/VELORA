package com.velora.musicplayer.core.common

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** A song found on an online source and streamed straight from it (nothing is downloaded). */
data class OnlineTrack(
    val source: String,
    val sourceId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val streamUrl: String,
    /** True when the source only offers a short (about 30 s) sample. */
    val isPreview: Boolean,
    /** yyyy-MM-dd (or empty when unknown); used to list a discography newest first. */
    val releaseDate: String = "",
    /** Set only when the artist/source explicitly allows saving the full file. */
    val downloadUrl: String? = null,
) {
    /** Stable negative id so online songs flow through the same queue/UI code as library tracks (never collides with MediaStore ids). */
    val id: Long get() = -((("$source:$sourceId").hashCode().toLong() and 0x7FFFFFFFL) + 1L)

    /** Registers this song for playback and returns the library-shaped [Track] that represents it. */
    fun toTrack(): Track {
        OnlineRegistry.put(this)
        return Track(id, title, artist.ifBlank { UNKNOWN }, album.ifBlank { UNKNOWN }, 0L, durationMs, "", 0L, "audio/mpeg", title, 0)
    }
}

object OnlineRegistry {
    private val map = ConcurrentHashMap<Long, OnlineTrack>()
    fun put(track: OnlineTrack) { map[track.id] = track }
    fun get(id: Long): OnlineTrack? = map[id]
}

/** Small cached downloader for online cover art. */
object UrlBitmaps {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 10).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun load(url: String, maxPx: Int): Bitmap? {
        val key = "$url@$maxPx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 15_000 }
                try {
                    if (conn.responseCode !in 200..299) return@withContext null
                    val bytes = conn.inputStream.use { it.readBytes() }
                    if (bytes.size > 6_000_000) return@withContext null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= maxPx && bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    bmp?.also { cache.put(key, it) }
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
