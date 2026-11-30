package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentColorPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.nexbarDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexbar_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentColorPreset = AccentColorPreset.CYAN,
    val requestTimeoutSeconds: Int = 15,
    val defaultUserAgent: String = DEFAULT_USER_AGENT,
    val followRedirectsByDefault: Boolean = true,
    val saveSensitiveDataOptIn: Boolean = false,
    val recentToolIds: List<String> = emptyList(),
    val favoriteToolIds: Set<String> = setOf("http_lab", "url_toolkit", "encoding_lab", "jwt_inspector"),
    val activeWorkspaceId: Long = 1L
) {
    companion object {
        const val DEFAULT_USER_AGENT = "NEXBAR/1.0 (Android; Mobile Security Toolkit)"
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val TIMEOUT_SECONDS = intPreferencesKey("request_timeout_seconds")
        val DEFAULT_USER_AGENT = stringPreferencesKey("default_user_agent")
        val FOLLOW_REDIRECTS = booleanPreferencesKey("follow_redirects_default")
        val SAVE_SENSITIVE_OPT_IN = booleanPreferencesKey("save_sensitive_data_opt_in")
        val RECENT_TOOLS = stringPreferencesKey("recent_tool_ids")
        val FAVORITE_TOOLS = stringPreferencesKey("favorite_tool_ids")
        val ACTIVE_WORKSPACE_ID = longPreferencesKey("active_workspace_id")
    }

    val settingsFlow: Flow<AppSettings> = context.nexbarDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.DARK

        val accent = prefs[Keys.ACCENT_PRESET]?.let { name ->
            AccentColorPreset.entries.firstOrNull { it.name == name }
        } ?: AccentColorPreset.CYAN

        val recent = prefs[Keys.RECENT_TOOLS]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val favorites = prefs[Keys.FAVORITE_TOOLS]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: setOf("http_lab", "url_toolkit", "encoding_lab", "jwt_inspector")

        AppSettings(
            themeMode = theme,
            accentPreset = accent,
            requestTimeoutSeconds = (prefs[Keys.TIMEOUT_SECONDS] ?: 15).coerceIn(5, 60),
            defaultUserAgent = prefs[Keys.DEFAULT_USER_AGENT]?.ifBlank { AppSettings.DEFAULT_USER_AGENT }
                ?: AppSettings.DEFAULT_USER_AGENT,
            followRedirectsByDefault = prefs[Keys.FOLLOW_REDIRECTS] ?: true,
            saveSensitiveDataOptIn = prefs[Keys.SAVE_SENSITIVE_OPT_IN] ?: false,
            recentToolIds = recent,
            favoriteToolIds = favorites,
            activeWorkspaceId = prefs[Keys.ACTIVE_WORKSPACE_ID] ?: 1L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nexbarDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPreset(preset: AccentColorPreset) {
        context.nexbarDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setTimeoutSeconds(seconds: Int) {
        context.nexbarDataStore.edit { it[Keys.TIMEOUT_SECONDS] = seconds.coerceIn(5, 60) }
    }

    suspend fun setDefaultUserAgent(userAgent: String) {
        context.nexbarDataStore.edit {
            it[Keys.DEFAULT_USER_AGENT] = userAgent.ifBlank { AppSettings.DEFAULT_USER_AGENT }
        }
    }

    suspend fun setFollowRedirectsDefault(follow: Boolean) {
        context.nexbarDataStore.edit { it[Keys.FOLLOW_REDIRECTS] = follow }
    }

    suspend fun setSaveSensitiveOptIn(enabled: Boolean) {
        context.nexbarDataStore.edit { it[Keys.SAVE_SENSITIVE_OPT_IN] = enabled }
    }

    suspend fun setActiveWorkspaceId(workspaceId: Long) {
        context.nexbarDataStore.edit { it[Keys.ACTIVE_WORKSPACE_ID] = workspaceId }
    }

    suspend fun recordToolUsed(toolId: String) {
        context.nexbarDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_TOOLS]
                ?.split(",")
                ?.filter { it.isNotBlank() && it != toolId }
                ?: emptyList()
            val updated = (listOf(toolId) + current).take(8)
            prefs[Keys.RECENT_TOOLS] = updated.joinToString(",")
        }
    }

    suspend fun toggleFavoriteTool(toolId: String) {
        context.nexbarDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TOOLS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.toMutableSet()
                ?: mutableSetOf("http_lab", "url_toolkit", "encoding_lab", "jwt_inspector")
            if (!current.add(toolId)) {
                current.remove(toolId)
            }
            prefs[Keys.FAVORITE_TOOLS] = current.joinToString(",")
        }
    }

    suspend fun exportSettingsJson(): String {
        val current = settingsFlow.first()
        return JSONObject().apply {
            put("app", "NEXBAR")
            put("developer", "Motadev")
            put("themeMode", current.themeMode.name)
            put("accentPreset", current.accentPreset.name)
            put("requestTimeoutSeconds", current.requestTimeoutSeconds)
            put("defaultUserAgent", current.defaultUserAgent)
            put("followRedirectsByDefault", current.followRedirectsByDefault)
            put("saveSensitiveDataOptIn", current.saveSensitiveDataOptIn)
            put("favoriteTools", JSONArray(current.favoriteToolIds.toList()))
            put("activeWorkspaceId", current.activeWorkspaceId)
        }.toString(2)
    }
}
