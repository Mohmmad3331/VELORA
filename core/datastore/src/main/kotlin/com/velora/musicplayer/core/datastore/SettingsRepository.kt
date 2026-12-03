package com.velora.musicplayer.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.musicplayer.core.common.AccentTheme
import com.velora.musicplayer.core.common.UiStyle
import com.velora.musicplayer.core.common.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.veloraDataStore by preferencesDataStore(name = "velora_settings")

data class SavedQueue(val trackIds: List<Long>, val index: Int, val positionMs: Long)
data class LastScan(val count: Int, val atMs: Long)

/** User-provided speech-to-text API (OpenAI-compatible). The key is stored encrypted. */
data class CloudAsrConfig(val apiKey: String, val baseUrl: String, val model: String) {
    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "whisper-1"
    }
}

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.veloraDataStore

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_theme")
        val COLLECT_STATS = booleanPreferencesKey("collect_stats")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val QUEUE_IDS = stringPreferencesKey("queue_ids")
        val QUEUE_INDEX = intPreferencesKey("queue_index")
        val QUEUE_POSITION = longPreferencesKey("queue_position")
        val LAST_SCAN_COUNT = intPreferencesKey("last_scan_count")
        val LAST_SCAN_AT = longPreferencesKey("last_scan_at")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val EFFECTS = stringPreferencesKey("audio_effects")
        val CUSTOM_PRESETS = stringPreferencesKey("custom_presets")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val LYRICS_ONLINE = booleanPreferencesKey("lyrics_online")
        val ASR_KEY = stringPreferencesKey("asr_api_key_enc")
        val ASR_BASE = stringPreferencesKey("asr_base_url")
        val ASR_MODEL = stringPreferencesKey("asr_model")
    }

    val themeMode: Flow<ThemeMode> = store.data.map { ThemeMode.fromKey(it[Keys.THEME]) }
    val uiStyle: Flow<UiStyle> = store.data.map { UiStyle.fromKey(it[Keys.UI_STYLE]) }
    suspend fun setUiStyle(style: UiStyle) = store.edit { it[Keys.UI_STYLE] = style.key }
    val accentTheme: Flow<AccentTheme> = store.data.map { AccentTheme.fromKey(it[Keys.ACCENT]) }
    /** Auto-search of lyrics on LRCLIB (only title/artist/album text is sent). On by default. */
    val lyricsOnline: Flow<Boolean> = store.data.map { it[Keys.LYRICS_ONLINE] ?: true }
    suspend fun setLyricsOnline(enabled: Boolean) = store.edit { it[Keys.LYRICS_ONLINE] = enabled }
    val collectStats: Flow<Boolean> = store.data.map { it[Keys.COLLECT_STATS] ?: true }
    val searchHistory: Flow<List<String>> = store.data.map { prefs ->
        prefs[Keys.SEARCH_HISTORY]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
    }
    val lastScan: Flow<LastScan?> = store.data.map { prefs ->
        val at = prefs[Keys.LAST_SCAN_AT] ?: return@map null
        LastScan(prefs[Keys.LAST_SCAN_COUNT] ?: 0, at)
    }

    /** null = not read yet. */
    val onboardingDone: Flow<Boolean?> = store.data.map { it[Keys.ONBOARDING_DONE] ?: false }
    suspend fun setOnboardingDone() = store.edit { it[Keys.ONBOARDING_DONE] = true }

    val effects: Flow<String?> = store.data.map { it[Keys.EFFECTS] }
    val customPresets: Flow<String?> = store.data.map { it[Keys.CUSTOM_PRESETS] }
    suspend fun saveCustomPresets(serialized: String) = store.edit { it[Keys.CUSTOM_PRESETS] = serialized }
    suspend fun saveEffects(serialized: String) = store.edit { it[Keys.EFFECTS] = serialized }

    /** null when no key has been saved (or it can no longer be decrypted). */
    val cloudAsr: Flow<CloudAsrConfig?> = store.data.map { prefs ->
        val key = SecretBox.decrypt(prefs[Keys.ASR_KEY]) ?: return@map null
        CloudAsrConfig(
            key,
            prefs[Keys.ASR_BASE]?.takeIf { it.isNotBlank() } ?: CloudAsrConfig.DEFAULT_BASE_URL,
            prefs[Keys.ASR_MODEL]?.takeIf { it.isNotBlank() } ?: CloudAsrConfig.DEFAULT_MODEL,
        )
    }

    suspend fun setCloudAsr(config: CloudAsrConfig) {
        val enc = SecretBox.encrypt(config.apiKey.trim())
        store.edit {
            it[Keys.ASR_KEY] = enc
            it[Keys.ASR_BASE] = config.baseUrl.trim().trimEnd('/')
            it[Keys.ASR_MODEL] = config.model.trim()
        }
    }

    suspend fun clearCloudAsr() = store.edit {
        it.remove(Keys.ASR_KEY); it.remove(Keys.ASR_BASE); it.remove(Keys.ASR_MODEL)
    }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[Keys.THEME] = mode.key }
    suspend fun setAccentTheme(accent: AccentTheme) = store.edit { it[Keys.ACCENT] = accent.key }
    suspend fun setCollectStats(enabled: Boolean) = store.edit { it[Keys.COLLECT_STATS] = enabled }
    suspend fun collectStatsNow(): Boolean = collectStats.first()

    suspend fun addSearchHistory(query: String) {
        val q = query.trim().replace('\n', ' ')
        if (q.isEmpty()) return
        store.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
            prefs[Keys.SEARCH_HISTORY] = (listOf(q) + current.filterNot { it.equals(q, true) })
                .take(MAX_HISTORY).joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() = store.edit { it.remove(Keys.SEARCH_HISTORY) }

    suspend fun setLastScan(count: Int, atMs: Long) = store.edit {
        it[Keys.LAST_SCAN_COUNT] = count
        it[Keys.LAST_SCAN_AT] = atMs
    }

    suspend fun saveQueue(trackIds: List<Long>, index: Int) = store.edit {
        it[Keys.QUEUE_IDS] = trackIds.joinToString(",")
        it[Keys.QUEUE_INDEX] = index
    }

    suspend fun savePosition(positionMs: Long) = store.edit { it[Keys.QUEUE_POSITION] = positionMs }

    suspend fun loadQueue(): SavedQueue? {
        val prefs: Preferences = store.data.first()
        val ids = prefs[Keys.QUEUE_IDS]?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()
        if (ids.isEmpty()) return null
        return SavedQueue(ids, prefs[Keys.QUEUE_INDEX] ?: 0, prefs[Keys.QUEUE_POSITION] ?: 0L)
    }

    private companion object {
        const val MAX_HISTORY = 10
    }
}
