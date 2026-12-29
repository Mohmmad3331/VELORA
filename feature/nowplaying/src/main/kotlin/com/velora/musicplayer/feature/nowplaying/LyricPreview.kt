package com.velora.musicplayer.feature.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.common.ParsedLyrics
import com.velora.musicplayer.core.data.LyricsRepository
import com.velora.musicplayer.core.data.OnlineLyricsService
import com.velora.musicplayer.core.playback.PlayerController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/** Lyrics of a track plus the user's sync offset, from the device or (not yet saved) from the online cache. */
private data class TimedLyrics(val parsed: ParsedLyrics, val offsetMs: Long)

private fun timedLyrics(trackId: Long?, local: LyricsRepository, online: OnlineLyricsService): Flow<TimedLyrics?> =
    if (trackId == null) flowOf(null)
    else combine(local.observe(trackId), online.observeOnline(trackId)) { saved, remote ->
        when {
            saved != null -> TimedLyrics(saved.parsed, saved.offsetMs)
            remote != null -> TimedLyrics(LrcParser.parse(remote.displayText.orEmpty()), 0L)
            else -> null
        }
    }

/**
 * The line being sung (and the next one) under the cover on the Now Playing screen. Takes no space when the song
 * has no synced lyrics. Tap opens the full lyrics.
 */
@Composable
internal fun LyricPreview(
    player: PlayerController,
    trackId: Long?,
    lyrics: LyricsRepository,
    onlineLyrics: OnlineLyricsService,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val data by remember(trackId) { timedLyrics(trackId, lyrics, onlineLyrics) }.collectAsStateWithLifecycle(null)
    val current = data
    if (current == null || !current.parsed.synced || current.parsed.lines.isEmpty()) return
    val lines = current.parsed.lines
    val position by player.position.collectAsStateWithLifecycle()
    val active by remember(lines, current.offsetMs) {
        derivedStateOf { LrcParser.activeIndex(lines, position + current.offsetMs) }
    }
    Column(
        modifier.fillMaxWidth().height(72.dp).clickable(onClick = onOpen).padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Crossfade(targetState = active, label = "lyric-line") { index ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    lines.getOrNull(index)?.text?.ifBlank { "♪" } ?: "♪",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    lines.getOrNull(index + 1)?.text.orEmpty(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
