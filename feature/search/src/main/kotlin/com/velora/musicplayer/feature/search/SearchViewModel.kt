package com.velora.musicplayer.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.api.onlinemusic.OnlineArtist
import com.velora.musicplayer.api.onlinemusic.OnlineMusicSearch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.velora.musicplayer.core.common.OnlineTrack
import kotlinx.coroutines.flow.flow
import com.velora.musicplayer.core.common.AlbumSummary
import com.velora.musicplayer.core.common.ArtistSummary
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.data.LibraryRepository
import com.velora.musicplayer.core.data.StatsRepository
import com.velora.musicplayer.core.datastore.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchResults(
    val songs: List<Track> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
) {
    val isEmpty: Boolean get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty()
}

sealed interface DiscographyState {
    data object Loading : DiscographyState
    data class Ready(val tracks: List<OnlineTrack>) : DiscographyState
}

sealed interface OnlineState {
    data object Idle : OnlineState
    data object Loading : OnlineState
    data class Done(val tracks: List<OnlineTrack>, val failed: List<String>, val offline: Boolean, val artists: List<OnlineArtist> = emptyList()) : OnlineState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    stats: StatsRepository,
    private val onlineSearch: OnlineMusicSearch,
) : ViewModel() {
    val query = MutableStateFlow("")

    /** Local-only search; no online source is configured. */
    val results: StateFlow<SearchResults> = query
        .debounce(200)
        .flatMapLatest { q ->
            val text = q.trim()
            if (text.isEmpty()) flowOf(SearchResults())
            else combine(library.searchTracks(text), library.searchAlbums(text), library.searchArtists(text)) { s, al, ar ->
                SearchResults(s, al, ar)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    /** Online catalogues (Audius, Deezer, iTunes); only the typed text leaves the device. */
    val online: StateFlow<OnlineState> = query
        .debounce(600)
        .flatMapLatest { q ->
            flow {
                val text = q.trim()
                if (text.length < 2) { emit(OnlineState.Idle); return@flow }
                emit(OnlineState.Loading)
                val (r, artists) = coroutineScope {
                    val songs = async { onlineSearch.search(text) }
                    val people = async { runCatching { onlineSearch.searchArtists(text) }.getOrDefault(emptyList()) }
                    songs.await() to people.await()
                }
                emit(OnlineState.Done(r.tracks, r.failedSources, r.offline, artists))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnlineState.Idle)

    val history: StateFlow<List<String>> = settings.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Idle-state suggestions: all derived from the user's own library and listening history.
    val topArtists: StateFlow<List<ArtistSummary>> = library.observeArtists()
        .map { list -> list.filter { it.name != com.velora.musicplayer.core.common.UNKNOWN }.sortedByDescending { it.trackCount }.take(8) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val mostPlayed: StateFlow<List<Track>> = stats.observeMostPlayed(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentlyAdded: StateFlow<List<Track>> = library.observeRecentlyAdded(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Open artist page (Spotify-style discography, newest first). */
    val openArtist = MutableStateFlow<OnlineArtist?>(null)
    val discography = MutableStateFlow<DiscographyState>(DiscographyState.Loading)
    private var discographyJob: kotlinx.coroutines.Job? = null

    fun openArtist(artist: OnlineArtist) {
        openArtist.value = artist
        discography.value = DiscographyState.Loading
        discographyJob?.cancel()
        discographyJob = viewModelScope.launch {
            discography.value = try { DiscographyState.Ready(onlineSearch.artistTracks(artist)) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { DiscographyState.Ready(emptyList()) }
        }
    }

    fun closeArtist() { discographyJob?.cancel(); openArtist.value = null }

    fun setQuery(value: String) { query.value = value }
    fun remember(value: String) { viewModelScope.launch { settings.addSearchHistory(value) } }
    fun clearHistory() { viewModelScope.launch { settings.clearSearchHistory() } }
}
