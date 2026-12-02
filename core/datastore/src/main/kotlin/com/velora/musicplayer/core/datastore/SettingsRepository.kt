package com.velora.musicplayer.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.musicplayer.core.common.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.veloraDataStore by preferencesDataStore(name = "velora_settings")

data class SavedQueue(val trackIds: List<Long>, val index: Int, val positionMs: Long)
data class LastScan(val count: Int, val atMs: Long)

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.veloraDataStore

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val COLLECT_STATS = booleanPreferencesKey("collect_stats")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val QUEUE_IDS = stringPreferencesKey("queue_ids")
        val QUEUE_INDEX = intPreferencesKey("queue_index")
        val QUEUE_POSITION = longPreferencesKey("queue_position")
        val LAST_SCAN_COUNT = intPreferencesKey("last_scan_count")
        val LAST_SCAN_AT = longPreferencesKey("last_scan_at")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val EFFECTS = stringPreferencesKey("audio_effects")
    }

    val themeMode: Flow<ThemeMode> = store.data.map { ThemeMode.fromKey(it[Keys.THEME]) }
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
    suspend fun saveEffects(serialized: String) = store.edit { it[Keys.EFFECTS] = serialized }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[Keys.THEME] = mode.key }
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
