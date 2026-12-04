package com.velora.musicplayer.core.ui

import com.velora.musicplayer.core.designsystem.LocalBottomBarInset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.RoundIconButton
import com.velora.musicplayer.core.designsystem.quantityString

/** Generic detail screen for any list of tracks (album, artist, folder, playlist, …). */
@Composable
fun TrackListScreen(
    title: String,
    tracks: List<Track>?,
    actions: TrackActions,
    onBack: () -> Unit,
    emptyMessage: String,
    modifier: Modifier = Modifier,
    extraMenu: (Track) -> List<MenuAction> = { emptyList() },
    headerExtra: @Composable (() -> Unit)? = null,
    /** When set, rows can be long-pressed and dragged; called with the new order of track ids on drop. */
    reorder: ((List<Long>) -> Unit)? = null,
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var order by androidx.compose.runtime.remember(tracks) { androidx.compose.runtime.mutableStateOf(tracks) }
    var dragId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    var dragOffset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(
                            title,
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tracks != null) {
                            Text(
                                com.velora.musicplayer.core.designsystem.quantityString(R.plurals.songs_count, tracks.size),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    headerExtra?.invoke()
                }
                if (!tracks.isNullOrEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { actions.play(tracks, 0) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Text(stringResource(R.string.action_play), modifier = Modifier.padding(start = 6.dp))
                        }
                        OutlinedButton(onClick = { actions.shuffle(tracks) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Shuffle, null)
                            Text(stringResource(R.string.action_shuffle), modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }
        if (tracks != null && tracks.isEmpty()) {
            item {
                Text(
                    emptyMessage,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 32.dp),
                )
            }
        }
        if (tracks != null) {
            if (reorder != null && tracks.size > 1) {
                item {
                    Text(
                        stringResource(R.string.playlist_reorder_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            val shown = order ?: tracks
            val hasHint = reorder != null && tracks.size > 1
            val headerCount = 1 + (if (hasHint) 1 else 0)
            itemsIndexed(shown, key = { _, t -> t.id }) { index, track ->
                val dragging = dragId == track.id
                val rowModifier = if (reorder == null) Modifier else Modifier
                    .then(if (dragging) Modifier else Modifier.animateItem())
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragging) dragOffset else 0f
                        scaleX = if (dragging) 1.03f else 1f
                        scaleY = if (dragging) 1.03f else 1f
                    }
                    .pointerInput(track.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragId = track.id; dragOffset = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                val list = order ?: return@detectDragGesturesAfterLongPress
                                val cur = list.indexOfFirst { it.id == track.id }
                                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur + headerCount }
                                if (cur >= 0 && info != null) {
                                    val target = when {
                                        dragOffset > info.size / 2f && cur < list.lastIndex -> cur + 1
                                        dragOffset < -info.size / 2f && cur > 0 -> cur - 1
                                        else -> cur
                                    }
                                    if (target != cur) {
                                        order = list.toMutableList().apply { add(target, removeAt(cur)) }
                                        dragOffset += (if (target > cur) -1f else 1f) * info.size
                                    }
                                }
                            },
                            onDragEnd = {
                                dragId = null; dragOffset = 0f
                                order?.let { reorder?.invoke(it.map { t -> t.id }) }
                            },
                            onDragCancel = { dragId = null; dragOffset = 0f },
                        )
                    }
                TrackRow(track, actions, onClick = { actions.play(shown, index) }, modifier = rowModifier, extraMenu = extraMenu(track))
            }
        }
    }
}
