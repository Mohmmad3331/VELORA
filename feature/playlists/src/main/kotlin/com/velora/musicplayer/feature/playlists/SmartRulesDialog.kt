package com.velora.musicplayer.feature.playlists

import com.velora.musicplayer.core.designsystem.VeloraSwitch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.velora.musicplayer.core.common.SmartRules
import com.velora.musicplayer.core.designsystem.R

/** [id] null means a new smart playlist. */
data class SmartEditorTarget(val id: Long?, val name: String, val rules: SmartRules)

@Composable
fun SmartRulesDialog(target: SmartEditorTarget, onSave: (String, SmartRules) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(target.name) }
    var artist by remember { mutableStateOf(target.rules.artistContains) }
    var album by remember { mutableStateOf(target.rules.albumContains) }
    var fav by remember { mutableStateOf(target.rules.onlyFavorites) }
    var minPlays by remember { mutableStateOf(target.rules.minPlayCount.toString()) }
    var days by remember { mutableStateOf(target.rules.addedWithinDays.toString()) }
    var minDur by remember { mutableStateOf(target.rules.minDurationSec.toString()) }
    var maxDur by remember { mutableStateOf(target.rules.maxDurationSec.toString()) }
    var limit by remember { mutableStateOf(target.rules.limit.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (target.id == null) R.string.smart_new else R.string.smart_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.playlist_name_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(artist, { artist = it.take(80) }, label = { Text(stringResource(R.string.smart_artist)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(album, { album = it.take(80) }, label = { Text(stringResource(R.string.smart_album)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.smart_fav), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    VeloraSwitch(fav, { fav = it })
                }
                NumberField(minPlays, R.string.smart_min_plays) { minPlays = it }
                NumberField(days, R.string.smart_added_days) { days = it }
                NumberField(minDur, R.string.smart_min_dur) { minDur = it }
                NumberField(maxDur, R.string.smart_max_dur) { maxDur = it }
                NumberField(limit, R.string.smart_limit) { limit = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        name.trim(),
                        SmartRules(
                            artistContains = artist.trim(), albumContains = album.trim(), onlyFavorites = fav,
                            minPlayCount = minPlays.toIntOrNull() ?: 0, addedWithinDays = days.toIntOrNull() ?: 0,
                            minDurationSec = minDur.toIntOrNull() ?: 0, maxDurationSec = maxDur.toIntOrNull() ?: 0,
                            limit = limit.toIntOrNull() ?: 0,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } },
    )
}

@Composable
private fun NumberField(value: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, { onChange(it.filter(Char::isDigit).take(6)) },
        label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
    )
}
