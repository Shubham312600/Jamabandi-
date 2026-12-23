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

enum class AppThemeMode(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark")
}

private val Context.jamabandiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jamabandi_prefs"
)

class PreferencesRepository(private val context: Context) {

    companion object {
        const val DEFAULT_AI_BACKEND_URL =
            "https://ais-pre-qbdn73lgtldbt35vkga4qn-528403783033.asia-east1.run.app"
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val DESKTOP_VIEWPORT = booleanPreferencesKey("desktop_viewport")
        val WEB_PORTAL_ENABLED = booleanPreferencesKey("web_portal_enabled")
        val SYNC_TOKEN_REFRESH_SECONDS = intPreferencesKey("sync_token_refresh_seconds")
        val SAVE_FOLDER_URI = stringPreferencesKey("save_folder_uri")
        val SAVE_FOLDER_PATH = stringPreferencesKey("save_folder_path")
        val AI_BACKEND_URL = stringPreferencesKey("ai_backend_url")
        val AI_CONNECTION_MODE = stringPreferencesKey("ai_connection_mode")
        val AI_MODEL_ID = stringPreferencesKey("ai_model_id")
    }

    val languageFlow: Flow<AppLanguage> = context.jamabandiDataStore.data.map { prefs ->
        when (prefs[Keys.LANGUAGE]) {
            AppLanguage.HINDI.code -> AppLanguage.HINDI
            else -> AppLanguage.ENGLISH
        }
    }

    val themeModeFlow: Flow<AppThemeMode> = context.jamabandiDataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            AppThemeMode.LIGHT.code -> AppThemeMode.LIGHT
            AppThemeMode.DARK.code -> AppThemeMode.DARK
            else -> AppThemeMode.SYSTEM
        }
    }

    val desktopViewportFlow: Flow<Boolean> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.DESKTOP_VIEWPORT] ?: true
    }

    val webPortalEnabledFlow: Flow<Boolean> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.WEB_PORTAL_ENABLED] ?: true
    }

    val syncTokenRefreshSecondsFlow: Flow<Int> = context.jamabandiDataStore.data.map { prefs ->
        (prefs[Keys.SYNC_TOKEN_REFRESH_SECONDS] ?: 0).coerceIn(0, 3600)
    }

    val saveFolderUriFlow: Flow<String?> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.SAVE_FOLDER_URI]?.takeIf { it.isNotBlank() }
    }

    val saveFolderPathFlow: Flow<String?> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.SAVE_FOLDER_PATH]?.takeIf { it.isNotBlank() }
    }

    val aiBackendUrlFlow: Flow<String> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.AI_BACKEND_URL]?.takeIf { it.startsWith("https://") } ?: ""
    }

    val aiConnectionModeFlow: Flow<String> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.AI_CONNECTION_MODE]?.takeIf { it == "companion_server" || it == "direct_gemini" }
            ?: "direct_gemini"
    }

    val aiModelIdFlow: Flow<String> = context.jamabandiDataStore.data.map { prefs ->
        prefs[Keys.AI_MODEL_ID]?.takeIf { it.isNotBlank() } ?: "gemini-2.5-flash"
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.code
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

    suspend fun setSaveFolder(uriString: String, displayPath: String) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.SAVE_FOLDER_URI] = uriString
            prefs[Keys.SAVE_FOLDER_PATH] = displayPath
        }
    }

    suspend fun clearSaveFolder() {
        context.jamabandiDataStore.edit { prefs ->
            prefs.remove(Keys.SAVE_FOLDER_URI)
            prefs.remove(Keys.SAVE_FOLDER_PATH)
        }
    }

    suspend fun setAiBackendUrl(url: String) {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.isNotEmpty() && !trimmed.startsWith("https://")) return
        context.jamabandiDataStore.edit { prefs ->
            if (trimmed.isEmpty()) prefs.remove(Keys.AI_BACKEND_URL)
            else prefs[Keys.AI_BACKEND_URL] = trimmed
        }
    }

    suspend fun setAiConnectionMode(mode: String) {
        val normalized = if (mode == "companion_server") "companion_server" else "direct_gemini"
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.AI_CONNECTION_MODE] = normalized
        }
    }

    suspend fun setAiModelId(modelId: String) {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.AI_MODEL_ID] = modelId.trim().ifBlank { "gemini-2.5-flash" }
        }
    }

    suspend fun resetToDefaults() {
        context.jamabandiDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = AppLanguage.ENGLISH.code
            prefs[Keys.THEME_MODE] = AppThemeMode.SYSTEM.code
            prefs[Keys.DESKTOP_VIEWPORT] = true
            prefs[Keys.WEB_PORTAL_ENABLED] = true
            prefs[Keys.SYNC_TOKEN_REFRESH_SECONDS] = 0
            prefs.remove(Keys.SAVE_FOLDER_URI)
            prefs.remove(Keys.SAVE_FOLDER_PATH)
            prefs.remove(Keys.AI_BACKEND_URL)
            prefs[Keys.AI_CONNECTION_MODE] = "direct_gemini"
            prefs[Keys.AI_MODEL_ID] = "gemini-2.5-flash"
        }
    }
}
