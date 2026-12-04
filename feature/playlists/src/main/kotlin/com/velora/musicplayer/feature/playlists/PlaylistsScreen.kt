package com.velora.musicplayer.feature.playlists

import com.velora.musicplayer.core.designsystem.LocalBottomBarInset
import com.velora.musicplayer.core.designsystem.glass
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.CollectionKind
import com.velora.musicplayer.core.common.PlaylistSummary
import com.velora.musicplayer.core.designsystem.EmptyStateCard
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.SectionHeader
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.quantityString
import com.velora.musicplayer.core.designsystem.totalDurationText
import com.velora.musicplayer.core.ui.MenuAction
import com.velora.musicplayer.core.ui.NameDialog
import com.velora.musicplayer.core.ui.TrackActions
import com.velora.musicplayer.core.ui.TrackListScreen

@Composable
fun PlaylistsScreen(
    viewModel: PlaylistsViewModel,
    onOpenPlaylist: (Long) -> Unit,
    onOpenSmart: (Long) -> Unit,
    onOpenCollection: (kind: String, arg: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playlists by viewModel.summaries.collectAsStateWithLifecycle()
    val favoritesCount by viewModel.favoritesCount.collectAsStateWithLifecycle()
    val recentCount by viewModel.recentCount.collectAsStateWithLifecycle()
    val smartLists by viewModel.smartSummaries.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var smartEditor by remember { mutableStateOf<SmartEditorTarget?>(null) }
    var smartDeleting by remember { mutableStateOf<PlaylistSummary?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var renaming by remember { mutableStateOf<PlaylistSummary?>(null) }
    var deleting by remember { mutableStateOf<PlaylistSummary?>(null) }

    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.playlists_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.playlists_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { creating = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) {
                    Icon(Icons.Rounded.Add, null)
                    Text(stringResource(R.string.playlist_new), modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        item { SectionHeader(stringResource(R.string.auto_collections)) }
        item { CollectionCard(Icons.Rounded.Favorite, stringResource(R.string.collection_favorites), quantityString(R.plurals.songs_count, favoritesCount)) { onOpenCollection(CollectionKind.FAVORITES, "-") } }
        item { CollectionCard(Icons.Rounded.History, stringResource(R.string.collection_recent), quantityString(R.plurals.songs_count, recentCount)) { onOpenCollection(CollectionKind.RECENTLY_PLAYED, "-") } }
        item { CollectionCard(Icons.Rounded.Star, stringResource(R.string.collection_most), null) { onOpenCollection(CollectionKind.MOST_PLAYED, "-") } }

        item { SectionHeader(stringResource(R.string.smart_title), actionLabel = stringResource(R.string.smart_new), onAction = { smartEditor = SmartEditorTarget(null, "", com.velora.musicplayer.core.common.SmartRules()) }) }
        if (smartLists.isEmpty()) item { Text(stringResource(R.string.smart_desc), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        items(smartLists, key = { "smart-" + it.id }) { sp ->
            var menuOpen by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).clickable { onOpenSmart(sp.id) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(sp.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(quantityString(R.plurals.songs_count, sp.trackCount), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.menu_more), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.smart_edit)) }, onClick = {
                            menuOpen = false
                            scope.launch { viewModel.smartRules(sp.id)?.let { smartEditor = SmartEditorTarget(sp.id, sp.name, it) } }
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.playlist_delete)) }, onClick = { menuOpen = false; smartDeleting = sp })
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.playlists_title)) }
        val list = playlists
        if (list != null && list.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Rounded.Add,
                    stringResource(R.string.playlists_empty),
                    stringResource(R.string.playlists_empty_message),
                    primaryLabel = stringResource(R.string.playlist_create),
                    onPrimary = { creating = true },
                )
            }
        }
        items(list.orEmpty(), key = { it.id }) { playlist ->
            var menuOpen by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp))
                    .clickable { onOpenPlaylist(playlist.id) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(playlist.artTrackId, playlist.name, Modifier.size(72.dp), cornerRadius = 14.dp, sizePx = 200)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(playlist.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        quantityString(R.plurals.songs_count, playlist.trackCount) +
                            if (playlist.trackCount > 0) " · " + totalDurationText(playlist.totalDurationMs) else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.menu_more), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.playlist_rename)) }, onClick = { menuOpen = false; renaming = playlist })
                        DropdownMenuItem(text = { Text(stringResource(R.string.playlist_delete)) }, onClick = { menuOpen = false; deleting = playlist })
                    }
                }
            }
        }
    }

    smartEditor?.let { t ->
        SmartRulesDialog(
            target = t,
            onSave = { name, rules -> if (t.id == null) viewModel.createSmart(name, rules) else viewModel.updateSmart(t.id, name, rules); smartEditor = null },
            onDismiss = { smartEditor = null },
        )
    }
    smartDeleting?.let { target ->
        AlertDialog(
            onDismissRequest = { smartDeleting = null },
            title = { Text(stringResource(R.string.playlist_delete_title)) },
            text = { Text(stringResource(R.string.playlist_delete_message)) },
            confirmButton = { TextButton(onClick = { viewModel.deleteSmart(target.id); smartDeleting = null }) { Text(stringResource(R.string.playlist_delete)) } },
            dismissButton = { TextButton(onClick = { smartDeleting = null }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
    if (creating) NameDialog(
        title = stringResource(R.string.playlist_create_title),
        confirmLabel = stringResource(R.string.playlist_create),
        onConfirm = { viewModel.create(it); creating = false },
        onDismiss = { creating = false },
    )
    renaming?.let { target ->
        NameDialog(
            title = stringResource(R.string.playlist_rename_title),
            confirmLabel = stringResource(R.string.playlist_save),
            initial = target.name,
            onConfirm = { viewModel.rename(target.id, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.playlist_delete_title)) },
            text = { Text(stringResource(R.string.playlist_delete_message)) },
            confirmButton = { TextButton(onClick = { viewModel.delete(target.id); deleting = null }) { Text(stringResource(R.string.playlist_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
}

@Composable
private fun CollectionCard(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    viewModel: PlaylistDetailViewModel,
    actions: TrackActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name by viewModel.name.collectAsStateWithLifecycle()
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val removeLabel = stringResource(R.string.playlist_remove_track)
    val coverLabel = stringResource(R.string.playlist_set_cover)
    TrackListScreen(
        title = name.orEmpty(),
        tracks = tracks,
        actions = actions,
        onBack = onBack,
        emptyMessage = stringResource(R.string.playlist_empty_tracks),
        modifier = modifier,
        extraMenu = { track -> listOf(MenuAction(coverLabel) { viewModel.setCover(track.id) }, MenuAction(removeLabel) { viewModel.remove(track.id) }) },
        reorder = viewModel::reorder,
        headerExtra = { androidx.compose.material3.TextButton(onClick = { viewModel.setCover(null) }) { Text(stringResource(R.string.playlist_reset_cover)) } },
    )
}

@Composable
fun SmartDetailScreen(
    viewModel: SmartDetailViewModel,
    actions: TrackActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    TrackListScreen(
        title = detail?.info?.name.orEmpty(),
        tracks = detail?.tracks,
        actions = actions,
        onBack = onBack,
        emptyMessage = stringResource(R.string.smart_empty_hint),
        modifier = modifier,
    )
}
