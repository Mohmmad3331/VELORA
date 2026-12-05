package com.velora.musicplayer.core.ui

import android.content.Context
import android.widget.Toast
import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.data.FavoritesRepository
import com.velora.musicplayer.core.data.PlaylistRepository
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shared user actions on tracks (play, queue, favorites, playlists), used by every screen. */
class TrackActions(
    context: Context,
    val player: PlayerController,
    private val favorites: FavoritesRepository,
    private val playlistRepository: PlaylistRepository,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext

    val favoriteIds: StateFlow<Set<Long>> =
        favorites.observeIds().stateIn(scope, SharingStarted.Eagerly, emptySet())
    val playlists: StateFlow<List<PlaylistSummary>> =
        playlistRepository.observeSummaries().stateIn(scope, SharingStarted.Eagerly, emptyList())
    val currentTrackId: StateFlow<Long?> =
        player.state.map { it.currentTrackId }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    fun play(tracks: List<Track>, index: Int) = player.playTracks(tracks, index)
    fun shuffle(tracks: List<Track>) = player.shuffleAll(tracks)

    fun playNext(track: Track) {
        player.playNext(track)
        toast(appContext.getString(R.string.toast_play_next))
    }

    fun addToQueue(track: Track) {
        player.addToQueue(track)
        toast(appContext.getString(R.string.toast_added_queue))
    }

    fun toggleFavorite(trackId: Long) {
        if (trackId < 0) return // online songs aren't part of the library
        scope.launch { favorites.toggle(trackId) }
    }

    fun addToPlaylist(playlist: PlaylistSummary, track: Track) {
        scope.launch {
            playlistRepository.addTrack(playlist.id, track.id)
            toast(appContext.getString(R.string.toast_added_playlist, playlist.name))
        }
    }

    fun createPlaylistAndAdd(name: String, track: Track?) {
        scope.launch {
            val id = playlistRepository.create(name)
            if (track != null) {
                playlistRepository.addTrack(id, track.id)
                toast(appContext.getString(R.string.toast_added_playlist, name.trim()))
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
}
