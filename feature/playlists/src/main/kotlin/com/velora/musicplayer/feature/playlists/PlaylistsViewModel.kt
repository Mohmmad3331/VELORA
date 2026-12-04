package com.velora.musicplayer.feature.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.data.FavoritesRepository
import com.velora.musicplayer.core.data.PlaylistRepository
import com.velora.musicplayer.core.data.SmartDetail
import com.velora.musicplayer.core.data.SmartPlaylistRepository
import com.velora.musicplayer.core.common.SmartRules
import com.velora.musicplayer.core.data.StatsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaylistsViewModel(
    private val playlists: PlaylistRepository,
    favorites: FavoritesRepository,
    stats: StatsRepository,
    private val smart: SmartPlaylistRepository,
) : ViewModel() {
    val smartSummaries: StateFlow<List<PlaylistSummary>> = smart.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    suspend fun smartRules(id: Long): SmartRules? = smart.observeDetail(id).first()?.info?.rules
    fun createSmart(name: String, rules: SmartRules) { viewModelScope.launch { smart.create(name, rules) } }
    fun updateSmart(id: Long, name: String, rules: SmartRules) { viewModelScope.launch { smart.update(id, name, rules) } }
    fun deleteSmart(id: Long) { viewModelScope.launch { smart.delete(id) } }

    val summaries: StateFlow<List<PlaylistSummary>?> = playlists.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val favoritesCount: StateFlow<Int> = favorites.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val recentCount: StateFlow<Int> = stats.observeRecentlyPlayedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun create(name: String) { viewModelScope.launch { playlists.create(name) } }
    fun rename(id: Long, name: String) { viewModelScope.launch { playlists.rename(id, name) } }
    fun delete(id: Long) { viewModelScope.launch { playlists.delete(id) } }
}

class PlaylistDetailViewModel(
    private val playlists: PlaylistRepository,
    val playlistId: Long,
) : ViewModel() {
    val name: StateFlow<String?> = playlists.observeName(playlistId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val tracks: StateFlow<List<Track>?> = playlists.observeTracks(playlistId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun remove(trackId: Long) { viewModelScope.launch { playlists.removeTrack(playlistId, trackId) } }
    fun reorder(ids: List<Long>) { viewModelScope.launch { playlists.reorder(playlistId, ids) } }
    fun setCover(trackId: Long?) { viewModelScope.launch { playlists.setCover(playlistId, trackId) } }
}

class SmartDetailViewModel(private val smart: SmartPlaylistRepository, val id: Long) : ViewModel() {
    val detail: StateFlow<SmartDetail?> = smart.observeDetail(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
