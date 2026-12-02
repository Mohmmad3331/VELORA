package com.velora.musicplayer.core.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.velora.musicplayer.core.common.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * App-side handle to the playback service. All calls must come from the main thread.
 * Commands issued before the service connection is ready are queued and replayed.
 */
class PlayerController(context: Context, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _position = MutableStateFlow(0L)
    /** Current position in ms; updated ~2x/second while playing. */
    val position: StateFlow<Long> = _position.asStateFlow()

    private val _events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PlayerEvent> = _events.asSharedFlow()

    /** Called when a track starts while the user is playing (used for listening stats). */
    var onTrackStarted: ((Long) -> Unit)? = null

    private var ticker: Job? = null
    private var sleepJob: Job? = null
    private var sleepAtEnd = false

    fun connect() {
        if (future != null) return
        val token = SessionToken(appContext, ComponentName(appContext, VeloraPlaybackService::class.java))
        val f = MediaController.Builder(appContext, token).buildAsync()
        future = f
        f.addListener({
            try {
                val c = f.get()
                controller = c
                c.addListener(listener)
                publishAll(c)
                while (pending.isNotEmpty()) pending.removeFirst().invoke(c)
            } catch (e: Exception) {
                future = null // allow a later retry
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun release() {
        ticker?.cancel()
        sleepJob?.cancel()
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        controller = null
        future = null
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else {
            pending.addLast(block)
            connect()
        }
    }

    // ---- commands ----
    fun playTracks(tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        scope.launch {
            val items = withContext(Dispatchers.Default) { tracks.map { it.toMediaItem() } }
            withController { c ->
                c.shuffleModeEnabled = shuffle
                c.setMediaItems(items, startIndex.coerceIn(0, items.lastIndex), 0L)
                c.prepare()
                c.play()
            }
        }
    }

    fun shuffleAll(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        playTracks(tracks, Random.nextInt(tracks.size), shuffle = true)
    }

    fun togglePlayPause() = withController { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(positionMs: Long) = withController {
        it.seekTo(positionMs)
        _position.value = positionMs
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playNext(track: Track) {
        val item = track.toMediaItem()
        withController { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItem(item); c.prepare(); c.play()
            } else c.addMediaItem(c.currentMediaItemIndex + 1, item)
        }
    }

    fun addToQueue(track: Track) {
        val item = track.toMediaItem()
        withController { c ->
            if (c.mediaItemCount == 0) {
                c.setMediaItem(item); c.prepare(); c.play()
            } else c.addMediaItem(item)
        }
    }

    fun skipToQueueItem(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) {
            it.seekToDefaultPosition(index)
            it.prepare()
            it.play()
        }
    }

    fun removeFromQueue(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }

    fun moveQueueItem(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount && from != to) it.moveMediaItem(from, to)
    }

    fun clearQueue() = withController {
        it.stop()
        it.clearMediaItems()
    }

    /** Loads a queue without starting playback (used to restore the last session). */
    fun restoreQueue(tracks: List<Track>, index: Int, positionMs: Long) {
        if (tracks.isEmpty()) return
        scope.launch {
            val items = withContext(Dispatchers.Default) { tracks.map { it.toMediaItem() } }
            withController { c ->
                if (c.mediaItemCount == 0) {
                    c.setMediaItems(items, index.coerceIn(0, items.lastIndex), positionMs)
                    c.prepare()
                }
            }
        }
    }

    fun queueIsEmpty(): Boolean = (controller?.mediaItemCount ?: 0) == 0

    // ---- sleep timer ----
    fun startSleepTimer(minutes: Int) {
        cancelSleepTimer()
        val endAt = SystemClock.elapsedRealtime() + minutes * 60_000L
        sleepJob = scope.launch {
            while (isActive) {
                val left = endAt - SystemClock.elapsedRealtime()
                if (left <= 0) break
                _state.update { it.copy(sleepRemainingMs = left) }
                delay(1_000)
            }
            fadeOutAndPause()
            _state.update { it.copy(sleepRemainingMs = null) }
        }
    }

    fun sleepAtEndOfTrack() {
        cancelSleepTimer()
        sleepAtEnd = true
        _state.update { it.copy(sleepAtEndOfTrack = true) }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        sleepAtEnd = false
        _state.update { it.copy(sleepRemainingMs = null, sleepAtEndOfTrack = false) }
    }

    private suspend fun fadeOutAndPause() {
        val c = controller ?: return
        val canFade = c.isCommandAvailable(Player.COMMAND_SET_VOLUME)
        if (canFade) {
            for (step in 10 downTo 0) {
                c.volume = step / 10f
                delay(250)
            }
        }
        c.pause()
        if (canFade) c.volume = 1f
    }

    // ---- state publishing ----
    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            controller?.let { publishBasic(it) }
            ticker?.cancel()
            val c = controller
            if (isPlaying && c != null) {
                ticker = scope.launch {
                    while (isActive) {
                        _position.value = c.currentPosition.coerceAtLeast(0L)
                        delay(400)
                    }
                }
            } else if (c != null) _position.value = c.currentPosition.coerceAtLeast(0L)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            controller?.let { publishBasic(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val c = controller ?: return
            publishBasic(c)
            _position.value = c.currentPosition.coerceAtLeast(0L)
            if (mediaItem != null && c.playWhenReady) {
                mediaItem.mediaId.toLongOrNull()?.let { onTrackStarted?.invoke(it) }
            }
            if (sleepAtEnd && (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
            ) {
                c.pause()
                cancelSleepTimer()
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            controller?.let { publishQueue(it); publishBasic(it) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            controller?.let { publishBasic(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            controller?.let { publishBasic(it) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val c = controller ?: return
            _events.tryEmit(PlayerEvent.PlaybackFailed(c.mediaMetadata.title?.toString().orEmpty()))
            if (c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
                c.prepare()
                c.play()
            }
        }
    }

    private fun publishAll(c: MediaController) {
        publishQueue(c)
        publishBasic(c)
        _position.value = c.currentPosition.coerceAtLeast(0L)
        if (c.isPlaying) listener.onIsPlayingChanged(true)
    }

    private fun publishBasic(c: MediaController) {
        val item = c.currentMediaItem
        val md = item?.mediaMetadata
        val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: md?.durationMs ?: 0L
        _state.update {
            it.copy(
                connected = true,
                currentTrackId = item?.mediaId?.toLongOrNull(),
                title = md?.title?.toString().orEmpty(),
                artist = md?.artist?.toString().orEmpty(),
                album = md?.albumTitle?.toString().orEmpty(),
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                durationMs = duration,
                shuffle = c.shuffleModeEnabled,
                repeatMode = c.repeatMode,
                currentIndex = c.currentMediaItemIndex,
            )
        }
    }

    private fun publishQueue(c: MediaController) {
        val entries = ArrayList<QueueEntry>(c.mediaItemCount)
        for (i in 0 until c.mediaItemCount) {
            val item = c.getMediaItemAt(i)
            val id = item.mediaId.toLongOrNull() ?: continue
            entries += QueueEntry(id, item.mediaMetadata.title?.toString().orEmpty(), item.mediaMetadata.artist?.toString().orEmpty())
        }
        _state.update { it.copy(queue = entries) }
    }
}
