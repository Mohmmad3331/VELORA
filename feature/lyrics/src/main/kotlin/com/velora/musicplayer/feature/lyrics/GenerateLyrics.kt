package com.velora.musicplayer.feature.lyrics

import com.velora.musicplayer.core.designsystem.glass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.lyricsai.GenError
import com.velora.musicplayer.core.lyricsai.GenPhase
import com.velora.musicplayer.core.lyricsai.LyricsGenerator

/** Choose the language, download the TinyASR pack if it is missing, then start generation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenerateLyricsDialog(
    generator: LyricsGenerator,
    trackId: Long,
    hasExisting: Boolean,
    title: String,
    artist: String,
    onDismiss: () -> Unit,
) {
    val installed by generator.tinyAsrInstalled.collectAsStateWithLifecycle()
    val state by generator.state.collectAsStateWithLifecycle()
    var language by remember { mutableStateOf("fa") }
    val available = generator.tinyAsrAvailable
    val downloading = state.phase == GenPhase.Downloading

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lyricsai_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.lyricsai_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.lyricsai_language), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("auto" to R.string.lyricsai_lang_auto, "fa" to R.string.lang_fa, "en" to R.string.lang_en).forEach { (code, label) ->
                        FilterChip(selected = language == code, onClick = { language = code }, label = { Text(stringResource(label)) })
                    }
                }
                Text(stringResource(R.string.lyricsai_tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.lyricsai_tiny_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!available) {
                    Text(stringResource(R.string.lyricsai_err_engine), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                } else if (downloading) {
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.lyricsai_downloading, (state.progress * 100).toInt()), style = MaterialTheme.typography.bodySmall)
                } else if (!installed) {
                    Text(stringResource(R.string.lyricsai_download_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    TextButton(onClick = { generator.deleteTinyAsr() }) { Text(stringResource(R.string.lyricsai_delete_model)) }
                }
                if (hasExisting) Text(stringResource(R.string.lyricsai_replace_warn), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (state.phase == GenPhase.Failed && state.trackId == null) Text(errorText(state.error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            when {
                !available -> Unit
                downloading -> TextButton(onClick = { generator.cancel() }) { Text(stringResource(R.string.lyricsai_cancel)) }
                !installed -> TextButton(onClick = { generator.downloadTinyAsr() }) { Text(stringResource(R.string.lyricsai_download)) }
                else -> TextButton(onClick = { generator.generate(trackId, language, title, artist); onDismiss() }) { Text(stringResource(R.string.lyricsai_start)) }
            }
        },
        dismissButton = { if (!downloading) TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } },
    )
}

/** Progress / result strip for the song currently being generated. */
@Composable
fun GenerationStatus(generator: LyricsGenerator, trackId: Long, modifier: Modifier = Modifier) {
    val state by generator.state.collectAsStateWithLifecycle()
    if (state.trackId != trackId || state.phase == GenPhase.Idle || state.phase == GenPhase.Downloading) return
    Column(
        modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (state.phase) {
            GenPhase.Decoding, GenPhase.Transcribing -> {
                Text(stringResource(if (state.phase == GenPhase.Decoding) R.string.lyricsai_decoding else R.string.lyricsai_transcribing), color = MaterialTheme.colorScheme.onSurface)
                if (state.phase == GenPhase.Transcribing && state.progress > 0f) LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton(onClick = { generator.cancel() }) { Text(stringResource(R.string.lyricsai_cancel)) }
            }
            GenPhase.Done -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.lyricsai_done), color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                TextButton(onClick = { generator.dismiss() }) { Text(stringResource(R.string.dialog_close)) }
            }
            GenPhase.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(errorText(state.error), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                TextButton(onClick = { generator.dismiss() }) { Text(stringResource(R.string.dialog_close)) }
            }
            else -> Unit
        }
    }
}

@Composable
private fun errorText(error: GenError?): String = stringResource(
    when (error) {
        GenError.Network -> R.string.lyricsai_err_network
        GenError.Decode -> R.string.lyricsai_err_decode
        GenError.Empty -> R.string.lyricsai_err_empty
        GenError.TooLong -> R.string.lyricsai_err_toolong
        else -> R.string.lyricsai_err_engine
    },
)
