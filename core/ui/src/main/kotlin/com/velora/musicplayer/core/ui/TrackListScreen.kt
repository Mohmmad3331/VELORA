package com.velora.musicplayer.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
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
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(track, actions, onClick = { actions.play(tracks, index) }, extraMenu = extraMenu(track))
            }
        }
    }
}
