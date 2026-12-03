package com.velora.musicplayer.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.core.common.AlbumSummary
import com.velora.musicplayer.core.common.ArtistSummary
import com.velora.musicplayer.core.common.FolderSummary
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.SongSort
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.data.LibraryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class LibraryTab { Songs, Albums, Artists, Folders }
enum class DurationFilter { All, Short, Medium, Long }

/** Null lists mean "still loading". */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val library: LibraryRepository) : ViewModel() {
    val sort = MutableStateFlow(SongSort.Title)
    val tab = MutableStateFlow(LibraryTab.Songs)

    val descending = MutableStateFlow(false)
    val grid = MutableStateFlow(false)
    val filterText = MutableStateFlow("")
    val durationFilter = MutableStateFlow(DurationFilter.All)

    /** Sorted by the repository, then reversed / filtered here. Null = still loading. */
    val songs: StateFlow<List<Track>?> = combine(
        sort.flatMapLatest { library.observeSongs(it) }, descending, filterText, durationFilter,
    ) { list, desc, text, dur ->
        val q = text.trim()
        list.asSequence()
            .filter { q.isEmpty() || it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
            .filter {
                when (dur) {
                    DurationFilter.All -> true
                    DurationFilter.Short -> it.durationMs < 3 * 60_000L
                    DurationFilter.Medium -> it.durationMs in (3 * 60_000L)..(6 * 60_000L)
                    DurationFilter.Long -> it.durationMs > 6 * 60_000L
                }
            }
            .toList()
            .let { if (desc) it.asReversed() else it }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Unfiltered song count for the tab tile. */
    val totalSongs: StateFlow<Int?> = library.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val albums: StateFlow<List<AlbumSummary>?> = library.observeAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val artists: StateFlow<List<ArtistSummary>?> = library.observeArtists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val folders: StateFlow<List<FolderSummary>?> = library.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val scanState: StateFlow<ScanState> = library.scanState

    fun setSort(value: SongSort) { sort.value = value }
    fun setTab(value: LibraryTab) { tab.value = value }
    fun toggleDescending() { descending.value = !descending.value }
    fun toggleGrid() { grid.value = !grid.value }
    fun setFilterText(value: String) { filterText.value = value }
    fun setDurationFilter(value: DurationFilter) { durationFilter.value = value }
}

/** Backs the album / artist / folder / favorites / recent / most-played detail screens. */
class CollectionViewModel(
    library: LibraryRepository,
    kind: String,
    val arg: String,
) : ViewModel() {
    val tracks: StateFlow<List<Track>?> = library.observeCollection(kind, arg)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
