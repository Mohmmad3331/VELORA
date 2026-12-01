package com.velora.musicplayer.feature.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.data.FavoritesRepository
import com.velora.musicplayer.core.data.PlaylistRepository
import com.velora.musicplayer.core.data.StatsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaylistsViewModel(
    private val playlists: PlaylistRepository,
    favorites: FavoritesRepository,
    stats: StatsRepository,
) : ViewModel() {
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
}
