package com.velora.musicplayer.feature.nowplaying

import com.velora.musicplayer.core.designsystem.glass
import com.velora.musicplayer.core.designsystem.glassSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.velora.musicplayer.core.common.UNKNOWN
import com.velora.musicplayer.core.common.formatDuration
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.glassPanel
import com.velora.musicplayer.core.designsystem.onAccent
import com.velora.musicplayer.core.designsystem.rememberArtworkAccent
import androidx.compose.ui.draw.blur
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.designsystem.quantityString
import com.velora.musicplayer.core.playback.PlayerController
import com.velora.musicplayer.core.ui.TrackActions

/**
 * Now Playing with a frosted-glass look: blurred artwork backdrop, glass control panels and an
 * accent colour taken from the current track's cover.
 */
@Composable
fun NowPlayingScreen(
    actions: TrackActions,
    lyrics: com.velora.musicplayer.core.data.LyricsRepository,
    onlineLyrics: com.velora.musicplayer.core.data.OnlineLyricsService,
    onBack: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by actions.player.state.collectAsStateWithLifecycle()
    val trackId = current.currentTrackId
    val base = MaterialTheme.colorScheme
    val accent by androidx.compose.animation.animateColorAsState(
        rememberArtworkAccent(trackId, base.primary), androidx.compose.animation.core.tween(600), label = "accent",
    )
    MaterialTheme(
        colorScheme = base.copy(primary = accent, onPrimary = onAccent(accent), primaryContainer = accent.copy(alpha = 0.25f)),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
    ) {
        val npBackdrop = com.velora.musicplayer.core.designsystem.rememberGlassBackdrop()
        androidx.compose.runtime.CompositionLocalProvider(
            com.velora.musicplayer.core.designsystem.LocalGlassBackdrop provides npBackdrop,
        ) {
            Box(modifier.fillMaxSize()) {
                // Everything inside this Box is what the glass panels blur.
                Box(Modifier.fillMaxSize().glassSource(npBackdrop).background(base.background)) {
                    if (trackId != null && android.os.Build.VERSION.SDK_INT >= 31) {
                        TrackArtwork(
                            trackId, current.album,
                            Modifier.fillMaxSize().blur(70.dp).alpha(0.6f),
                            cornerRadius = 0.dp, sizePx = 256,
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(accent.copy(alpha = 0.28f), base.background.copy(alpha = 0.60f), base.background.copy(alpha = 0.90f)),
                            ),
                        ),
                    )
                }
                NowPlayingBody(actions, lyrics, onlineLyrics, onBack, onOpenLyrics, onOpenAudioStudio, Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing))
            }
        }
    }
}

@Composable
private fun NowPlayingBody(
    actions: TrackActions,
    lyrics: com.velora.musicplayer.core.data.LyricsRepository,
    onlineLyrics: com.velora.musicplayer.core.data.OnlineLyricsService,
    onBack: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenAudioStudio: () -> Unit,
    modifier: Modifier,
) {
    val player = actions.player
    val state by player.state.collectAsStateWithLifecycle()
    val favorites by actions.favoriteIds.collectAsStateWithLifecycle()
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    val vizContext = androidx.compose.ui.platform.LocalContext.current
    fun hasMic() = vizContext.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
    var showViz by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val micLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> showViz = ok }
    androidx.compose.runtime.DisposableEffect(showViz) {
        if (showViz && hasMic()) com.velora.musicplayer.core.playback.VisualizerHub.start()
        onDispose { com.velora.musicplayer.core.playback.VisualizerHub.stop() }
    }

    // Nothing to show once the queue is cleared.
    LaunchedEffect(state.connected, state.hasMedia) { if (state.connected && !state.hasMedia) onBack() }
    if (!state.hasMedia) return

    val trackId = state.currentTrackId
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.cd_collapse), onBack)
            Text(
                stringResource(R.string.now_playing),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = androidx.compose.ui.unit.TextUnit(2f, androidx.compose.ui.unit.TextUnitType.Sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(40.dp))
        }
        Spacer(Modifier.height(20.dp))
        if (!landscape) Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            TrackArtwork(
                trackId, state.album,
                Modifier.fillMaxWidth().aspectRatio(1f),
                cornerRadius = 30.dp, sizePx = 720,
                contentDescription = stringResource(R.string.cd_artwork),
            )
        }
        Spacer(Modifier.height(if (landscape) 24.dp else 8.dp))
        if (!landscape) LyricPreview(player, trackId, lyrics, onlineLyrics, onOpenLyrics)
        Spacer(Modifier.height(if (landscape) 0.dp else 8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.title, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(displayArtist(state.artist.ifBlank { UNKNOWN }), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val isFav = trackId != null && trackId in favorites
            IconButton(onClick = { trackId?.let(actions::toggleFavorite) }) {
                Icon(
                    if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    stringResource(R.string.cd_favorite),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        if (showViz) {
            Spacer(Modifier.height(8.dp))
            SpectrumBars(Modifier.fillMaxWidth().height(52.dp))
        }
        Spacer(Modifier.height(12.dp))

        // Seek bar and transport controls keep their physical left/right layout in RTL.
        Column(Modifier.fillMaxWidth().glassPanel().padding(horizontal = 14.dp, vertical = 12.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SeekBar(player, state.durationMs)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { player.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, stringResource(R.string.cd_shuffle), tint = if (state.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { player.previous() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(36.dp))
                }
                Box(
                    Modifier.size(70.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { player.togglePlayPause() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isBuffering && !state.isPlaying) CircularProgressIndicator(Modifier.size(30.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp)
                    else Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(onClick = { player.next() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { player.cycleRepeat() }) {
                    Icon(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        stringResource(when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> R.string.cd_repeat_one
                            Player.REPEAT_MODE_ALL -> R.string.cd_repeat_all
                            else -> R.string.cd_repeat_off
                        }),
                        tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().glassPanel(22.dp).padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            ToolButton(Icons.Rounded.Notes, stringResource(R.string.np_lyrics), enabled = true) { onOpenLyrics() }
            ToolButton(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.np_queue), enabled = true) { showQueue = true }
            ToolButton(
                Icons.Rounded.Timer, stringResource(R.string.np_sleep), enabled = true,
                highlighted = state.sleepRemainingMs != null || state.sleepAtEndOfTrack,
            ) { showSleep = true }
            ToolButton(Icons.Rounded.GraphicEq, stringResource(R.string.np_fx), enabled = true) { onOpenAudioStudio() }
            ToolButton(Icons.Rounded.Equalizer, stringResource(R.string.np_visualizer), enabled = true, highlighted = showViz) {
                if (showViz) showViz = false else if (hasMic()) showViz = true else micLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    if (landscape) {
        // Two panes: big cover on the left, everything else scrolls on the right.
        Row(
            modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                TrackArtwork(
                    trackId, state.album,
                    Modifier.fillMaxHeight(0.92f).aspectRatio(1f),
                    cornerRadius = 30.dp, sizePx = 720,
                    contentDescription = stringResource(R.string.cd_artwork),
                )
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = body,
            )
        }
    } else {
        Column(
            modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = body,
        )
    }

    if (showQueue) QueueSheet(player, onDismiss = { showQueue = false })
    if (showSleep) SleepDialog(player, onDismiss = { showSleep = false })
}

@Composable
private fun SeekBar(player: PlayerController, durationMs: Long) {
    val position by player.position.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val duration = durationMs.coerceAtLeast(1L)
    val fraction = if (dragging) dragValue else (position.toFloat() / duration).coerceIn(0f, 1f)
    val seekDescription = stringResource(R.string.cd_seek)
    Column {
        Slider(
            value = fraction,
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = {
                player.seekTo((dragValue * duration).toLong())
                dragging = false
            },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val shownPosition = if (dragging) (dragValue * duration).toLong() else position
            Text(formatDuration(shownPosition), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(formatDuration(durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).glass(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    highlighted: Boolean = false,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .alpha(if (enabled) 1f else 0.45f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        if (badge != null) Text(badge, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(player: PlayerController, onDismiss: () -> Unit) {
    val state by player.state.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.queue_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { player.clearQueue(); onDismiss() }, enabled = state.queue.isNotEmpty()) { Text(stringResource(R.string.queue_clear)) }
        }
        if (state.queue.isEmpty()) {
            Text(stringResource(R.string.queue_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            itemsIndexed(state.queue) { index, entry ->
                val current = index == state.currentIndex
                Row(
                    Modifier.fillMaxWidth().clickable { player.skipToQueueItem(index) }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(entry.trackId, entry.title, Modifier.size(44.dp), cornerRadius = 10.dp, sizePx = 128)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(entry.title, color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(displayArtist(entry.artist.ifBlank { UNKNOWN }), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { player.moveQueueItem(index, index - 1) }, enabled = index > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.queue_move_up), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { player.moveQueueItem(index, index + 1) }, enabled = index < state.queue.lastIndex) {
                        Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.queue_move_down), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { player.removeFromQueue(index) }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_remove), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepDialog(player: PlayerController, onDismiss: () -> Unit) {
    val state by player.state.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_title)) },
        text = {
            Column {
                val remaining = state.sleepRemainingMs
                if (remaining != null) {
                    Text(stringResource(R.string.sleep_active, formatDuration(remaining)), color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp))
                } else if (state.sleepAtEndOfTrack) {
                    Text(stringResource(R.string.sleep_active_end), color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp))
                }
                listOf(15, 30, 45, 60).forEach { minutes ->
                    Text(
                        quantityString(R.plurals.sleep_minutes, minutes),
                        modifier = Modifier.fillMaxWidth().clickable { player.startSleepTimer(minutes); onDismiss() }.padding(vertical = 12.dp),
                    )
                }
                Text(
                    stringResource(R.string.sleep_end_of_track),
                    modifier = Modifier.fillMaxWidth().clickable { player.sleepAtEndOfTrack(); onDismiss() }.padding(vertical = 12.dp),
                )
            }
        },
        confirmButton = {
            if (state.sleepRemainingMs != null || state.sleepAtEndOfTrack) {
                TextButton(onClick = { player.cancelSleepTimer(); onDismiss() }) { Text(stringResource(R.string.sleep_cancel)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_close)) } },
    )
}

/** Live spectrum bars drawn from [com.velora.musicplayer.core.playback.VisualizerHub]. */
@Composable
private fun SpectrumBars(modifier: Modifier = Modifier) {
    val bands by com.velora.musicplayer.core.playback.VisualizerHub.bands.collectAsStateWithLifecycle()
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier.drawBehind {
            val n = bands.size
            val gap = 3.dp.toPx()
            val bw = (size.width - gap * (n - 1)) / n
            bands.forEachIndexed { i, v ->
                val h = (size.height * v).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color.copy(alpha = 0.45f + 0.55f * v),
                    topLeft = androidx.compose.ui.geometry.Offset(i * (bw + gap), size.height - h),
                    size = androidx.compose.ui.geometry.Size(bw, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 2f),
                )
            }
        },
    )
}
