package com.velora.musicplayer.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.designsystem.frostedBar
import com.velora.musicplayer.core.playback.PlayerController

private fun fade(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The player that sits right above the dock. It starts as a glass card (cover, title, transport). Tap the
 * card and it pulls together like a drop, falls onto the bulge of the dock and becomes a turning record;
 * tap the record to open the gramophone page, or tap the dock handle to let the card grow back.
 */
@Composable
fun DockPlayer(
    player: PlayerController,
    collapsed: Boolean,
    onCardClick: () -> Unit,
    onRecordClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by player.state.collectAsStateWithLifecycle()
    if (!state.hasMedia) return
    val position by player.position.collectAsStateWithLifecycle()
    val progress = if (state.durationMs > 0) (position.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    val angle = rememberRecordAngle(state.isPlaying)
    // A bouncy spring gives the drop its wobble when it lands.
    val p by animateFloatAsState(if (collapsed) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 240f), label = "dropMorph")
    val recordSize = 216.dp
    val cardHeight = 68.dp
    val label = stringResource(R.string.now_playing)

    val pc = p.coerceIn(0f, 1f)
    // Only the upper half of the record shows: its centre sits on the dock's top edge, the dock covers the rest.
    // The layout reports a shorter height so the lower half does not reserve space.
    val hiddenDp = recordSize / 2 + 26.dp
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .layout { m, c ->
                val pl = m.measure(c)
                val cut = (hiddenDp.toPx() * pc).roundToInt().coerceAtMost(pl.height)
                layout(pl.width, pl.height - cut) { pl.place(0, 0) }
            }
            .padding(top = 6.dp, bottom = lerp(6.dp, 0.dp, pc)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val w = lerp(maxWidth - 24.dp, recordSize, p).coerceAtLeast(recordSize * 0.7f)
        val h = lerp(cardHeight, recordSize, p).coerceAtLeast(recordSize * 0.7f)
        val shape = RoundedCornerShape(lerp(22.dp, recordSize / 2, p.coerceIn(0f, 1f)))
        Box(
            Modifier
                .size(w, h)
                .clickable(onClick = if (collapsed) onRecordClick else onCardClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            // Glass body: it melts away as the record appears.
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = 1f - fade(p, 0.35f, 0.8f) }
                    .frostedBar(shape)
                    .clip(shape),
            )
            // Card content: fades out while the card gathers.
            Column(
                Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fade(p, 0f, 0.4f) },
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                Row(Modifier.padding(horizontal = 10.dp).weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(state.currentTrackId, state.album, Modifier.size(44.dp), cornerRadius = 10.dp, sizePx = 128)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(state.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(displayArtist(state.artist.ifBlank { com.velora.musicplayer.core.common.UNKNOWN }), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
            // The record: grows out of the drop.
            val rs = fade(p, 0.45f, 1f)
            if (rs > 0f) VinylRecord(
                state.currentTrackId, state.album, angle,
                Modifier.size(recordSize).graphicsLayer { alpha = rs; scaleX = 0.6f + 0.4f * rs; scaleY = 0.6f + 0.4f * rs }
                    .shadow(10.dp, CircleShape).clip(CircleShape),
                artSizePx = 400, labelFraction = 0.58f,
            )
        }
    }
}
