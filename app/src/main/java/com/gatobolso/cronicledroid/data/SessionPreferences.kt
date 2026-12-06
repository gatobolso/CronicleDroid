package com.gatobolso.cronicledroid.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gatobolso.cronicledroid.model.ServerProfile
import com.gatobolso.cronicledroid.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "cronicle_prefs")

class SessionPreferences(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_PROFILES = stringPreferencesKey("server_profiles")
        private val KEY_ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        private val KEY_SESSION_ID = stringPreferencesKey("session_id")
        private val KEY_USERNAME = stringPreferencesKey("username")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_CHART_LIMIT = intPreferencesKey("job_chart_limit")
        private val KEY_CHART_SCALE = stringPreferencesKey("job_chart_scale")
        private val KEY_UPCOMING_VIEW = stringPreferencesKey("upcoming_view")
        private val KEY_SCHEDULE_GROUP_BY = stringPreferencesKey("schedule_group_by")
        private val KEY_SCHEDULE_COLLAPSED_GROUPS = stringSetPreferencesKey("schedule_collapsed_groups")
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        when (prefs[KEY_THEME_MODE]) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val chartLimitFlow: Flow<Int> = context.dataStore.data.map { it[KEY_CHART_LIMIT] ?: 50 }
    val chartScaleFlow: Flow<String> = context.dataStore.data.map { it[KEY_CHART_SCALE] ?: "linear" }
    val upcomingViewFlow: Flow<String> = context.dataStore.data.map { it[KEY_UPCOMING_VIEW] ?: "grid" }
    val scheduleGroupByFlow: Flow<String> = context.dataStore.data.map { it[KEY_SCHEDULE_GROUP_BY] ?: "category" }
    val scheduleCollapsedGroupsFlow: Flow<Set<String>> = context.dataStore.data.map {
        it[KEY_SCHEDULE_COLLAPSED_GROUPS] ?: emptySet()
    }

    suspend fun getProfiles(): List<ServerProfile> {
        val raw = context.dataStore.data.first()[KEY_PROFILES] ?: return emptyList()
        return runCatching { json.decodeFromString<List<ServerProfile>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveProfiles(profiles: List<ServerProfile>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PROFILES] = json.encodeToString(profiles)
        }
    }

    suspend fun getActiveProfileId(): String? = context.dataStore.data.first()[KEY_ACTIVE_PROFILE_ID]

    suspend fun setActiveProfileId(id: String?) {
        context.dataStore.edit { prefs ->
            if (id == null) prefs.remove(KEY_ACTIVE_PROFILE_ID)
            else prefs[KEY_ACTIVE_PROFILE_ID] = id
        }
    }

    suspend fun getSessionId(): String = context.dataStore.data.first()[KEY_SESSION_ID] ?: ""

    suspend fun setSessionId(sessionId: String) {
        context.dataStore.edit { prefs ->
            if (sessionId.isBlank()) prefs.remove(KEY_SESSION_ID)
            else prefs[KEY_SESSION_ID] = sessionId
        }
    }

    suspend fun getUsername(): String = context.dataStore.data.first()[KEY_USERNAME] ?: ""

    suspend fun setUsername(username: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USERNAME] = username
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setChartLimit(limit: Int) {
        context.dataStore.edit { it[KEY_CHART_LIMIT] = limit }
    }

    suspend fun setChartScale(scale: String) {
        context.dataStore.edit { it[KEY_CHART_SCALE] = scale }
    }

    suspend fun setUpcomingView(mode: String) {
        context.dataStore.edit { it[KEY_UPCOMING_VIEW] = mode }
    }

    suspend fun setScheduleGroupBy(groupBy: String) {
        context.dataStore.edit { it[KEY_SCHEDULE_GROUP_BY] = groupBy }
    }

    suspend fun setScheduleCollapsedGroup(groupKey: String, collapsed: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SCHEDULE_COLLAPSED_GROUPS]?.toMutableSet() ?: mutableSetOf()
            if (collapsed) current.add(groupKey) else current.remove(groupKey)
            prefs[KEY_SCHEDULE_COLLAPSED_GROUPS] = current
        }
    }
}
