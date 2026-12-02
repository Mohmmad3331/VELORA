package com.velora.musicplayer.feature.audiostudio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.designsystem.EmptyStateCard
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.RoundIconButton
import com.velora.musicplayer.core.playback.AudioEffectsHub
import java.util.Locale

/**
 * Real controls over the platform equalizer / bass boost / virtualizer attached to the player's
 * audio session. The band count and ranges come from the device, never invented here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioStudioScreen(hub: AudioEffectsHub, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val caps by hub.capabilities.collectAsStateWithLifecycle()
    val settings by hub.settings.collectAsStateWithLifecycle()
    val available = caps.equalizer || caps.bassBoost || caps.virtualizer

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack)
            Text(stringResource(R.string.fx_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
        }
        if (!available) {
            EmptyStateCard(Icons.Rounded.GraphicEq, stringResource(R.string.fx_title), stringResource(R.string.fx_no_session) + "\n" + stringResource(R.string.fx_unsupported))
            return@Column
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.fx_enable), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = settings.enabled, onCheckedChange = hub::setEnabled)
        }
        if (caps.equalizer && caps.presets.isNotEmpty()) {
            Text(stringResource(R.string.fx_presets), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                caps.presets.forEachIndexed { i, name ->
                    FilterChip(selected = settings.preset == i, onClick = { hub.usePreset(i) }, label = { Text(name) }, enabled = settings.enabled)
                }
            }
        }
        if (caps.equalizer && caps.bandCentersHz.isNotEmpty()) {
            Text(stringResource(R.string.fx_bands, caps.bandCentersHz.size), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            caps.bandCentersHz.forEachIndexed { i, hz ->
                val level = settings.bandLevelsMb.getOrElse(i) { 0 }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(hzLabel(hz), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(56.dp))
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { hub.setBand(i, it.toInt()) },
                        valueRange = caps.minLevelMb.toFloat()..caps.maxLevelMb.toFloat(),
                        enabled = settings.enabled,
                        modifier = Modifier.weight(1f),
                    )
                    Text(String.format(Locale.getDefault(), "%+.1f", level / 100f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(44.dp))
                }
            }
        }
        if (caps.bassBoost) StrengthRow(stringResource(R.string.fx_bass), settings.bassStrength, settings.enabled, hub::setBass)
        if (caps.virtualizer) StrengthRow(stringResource(R.string.fx_virtualizer), settings.virtualizerStrength, settings.enabled, hub::setVirtualizer)
        OutlinedButton(onClick = hub::reset, enabled = settings.enabled) { Text(stringResource(R.string.fx_reset)) }
        Text(stringResource(R.string.fx_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StrengthRow(label: String, value: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Column {
        Text(label, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
        Slider(value = value.toFloat(), onValueChange = { onChange(it.toInt()) }, valueRange = 0f..1000f, enabled = enabled)
    }
}

private fun hzLabel(hz: Int): String =
    if (hz >= 1000) String.format(Locale.getDefault(), "%.1f kHz", hz / 1000f) else String.format(Locale.getDefault(), "%d Hz", hz)
