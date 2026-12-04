package com.velora.musicplayer.feature.settings

import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.fillMaxSize
import com.velora.musicplayer.core.designsystem.VeloraSwitch
import com.velora.musicplayer.core.designsystem.LocalBottomBarInset
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import com.velora.musicplayer.core.designsystem.glass
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment as UiAlignment
import com.velora.musicplayer.core.common.AccentTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
    val accent by viewModel.accentTheme.collectAsStateWithLifecycle()
    var pickingColor by remember { mutableStateOf(false) }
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

    Column(modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp + LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack)
            Text(stringResource(R.string.settings_title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
        }

        Group(stringResource(R.string.settings_lyrics_online)) {
            val lyricsOn by viewModel.lyricsOnline.collectAsStateWithLifecycle()
            val lp by viewModel.lyricsProgress.collectAsStateWithLifecycle()
            val lyricsFound by viewModel.lyricsFound.collectAsStateWithLifecycle()
            val lyricsScope = androidx.compose.runtime.rememberCoroutineScope()
            val savedMsg = stringResource(R.string.settings_lyrics_saved_all)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_lyrics_auto), color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.settings_lyrics_auto_desc), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                VeloraSwitch(checked = lyricsOn, onCheckedChange = viewModel::setLyricsOnline)
            }
            if (lyricsOn) {
                val status = when {
                    lp.pause == com.velora.musicplayer.core.data.LyricsScanProgress.Pause.Offline -> stringResource(R.string.settings_lyrics_offline)
                    lp.pause != null -> stringResource(R.string.settings_lyrics_slow)
                    lp.running -> stringResource(R.string.settings_lyrics_progress, lp.done, lp.total)
                    else -> stringResource(R.string.settings_lyrics_found, lyricsFound)
                }
                Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            ActionText(stringResource(R.string.settings_lyrics_save_all)) {
                lyricsScope.launch {
                    val n = viewModel.saveAllLyricsOffline()
                    Toast.makeText(context, String.format(savedMsg, n), Toast.LENGTH_SHORT).show()
                }
            }
        }
        Group(stringResource(R.string.settings_ai)) {
            val cloud by viewModel.cloudAsr.collectAsStateWithLifecycle()
            var keyText by remember { mutableStateOf("") }
            var baseText by remember(cloud) { mutableStateOf(cloud?.baseUrl ?: "https://api.openai.com/v1") }
            var modelText by remember(cloud) { mutableStateOf(cloud?.model ?: "whisper-1") }
            var showKey by remember { mutableStateOf(false) }
            Text(stringResource(R.string.settings_ai_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it.trim() },
                label = { Text(stringResource(R.string.settings_ai_key)) },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = { ActionText(stringResource(if (showKey) R.string.settings_ai_hide else R.string.settings_ai_show)) { showKey = !showKey } },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = baseText, onValueChange = { baseText = it },
                label = { Text(stringResource(R.string.settings_ai_base)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = modelText, onValueChange = { modelText = it },
                label = { Text(stringResource(R.string.settings_ai_model)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.settings_ai_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(
                stringResource(if (cloud != null) R.string.settings_ai_saved else R.string.settings_ai_none),
                color = if (cloud != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ActionText(stringResource(R.string.settings_ai_save)) {
                    viewModel.saveCloudAsr(keyText, baseText, modelText)
                    keyText = ""
                }
                if (cloud != null) ActionText(stringResource(R.string.settings_ai_remove)) { viewModel.clearCloudAsr(); keyText = "" }
            }
        }

        Group(stringResource(R.string.settings_appearance), initiallyOpen = true) {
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
            Text(stringResource(R.string.settings_accent), color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AccentTheme.entries.forEach { option ->
                    val swatch = Color(option.primary)
                    val selected = accent == option
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(swatch)
                            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { viewModel.setAccentTheme(option) },
                        contentAlignment = UiAlignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, stringResource(accentLabel(option)), tint = Color(0xFF14110A))
                    }
                }
                // Custom colour: the swatch shows the picked colour once chosen, a rainbow dot before.
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .border(if (accent.isCustom) 3.dp else 1.dp, if (accent.isCustom) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { pickingColor = true },
                    contentAlignment = UiAlignment.Center,
                ) {
                    if (accent.isCustom) Box(Modifier.fillMaxSize().background(Color(accent.primary)))
                    else com.velora.musicplayer.core.designsystem.RainbowDot(Modifier.fillMaxSize())
                    if (accent.isCustom) Icon(Icons.Rounded.Check, stringResource(R.string.accent_custom), tint = Color(0xFF14110A))
                }
            }
            if (pickingColor) com.velora.musicplayer.core.designsystem.ColorPickerDialog(
                initial = Color(accent.primary),
                onDismiss = { pickingColor = false },
                onConfirm = { c -> viewModel.setAccentTheme(AccentTheme.custom(c.toArgb().toLong() and 0xFFFFFFFFL)); pickingColor = false },
            )
            Text(stringResource(accentLabel(accent)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val uiStyle by viewModel.uiStyle.collectAsStateWithLifecycle()
            Text(stringResource(R.string.settings_style), color = MaterialTheme.colorScheme.onSurface)
            StyleChooser(uiStyle, currentLanguage) { viewModel.setUiStyle(it) }
            Text(styleDescription(uiStyle, currentLanguage), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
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
                VeloraSwitch(checked = collectStats, onCheckedChange = viewModel::setCollectStats)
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

/** Collapsible settings category: tap the header to open or close it. */
@Composable
private fun Group(title: String, initiallyOpen: Boolean = false, content: @Composable () -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(initiallyOpen) }
    val rotation by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.KeyboardArrowDown, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = rotation },
            )
        }
        androidx.compose.animation.AnimatedVisibility(visible = open) {
            Column(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { content() }
        }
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

private fun accentLabel(accent: AccentTheme): Int = when (accent) {
    AccentTheme.Gold -> R.string.accent_gold
    AccentTheme.Rose -> R.string.accent_rose
    AccentTheme.Ocean -> R.string.accent_ocean
    AccentTheme.Emerald -> R.string.accent_emerald
    AccentTheme.Crimson -> R.string.accent_crimson
    AccentTheme.Violet -> R.string.accent_violet
    AccentTheme.Teal -> R.string.accent_teal
    AccentTheme.Sunset -> R.string.accent_sunset
    AccentTheme.Fuchsia -> R.string.accent_fuchsia
    AccentTheme.Mint -> R.string.accent_mint
    AccentTheme.Indigo -> R.string.accent_indigo
    AccentTheme.Silver -> R.string.accent_silver
    else -> R.string.accent_custom
}

private fun builtInLabel(s: com.velora.musicplayer.core.common.UiStyle): Int? = when (s) {
    com.velora.musicplayer.core.common.UiStyle.Glass -> R.string.style_glass
    com.velora.musicplayer.core.common.UiStyle.Liquid -> R.string.style_liquid
    com.velora.musicplayer.core.common.UiStyle.Pixel -> R.string.style_pixel
    com.velora.musicplayer.core.common.UiStyle.Neon -> R.string.style_neon
    com.velora.musicplayer.core.common.UiStyle.Classic -> R.string.style_classic
    com.velora.musicplayer.core.common.UiStyle.Art -> R.string.style_art
    else -> null
}

private fun builtInDesc(s: com.velora.musicplayer.core.common.UiStyle): Int? = when (s) {
    com.velora.musicplayer.core.common.UiStyle.Glass -> R.string.style_glass_desc
    com.velora.musicplayer.core.common.UiStyle.Liquid -> R.string.style_liquid_desc
    com.velora.musicplayer.core.common.UiStyle.Pixel -> R.string.style_pixel_desc
    com.velora.musicplayer.core.common.UiStyle.Neon -> R.string.style_neon_desc
    com.velora.musicplayer.core.common.UiStyle.Classic -> R.string.style_classic_desc
    com.velora.musicplayer.core.common.UiStyle.Art -> R.string.style_art_desc
    else -> null
}

@Composable
private fun styleName(s: com.velora.musicplayer.core.common.UiStyle, lang: String): String =
    builtInLabel(s)?.let { stringResource(it) } ?: if (lang == "fa") s.fa else s.en

@Composable
private fun styleDescription(s: com.velora.musicplayer.core.common.UiStyle, lang: String): String =
    builtInDesc(s)?.let { stringResource(it) } ?: if (lang == "fa") s.descFa else s.descEn

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun StyleChooser(selected: com.velora.musicplayer.core.common.UiStyle, lang: String, onSelect: (com.velora.musicplayer.core.common.UiStyle) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.velora.musicplayer.core.common.UiStyle.entries.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(styleName(option, lang)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
            )
        }
    }
}
