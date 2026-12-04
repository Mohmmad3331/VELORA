package com.velora.musicplayer.feature.library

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.velora.musicplayer.core.common.Track
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.CollectionKind
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.SongSort
import com.velora.musicplayer.core.designsystem.EmptyStateCard
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.displayAlbum
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.designsystem.quantityString
import com.velora.musicplayer.core.ui.TrackActions
import com.velora.musicplayer.core.ui.TrackRow

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    actions: TrackActions,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenCollection: (kind: String, arg: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val scan by viewModel.scanState.collectAsStateWithLifecycle()
    val grid by viewModel.grid.collectAsStateWithLifecycle()
    val descending by viewModel.descending.collectAsStateWithLifecycle()
    val filterText by viewModel.filterText.collectAsStateWithLifecycle()
    val durationFilter by viewModel.durationFilter.collectAsStateWithLifecycle()
    val totalSongs by viewModel.totalSongs.collectAsStateWithLifecycle()
    val asGrid = grid && tab != LibraryTab.Folders

    LazyVerticalGrid(
        columns = if (tab == LibraryTab.Albums || asGrid) GridCells.Adaptive(150.dp) else GridCells.Fixed(1),
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp + LocalBottomBarInset.current),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.library_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.library_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            val pool = songs.orEmpty()
            val picks = remember(pool.isNotEmpty()) { pool.shuffled().take(4) }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabTile(Icons.Rounded.MusicNote, stringResource(R.string.tab_songs), totalSongs, tab == LibraryTab.Songs, picks.getOrNull(0), Modifier.weight(1f)) { viewModel.setTab(LibraryTab.Songs) }
                TabTile(Icons.Rounded.Album, stringResource(R.string.tab_albums), albums?.size, tab == LibraryTab.Albums, picks.getOrNull(1), Modifier.weight(1f)) { viewModel.setTab(LibraryTab.Albums) }
                TabTile(Icons.Rounded.Person, stringResource(R.string.tab_artists), artists?.size, tab == LibraryTab.Artists, picks.getOrNull(2), Modifier.weight(1f)) { viewModel.setTab(LibraryTab.Artists) }
                TabTile(Icons.Rounded.Folder, stringResource(R.string.tab_folders), folders?.size, tab == LibraryTab.Folders, picks.getOrNull(3), Modifier.weight(1f)) { viewModel.setTab(LibraryTab.Folders) }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.all_songs).takeIf { tab == LibraryTab.Songs } ?: tabTitle(tab),
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (tab != LibraryTab.Folders) Icon(
                        if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        stringResource(if (grid) R.string.view_list else R.string.view_grid),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { viewModel.toggleGrid() }.padding(8.dp).size(20.dp),
                    )
                    if (tab == LibraryTab.Songs) SortMenu(sort, descending, onToggleOrder = { viewModel.toggleDescending() }) { viewModel.setSort(it) }
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = scan != ScanState.Scanning, onClick = onScan).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_scan), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (scan == ScanState.Scanning) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.scanning), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(
                            stringResource(R.string.action_cancel),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable(onClick = onCancelScan).padding(4.dp),
                        )
                    }
                }
                if (scan is ScanState.Failed) {
                    Text(stringResource(R.string.scan_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (tab == LibraryTab.Songs && (totalSongs ?: 0) > 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = filterText,
                        onValueChange = viewModel::setFilterText,
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.library_filter_hint)) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DurationFilter.entries.forEach { f ->
                            androidx.compose.material3.FilterChip(
                                selected = durationFilter == f,
                                onClick = { viewModel.setDurationFilter(f) },
                                label = {
                                    Text(
                                        stringResource(when (f) {
                                            DurationFilter.All -> R.string.filter_all
                                            DurationFilter.Short -> R.string.filter_short
                                            DurationFilter.Medium -> R.string.filter_medium
                                            DurationFilter.Long -> R.string.filter_long
                                        }),
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        if (songs?.isEmpty() == true && (totalSongs ?: 0) == 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (!permissionGranted) EmptyStateCard(
                    Icons.Rounded.MusicNote,
                    stringResource(R.string.empty_perm_title),
                    stringResource(R.string.empty_perm_message),
                    primaryLabel = stringResource(R.string.empty_perm_action),
                    onPrimary = onRequestPermission,
                ) else EmptyStateCard(
                    Icons.Rounded.MusicNote,
                    stringResource(R.string.empty_none_title),
                    stringResource(R.string.empty_none_message),
                    primaryLabel = stringResource(R.string.action_scan),
                    onPrimary = onScan,
                )
            }
            return@LazyVerticalGrid
        }

        if (tab == LibraryTab.Songs && songs?.isEmpty() == true) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.library_filter_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
            }
        }

        when (tab) {
            LibraryTab.Songs -> songs?.let { list ->
                itemsIndexed(list, key = { _, t -> t.id }) { index, track ->
                    if (asGrid) {
                        Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable { actions.play(list, index) }) {
                            TrackArtwork(track.id, track.album, Modifier.fillMaxWidth().aspectRatio(1f), cornerRadius = 18.dp, sizePx = 360)
                            Text(track.title, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                            Text(displayArtist(track.artist), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        TrackRow(track, actions, onClick = { actions.play(list, index) })
                    }
                }
            }
            LibraryTab.Albums -> albums?.let { list ->
                items(list, key = { it.albumId }) { album ->
                    Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable { onOpenCollection(CollectionKind.ALBUM, album.albumId.toString()) }) {
                        TrackArtwork(album.artTrackId, album.name, Modifier.fillMaxWidth().aspectRatio(1f), cornerRadius = 18.dp, sizePx = 360)
                        Text(displayAlbum(album.name), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        Text(displayArtist(album.artist), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            LibraryTab.Artists -> artists?.let { list ->
                items(list, key = { it.name }) { artist ->
                  if (asGrid) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onOpenCollection(CollectionKind.ARTIST, artist.name) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        TrackArtwork(artist.artTrackId, artist.name, Modifier.fillMaxWidth(0.8f).aspectRatio(1f), cornerRadius = 100.dp, sizePx = 320)
                        Text(displayArtist(artist.name), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        Text(quantityString(R.plurals.songs_count, artist.trackCount), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                  } else {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenCollection(CollectionKind.ARTIST, artist.name) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrackArtwork(artist.artTrackId, artist.name, Modifier.size(52.dp), cornerRadius = 26.dp, sizePx = 160)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(displayArtist(artist.name), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                quantityString(R.plurals.songs_count, artist.trackCount) + " · " + quantityString(R.plurals.albums_count, artist.albumCount),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                  }
                }
            }
            LibraryTab.Folders -> folders?.let { list ->
                items(list, key = { it.path }) { folder ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenCollection(CollectionKind.FOLDER, folder.path) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(48.dp).glass(CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(folder.path, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(quantityString(R.plurals.songs_count, folder.trackCount), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun tabTitle(tab: LibraryTab): String = stringResource(
    when (tab) {
        LibraryTab.Songs -> R.string.tab_songs
        LibraryTab.Albums -> R.string.tab_albums
        LibraryTab.Artists -> R.string.tab_artists
        LibraryTab.Folders -> R.string.tab_folders
    }
)

@Composable
private fun TabTile(icon: ImageVector, label: String, count: Int?, selected: Boolean, track: Track?, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .height(112.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (selected) Modifier.border(2.dp, primary, shape) else Modifier)
            .clickable(onClick = onClick),
    ) {
        if (track != null) {
            TrackArtwork(track.id, track.album.ifBlank { track.title }, Modifier.fillMaxSize(), cornerRadius = 0.dp, sizePx = 256)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = if (selected) 0.55f else 0.72f))
                )
            )
        )
        if (selected) Box(Modifier.fillMaxSize().background(primary.copy(alpha = 0.16f)))
        Column(
            Modifier.fillMaxSize().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            Icon(icon, null, tint = if (selected) primary else Color.White, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, color = if (selected) primary else Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(count?.toString() ?: "–", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SortMenu(current: SongSort, descending: Boolean, onToggleOrder: () -> Unit, onSelect: (SongSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = true }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Sort, stringResource(R.string.sort_label), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SongSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(when (option) {
                                SongSort.Title -> R.string.sort_title
                                SongSort.Artist -> R.string.sort_artist
                                SongSort.DateAdded -> R.string.sort_recent
                                SongSort.Album -> R.string.sort_album
                                SongSort.Duration -> R.string.sort_duration
                            }),
                            color = if (option == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = { open = false; onSelect(option) },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(if (descending) R.string.sort_order_desc else R.string.sort_order_asc), color = MaterialTheme.colorScheme.onSurface) },
                onClick = { open = false; onToggleOrder() },
            )
        }
    }
}
