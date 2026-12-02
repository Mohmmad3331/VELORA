package com.velora.musicplayer.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.SongSort
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.data.FavoritesRepository
import com.velora.musicplayer.core.common.Recommendation
import com.velora.musicplayer.core.data.LibraryRepository
import com.velora.musicplayer.core.data.MusicDnaRepository
import com.velora.musicplayer.core.data.StatsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    /** -1 while the first database read is pending. */
    val trackCount: Int = -1,
    val recentlyAdded: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val mostPlayed: List<Track> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val scanState: ScanState = ScanState.Idle,
)

private data class HomeLists(
    val added: List<Track>,
    val played: List<Track>,
    val most: List<Track>,
    val favorites: List<Track>,
)

class HomeViewModel(
    private val library: LibraryRepository,
    stats: StatsRepository,
    favorites: FavoritesRepository,
    dna: MusicDnaRepository,
) : ViewModel() {
    /** Empty until there is enough listening history; computed on-device only. */
    val recommendations: StateFlow<List<Recommendation>> = dna.observe()
        .map { if (it.enoughData) it.recommendations.take(5) else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())


    private val lists = combine(
        library.observeRecentlyAdded(12),
        stats.observeRecentlyPlayed(12),
        stats.observeMostPlayed(5),
        favorites.observeTracks().map { it.take(12) },
    ) { a, p, m, f -> HomeLists(a, p, m, f) }

    val uiState: StateFlow<HomeUiState> = combine(lists, library.observeCount(), library.scanState) { l, count, scan ->
        HomeUiState(count, l.added, l.played, l.most, l.favorites, scan)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Full library in title order, used for "Shuffle all". Read on demand. */
    suspend fun allSongs(): List<Track> = library.observeSongs(SongSort.Title).first()
}
