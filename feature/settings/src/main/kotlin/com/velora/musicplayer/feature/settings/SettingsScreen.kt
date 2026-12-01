package com.velora.musicplayer.feature.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.ThemeMode
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.RoundIconButton
import com.velora.musicplayer.core.designsystem.quantityString
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    currentLanguage: String,
    onSetLanguage: (String) -> Unit,
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme by viewModel.themeMode.collectAsStateWithLifecycle()
    val collectStats by viewModel.collectStats.collectAsStateWithLifecycle()
    val lastScan by viewModel.lastScan.collectAsStateWithLifecycle()
    val scan by viewModel.scanState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val doneText = stringResource(R.string.settings_cleared)
    var licenses by remember { mutableStateOf(false) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack)
            Text(stringResource(R.string.settings_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
        }

        Group(stringResource(R.string.settings_appearance)) {
            Text(stringResource(R.string.settings_theme), color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = theme == mode,
                        onClick = { viewModel.setTheme(mode) },
                        label = { Text(stringResource(when (mode) { ThemeMode.Dark -> R.string.theme_dark; ThemeMode.Light -> R.string.theme_light; ThemeMode.System -> R.string.theme_system })) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(stringResource(R.string.settings_language), color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("fa" to R.string.lang_fa, "en" to R.string.lang_en).forEach { (tag, label) ->
                    FilterChip(
                        selected = currentLanguage == tag,
                        onClick = { if (currentLanguage != tag) onSetLanguage(tag) },
                        label = { Text(stringResource(label)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
                    )
                }
            }
        }

        Group(stringResource(R.string.settings_library)) {
            val last = lastScan
            Text(
                if (last == null) stringResource(R.string.settings_never_scanned)
                else stringResource(
                    R.string.settings_last_scan,
                    quantityString(R.plurals.songs_count, last.count) + " · " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last.atMs)),
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(stringResource(R.string.settings_auto_scan_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (scan == ScanState.Scanning) {
                Text(stringResource(R.string.scanning), color = MaterialTheme.colorScheme.primary)
                ActionText(stringResource(R.string.action_cancel)) { viewModel.cancelScan() }
            } else {
                ActionText(stringResource(R.string.action_scan)) { viewModel.scan() }
            }
        }

        Group(stringResource(R.string.settings_privacy)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_collect_stats), color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.settings_collect_stats_desc), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = collectStats, onCheckedChange = viewModel::setCollectStats)
            }
            ActionText(stringResource(R.string.settings_clear_history)) {
                viewModel.clearListeningHistory(); Toast.makeText(context, doneText, Toast.LENGTH_SHORT).show()
            }
            ActionText(stringResource(R.string.settings_clear_search)) {
                viewModel.clearSearchHistory(); Toast.makeText(context, doneText, Toast.LENGTH_SHORT).show()
            }
        }

        Group(stringResource(R.string.settings_about)) {
            Text(stringResource(R.string.settings_version, versionName), color = MaterialTheme.colorScheme.onSurface)
            ActionText(stringResource(R.string.settings_licenses)) { licenses = true }
            Text(stringResource(R.string.settings_roadmap), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (licenses) AlertDialog(
        onDismissRequest = { licenses = false },
        title = { Text(stringResource(R.string.settings_licenses)) },
        text = { Text(stringResource(R.string.settings_licenses_body)) },
        confirmButton = { TextButton(onClick = { licenses = false }) { Text(stringResource(R.string.dialog_close)) } },
    )
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }
    }
}

@Composable
private fun ActionText(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp),
    )
}
