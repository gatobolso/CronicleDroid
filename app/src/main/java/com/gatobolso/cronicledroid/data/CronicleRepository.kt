package com.gatobolso.cronicledroid.data

import com.gatobolso.cronicledroid.model.*
import com.gatobolso.cronicledroid.ui.theme.ThemeMode
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import java.util.UUID

@Serializable
private data class SocketStatusPayload(
    val manager: Boolean = true,
    val epoch: Double? = null,
    val servers: Map<String, ServerInfo>? = null,
    val active_jobs: Map<String, JobInfo>? = null
)

data class AppSessionState(
    val isInitialized: Boolean = false,
    val isConnecting: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isApiKeyMode: Boolean = false,
    val profiles: List<ServerProfile> = emptyList(),
    val activeProfile: ServerProfile? = null,
    val serverConfig: AppConfigResponse? = null,
    val user: UserRecord? = null,
    val sessionId: String = "",
    val epoch: Double = System.currentTimeMillis() / 1000.0,
    val state: ManagerState = ManagerState(),
    val schedule: List<CronicleEvent> = emptyList(),
    val categories: List<Category> = emptyList(),
    val plugins: List<Plugin> = emptyList(),
    val serverGroups: List<ServerGroup> = emptyList(),
    val servers: Map<String, ServerInfo> = emptyMap(),
    val nearbyServers: Map<String, ServerInfo> = emptyMap(),
    val activeJobs: Map<String, JobInfo> = emptyMap(),
    val eventQueue: Map<String, Int> = emptyMap(),
    val secrets: List<SecretItem> = emptyList(),
    val upcomingRuns: List<UpcomingRun> = emptyList(),
    val socketConnected: Boolean = false,
    val errorBanner: String? = null,
    val statusBanner: String? = null
) {
    val defaultTz: String
        get() = serverConfig?.config?.tz?.takeIf { it.isNotBlank() } ?: java.util.TimeZone.getDefault().id

    val hh24: Boolean
        get() = serverConfig?.config?.ui?.hh24 == true
}

class CronicleRepository(val prefs: SessionPreferences) {

    val api = CronicleApiClient()
    private val socketManager = CronicleSocketManager(api.httpClient)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _session = MutableStateFlow(AppSessionState())
    val session: StateFlow<AppSessionState> = _session.asStateFlow()

    val themeModeFlow = prefs.themeModeFlow
    val chartLimitFlow = prefs.chartLimitFlow
    val chartScaleFlow = prefs.chartScaleFlow
    val upcomingViewFlow = prefs.upcomingViewFlow
    val scheduleGroupByFlow = prefs.scheduleGroupByFlow
    val scheduleCollapsedGroupsFlow = prefs.scheduleCollapsedGroupsFlow

    private var pollingJob: Job? = null
    private var clockTickJob: Job? = null

    init {
        observeSocket()
        bootstrap()
    }

    private fun observeSocket() {
        scope.launch {
            socketManager.connected.collect { connected ->
                _session.update { it.copy(socketConnected = connected) }
            }
        }
        scope.launch {
            socketManager.events.collect { ev ->
                when (ev) {
                    is SocketEvent.Status -> handleSocketStatus(ev.rawJson)
                    is SocketEvent.Update -> handleSocketUpdate(ev.rawJson)
                    is SocketEvent.AuthFailure -> {
                        _session.update { it.copy(errorBanner = "Socket auth failed: ${ev.reason}") }
                    }
                }
            }
        }
    }

    private fun bootstrap() {
        scope.launch {
            val profiles = prefs.getProfiles()
            val activeId = prefs.getActiveProfileId()
            val storedSession = prefs.getSessionId()
            val activeProfile = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()

            _session.update {
                it.copy(
                    profiles = profiles,
                    activeProfile = activeProfile,
                    sessionId = storedSession
                )
            }

            if (activeProfile != null) {
                api.configureEndpoint(activeProfile.baseUrl, activeProfile.basePath)
                if (activeProfile.apiKey.isNotBlank()) {
                    connectWithApiKey(activeProfile)
                } else if (storedSession.isNotBlank()) {
                    tryResumeSession(activeProfile, storedSession)
                } else {
                    loadServerConfigOnly(activeProfile)
                }
            }
            _session.update { it.copy(isInitialized = true) }
        }
    }

    suspend fun loadServerConfigOnly(profile: ServerProfile): Result<AppConfigResponse> = runCatching {
        _session.update { it.copy(isConnecting = true, errorBanner = null) }
        api.configureEndpoint(profile.baseUrl, profile.basePath)
        val cfg = api.fetchConfig()
        _session.update { it.copy(isConnecting = false, serverConfig = cfg, activeProfile = profile) }
        cfg
    }.onFailure { err ->
        android.util.Log.e("CronicleDroid", "loadServerConfigOnly failed", err)
        _session.update { it.copy(isConnecting = false, errorBanner = err.message ?: "Failed to connect") }
    }

    private suspend fun upsertProfile(
        name: String,
        baseUrl: String,
        basePath: String,
        savedUsername: String,
        apiKey: String,
        existingId: String?
    ): ServerProfile {
        val cleanUrl = baseUrl.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it"
        }
        val cleanPath = basePath.trim().ifBlank { "/" }
        val profile = ServerProfile(
            id = existingId ?: UUID.randomUUID().toString(),
            name = name.trim().ifBlank { cleanUrl.removePrefix("https://").removePrefix("http://") },
            baseUrl = cleanUrl,
            basePath = cleanPath,
            savedUsername = savedUsername,
            apiKey = apiKey.trim()
        )
        val updated = _session.value.profiles.filterNot { it.id == profile.id } + profile
        prefs.saveProfiles(updated)
        prefs.setActiveProfileId(profile.id)
        _session.update { it.copy(profiles = updated, activeProfile = profile) }
        return profile
    }

    suspend fun saveAndSelectProfile(
        name: String,
        baseUrl: String,
        basePath: String,
        apiKey: String = "",
        existingId: String? = null
    ): Result<ServerProfile> {
        val existing = _session.value.profiles.firstOrNull { it.id == existingId }
        val profile = upsertProfile(
            name = name,
            baseUrl = baseUrl,
            basePath = basePath,
            savedUsername = existing?.savedUsername ?: _session.value.activeProfile?.savedUsername.orEmpty(),
            apiKey = apiKey,
            existingId = existingId
        )
        return if (profile.apiKey.isNotBlank()) {
            connectWithApiKey(profile).map { profile }
        } else {
            loadServerConfigOnly(profile).map { profile }
        }
    }

    suspend fun selectSavedProfile(profile: ServerProfile): Result<AppConfigResponse> {
        prefs.setActiveProfileId(profile.id)
        _session.update { it.copy(activeProfile = profile, errorBanner = null) }
        return loadServerConfigOnly(profile)
    }

    suspend fun deleteProfile(profileId: String) {
        val updated = _session.value.profiles.filterNot { it.id == profileId }
        prefs.saveProfiles(updated)
        val nextActive = updated.firstOrNull()
        prefs.setActiveProfileId(nextActive?.id)
        _session.update { it.copy(profiles = updated, activeProfile = nextActive, serverConfig = null) }
    }

    suspend fun tryResumeSession(profile: ServerProfile, sessionId: String): Result<Unit> = runCatching {
        _session.update { it.copy(isConnecting = true, errorBanner = null) }
        api.configureEndpoint(profile.baseUrl, profile.basePath)
        api.sessionId = sessionId
        api.apiKey = ""
        val cfg = api.fetchConfig()
        val resp = api.resumeSession(sessionId)
        if (resp.user != null && !resp.sessionId.isNullOrBlank()) {
            applyLoginSuccess(profile, cfg, resp)
        } else {
            prefs.setSessionId("")
            api.sessionId = ""
            _session.update { it.copy(isConnecting = false, serverConfig = cfg, isLoggedIn = false) }
        }
    }.onFailure { err ->
        android.util.Log.e("CronicleDroid", "tryResumeSession failed", err)
        prefs.setSessionId("")
        api.sessionId = ""
        _session.update { it.copy(isConnecting = false, isLoggedIn = false) }
    }

    suspend fun loginWithServer(
        name: String,
        baseUrl: String,
        basePath: String,
        username: String,
        password: String,
        existingId: String? = null
    ): Result<Unit> = runCatching {
        val cleanUser = username.trim().lowercase()
        val profile = upsertProfile(
            name = name,
            baseUrl = baseUrl,
            basePath = basePath,
            savedUsername = cleanUser,
            apiKey = "",
            existingId = existingId
        )
        _session.update { it.copy(isConnecting = true, errorBanner = null) }
        api.configureEndpoint(profile.baseUrl, profile.basePath)
        api.apiKey = ""
        val cfg = api.fetchConfig()
        val resp = api.login(cleanUser, password)
        prefs.setUsername(cleanUser)
        applyLoginSuccess(profile, cfg, resp)
    }.onFailure { err ->
        android.util.Log.e("CronicleDroid", "loginWithServer failed", err)
        _session.update { it.copy(isConnecting = false, errorBanner = err.message ?: "Login failed") }
    }

    suspend fun connectWithServerApiKey(
        name: String,
        baseUrl: String,
        basePath: String,
        apiKey: String,
        existingId: String? = null
    ): Result<Unit> {
        val existing = _session.value.profiles.firstOrNull { it.id == existingId }
        val profile = upsertProfile(
            name = name,
            baseUrl = baseUrl,
            basePath = basePath,
            savedUsername = existing?.savedUsername.orEmpty(),
            apiKey = apiKey,
            existingId = existingId
        )
        return connectWithApiKey(profile)
    }

    suspend fun login(username: String, password: String): Result<Unit> = runCatching {
        val profile = _session.value.activeProfile
            ?: throw IllegalStateException("Enter the server URL first")
        loginWithServer(
            name = profile.name,
            baseUrl = profile.baseUrl,
            basePath = profile.basePath,
            username = username,
            password = password,
            existingId = profile.id
        ).getOrThrow()
    }

    suspend fun connectWithApiKey(profile: ServerProfile): Result<Unit> = runCatching {
        _session.update { it.copy(isConnecting = true, errorBanner = null) }
        api.configureEndpoint(profile.baseUrl, profile.basePath)
        api.sessionId = ""
        api.apiKey = profile.apiKey.trim()
        val cfg = api.fetchConfig()
        val schedule = api.getSchedule().rows
        val cats = runCatching { api.getCategories().rows }.getOrDefault(emptyList())
        val plugins = runCatching { api.getPlugins().rows }.getOrDefault(emptyList())
        val activeJobs = runCatching { api.getActiveJobs().jobs }.getOrDefault(emptyMap())
        val mgrState = runCatching { api.getManagerState().state }.getOrDefault(ManagerState())
        val matchedApiKey = runCatching { api.getApiKeys().rows }.getOrNull()
        val isAdminKey = matchedApiKey != null
        val keyItem = matchedApiKey?.firstOrNull { it.key == api.apiKey }
        val serversResp = if (isAdminKey) {
            runCatching { api.getServers() }.getOrNull()
        } else {
            null
        }
        val servers = serversResp?.servers ?: emptyMap()
        val nearby = serversResp?.nearby ?: emptyMap()

        val resolvedPrivileges = when {
            keyItem != null -> buildJsonObject {
                keyItem.privileges.forEach { (k, v) -> put(k, v) }
                put("admin", 1)
            }
            isAdminKey -> buildJsonObject { put("admin", 1) }
            else -> buildJsonObject {
                put("admin", 0)
                put("create_events", 1)
                put("edit_events", 1)
                put("delete_events", 1)
                put("run_events", 1)
                put("abort_events", 1)
                put("state_update", 1)
                put("disable_enable_events", 1)
            }
        }

        val pseudoUser = UserRecord(
            username = "api_key",
            fullName = keyItem?.title?.takeIf { it.isNotBlank() } ?: profile.name,
            privileges = resolvedPrivileges
        )
        _session.update {
            it.copy(
                isConnecting = false,
                isLoggedIn = true,
                isApiKeyMode = true,
                activeProfile = profile,
                serverConfig = cfg,
                user = pseudoUser,
                schedule = schedule.filter { e -> pseudoUser.hasCategoryAccess(e.category) },
                categories = cats,
                plugins = plugins,
                servers = servers,
                nearbyServers = nearby,
                activeJobs = activeJobs,
                state = mgrState,
                upcomingRuns = CronTimingUtils.computeUpcomingRuns(
                    schedule, mgrState, cats, plugins, cfg.config.tz ?: ""
                )
            )
        }
        startFallbackPolling()
        startClockTicker()
    }.onFailure { err ->
        android.util.Log.e("CronicleDroid", "connectWithApiKey failed", err)
        _session.update { it.copy(isConnecting = false, errorBanner = err.message ?: "API Key connection failed") }
    }

    private suspend fun applyLoginSuccess(profile: ServerProfile, cfg: AppConfigResponse, resp: LoginResponse) {
        val sid = resp.sessionId ?: ""
        val user = resp.user ?: throw IllegalStateException("Missing user in login response")
        api.sessionId = sid
        prefs.setSessionId(sid)

        val prunedSchedule = filterScheduleForUser(user, resp.schedule, resp.serverGroups)
        val prunedCats = filterCategoriesForUser(user, resp.categories)
        val prunedJobs = filterJobsForUser(user, resp.activeJobs, resp.serverGroups)

        _session.update {
            it.copy(
                isConnecting = false,
                isLoggedIn = true,
                isApiKeyMode = false,
                activeProfile = profile,
                serverConfig = cfg,
                user = user,
                sessionId = sid,
                epoch = resp.epoch ?: (System.currentTimeMillis() / 1000.0),
                state = resp.state,
                schedule = prunedSchedule,
                categories = prunedCats,
                plugins = resp.plugins,
                serverGroups = resp.serverGroups,
                servers = resp.servers,
                nearbyServers = resp.nearby,
                activeJobs = prunedJobs,
                eventQueue = resp.eventQueue,
                secrets = if (user.isAdmin) resp.secrets else emptyList(),
                upcomingRuns = CronTimingUtils.computeUpcomingRuns(
                    prunedSchedule, resp.state, prunedCats, resp.plugins, cfg.config.tz ?: ""
                ),
                errorBanner = null
            )
        }

        socketManager.connect(profile.baseUrl, cfg.config.basePath, sid)
        startFallbackPolling()
        startClockTicker()
    }

    suspend fun logout() {
        runCatching {
            if (!_session.value.isApiKeyMode && api.sessionId.isNotBlank()) {
                api.logout()
            }
        }
        socketManager.disconnect()
        pollingJob?.cancel()
        clockTickJob?.cancel()
        api.sessionId = ""
        api.apiKey = ""
        prefs.setSessionId("")
        _session.update {
            it.copy(
                isLoggedIn = false,
                isApiKeyMode = false,
                user = null,
                sessionId = "",
                schedule = emptyList(),
                categories = emptyList(),
                plugins = emptyList(),
                servers = emptyMap(),
                activeJobs = emptyMap(),
                eventQueue = emptyMap(),
                secrets = emptyList(),
                upcomingRuns = emptyList(),
                statusBanner = "Logged out"
            )
        }
    }

    fun refreshAllData() {
        scope.launch { refreshAll() }
    }

    suspend fun refreshAll(): Result<Unit> = runCatching {
        val schedule = api.getSchedule().rows
        val cats = api.getCategories().rows
        val plugins = api.getPlugins().rows
        val activeJobs = api.getActiveJobs().jobs
        val mgrState = api.getManagerState().state
        val serversResp = if (_session.value.user?.isAdmin == true) {
            runCatching { api.getServers() }.getOrNull()
        } else {
            null
        }
        val servers = serversResp?.servers ?: _session.value.servers
        val nearby = serversResp?.nearby ?: _session.value.nearbyServers
        val user = _session.value.user
        val groups = _session.value.serverGroups
        val prunedSchedule = if (user != null) filterScheduleForUser(user, schedule, groups) else schedule
        val prunedCats = if (user != null) filterCategoriesForUser(user, cats) else cats
        val prunedJobs = if (user != null) filterJobsForUser(user, activeJobs, groups) else activeJobs

        _session.update { cur ->
            cur.copy(
                schedule = prunedSchedule,
                categories = prunedCats,
                plugins = plugins,
                activeJobs = prunedJobs,
                state = mgrState,
                servers = servers,
                nearbyServers = nearby,
                upcomingRuns = CronTimingUtils.computeUpcomingRuns(
                    prunedSchedule, mgrState, prunedCats, plugins, cur.defaultTz
                )
            )
        }
    }.onFailure { err ->
        _session.update { it.copy(errorBanner = err.message ?: "Refresh failed") }
    }

    private fun startFallbackPolling() {
        pollingJob?.cancel()
        pollingJob = scope.launch {
            while (isActive) {
                delay(if (_session.value.socketConnected) 15_000L else 4_000L)
                if (!_session.value.isLoggedIn) continue
                runCatching {
                    val activeJobs = api.getActiveJobs().jobs
                    val mgrState = api.getManagerState().state
                    val user = _session.value.user
                    val groups = _session.value.serverGroups
                    val prunedJobs = if (user != null) filterJobsForUser(user, activeJobs, groups) else activeJobs
                    _session.update { cur ->
                        cur.copy(
                            activeJobs = prunedJobs,
                            state = mgrState,
                            upcomingRuns = CronTimingUtils.computeUpcomingRuns(
                                cur.schedule, mgrState, cur.categories, cur.plugins, cur.defaultTz
                            )
                        )
                    }
                }
            }
        }
    }

    private fun startClockTicker() {
        clockTickJob?.cancel()
        clockTickJob = scope.launch {
            while (isActive) {
                delay(1000L)
                if (_session.value.isLoggedIn && !_session.value.socketConnected) {
                    _session.update { it.copy(epoch = it.epoch + 1.0) }
                }
            }
        }
    }

    private fun handleSocketStatus(rawJson: String) {
        runCatching {
            val status = api.json.decodeFromString<SocketStatusPayload>(rawJson)
            if (!status.manager) return
            val user = _session.value.user
            val groups = _session.value.serverGroups
            val jobs = status.active_jobs?.let {
                if (user != null) filterJobsForUser(user, it, groups) else it
            }
            _session.update { cur ->
                cur.copy(
                    epoch = status.epoch ?: cur.epoch,
                    servers = status.servers ?: cur.servers,
                    activeJobs = jobs ?: cur.activeJobs
                )
            }
        }
    }

    private fun handleSocketUpdate(rawJson: String) {
        runCatching {
            val obj = api.json.decodeFromString<JsonObject>(rawJson)
            val user = _session.value.user
            val cur = _session.value

            var newSchedule = cur.schedule
            var newCats = cur.categories
            var newPlugins = cur.plugins
            var newGroups = cur.serverGroups
            var newServers = cur.servers
            var newNearby = cur.nearbyServers
            var newSecrets = cur.secrets
            var newState = cur.state
            var newQueues = cur.eventQueue

            obj["server_groups"]?.let {
                newGroups = api.json.decodeFromJsonElement<List<ServerGroup>>(it)
            }
            obj["categories"]?.let {
                val decoded = api.json.decodeFromJsonElement<List<Category>>(it)
                newCats = if (user != null) filterCategoriesForUser(user, decoded) else decoded
            }
            obj["plugins"]?.let {
                newPlugins = api.json.decodeFromJsonElement<List<Plugin>>(it)
            }
            obj["schedule"]?.let {
                val decoded = api.json.decodeFromJsonElement<List<CronicleEvent>>(it)
                newSchedule = if (user != null) filterScheduleForUser(user, decoded, newGroups) else decoded
            }
            obj["servers"]?.let {
                newServers = api.json.decodeFromJsonElement<Map<String, ServerInfo>>(it)
            }
            obj["nearby"]?.let {
                newNearby = api.json.decodeFromJsonElement<Map<String, ServerInfo>>(it)
            }
            obj["secrets"]?.let { elem ->
                runCatching {
                    val decoded = api.json.decodeFromJsonElement<List<SecretItem>>(elem)
                    newSecrets = decoded
                }
            }
            obj["state"]?.let {
                newState = api.json.decodeFromJsonElement<ManagerState>(it)
            }
            obj["eventQueue"]?.let {
                newQueues = api.json.decodeFromJsonElement<Map<String, Int>>(it)
            }

            val newUpcoming = CronTimingUtils.computeUpcomingRuns(
                newSchedule, newState, newCats, newPlugins, cur.defaultTz
            )
            _session.update {
                it.copy(
                    schedule = newSchedule,
                    categories = newCats,
                    plugins = newPlugins,
                    serverGroups = newGroups,
                    servers = newServers,
                    nearbyServers = newNearby,
                    secrets = newSecrets,
                    state = newState,
                    eventQueue = newQueues,
                    upcomingRuns = newUpcoming
                )
            }
        }
    }

    private fun filterScheduleForUser(
        user: UserRecord,
        items: List<CronicleEvent>,
        groups: List<ServerGroup>
    ): List<CronicleEvent> {
        if (!user.isCategoryLimited && !user.isGroupLimited) return items
        return items.filter { user.hasCategoryAccess(it.category) && user.hasGroupAccess(it.target, groups) }
    }

    private fun filterCategoriesForUser(user: UserRecord, cats: List<Category>): List<Category> {
        if (!user.isCategoryLimited) return cats
        return cats.filter { user.hasCategoryAccess(it.id) }
    }

    private fun filterJobsForUser(
        user: UserRecord,
        jobs: Map<String, JobInfo>,
        groups: List<ServerGroup>
    ): Map<String, JobInfo> {
        if (!user.isCategoryLimited && !user.isGroupLimited) return jobs
        return jobs.filterValues { user.hasCategoryAccess(it.category) && user.hasGroupAccess(it.target, groups) }
    }

    suspend fun toggleScheduler(enabled: Boolean): Result<Unit> = runCatching {
        api.updateManagerState(enabled)
        _session.update { cur ->
            cur.copy(
                state = cur.state.copy(enabled = enabled),
                statusBanner = if (enabled) "Scheduler enabled" else "Scheduler disabled"
            )
        }
    }.onFailure { err ->
        _session.update { it.copy(errorBanner = err.message) }
    }

    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)
    suspend fun setChartLimit(limit: Int) = prefs.setChartLimit(limit)
    suspend fun setChartScale(scale: String) = prefs.setChartScale(scale)
    suspend fun setUpcomingView(mode: String) = prefs.setUpcomingView(mode)
    suspend fun setScheduleGroupBy(groupBy: String) = prefs.setScheduleGroupBy(groupBy)
    suspend fun setScheduleCollapsedGroup(groupKey: String, collapsed: Boolean) =
        prefs.setScheduleCollapsedGroup(groupKey, collapsed)

    fun updateCurrentUser(user: UserRecord) {
        _session.update { it.copy(user = user) }
    }

    fun updateLocalSecretMeta(id: String, removed: Boolean, size: Int = 0, encrypted: Boolean = true) {
        _session.update { cur ->
            val updated = cur.secrets.filterNot { it.id == id } + if (removed) {
                emptyList()
            } else {
                listOf(SecretItem(id = id, size = size, encrypted = encrypted))
            }
            cur.copy(secrets = updated)
        }
    }

    fun upsertLocalServerGroup(group: ServerGroup) {
        _session.update { cur ->
            val updated = cur.serverGroups.filterNot { it.id == group.id } + group
            cur.copy(serverGroups = updated)
        }
    }

    fun removeLocalServerGroup(id: String) {
        _session.update { cur ->
            cur.copy(serverGroups = cur.serverGroups.filterNot { it.id == id })
        }
    }

    fun showMessage(msg: String) {
        _session.update { it.copy(statusBanner = msg, errorBanner = null) }
    }

    fun showError(msg: String) {
        _session.update { it.copy(errorBanner = msg) }
    }

    fun clearBanners() {
        _session.update { it.copy(statusBanner = null, errorBanner = null) }
    }
}
