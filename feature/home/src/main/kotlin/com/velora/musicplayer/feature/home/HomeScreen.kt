package com.velora.musicplayer.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.CollectionKind
import com.velora.musicplayer.core.common.GreetingPeriod
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.Track
import com.velora.musicplayer.core.common.greetingPeriod
import com.velora.musicplayer.core.designsystem.EmptyStateCard
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.RoundIconButton
import com.velora.musicplayer.core.designsystem.SectionHeader
import com.velora.musicplayer.core.designsystem.TrackArtwork
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.ui.TrackActions
import com.velora.musicplayer.core.ui.TrackRow
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    actions: TrackActions,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onScan: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenCollection: (kind: String, arg: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recs by viewModel.recommendations.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val greeting = stringResource(
        when (greetingPeriod(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))) {
            GreetingPeriod.Morning -> R.string.greeting_morning
            GreetingPeriod.Afternoon -> R.string.greeting_afternoon
            GreetingPeriod.Evening -> R.string.greeting_evening
            GreetingPeriod.Night -> R.string.greeting_night
        }
    )

    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "V E L O R A",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                RoundIconButton(Icons.Rounded.Translate, stringResource(R.string.cd_language), onToggleLanguage)
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Icons.Rounded.Settings, stringResource(R.string.cd_settings), onOpenSettings)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(greeting, color = MaterialTheme.colorScheme.onBackground, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.home_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(onClick = onOpenSearch)
                        .padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.search_hint_home), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (state.trackCount == 0) {
            item {
                when {
                    !permissionGranted -> EmptyStateCard(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(R.string.empty_perm_title),
                        message = stringResource(R.string.empty_perm_message),
                        primaryLabel = stringResource(R.string.empty_perm_action),
                        onPrimary = onRequestPermission,
                    )
                    state.scanState == ScanState.Scanning -> EmptyStateCard(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(R.string.scanning),
                        message = "",
                    )
                    else -> EmptyStateCard(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(R.string.empty_none_title),
                        message = stringResource(R.string.empty_none_message),
                        primaryLabel = stringResource(R.string.action_scan),
                        onPrimary = onScan,
                    )
                }
            }
            return@LazyColumn
        }
        if (state.trackCount < 0) return@LazyColumn

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { scope.launch { actions.shuffle(viewModel.allSongs()) } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) {
                    Icon(Icons.Rounded.Shuffle, null)
                    Text(stringResource(R.string.shortcut_shuffle_all), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onOpenCollection(CollectionKind.FAVORITES, "-") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Favorite, null)
                    Text(stringResource(R.string.collection_favorites), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                }
            }
        }

        if (state.recentlyPlayed.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        stringResource(R.string.section_continue),
                        actionLabel = stringResource(R.string.action_see_all),
                        onAction = { onOpenCollection(CollectionKind.RECENTLY_PLAYED, "-") },
                    )
                    TrackCardRow(state.recentlyPlayed, actions)
                }
            }
        }
        if (recs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.section_for_you)) }
            itemsIndexed(recs, key = { _, r -> "r${r.track.id}" }) { index, rec ->
                Column {
                    Text(stringResource(R.string.dna_reason, com.velora.musicplayer.core.designsystem.displayArtist(rec.reasonArtist)), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    TrackRow(rec.track, actions, onClick = { actions.play(recs.map { it.track }, index) })
                }
            }
        }
        if (state.mostPlayed.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.section_most_played), actionLabel = stringResource(R.string.action_see_all), onAction = { onOpenCollection(CollectionKind.MOST_PLAYED, "-") }) }
            itemsIndexed(state.mostPlayed, key = { _, t -> "m${t.id}" }) { index, track ->
                TrackRow(track, actions, onClick = { actions.play(state.mostPlayed, index) })
            }
        }
        if (state.favorites.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        stringResource(R.string.section_favorites),
                        actionLabel = stringResource(R.string.action_see_all),
                        onAction = { onOpenCollection(CollectionKind.FAVORITES, "-") },
                    )
                    TrackCardRow(state.favorites, actions)
                }
            }
        }
        item {
            SectionHeader(
                stringResource(R.string.section_recently_added),
                actionLabel = stringResource(R.string.action_see_all),
                onAction = { onOpenCollection(CollectionKind.RECENTLY_ADDED, "-") },
            )
        }
        itemsIndexed(state.recentlyAdded.take(8), key = { _, t -> "a${t.id}" }) { index, track ->
            TrackRow(track, actions, onClick = { actions.play(state.recentlyAdded, index) })
        }
    }
}

@Composable
private fun TrackCardRow(tracks: List<Track>, actions: TrackActions) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            Column(
                Modifier
                    .width(148.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { actions.play(tracks, index) },
            ) {
                TrackArtwork(track.id, track.album, Modifier.size(148.dp), cornerRadius = 20.dp, sizePx = 320)
                Text(
                    track.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    displayArtist(track.artist),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
