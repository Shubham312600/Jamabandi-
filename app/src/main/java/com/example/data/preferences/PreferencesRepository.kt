package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jamabandiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jamabandi_prefs"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val DESKTOP_VIEWPORT = booleanPreferencesKey("desktop_viewport")
        val WEB_PORTAL_ENABLED = booleanPreferencesKey("web_portal_enabled")
        val SYNC_TOKEN_REFRESH_SECONDS = intPreferencesKey("sync_token_refresh_seconds")
    }

    val languageFlow: Flow<AppLanguage> = context.jamabandiDataStore.data.map { prefs ->
        when (prefs[Keys.LANGUAGE]) {
            AppLanguage.HINDI.code -> AppLanguage.HINDI
            else -> AppLanguage.ENGLISH
        }
    }

    val desktopViewportFlow: Flow<Boolean> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.DESKTOP_VIEWPORT] ?: true
    }

    val webPortalEnabledFlow: Flow<Boolean> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.WEB_PORTAL_ENABLED] ?: true
    }

    val syncTokenRefreshSecondsFlow: Flow<Int> = context.jamabandiDataStore.data.map { prefs ->
        (prefs[Keys.SYNC_TOKEN_REFRESH_SECONDS] ?: 120).coerceIn(0, 3600)
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setDesktopViewport(enabled: Boolean) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.DESKTOP_VIEWPORT] = enabled
        }
    }

    suspend fun setWebPortalEnabled(enabled: Boolean) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.WEB_PORTAL_ENABLED] = enabled
        }
    }

    suspend fun setSyncTokenRefreshSeconds(seconds: Int) {
        val clamped = if (seconds <= 0) 0 else seconds.coerceIn(10, 3600)
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.SYNC_TOKEN_REFRESH_SECONDS] = clamped
        }
    }
}
