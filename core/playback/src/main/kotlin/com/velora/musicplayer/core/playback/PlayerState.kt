package com.velora.musicplayer.core.playback

data class QueueEntry(val trackId: Long, val title: String, val artist: String)

data class PlayerState(
    val connected: Boolean = false,
    val currentTrackId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    /** One of androidx.media3.common.Player.REPEAT_MODE_*. */
    val repeatMode: Int = 0,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = 0,
    val sleepRemainingMs: Long? = null,
    val sleepAtEndOfTrack: Boolean = false,
) {
    val hasMedia: Boolean get() = currentTrackId != null
}

sealed interface PlayerEvent {
    data class PlaybackFailed(val title: String) : PlayerEvent
}
