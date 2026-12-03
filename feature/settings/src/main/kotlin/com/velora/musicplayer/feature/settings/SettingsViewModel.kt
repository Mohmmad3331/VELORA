package com.velora.musicplayer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.musicplayer.core.common.ScanState
import com.velora.musicplayer.core.common.AccentTheme
import com.velora.musicplayer.core.common.ThemeMode
import android.net.Uri
import com.velora.musicplayer.core.common.FolderSummary
import com.velora.musicplayer.core.data.BackupData
import com.velora.musicplayer.core.data.BackupException
import com.velora.musicplayer.core.data.BackupRepository
import com.velora.musicplayer.core.data.RestoreResult
import com.velora.musicplayer.core.data.LibraryRepository
import com.velora.musicplayer.core.data.StatsRepository
import com.velora.musicplayer.core.datastore.CloudAsrConfig
import com.velora.musicplayer.core.datastore.LastScan
import com.velora.musicplayer.core.datastore.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val library: LibraryRepository,
    private val stats: StatsRepository,
    private val backup: BackupRepository,
    private val onlineLyrics: com.velora.musicplayer.core.data.OnlineLyricsService,
) : ViewModel() {
    val lyricsOnline: StateFlow<Boolean> = settings.lyricsOnline.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val lyricsProgress: StateFlow<com.velora.musicplayer.core.data.LyricsScanProgress> = onlineLyrics.progress
    val lyricsFound: StateFlow<Int> = onlineLyrics.foundCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    fun setLyricsOnline(enabled: Boolean) { viewModelScope.launch { settings.setLyricsOnline(enabled) } }
    suspend fun saveAllLyricsOffline(): Int = onlineLyrics.saveAllOffline()

    val folders: StateFlow<List<FolderSummary>> = library.observeFolders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val ignoredFolders: StateFlow<Set<String>> = library.observeIgnoredFolders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    fun setFolderIgnored(path: String, ignored: Boolean) { viewModelScope.launch { library.setFolderIgnored(path, ignored) } }

    suspend fun exportBackup(uri: Uri): Boolean = backup.export(uri)
    /** Returns the parsed backup or the failure reason. */
    suspend fun readBackup(uri: Uri): Result<BackupData> = try { Result.success(backup.read(uri)) } catch (e: BackupException) { Result.failure(e) }
    suspend fun applyBackup(data: BackupData): RestoreResult = backup.apply(data)

    val themeMode: StateFlow<ThemeMode> = settings.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.Dark)
    val uiStyle: StateFlow<com.velora.musicplayer.core.common.UiStyle> = settings.uiStyle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.velora.musicplayer.core.common.UiStyle.Glass)
    fun setUiStyle(style: com.velora.musicplayer.core.common.UiStyle) { viewModelScope.launch { settings.setUiStyle(style) } }
    val accentTheme: StateFlow<AccentTheme> = settings.accentTheme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccentTheme.Gold)
    val collectStats: StateFlow<Boolean> = settings.collectStats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val lastScan: StateFlow<LastScan?> = settings.lastScan.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val scanState: StateFlow<ScanState> = library.scanState

    val cloudAsr: StateFlow<CloudAsrConfig?> = settings.cloudAsr.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun saveCloudAsr(key: String, baseUrl: String, model: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            settings.setCloudAsr(
                CloudAsrConfig(
                    key,
                    baseUrl.ifBlank { CloudAsrConfig.DEFAULT_BASE_URL },
                    model.ifBlank { CloudAsrConfig.DEFAULT_MODEL },
                ),
            )
        }
    }
    fun clearCloudAsr() { viewModelScope.launch { settings.clearCloudAsr() } }

    fun setTheme(mode: ThemeMode) { viewModelScope.launch { settings.setThemeMode(mode) } }
    fun setAccentTheme(accent: AccentTheme) { viewModelScope.launch { settings.setAccentTheme(accent) } }
    fun setCollectStats(enabled: Boolean) { viewModelScope.launch { settings.setCollectStats(enabled) } }
    fun clearListeningHistory() { viewModelScope.launch { stats.clear() } }
    fun clearSearchHistory() { viewModelScope.launch { settings.clearSearchHistory() } }
    fun scan() = library.startScan()
    fun cancelScan() = library.cancelScan()
}
