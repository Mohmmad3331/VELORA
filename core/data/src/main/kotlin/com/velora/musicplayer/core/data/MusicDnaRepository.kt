package com.velora.musicplayer.core.data

import com.velora.musicplayer.core.common.MusicDna
import com.velora.musicplayer.core.common.NameCount
import com.velora.musicplayer.core.common.Recommendation
import com.velora.musicplayer.core.common.UNKNOWN
import com.velora.musicplayer.core.database.VeloraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** On-device taste profile and recommendations from local listening stats. Nothing leaves the device. */
class MusicDnaRepository(private val database: VeloraDatabase) {
    fun observe(): Flow<MusicDna> = combine(
        database.trackDao().observeByTitle(),
        database.insightsDao().observeStats(),
        database.favoriteDao().observeIds(),
    ) { entities, stats, favs ->
        val tracks = entities.map { it.toTrack() }
        val plays = stats.filter { it.playCount > 0 }.associate { it.trackId to it.playCount }
        val byId = tracks.associateBy { it.id }
        val played = plays.filterKeys { it in byId }
        val total = played.values.sum()

        fun top(keyOf: (com.velora.musicplayer.core.common.Track) -> String) = played.entries
            .groupBy({ keyOf(byId.getValue(it.key)) }, { it.value })
            .filterKeys { it != UNKNOWN && it.isNotBlank() }
            .map { NameCount(it.key, it.value.sum()) }
            .sortedByDescending { it.count }
            .take(5)

        val topArtists = top { it.artist }
        val topAlbums = top { it.album }
        val minutes = played.entries.sumOf { it.value * (byId.getValue(it.key).durationMs / 60_000L) }

        val recs = if (total >= MusicDna.MIN_PLAYS_FOR_DNA) {
            topArtists.take(3).flatMap { artist ->
                tracks.filter { it.artist == artist.name && (plays[it.id] ?: 0) <= 1 }
                    .sortedByDescending { it.dateAddedSec }
                    .take(5)
                    .map { Recommendation(it, artist.name) }
            }.distinctBy { it.track.id }.take(12)
        } else emptyList()

        MusicDna(total, played.size, favs.count { it in byId }, minutes, topArtists, topAlbums, recs)
    }.flowOn(Dispatchers.Default)
}
