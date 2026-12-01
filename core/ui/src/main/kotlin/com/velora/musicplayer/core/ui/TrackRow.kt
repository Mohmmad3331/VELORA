package com.velora.musicplayer.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.common.formatDuration
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.displayArtist

/** An extra, screen-specific entry for a track's ⋯ menu (e.g. "Remove from playlist"). */
data class MenuAction(val label: String, val onClick: () -> Unit)

@Composable
fun TrackRow(
    track: Track,
    actions: TrackActions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    extraMenu: List<MenuAction> = emptyList(),
) {
    val favorites by actions.favoriteIds.collectAsStateWithLifecycle()
    val currentId by actions.currentTrackId.collectAsStateWithLifecycle()
    val isFavorite = track.id in favorites
    val isCurrent = currentId == track.id
    var menuOpen by remember { mutableStateOf(false) }
    var playlistDialog by remember { mutableStateOf(false) }

    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(track.id, track.album, Modifier.size(52.dp), cornerRadius = 12.dp, sizePx = 160)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                displayArtist(track.artist),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(formatDuration(track.durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.menu_more), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_play_next)) },
                    onClick = { menuOpen = false; actions.playNext(track) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_add_queue)) },
                    onClick = { menuOpen = false; actions.addToQueue(track) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(if (isFavorite) R.string.menu_remove_favorite else R.string.menu_add_favorite)) },
                    onClick = { menuOpen = false; actions.toggleFavorite(track.id) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_add_playlist)) },
                    onClick = { menuOpen = false; playlistDialog = true },
                )
                extraMenu.forEach { item ->
                    DropdownMenuItem(text = { Text(item.label) }, onClick = { menuOpen = false; item.onClick() })
                }
            }
        }
    }
    if (playlistDialog) AddToPlaylistDialog(track, actions) { playlistDialog = false }
}
