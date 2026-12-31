package com.velora.musicplayer.feature.nowplaying

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.data.LyricsRepository
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.frostedBar
import com.velora.musicplayer.core.lyricsai.GenError
import com.velora.musicplayer.core.lyricsai.GenPhase
import com.velora.musicplayer.core.lyricsai.LyricsGenerator
import com.velora.musicplayer.core.playback.PlayerController
import kotlinx.coroutines.flow.first

private fun fade(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The cover with a small drop-shaped tab hanging from its bottom edge. Tap the tab and the cover pulls together
 * like a drop into the tab and the lyrics grow out of it, in the same place. A song without lyrics gets them made
 * by the downloaded on-device model.
 */
@Composable
internal fun CoverOrLyrics(
    player: PlayerController,
    generator: LyricsGenerator,
    lyrics: LyricsRepository,
    trackId: Long?,
    album: String,
    title: String,
    artist: String,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lp by animateFloatAsState(if (open) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 220f), label = "coverDrop")
    val bottomCenter = TransformOrigin(0.5f, 1f)
    Box(modifier.fillMaxWidth().aspectRatio(1f)) {
        if (lp < 0.98f) TrackArtwork(
            trackId, album,
            Modifier.fillMaxSize().graphicsLayer {
                transformOrigin = bottomCenter
                val s = (1f - lp).coerceAtLeast(0f)
                scaleX = s; scaleY = s
                alpha = 1f - fade(lp, 0.2f, 0.7f)
            },
            cornerRadius = 30.dp, sizePx = 720,
            contentDescription = stringResource(R.string.cd_artwork),
        )
        if (lp > 0.02f) LyricsPanel(
            player, generator, lyrics, trackId, title, artist, open,
            Modifier.fillMaxSize().graphicsLayer {
                transformOrigin = bottomCenter
                val s = lp.coerceAtLeast(0f)
                scaleX = s; scaleY = s
                alpha = fade(lp, 0.25f, 0.75f)
            },
        )
        DropTab(open, onToggle, Modifier.align(Alignment.BottomCenter).offset(y = 22.dp))
    }
}

@Composable
private fun DropTab(open: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
    Box(
        modifier.width(76.dp).height(32.dp).frostedBar(shape, blur = 20.dp, opacity = 0.95f).clip(shape).clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            stringResource(R.string.np_lyrics),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun LyricsPanel(
    player: PlayerController,
    generator: LyricsGenerator,
    lyrics: LyricsRepository,
    trackId: Long?,
    title: String,
    artist: String,
    open: Boolean,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(30.dp)
    val data by remember(trackId) { timedLyrics(trackId, lyrics) }.collectAsStateWithLifecycle(null)
    val gen by generator.state.collectAsStateWithLifecycle()
    val installed by generator.tinyAsrInstalled.collectAsStateWithLifecycle()
    var attempted by rememberSaveable(trackId) { mutableStateOf(false) }
    val lines = data?.parsed?.lines.orEmpty()

    // No lyrics yet: let the downloaded model write them, once per song.
    LaunchedEffect(open, trackId, installed) {
        val id = trackId ?: return@LaunchedEffect
        if (!open || id < 0 || attempted || !generator.tinyAsrAvailable || !installed) return@LaunchedEffect
        val saved = lyrics.observe(id).first()
        if (saved?.text.isNullOrBlank() && !generator.state.value.busy) {
            attempted = true
            generator.generate(id, "fa", title, artist)
        }
    }

    Box(modifier.frostedBar(shape, blur = 26.dp, opacity = 0.9f).clip(shape).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        if (lines.isNotEmpty()) {
            val position by player.position.collectAsStateWithLifecycle()
            val offset = data?.offsetMs ?: 0L
            val synced = data?.parsed?.synced == true
            val active by remember(lines, offset, synced) {
                derivedStateOf { if (synced) LrcParser.activeIndex(lines, position + offset) else -1 }
            }
            val listState = rememberLazyListState()
            LaunchedEffect(active, open) {
                if (open && active >= 0) listState.animateScrollToItem(active, -(listState.layoutInfo.viewportSize.height / 3))
            }
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 24.dp, bottom = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                itemsIndexed(lines) { i, line ->
                    val on = i == active
                    Text(
                        line.text.ifBlank { "♪" },
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = if (synced) 0.55f else 0.85f),
                        style = if (on) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)
                            .then(if (synced) Modifier.clickable { player.seekTo((line.timeMs - offset).coerceAtLeast(0L)) } else Modifier),
                    )
                }
            }
        } else {
            val mine = gen.trackId == trackId
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    !generator.tinyAsrAvailable -> Message(stringResource(R.string.lyricsai_err_engine), error = true)
                    gen.phase == GenPhase.Downloading -> {
                        Message(stringResource(R.string.lyricsai_downloading, (gen.progress * 100).toInt()))
                        LinearProgressIndicator(progress = { gen.progress }, Modifier.fillMaxWidth(0.7f))
                    }
                    gen.busy && mine -> {
                        Message(stringResource(if (gen.phase == GenPhase.Decoding) R.string.lyricsai_decoding else R.string.lyricsai_transcribing))
                        if (gen.phase == GenPhase.Transcribing && gen.progress > 0f) LinearProgressIndicator(progress = { gen.progress }, Modifier.fillMaxWidth(0.7f))
                        else LinearProgressIndicator(Modifier.fillMaxWidth(0.7f))
                    }
                    gen.phase == GenPhase.Failed && mine -> {
                        Message(
                            stringResource(
                                when (gen.error) {
                                    GenError.Network -> R.string.lyricsai_err_network
                                    GenError.Decode -> R.string.lyricsai_err_decode
                                    GenError.Empty -> R.string.lyricsai_err_empty
                                    GenError.TooLong -> R.string.lyricsai_err_toolong
                                    else -> R.string.lyricsai_err_engine
                                },
                            ),
                            error = true,
                        )
                        if (trackId != null && trackId >= 0 && installed) TextButton(onClick = { generator.dismiss(); generator.generate(trackId, "fa", title, artist) }) {
                            Text(stringResource(R.string.np_lyrics_retry))
                        }
                    }
                    !installed -> {
                        Message(stringResource(R.string.lyricsai_download_note))
                        TextButton(onClick = { generator.downloadTinyAsr() }) { Text(stringResource(R.string.lyricsai_download)) }
                    }
                    else -> LinearProgressIndicator(Modifier.fillMaxWidth(0.5f))
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, error: Boolean = false) {
    Text(
        text,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}
