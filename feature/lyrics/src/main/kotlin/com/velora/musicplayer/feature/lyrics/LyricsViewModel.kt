package com.velora.musicplayer.feature.lyrics

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.api.lyrics.LyricsResult
import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.data.LyricsData
import com.velora.musicplayer.core.data.LyricsRepository
import com.velora.musicplayer.core.data.OnlineLyricsService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LyricsUi {
    data object Loading : LyricsUi
    data object None : LyricsUi
    /** [online] = shown from LRCLIB and not yet saved on this device. */
    data class Has(val data: LyricsData, val online: Boolean = false) : LyricsUi
}

enum class OnlineStatus { Idle, Searching, NotFound, Offline, Busy, Error }

class LyricsViewModel(
    private val repository: LyricsRepository,
    private val online: OnlineLyricsService,
    private val trackId: Long,
) : ViewModel() {
    private val status = MutableStateFlow(OnlineStatus.Idle)
    val onlineStatus: StateFlow<OnlineStatus> = status

    val state: StateFlow<LyricsUi> = combine(repository.observe(trackId), online.observeOnline(trackId)) { local, remote ->
        when {
            local != null -> LyricsUi.Has(local)
            remote != null -> {
                val text = remote.displayText.orEmpty()
                LyricsUi.Has(LyricsData(text, 0L, LrcParser.parse(text)), online = true)
            }
            else -> LyricsUi.None
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LyricsUi.Loading)

    private val _importFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val importFailed: SharedFlow<Unit> = _importFailed
    private val _savedOffline = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val savedOffline: SharedFlow<Unit> = _savedOffline

    init {
        // Nothing local and nothing cached yet -> look it up (cache is checked first, so this is cheap).
        viewModelScope.launch {
            if (repository.observe(trackId).first() == null && online.enabled.first()) search(force = false)
        }
    }

    fun search(force: Boolean = true, title: String? = null, artist: String? = null) {
        viewModelScope.launch {
            status.value = OnlineStatus.Searching
            status.value = when (online.fetch(trackId, force, title, artist)) {
                is LyricsResult.Found -> OnlineStatus.Idle
                LyricsResult.NotFound -> OnlineStatus.NotFound
                LyricsResult.Offline -> OnlineStatus.Offline
                is LyricsResult.RateLimited -> OnlineStatus.Busy
                is LyricsResult.Error -> OnlineStatus.Error
            }
        }
    }

    fun saveOffline() {
        viewModelScope.launch { if (online.saveOffline(trackId)) _savedOffline.tryEmit(Unit) }
    }

    fun save(text: String) { viewModelScope.launch { repository.save(trackId, text) } }
    fun delete() { viewModelScope.launch { repository.delete(trackId) } }
    fun setOffset(ms: Long) {
        viewModelScope.launch {
            // Online lyrics have no stored offset: keep them on the device first, then adjust.
            if ((state.value as? LyricsUi.Has)?.online == true) online.saveOffline(trackId)
            repository.setOffset(trackId, ms)
        }
    }
    fun import(uri: Uri) { viewModelScope.launch { if (!repository.importFrom(trackId, uri)) _importFailed.tryEmit(Unit) } }
}
