package com.keesedip.cartsmart.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.keesedip.cartsmart.domain.model.AppSettings
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cartsmart_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_LIST_ID = stringPreferencesKey("active_list_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SHOW_HEADER_PROGRESS = booleanPreferencesKey("show_header_progress")
        val SHOW_HISTORY = booleanPreferencesKey("show_history")
        val TAP_ROW_TO_CHECK = booleanPreferencesKey("tap_row_to_check")
        val COMPACT_MODE = booleanPreferencesKey("compact_mode")
        val SHARED_LIST_NOTIFICATIONS = booleanPreferencesKey("shared_list_notifications")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            activeListId = prefs[Keys.ACTIVE_LIST_ID] ?: DEFAULT_LIST_ID,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            showHeaderProgress = prefs[Keys.SHOW_HEADER_PROGRESS] ?: true,
            showHistory = prefs[Keys.SHOW_HISTORY] ?: true,
            tapRowToCheck = prefs[Keys.TAP_ROW_TO_CHECK] ?: true,
            compactMode = prefs[Keys.COMPACT_MODE] ?: false,
            sharedListNotificationsEnabled = prefs[Keys.SHARED_LIST_NOTIFICATIONS] ?: true,
        )
    }

    suspend fun setActiveListId(listId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_LIST_ID] = listId }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setShowHeaderProgress(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HEADER_PROGRESS] = enabled }
    }

    suspend fun setShowHistory(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HISTORY] = enabled }
    }

    suspend fun setTapRowToCheck(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TAP_ROW_TO_CHECK] = enabled }
    }

    suspend fun setCompactMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPACT_MODE] = enabled }
    }

    suspend fun setSharedListNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHARED_LIST_NOTIFICATIONS] = enabled }
    }
}
