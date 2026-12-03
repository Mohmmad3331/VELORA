package com.velora.musicplayer.feature.settings

import com.velora.musicplayer.core.designsystem.glass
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.rememberCoroutineScope
import com.velora.musicplayer.core.data.BackupData
import com.velora.musicplayer.core.data.BackupException
import kotlinx.coroutines.launch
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
    onOpenMusicDna: () -> Unit,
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
    var foldersOpen by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupData?>(null) }
    val scope = rememberCoroutineScope()
    val exportDone = stringResource(R.string.backup_done)
    val exportFailed = stringResource(R.string.backup_failed)
    val invalidText = stringResource(R.string.backup_invalid)
    val newerText = stringResource(R.string.backup_newer)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = viewModel.exportBackup(uri)
            Toast.makeText(context, if (ok) exportDone else exportFailed, Toast.LENGTH_SHORT).show()
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            viewModel.readBackup(uri).fold(
                onSuccess = { pendingRestore = it },
                onFailure = { e ->
                    val newer = (e as? BackupException)?.reason == BackupException.Reason.NewerVersion
                    Toast.makeText(context, if (newer) newerText else invalidText, Toast.LENGTH_LONG).show()
                },
            )
        }
    }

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

        Group(stringResource(R.string.settings_features)) {
            ActionText(stringResource(R.string.dna_title)) { onOpenMusicDna() }
            ActionText(stringResource(R.string.folders_excluded)) { foldersOpen = true }
        }

        Group(stringResource(R.string.output_title)) { OutputInfo() }

        Group(stringResource(R.string.backup_title)) {
            Text(stringResource(R.string.backup_desc), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            ActionText(stringResource(R.string.backup_export)) { exportLauncher.launch("velora-backup.json") }
            ActionText(stringResource(R.string.backup_restore)) { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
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

    if (foldersOpen) {
        val folders by viewModel.folders.collectAsStateWithLifecycle()
        val ignored by viewModel.ignoredFolders.collectAsStateWithLifecycle()
        val all = (folders.map { it.path } + ignored).distinct().sorted()
        AlertDialog(
            onDismissRequest = { foldersOpen = false },
            title = { Text(stringResource(R.string.folders_excluded)) },
            text = {
                Column {
                    Text(stringResource(R.string.folders_excluded_desc), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (all.isEmpty()) Text(stringResource(R.string.folders_none), modifier = Modifier.padding(top = 12.dp))
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(all, key = { it }) { path ->
                            Row(Modifier.fillMaxWidth().clickable { viewModel.setFolderIgnored(path, path !in ignored) }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = path in ignored, onCheckedChange = { viewModel.setFolderIgnored(path, it) })
                                Text(path, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { foldersOpen = false; viewModel.scan() }) { Text(stringResource(R.string.dialog_close)) } },
        )
    }
    pendingRestore?.let { data ->
        val pv = data.preview
        val resultTemplate = stringResource(R.string.backup_result)
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = { Text(stringResource(R.string.backup_confirm_body, pv.favorites, pv.playlists, pv.smartPlaylists, pv.lyrics, pv.stats)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        val r = viewModel.applyBackup(data)
                        Toast.makeText(context, String.format(resultTemplate, r.applied, r.unmatched), Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.backup_restore_btn)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
    if (licenses) AlertDialog(
        onDismissRequest = { licenses = false },
        title = { Text(stringResource(R.string.settings_licenses)) },
        text = { Text(stringResource(R.string.settings_licenses_body)) },
        confirmButton = { TextButton(onClick = { licenses = false }) { Text(stringResource(R.string.dialog_close)) } },
    )
}

@Composable
private fun OutputInfo() {
    val context = LocalContext.current
    val am = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val labels = remember(am) {
        am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).mapNotNull { d ->
            when (d.type) {
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET -> R.string.output_wired
                android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> R.string.output_bt
                android.media.AudioDeviceInfo.TYPE_USB_DEVICE, android.media.AudioDeviceInfo.TYPE_USB_HEADSET -> R.string.output_usb
                android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> null
                else -> R.string.output_other
            }
        }.distinct()
    }
    if (labels.isEmpty()) Text(stringResource(R.string.output_none), color = MaterialTheme.colorScheme.onSurface)
    labels.forEach { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurface) }
    Text(stringResource(R.string.output_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(16.dp),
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
