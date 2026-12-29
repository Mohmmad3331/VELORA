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
import com.velora.musicplayer.core.lyricsai.SpeechEngine
import com.velora.musicplayer.core.lyricsai.WhisperModel

/** Choose language and model, download the model if missing, then start generation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenerateLyricsDialog(
    generator: LyricsGenerator,
    trackId: Long,
    hasExisting: Boolean,
    onDismiss: () -> Unit,
) {
    val installed by generator.installed.collectAsStateWithLifecycle()
    val state by generator.state.collectAsStateWithLifecycle()
    var language by remember { mutableStateOf("auto") }
    var model by remember { mutableStateOf(WhisperModel.Small) }
    val cloudReady by generator.cloudReady.collectAsStateWithLifecycle()
    val tinyInstalled by generator.tinyAsrInstalled.collectAsStateWithLifecycle()
    val tinyAvailable = generator.tinyAsrAvailable
    var engine by remember(cloudReady) { mutableStateOf(if (cloudReady) SpeechEngine.Cloud else if (tinyAvailable) SpeechEngine.TinyAsr else SpeechEngine.Whisper) }
    val useCloud = engine == SpeechEngine.Cloud
    val useTiny = engine == SpeechEngine.TinyAsr
    val isInstalled = if (useTiny) tinyInstalled else model in installed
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
                Text(stringResource(R.string.lyricsai_engine), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = useTiny, onClick = { engine = SpeechEngine.TinyAsr }, enabled = tinyAvailable && !downloading, label = { Text(stringResource(R.string.lyricsai_engine_tiny)) })
                    FilterChip(selected = engine == SpeechEngine.Whisper, onClick = { engine = SpeechEngine.Whisper }, enabled = !downloading, label = { Text(stringResource(R.string.lyricsai_engine_local)) })
                    FilterChip(selected = useCloud, onClick = { engine = SpeechEngine.Cloud }, enabled = cloudReady && !downloading, label = { Text(stringResource(R.string.lyricsai_engine_cloud)) })
                }
                if (useTiny) Text(stringResource(R.string.lyricsai_tiny_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!cloudReady) Text(stringResource(R.string.lyricsai_cloud_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (useCloud) Text(stringResource(R.string.lyricsai_cloud_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (engine == SpeechEngine.Whisper) Text(stringResource(R.string.lyricsai_model), style = MaterialTheme.typography.labelLarge)
                if (engine == SpeechEngine.Whisper) WhisperModel.entries.forEach { m ->
                    FilterChip(
                        selected = model == m, onClick = { model = m }, enabled = !downloading,
                        label = { Text(stringResource(if (m == WhisperModel.Base) R.string.lyricsai_model_base else R.string.lyricsai_model_small)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (useCloud) {
                    // No download needed with a personal API key.
                } else if (downloading) {
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.lyricsai_downloading, (state.progress * 100).toInt()), style = MaterialTheme.typography.bodySmall)
                } else if (!isInstalled) {
                    Text(stringResource(R.string.lyricsai_download_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    TextButton(onClick = { if (useTiny) generator.deleteTinyAsr() else generator.deleteModel(model) }) { Text(stringResource(R.string.lyricsai_delete_model)) }
                }
                if (hasExisting) Text(stringResource(R.string.lyricsai_replace_warn), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (state.phase == GenPhase.Failed && state.trackId == null) Text(errorText(state.error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            when {
                useCloud -> TextButton(onClick = { generator.generate(trackId, model, language, SpeechEngine.Cloud); onDismiss() }) { Text(stringResource(R.string.lyricsai_start)) }
                downloading -> TextButton(onClick = { generator.cancel() }) { Text(stringResource(R.string.lyricsai_cancel)) }
                !isInstalled -> TextButton(onClick = { if (useTiny) generator.downloadTinyAsr() else generator.downloadModel(model) }) { Text(stringResource(R.string.lyricsai_download)) }
                else -> TextButton(onClick = { generator.generate(trackId, model, language, engine); onDismiss() }) { Text(stringResource(R.string.lyricsai_start)) }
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
        GenError.Auth -> R.string.lyricsai_err_auth
        GenError.RateLimit -> R.string.lyricsai_err_limit
        else -> R.string.lyricsai_err_engine
    },
)
