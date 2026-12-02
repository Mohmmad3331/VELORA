package com.velora.musicplayer.core.data

import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.common.SmartPlaylistInfo
import com.velora.musicplayer.core.common.SmartRules
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.database.SmartPlaylistEntity
import com.velora.musicplayer.core.database.VeloraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject

object SmartRulesJson {
    fun toJson(r: SmartRules): String = JSONObject().apply {
        put("artist", r.artistContains); put("album", r.albumContains); put("fav", r.onlyFavorites)
        put("minPlays", r.minPlayCount); put("addedDays", r.addedWithinDays)
        put("minDur", r.minDurationSec); put("maxDur", r.maxDurationSec); put("limit", r.limit)
    }.toString()

    fun fromJson(json: String): SmartRules = try {
        val o = JSONObject(json)
        SmartRules(
            o.optString("artist"), o.optString("album"), o.optBoolean("fav"),
            o.optInt("minPlays"), o.optInt("addedDays"), o.optInt("minDur"), o.optInt("maxDur"), o.optInt("limit"),
        )
    } catch (e: Exception) { SmartRules() }
}

/** Playlists defined by rules; recomputed live whenever library, favorites or play stats change. */
class SmartPlaylistRepository(private val database: VeloraDatabase) {
    private val dao get() = database.smartPlaylistDao()

    private val inputs: Flow<Inputs> = combine(
        database.trackDao().observeByTitle(),
        database.favoriteDao().observeIds(),
        database.insightsDao().observeStats(),
        dao.observeAll(),
    ) { tracks, favs, stats, smarts ->
        Inputs(tracks.map { it.toTrack() }, favs.toSet(), stats.associate { it.trackId to it.playCount }, smarts)
    }.flowOn(Dispatchers.Default)

    private class Inputs(val tracks: List<Track>, val favs: Set<Long>, val plays: Map<Long, Int>, val smarts: List<SmartPlaylistEntity>)

    private fun evaluate(rules: SmartRules, i: Inputs): List<Track> {
        val now = System.currentTimeMillis() / 1000
        val matched = i.tracks.filter { rules.matches(it, it.id in i.favs, i.plays[it.id] ?: 0, now) }
        return if (rules.limit > 0) matched.sortedByDescending { it.dateAddedSec }.take(rules.limit) else matched
    }

    fun observeSummaries(): Flow<List<PlaylistSummary>> = combine(inputs) { arr ->
        val i = arr[0]
        i.smarts.map { s ->
            val tracks = evaluate(SmartRulesJson.fromJson(s.rulesJson), i)
            PlaylistSummary(s.id, s.name, tracks.size, tracks.sumOf { it.durationMs }, tracks.firstOrNull()?.id)
        }
    }

    /** Name + rules + matching tracks for one smart playlist; null if it no longer exists. */
    fun observeDetail(id: Long): Flow<SmartDetail?> = combine(inputs) { arr ->
        val i = arr[0]
        i.smarts.firstOrNull { it.id == id }?.let { s ->
            val rules = SmartRulesJson.fromJson(s.rulesJson)
            SmartDetail(SmartPlaylistInfo(s.id, s.name, rules), evaluate(rules, i))
        }
    }

    suspend fun create(name: String, rules: SmartRules): Long =
        dao.insert(SmartPlaylistEntity(name = name.trim(), rulesJson = SmartRulesJson.toJson(rules), createdAt = System.currentTimeMillis()))

    suspend fun update(id: Long, name: String, rules: SmartRules) {
        val existing = dao.getAll().firstOrNull { it.id == id } ?: return
        dao.upsert(existing.copy(name = name.trim(), rulesJson = SmartRulesJson.toJson(rules)))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

data class SmartDetail(val info: SmartPlaylistInfo, val tracks: List<Track>)
