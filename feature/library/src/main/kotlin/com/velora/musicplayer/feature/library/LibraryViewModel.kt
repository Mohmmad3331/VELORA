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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class LibraryTab { Songs, Albums, Artists, Folders }

/** Null lists mean "still loading". */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val library: LibraryRepository) : ViewModel() {
    val sort = MutableStateFlow(SongSort.Title)
    val tab = MutableStateFlow(LibraryTab.Songs)

    val songs: StateFlow<List<Track>?> = sort.flatMapLatest { library.observeSongs(it) }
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
