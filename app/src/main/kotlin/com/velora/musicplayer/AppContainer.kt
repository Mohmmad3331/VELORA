package com.velora.musicplayer

import android.content.Context
import com.velora.musicplayer.core.common.ArtworkSource
import com.velora.musicplayer.core.data.BackupRepository
import com.velora.musicplayer.core.data.FavoritesRepository
import com.velora.musicplayer.core.data.LyricsRepository
import com.velora.musicplayer.core.data.MusicDnaRepository
import com.velora.musicplayer.core.data.SmartPlaylistRepository
import com.velora.musicplayer.core.playback.AudioEffectsHub
import com.velora.musicplayer.core.playback.EffectSettings
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import com.velora.musicplayer.core.data.LibraryRepository
import com.velora.musicplayer.core.data.MediaChangeWatcher
import com.velora.musicplayer.core.data.PlaylistRepository
import com.velora.musicplayer.core.data.StatsRepository
import com.velora.musicplayer.core.database.VeloraDatabase
import com.velora.musicplayer.core.datastore.SettingsRepository
import kotlinx.coroutines.flow.map
import com.velora.musicplayer.core.media.MediaPermissions
import com.velora.musicplayer.core.media.MediaStoreArtworkSource
import com.velora.musicplayer.core.media.MediaStoreScanner
import com.velora.musicplayer.core.playback.PlayerController
import com.velora.musicplayer.core.ui.TrackActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency container. Chosen over Hilt on purpose: the graph is small, it avoids
 * annotation-processing build risk, and every module stays free of DI-framework coupling.
 * Swap for Hilt later by providing these same instances from modules.
 */
class AppContainer(private val context: Context) {
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: VeloraDatabase = VeloraDatabase.create(context)
    val settings = SettingsRepository(context)
    val artwork: ArtworkSource = MediaStoreArtworkSource(context)
    val onlineMusic = com.velora.musicplayer.api.onlinemusic.OnlineMusicSearch()

    val favorites = FavoritesRepository(database)
    val stats = StatsRepository(database, settings)
    val playlists = PlaylistRepository(database)
    val library = LibraryRepository(database, MediaStoreScanner(context), settings, ioScope, favorites, stats)

    val lyrics = LyricsRepository(context, database)
    val lyricsGenerator = com.velora.musicplayer.core.lyricsai.LyricsGenerator(
        context, lyrics,
        settings.cloudAsr.map { c -> c?.let { com.velora.musicplayer.core.lyricsai.CloudConfig(it.apiKey, it.baseUrl, it.model) } },
    )
    val onlineLyrics = com.velora.musicplayer.core.data.OnlineLyricsService(database, lyrics, settings, ioScope)
    val smartPlaylists = SmartPlaylistRepository(database)
    val musicDna = MusicDnaRepository(database)
    val backup = BackupRepository(context, database, settings)

    val player = PlayerController(context, mainScope)
    val actions = TrackActions(context, player, favorites, playlists, mainScope)

    private val watcher = MediaChangeWatcher(context, mainScope) {
        if (MediaPermissions.hasAudioAccess(context)) library.startScan()
    }
    private val persistence = PlaybackPersistence(player, library, settings, mainScope)

    fun start() {
        player.onTrackStarted = { id -> ioScope.launchRecord { stats.recordPlay(id) } }
        player.connect()
        persistence.start()
        onlineLyrics.start()
        mainScope.launch {
            player.state.collect { com.velora.musicplayer.widget.PlayerWidget.refresh(context, it) }
        }
        mainScope.launch {
            EffectSettings.parse(settings.effects.first())?.let(AudioEffectsHub::load)
            AudioEffectsHub.settings.drop(1).collect { settings.saveEffects(it.serialize()) }
        }
    }

    /** Called by the UI whenever audio permission state is known. */
    fun onAudioAccessChanged(granted: Boolean) {
        if (granted) {
            watcher.start()
            library.startScan()
            onlineLyrics.kick()
        } else watcher.stop()
    }

    private fun CoroutineScope.launchRecord(block: suspend () -> Unit) {
        launch { block() }
    }
}
