package com.velora.musicplayer.feature.lyrics

import com.velora.musicplayer.core.designsystem.LocalBottomBarInset
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.data.LyricsRepository
import com.velora.musicplayer.core.designsystem.EmptyStateCard
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.RoundIconButton
import com.velora.musicplayer.core.playback.PlayerController
import java.util.Locale

/** Full-screen lyrics for whatever is playing. Reads/edits local lyrics only. */
@Composable
fun LyricsScreen(
    player: PlayerController,
    repository: LyricsRepository,
    generator: com.velora.musicplayer.core.lyricsai.LyricsGenerator,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerState by player.state.collectAsStateWithLifecycle()
    val trackId = playerState.currentTrackId
    if (trackId == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val vm: LyricsViewModel = viewModel(key = "lyrics-$trackId", factory = viewModelFactory {
        initializer { LyricsViewModel(repository, trackId) }
    })
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val failedText = stringResource(R.string.lyrics_import_failed)
    LaunchedEffect(vm) { vm.importFailed.collect { Toast.makeText(context, failedText, Toast.LENGTH_SHORT).show() } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.import(uri) }
    var editing by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(playerState.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(stringResource(R.string.np_lyrics), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            RoundIconButton(Icons.Rounded.AutoAwesome, stringResource(R.string.lyrics_generate), { generating = true }, modifier = Modifier.padding(end = 8.dp), size = 40.dp)
            if (ui is LyricsUi.Has) {
                RoundIconButton(Icons.Rounded.Edit, stringResource(R.string.lyrics_paste), { editing = true }, size = 40.dp)
                RoundIconButton(Icons.Rounded.Delete, stringResource(R.string.lyrics_delete), { vm.delete() }, modifier = Modifier.padding(start = 8.dp), size = 40.dp)
            }
        }
        GenerationStatus(generator, trackId)
        when (val current = ui) {
            LyricsUi.Loading -> Unit
            LyricsUi.None -> EmptyStateCard(
                icon = Icons.Rounded.Notes,
                title = stringResource(R.string.lyrics_empty_title),
                message = stringResource(R.string.lyrics_empty_msg),
                primaryLabel = stringResource(R.string.lyrics_import),
                onPrimary = { picker.launch(arrayOf("*/*")) },
                secondaryLabel = stringResource(R.string.lyrics_paste),
                onSecondary = { editing = true },
            )
            is LyricsUi.Has -> {
                LyricsBody(player, current.data.parsed.lines, current.data.parsed.synced, current.data.offsetMs, onOffset = vm::setOffset)
            }
        }
    }

    if (generating) GenerateLyricsDialog(generator, trackId, hasExisting = ui is LyricsUi.Has, title = playerState.title, artist = playerState.artist, onDismiss = { generating = false })
    if (editing) {
        LyricsEditorDialog(
            player = player,
            initialText = (ui as? LyricsUi.Has)?.data?.text.orEmpty(),
            onSave = { vm.save(it); editing = false },
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun LyricsBody(
    player: PlayerController,
    lines: List<com.velora.musicplayer.core.common.LyricLine>,
    synced: Boolean,
    offsetMs: Long,
    onOffset: (Long) -> Unit,
) {
    val position by player.position.collectAsStateWithLifecycle()
    val active by remember(lines, offsetMs) {
        derivedStateOf { if (synced) LrcParser.activeIndex(lines, position + offsetMs) else -1 }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(active) { if (active >= 0) listState.animateScrollToItem((active - 3).coerceAtLeast(0)) }

    if (synced) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onOffset(offsetMs - 500) }, shape = RoundedCornerShape(12.dp)) { Text("−0.5") }
            Text(
                stringResource(R.string.lyrics_offset, String.format(Locale.getDefault(), "%.1f", offsetMs / 1000f)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onOffset(offsetMs + 500) }, shape = RoundedCornerShape(12.dp)) { Text("+0.5") }
        }
    } else {
        Text(stringResource(R.string.lyrics_unsynced), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp + LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(lines) { index, line ->
            val isActive = index == active
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = synced) { player.seekTo((line.timeMs - offsetMs).coerceAtLeast(0)) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (synced) Text(
                    formatLrcTime(line.timeMs),
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )
                Text(
                    line.text.ifBlank { "♪" },
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
