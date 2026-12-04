package com.velora.musicplayer.core.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.designsystem.glass
import com.velora.musicplayer.core.designsystem.frostedBar
import com.velora.musicplayer.core.playback.PlayerController

/** Persistent mini player. Renders nothing while the queue is empty. */
@Composable
fun MiniPlayer(player: PlayerController, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val state by player.state.collectAsStateWithLifecycle()
    if (!state.hasMedia) return
    val position by player.position.collectAsStateWithLifecycle()
    val progress = if (state.durationMs > 0) (position.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .frostedBar(RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(state.currentTrackId, state.album, Modifier.size(44.dp), cornerRadius = 10.dp, sizePx = 128)
            Spacer(Modifier.width(11.dp))
            androidx.compose.animation.AnimatedContent(
                targetState = state.title to state.artist,
                modifier = Modifier.weight(1f),
                transitionSpec = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                label = "miniTrack",
            ) { (title, artist) ->
                Column {
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(displayArtist(artist.ifBlank { com.velora.musicplayer.core.common.UNKNOWN }), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Transport icons keep their left/right meaning in RTL.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                IconButton(onClick = { player.previous() }) {
                    Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = { player.togglePlayPause() }) {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(onClick = { player.next() }) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 7.dp).height(2.dp).clip(RoundedCornerShape(1.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f),
        )
    }
}
