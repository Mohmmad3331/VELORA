package com.velora.musicplayer.core.data

import android.content.Context
import android.net.Uri
import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.common.readLimited
import com.velora.musicplayer.core.common.ParsedLyrics
import com.velora.musicplayer.core.database.LyricsEntity
import com.velora.musicplayer.core.database.VeloraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class LyricsData(val text: String, val offsetMs: Long, val parsed: ParsedLyrics)

/** Lyrics are stored locally only; nothing is fetched or uploaded. */
class LyricsRepository(context: Context, private val database: VeloraDatabase) {
    private val resolver = context.applicationContext.contentResolver
    private val dao get() = database.lyricsDao()

    fun observe(trackId: Long): Flow<LyricsData?> = dao.observe(trackId)
        .map { e -> e?.let { LyricsData(it.text, it.offsetMs, LrcParser.parse(it.text)) } }
        .flowOn(Dispatchers.Default)

    suspend fun save(trackId: Long, text: String) {
        val offset = dao.get(trackId)?.offsetMs ?: 0L
        if (text.isBlank()) dao.delete(trackId) else dao.upsert(LyricsEntity(trackId, text, offset))
    }

    suspend fun setOffset(trackId: Long, offsetMs: Long) {
        val current = dao.get(trackId) ?: return
        dao.upsert(current.copy(offsetMs = offsetMs.coerceIn(-30_000L, 30_000L)))
    }

    suspend fun delete(trackId: Long) = dao.delete(trackId)

    /** Reads a user-picked .lrc/.txt file (max 512 KB). Returns false when unreadable. */
    suspend fun importFrom(trackId: Long, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val bytes = resolver.openInputStream(uri)?.use { it.readLimited(MAX_BYTES) } ?: return@withContext false
            val text = String(bytes, Charsets.UTF_8)
            if (text.isBlank()) return@withContext false
            save(trackId, text)
            true
        } catch (e: Exception) {
            false
        }
    }

    private companion object { const val MAX_BYTES = 512 * 1024 }
}
