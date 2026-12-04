package com.velora.musicplayer.feature.musicdna

import com.velora.musicplayer.core.designsystem.LocalBottomBarInset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.MusicDna
import com.velora.musicplayer.core.common.NameCount
import com.velora.musicplayer.core.data.MusicDnaRepository
import com.velora.musicplayer.core.designsystem.EmptyStateCard
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.RoundIconButton
import com.velora.musicplayer.core.designsystem.displayAlbum
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.ui.TrackActions
import com.velora.musicplayer.core.ui.TrackRow
import kotlinx.coroutines.flow.Flow

/** Listening profile computed only from play counts stored on this device. */
@Composable
fun MusicDnaScreen(
    repository: MusicDnaRepository,
    actions: TrackActions,
    onClearTasteData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dna: MusicDna by (repository.observe() as Flow<MusicDna>).collectAsStateWithLifecycle(MusicDna())
    LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 20.dp + LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(stringResource(R.string.dna_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.dna_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!dna.enoughData) {
            item { EmptyStateCard(Icons.Rounded.Insights, stringResource(R.string.dna_title), stringResource(R.string.dna_not_enough, MusicDna.MIN_PLAYS_FOR_DNA)) }
            return@LazyColumn
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(dna.totalPlays.toString(), stringResource(R.string.dna_plays), Modifier.weight(1f))
                Stat(dna.playedTracks.toString(), stringResource(R.string.dna_songs), Modifier.weight(1f))
                Stat(dna.estimatedMinutes.toString(), stringResource(R.string.dna_minutes), Modifier.weight(1f))
            }
        }
        if (dna.topArtists.isNotEmpty()) item { Ranked(stringResource(R.string.dna_top_artists), dna.topArtists, true) }
        if (dna.topAlbums.isNotEmpty()) item { Ranked(stringResource(R.string.dna_top_albums), dna.topAlbums, false) }
        if (dna.recommendations.isNotEmpty()) {
            item { Text(stringResource(R.string.dna_recs), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(dna.recommendations, key = { it.track.id }) { rec ->
                Column {
                    Text(stringResource(R.string.dna_reason, displayArtist(rec.reasonArtist)), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    TrackRow(track = rec.track, actions = actions, onClick = { actions.player.playTracks(listOf(rec.track), 0) })
                }
            }
        }
        item { OutlinedButton(onClick = onClearTasteData) { Text(stringResource(R.string.dna_clear)) } }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Ranked(title: String, items: List<NameCount>, artist: Boolean) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
            items.forEachIndexed { i, it ->
                Row {
                    Text("${i + 1}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 12.dp))
                    Text(if (artist) displayArtist(it.name) else displayAlbum(it.name), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(it.count.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
