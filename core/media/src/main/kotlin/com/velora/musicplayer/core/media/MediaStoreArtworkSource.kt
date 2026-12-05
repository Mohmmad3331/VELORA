package com.velora.musicplayer.core.media

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.velora.musicplayer.core.common.ArtworkSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Album art through ContentResolver.loadThumbnail with a bounded in-memory cache. */
class MediaStoreArtworkSource(context: Context) : ArtworkSource {
    private val resolver = context.applicationContext.contentResolver
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val misses = HashSet<String>()

    override suspend fun load(trackId: Long, sizePx: Int): Bitmap? {
        if (trackId < 0) {
            val url = com.velora.musicplayer.core.common.OnlineRegistry.get(trackId)?.artworkUrl ?: return null
            return com.velora.musicplayer.core.common.UrlBitmaps.load(url, sizePx)
        }
        val key = "$trackId@$sizePx"
        cache.get(key)?.let { return it }
        if (synchronized(misses) { key in misses }) return null
        return withContext(Dispatchers.IO) {
            try {
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, trackId)
                resolver.loadThumbnail(uri, Size(sizePx, sizePx), null).also { cache.put(key, it) }
            } catch (e: Exception) {
                synchronized(misses) {
                    if (misses.size > 5000) misses.clear()
                    misses.add(key)
                }
                null
            }
        }
    }
}
