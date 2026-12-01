package com.velora.musicplayer

import com.velora.musicplayer.core.data.LibraryRepository
import com.velora.musicplayer.core.datastore.SettingsRepository
import com.velora.musicplayer.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Saves the queue + position and restores them (paused) after the app process restarts. */
@OptIn(FlowPreview::class)
class PlaybackPersistence(
    private val player: PlayerController,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private var restoreDone = false

    fun start() {
        scope.launch {
            player.state.filter { it.connected }.first()
            restore()
            restoreDone = true
        }
        scope.launch {
            player.state
                .filter { restoreDone }
                .map { s -> s.queue.map { it.trackId } to s.currentIndex }
                .distinctUntilChanged()
                .debounce(800)
                .collect { (ids, index) -> settings.saveQueue(ids, index) }
        }
        scope.launch {
            player.state
                .filter { restoreDone }
                .map { it.isPlaying to it.currentTrackId }
                .distinctUntilChanged()
                .collect { settings.savePosition(player.position.value) }
        }
    }

    private suspend fun restore() {
        if (!player.queueIsEmpty()) return // service already holds a live queue
        val saved = settings.loadQueue() ?: return
        val tracks = library.getTracksByIds(saved.trackIds)
        if (tracks.isEmpty() || !player.queueIsEmpty()) return
        val currentId = saved.trackIds.getOrNull(saved.index)
        val index = tracks.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
        player.restoreQueue(tracks, index, if (index >= 0 && tracks[index].id == currentId) saved.positionMs else 0L)
    }
}
