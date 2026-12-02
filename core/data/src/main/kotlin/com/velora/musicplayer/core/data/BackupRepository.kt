package com.velora.musicplayer.core.data

import android.content.Context
import android.net.Uri
import com.velora.musicplayer.core.common.ThemeMode
import com.velora.musicplayer.core.common.readLimited
import com.velora.musicplayer.core.database.FavoriteEntity
import com.velora.musicplayer.core.database.LyricsEntity
import com.velora.musicplayer.core.database.PlayStatEntity
import com.velora.musicplayer.core.database.PlaylistEntity
import com.velora.musicplayer.core.database.PlaylistTrackEntity
import com.velora.musicplayer.core.database.SmartPlaylistEntity
import com.velora.musicplayer.core.database.TrackEntity
import com.velora.musicplayer.core.database.VeloraDatabase
import com.velora.musicplayer.core.datastore.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupPreview(
    val version: Int, val createdAt: Long,
    val favorites: Int, val playlists: Int, val smartPlaylists: Int, val lyrics: Int, val stats: Int,
)

class BackupData internal constructor(internal val json: JSONObject, val preview: BackupPreview)

data class RestoreResult(val applied: Int, val unmatched: Int)

class BackupException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { Unreadable, NotVelora, NewerVersion }
}

/**
 * Local backup of playlists, favorites, lyrics, listening stats and a few settings (JSON, versioned).
 * Music files are never included. Tracks are matched on restore by title + artist + duration, because
 * MediaStore ids differ between devices. Restore only adds/merges; it never deletes existing data.
 */
class BackupRepository(
    context: Context,
    private val database: VeloraDatabase,
    private val settings: SettingsRepository,
) {
    private val resolver = context.applicationContext.contentResolver
    private val backup get() = database.backupDao()

    private fun key(t: TrackEntity) = "${t.title.trim().lowercase()}|${t.artist.trim().lowercase()}|${t.durationMs / 1000}"

    suspend fun export(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val keyById = backup.allTracks().associate { it.id to key(it) }
            val root = JSONObject()
            root.put("app", APP).put("version", VERSION).put("createdAt", System.currentTimeMillis())
            root.put("favorites", JSONArray().also { a -> backup.allFavorites().forEach { f -> keyById[f.trackId]?.let(a::put) } })
            val items = backup.allPlaylistItems().groupBy { it.playlistId }
            root.put("playlists", JSONArray().also { a ->
                backup.allPlaylists().forEach { p ->
                    a.put(JSONObject().put("name", p.name).put("tracks", JSONArray().also { t ->
                        items[p.id].orEmpty().forEach { i -> keyById[i.trackId]?.let(t::put) }
                    }))
                }
            })
            root.put("smart", JSONArray().also { a ->
                database.smartPlaylistDao().getAll().forEach { s -> a.put(JSONObject().put("name", s.name).put("rules", s.rulesJson)) }
            })
            root.put("lyrics", JSONArray().also { a ->
                database.lyricsDao().getAll().forEach { l ->
                    keyById[l.trackId]?.let { k -> a.put(JSONObject().put("key", k).put("text", l.text).put("offsetMs", l.offsetMs)) }
                }
            })
            root.put("stats", JSONArray().also { a ->
                backup.allStats().forEach { s ->
                    keyById[s.trackId]?.let { k -> a.put(JSONObject().put("key", k).put("count", s.playCount).put("last", s.lastPlayedAt)) }
                }
            })
            root.put("settings", JSONObject().put("theme", settings.themeMode.first().key).put("collectStats", settings.collectStatsNow()))
            resolver.openOutputStream(uri, "wt")?.use { it.write(root.toString().toByteArray(Charsets.UTF_8)) } ?: return@withContext false
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Validates the file and counts what it contains. Changes nothing. */
    suspend fun read(uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val text = try {
            resolver.openInputStream(uri)?.use { String(it.readLimited(MAX_BYTES), Charsets.UTF_8) }
        } catch (e: Exception) { null } ?: throw BackupException(BackupException.Reason.Unreadable)
        val json = try { JSONObject(text) } catch (e: JSONException) { throw BackupException(BackupException.Reason.Unreadable) }
        if (json.optString("app") != APP) throw BackupException(BackupException.Reason.NotVelora)
        val version = json.optInt("version", 0)
        if (version < 1 || version > VERSION) throw BackupException(BackupException.Reason.NewerVersion)
        BackupData(
            json,
            BackupPreview(
                version, json.optLong("createdAt"),
                json.optJSONArray("favorites")?.length() ?: 0, json.optJSONArray("playlists")?.length() ?: 0,
                json.optJSONArray("smart")?.length() ?: 0, json.optJSONArray("lyrics")?.length() ?: 0,
                json.optJSONArray("stats")?.length() ?: 0,
            ),
        )
    }

    suspend fun apply(data: BackupData): RestoreResult = withContext(Dispatchers.IO) {
        val json = data.json
        val idByKey = HashMap<String, Long>()
        backup.allTracks().forEach { idByKey.putIfAbsent(key(it), it.id) }
        var applied = 0
        var unmatched = 0
        fun resolve(k: String): Long? = idByKey[k].also { if (it == null) unmatched++ else applied++ }

        for (a in listOfNotNull(json.optJSONArray("favorites"))) {
            for (i in 0 until a.length()) resolve(a.getString(i))?.let { database.favoriteDao().add(FavoriteEntity(it, System.currentTimeMillis())) }
        }
        for (a in listOfNotNull(json.optJSONArray("playlists"))) {
            val existing = backup.allPlaylists()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val name = o.optString("name")
                if (name.isBlank()) continue
                val id = existing.firstOrNull { it.name == name }?.id
                    ?: database.playlistDao().insert(PlaylistEntity(name = name, createdAt = System.currentTimeMillis()))
                val tracks = o.optJSONArray("tracks") ?: continue
                for (j in 0 until tracks.length()) resolve(tracks.getString(j))?.let { tid ->
                    database.playlistDao().addTrack(PlaylistTrackEntity(id, tid, database.playlistDao().maxPosition(id) + 1, System.currentTimeMillis()))
                }
            }
        }
        for (a in listOfNotNull(json.optJSONArray("smart"))) {
            val existing = database.smartPlaylistDao().getAll().map { it.name }.toSet()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val name = o.optString("name")
                if (name.isNotBlank() && name !in existing) {
                    database.smartPlaylistDao().insert(SmartPlaylistEntity(name = name, rulesJson = o.optString("rules"), createdAt = System.currentTimeMillis()))
                    applied++
                }
            }
        }
        for (a in listOfNotNull(json.optJSONArray("lyrics"))) {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val id = resolve(o.optString("key")) ?: continue
                if (database.lyricsDao().get(id) == null) database.lyricsDao().upsert(LyricsEntity(id, o.optString("text"), o.optLong("offsetMs")))
            }
        }
        for (a in listOfNotNull(json.optJSONArray("stats"))) {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val id = resolve(o.optString("key")) ?: continue
                val current = backup.stat(id)
                backup.putStat(PlayStatEntity(id, maxOf(current?.playCount ?: 0, o.optInt("count")), maxOf(current?.lastPlayedAt ?: 0L, o.optLong("last"))))
            }
        }
        json.optJSONObject("settings")?.let { s ->
            settings.setThemeMode(ThemeMode.fromKey(s.optString("theme")))
            if (s.has("collectStats")) settings.setCollectStats(s.optBoolean("collectStats", true))
        }
        RestoreResult(applied, unmatched)
    }

    private companion object {
        const val APP = "VELORA"
        const val VERSION = 1
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
