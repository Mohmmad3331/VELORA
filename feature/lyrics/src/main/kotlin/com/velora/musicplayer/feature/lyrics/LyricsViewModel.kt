package com.velora.musicplayer.feature.lyrics

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.core.data.LyricsData
import com.velora.musicplayer.core.data.LyricsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LyricsUi {
    data object Loading : LyricsUi
    data object None : LyricsUi
    data class Has(val data: LyricsData) : LyricsUi
}

class LyricsViewModel(
    private val repository: LyricsRepository,
    private val trackId: Long,
) : ViewModel() {
    val state: StateFlow<LyricsUi> = repository.observe(trackId)
        .map { local -> if (local != null) LyricsUi.Has(local) else LyricsUi.None }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LyricsUi.Loading)

    private val _importFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val importFailed: SharedFlow<Unit> = _importFailed

    fun save(text: String) { viewModelScope.launch { repository.save(trackId, text) } }
    fun delete() { viewModelScope.launch { repository.delete(trackId) } }
    fun setOffset(ms: Long) { viewModelScope.launch { repository.setOffset(trackId, ms) } }
    fun import(uri: Uri) { viewModelScope.launch { if (!repository.importFrom(trackId, uri)) _importFailed.tryEmit(Unit) } }
}
