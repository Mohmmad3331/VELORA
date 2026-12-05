package com.velora.musicplayer.feature.search

import com.velora.musicplayer.core.designsystem.LocalBottomBarInset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.CollectionKind
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.SectionHeader
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.displayAlbum
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.designsystem.quantityString
import com.velora.musicplayer.core.ui.TrackActions
import com.velora.musicplayer.core.ui.TrackRow

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    actions: TrackActions,
    onOpenCollection: (kind: String, arg: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()
    val topArtists by viewModel.topArtists.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val artistOpen by viewModel.openArtist.collectAsStateWithLifecycle()
    val discography by viewModel.discography.collectAsStateWithLifecycle()
    if (artistOpen != null) {
        androidx.activity.compose.BackHandler { viewModel.closeArtist() }
        ArtistPage(artistOpen!!, discography, actions, { viewModel.closeArtist() }, modifier)
        return
    }
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { requester.requestFocus() } }

    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(R.string.search_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                TextField(
                    value = query,
                    onValueChange = viewModel::setQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(requester),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) Icon(
                            Icons.Rounded.Close, stringResource(R.string.cd_clear),
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { viewModel.setQuery("") }.padding(6.dp),
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.remember(query); focus.clearFocus() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                )
                Text(stringResource(R.string.search_online_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (query.isBlank()) {
            if (history.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.search_history), actionLabel = stringResource(R.string.search_clear_history), onAction = viewModel::clearHistory) }
                items(history, key = { "h$it" }) { entry ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { viewModel.setQuery(entry) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text(entry, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
            if (topArtists.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.search_popular_artists)) }
                item {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        topArtists.forEach { artist ->
                            androidx.compose.material3.AssistChip(
                                onClick = { onOpenCollection(CollectionKind.ARTIST, artist.name) },
                                label = { Text(displayArtist(artist.name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
            if (mostPlayed.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.search_most_played)) }
                itemsIndexed(mostPlayed, key = { _, t -> "mp${t.id}" }) { index, track ->
                    TrackRow(track, actions, onClick = { actions.play(mostPlayed, index) })
                }
            }
            if (recentlyAdded.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.search_recently_added)) }
                itemsIndexed(recentlyAdded, key = { _, t -> "ra${t.id}" }) { index, track ->
                    TrackRow(track, actions, onClick = { actions.play(recentlyAdded, index) })
                }
            }
            if (history.isEmpty() && topArtists.isEmpty() && recentlyAdded.isEmpty()) {
                item { Text(stringResource(R.string.search_start), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp)) }
            }
            return@LazyColumn
        }

        if (results.isEmpty) {
            item { Text(stringResource(R.string.search_no_results, query.trim()), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp)) }
            onlineSection(online, actions, query, viewModel)
            return@LazyColumn
        }

        if (results.artists.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.tab_artists)) }
            items(results.artists, key = { "ar${it.name}" }) { artist ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { viewModel.remember(query); onOpenCollection(CollectionKind.ARTIST, artist.name) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(artist.artTrackId, artist.name, Modifier.size(48.dp), cornerRadius = 24.dp, sizePx = 160)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(displayArtist(artist.name), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(quantityString(R.plurals.songs_count, artist.trackCount), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (results.albums.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.tab_albums)) }
            items(results.albums, key = { "al${it.albumId}" }) { album ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { viewModel.remember(query); onOpenCollection(CollectionKind.ALBUM, album.albumId.toString()) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(album.artTrackId, album.name, Modifier.size(52.dp), cornerRadius = 12.dp, sizePx = 160)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(displayAlbum(album.name), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(displayArtist(album.artist), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (results.songs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.search_songs)) }
            itemsIndexed(results.songs, key = { _, t -> "s${t.id}" }) { index, track ->
                TrackRow(track, actions, onClick = { viewModel.remember(query); actions.play(results.songs, index) })
            }
        }
        onlineSection(online, actions, query, viewModel)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.onlineSection(
    state: OnlineState,
    actions: TrackActions,
    query: String,
    viewModel: SearchViewModel,
) {
    item { SectionHeader(stringResource(R.string.search_online_title)) }
    when (state) {
        OnlineState.Idle -> Unit
        OnlineState.Loading -> item {
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.search_online_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        is OnlineState.Done -> {
            if (state.artists.isNotEmpty()) {
                item(key = "online-artists") {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(state.artists, key = { it.name + it.refs.keys.joinToString() }) { artist ->
                            Column(
                                Modifier.width(84.dp).clip(RoundedCornerShape(14.dp)).clickable { viewModel.remember(query); viewModel.openArtist(artist) }.padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                UrlImage(artist.imageUrl, artist.name, Modifier.size(72.dp), cornerRadius = 36.dp)
                                Text(artist.name, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
            if (state.tracks.isEmpty()) {
                item {
                    val msg = if (state.offline) R.string.search_online_offline else R.string.search_online_none
                    Text(stringResource(msg), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                }
            } else {
                itemsIndexed(state.tracks, key = { _, t -> "on${t.id}" }) { index, item ->
                    val track = androidx.compose.runtime.remember(item) { item.toTrack() }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.remember(query); actions.play(state.tracks.map { it.toTrack() }, index) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrackArtwork(track.id, track.title, Modifier.size(52.dp), cornerRadius = 12.dp, sizePx = 160)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(item.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                item.source.replaceFirstChar { it.uppercase() } + " · " + stringResource(if (item.isPreview) R.string.search_online_preview else R.string.search_online_full),
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Icon(
                            Icons.Rounded.PlaylistAdd, stringResource(R.string.search_online_queue),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { actions.player.addToQueue(track) }.padding(8.dp),
                        )
                    }
                }
                if (state.failed.isNotEmpty()) item {
                    Text(stringResource(R.string.search_online_failed, state.failed.joinToString(", ")), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Remote image with a letter fallback while loading or when missing. */
@Composable
internal fun UrlImage(url: String?, label: String, modifier: Modifier, cornerRadius: androidx.compose.ui.unit.Dp) {
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, url) {
        value = url?.let { com.velora.musicplayer.core.common.UrlBitmaps.load(it, 300)?.asImageBitmap() }
    }
    androidx.compose.foundation.layout.Box(
        modifier.clip(RoundedCornerShape(cornerRadius)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) androidx.compose.foundation.Image(b, label, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Text(label.take(1).uppercase(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ArtistPage(
    artist: com.velora.musicplayer.api.onlinemusic.OnlineArtist,
    state: DiscographyState,
    actions: TrackActions,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val started = stringResource(R.string.artist_download_started)
    val failed = stringResource(R.string.artist_download_failed)
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back),
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onBack).padding(8.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UrlImage(artist.imageUrl, artist.name, Modifier.size(88.dp), cornerRadius = 44.dp)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(artist.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Text(stringResource(R.string.artist_newest_first), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        when (state) {
            DiscographyState.Loading -> item {
                Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.search_online_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is DiscographyState.Ready -> {
                if (state.tracks.isEmpty()) item { Text(stringResource(R.string.search_online_none), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                var lastYear = ""
                state.tracks.forEachIndexed { index, song ->
                    val year = song.releaseDate.take(4)
                    if (year != lastYear) {
                        lastYear = year
                        val label = year.ifBlank { "—" }
                        item(key = "y$index$label") { SectionHeader(label) }
                    }
                    item(key = "t${song.id}") {
                        val track = androidx.compose.runtime.remember(song) { song.toTrack() }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable { actions.play(state.tracks.map { it.toTrack() }, index) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackArtwork(track.id, track.title, Modifier.size(52.dp), cornerRadius = 12.dp, sizePx = 160)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(song.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOf(song.album, song.releaseDate).filter { it.isNotBlank() }.joinToString(" · "),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    song.source.replaceFirstChar { it.uppercase() } + " · " + stringResource(if (song.isPreview) R.string.search_online_preview else R.string.search_online_full),
                                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            if (song.downloadUrl != null) Icon(
                                Icons.Rounded.Download, stringResource(R.string.artist_download),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { downloadOnlineTrack(context, song, started, failed) }.padding(8.dp),
                            )
                            Icon(
                                Icons.Rounded.PlaylistAdd, stringResource(R.string.search_online_queue),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { actions.player.addToQueue(track) }.padding(8.dp),
                            )
                        }
                    }
                }
                if (state.tracks.isNotEmpty() && state.tracks.none { it.downloadUrl != null }) item {
                    Text(stringResource(R.string.artist_no_download_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
