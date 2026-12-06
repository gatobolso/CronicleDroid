package com.gatobolso.cronicledroid.data

import com.gatobolso.cronicledroid.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class CronicleApiException(val code: Int, override val message: String) : Exception(message)

class CronicleApiClient {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    var baseUrl: String = ""
        private set

    @Volatile
    var basePath: String = "/"
        private set

    @Volatile
    var baseApiUri: String = "/api"
        private set

    @Volatile
    var sessionId: String = ""

    @Volatile
    var apiKey: String = ""

    fun configureEndpoint(url: String, customBasePath: String = "/") {
        val trimmed = url.trim().trimEnd('/')
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val parsed = runCatching { java.net.URI(withScheme) }.getOrNull()
        val origin = if (parsed != null && !parsed.scheme.isNullOrBlank() && !parsed.host.isNullOrBlank()) {
            val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
            "${parsed.scheme}://${parsed.host}$portPart"
        } else {
            withScheme
        }
        val urlPath = parsed?.path?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }?.let { "/$it" }
        val explicitPath = customBasePath.trim().let {
            if (it.isEmpty() || it == "/") "/" else "/${it.trim('/')}"
        }
        val effectivePath = if (explicitPath == "/" && urlPath != null) urlPath else explicitPath
        baseUrl = origin
        basePath = effectivePath
        baseApiUri = if (effectivePath == "/") "/api" else "$effectivePath/api"
    }

    private fun buildEndpointUrl(path: String): String {
        val cleanEndpoint = path.trimStart('/')
        return "$baseUrl${baseApiUri.trimEnd('/')}/$cleanEndpoint"
    }

    private fun Request.Builder.withAuth(): Request.Builder {
        if (sessionId.isNotBlank()) {
            header("X-Session-Id", sessionId)
            header("Cookie", "session_id=$sessionId")
        }
        if (apiKey.isNotBlank()) {
            header("X-API-Key", apiKey)
        }
        return this
    }

    private fun logError(message: String, err: Throwable? = null) {
        runCatching { android.util.Log.e("CronicleDroid", message, err) }
    }

    private suspend inline fun <reified T> postJson(
        endpoint: String,
        bodyObj: JsonObject = JsonObject(emptyMap())
    ): T = withContext(Dispatchers.IO) {
        val bodyStr = json.encodeToString(JsonObject.serializer(), bodyObj)
        val url = buildEndpointUrl(endpoint)
        val req = Request.Builder()
            .url(url)
            .withAuth()
            .post(bodyStr.toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    throw CronicleApiException(resp.code, "HTTP ${resp.code}: ${resp.message}")
                }
                checkCodeError(raw)
                json.decodeFromString<T>(raw)
            }
        } catch (err: Exception) {
            logError("POST $endpoint failed: ${err.message}", err)
            throw err
        }
    }

    private suspend inline fun <reified T> getJson(endpoint: String): T = withContext(Dispatchers.IO) {
        val url = buildEndpointUrl(endpoint)
        val req = Request.Builder()
            .url(url)
            .withAuth()
            .get()
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    throw CronicleApiException(resp.code, "HTTP ${resp.code}: ${resp.message}")
                }
                checkCodeError(raw)
                json.decodeFromString<T>(raw)
            }
        } catch (err: Exception) {
            logError("GET $endpoint failed: ${err.message}", err)
            throw err
        }
    }

    private fun checkCodeError(raw: String) {
        runCatching {
            val obj = json.decodeFromString<GenericResponse>(raw)
            if (obj.code != 0) {
                throw CronicleApiException(obj.code, obj.description ?: "Cronicle API error (${obj.code})")
            }
        }.onFailure {
            if (it is CronicleApiException) throw it
        }
    }

    suspend fun fetchConfig(): AppConfigResponse = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(buildEndpointUrl("app/config"))
            .withAuth()
            .get()
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code}: ${resp.message}")
                }
                val raw = resp.body.string().trim()
                if (raw.isEmpty()) throw IOException("Empty config response")
                val jsonPayload = raw
                    .removePrefix("app.receiveConfig(")
                    .removeSuffix(");")
                    .removeSuffix(")")
                    .trim()
                val cfg = json.decodeFromString<AppConfigResponse>(jsonPayload)
                if (cfg.config.baseApiUri.isNotBlank()) {
                    val serverApiUri = cfg.config.baseApiUri.trim()
                    if (basePath == "/" || serverApiUri.startsWith(basePath)) {
                        baseApiUri = serverApiUri
                    }
                }
                cfg
            }
        } catch (err: Exception) {
            logError("GET app/config failed: ${err.message}", err)
            throw err
        }
    }

    // --- Auth & User ---

    suspend fun login(username: String, password: String): LoginResponse {
        val body = buildJsonObject {
            put("username", username.trim().lowercase())
            put("password", password)
        }
        return postJson("user/login", body)
    }

    suspend fun resumeSession(storedSessionId: String): LoginResponse {
        val body = buildJsonObject {
            put("session_id", storedSessionId)
        }
        return postJson("user/resume_session", body)
    }

    suspend fun logout(): GenericResponse {
        val body = buildJsonObject {
            put("session_id", sessionId)
        }
        return postJson("user/logout", body)
    }

    suspend fun createAccount(username: String, email: String, fullName: String, password: String): GenericResponse {
        return postJson("user/create", buildJsonObject {
            put("username", username.trim().lowercase())
            put("email", email.trim())
            put("full_name", fullName.trim())
            put("password", password)
        })
    }

    suspend fun forgotPassword(email: String): GenericResponse {
        return postJson("user/forgot_password", buildJsonObject {
            put("email", email.trim())
        })
    }

    suspend fun updateMyAccount(
        username: String,
        fullName: String,
        email: String,
        oldPassword: String,
        newPassword: String
    ): GenericResponse {
        return postJson("user/update", buildJsonObject {
            put("username", username)
            put("full_name", fullName)
            put("email", email)
            put("old_password", oldPassword)
            if (newPassword.isNotBlank()) put("new_password", newPassword)
        })
    }

    suspend fun deleteMyAccount(username: String, password: String): GenericResponse {
        return postJson("user/delete", buildJsonObject {
            put("username", username)
            put("password", password)
        })
    }

    suspend fun checkUserExists(username: String): GenericResponse {
        return postJson("app/check_user_exists", buildJsonObject {
            put("username", username.trim().lowercase())
        })
    }

    // --- Core App / Home / Schedule ---

    suspend fun getSchedule(): ScheduleResponse = postJson("app/get_schedule")

    suspend fun getCategories(): CategoriesResponse = postJson("app/get_categories")

    suspend fun getPlugins(): PluginsResponse = postJson("app/get_plugins")

    suspend fun getActiveJobs(): ActiveJobsResponse = postJson("app/get_active_jobs")

    suspend fun getManagerState(): ManagerStateResponse = postJson("app/get_manager_state")

    suspend fun updateManagerState(enabled: Boolean): GenericResponse {
        return postJson("app/update_manager_state", buildJsonObject {
            put("enabled", if (enabled) 1 else 0)
        })
    }

    suspend fun createEvent(payload: JsonObject): GenericResponse = postJson("app/create_event", payload)

    suspend fun updateEvent(payload: JsonObject): GenericResponse = postJson("app/update_event", payload)

    suspend fun toggleEvent(id: String, enabled: Boolean, abortJobs: Boolean = false): GenericResponse {
        return postJson("app/toggle_event", buildJsonObject {
            put("id", id)
            put("enabled", if (enabled) 1 else 0)
            if (abortJobs) put("abort_jobs", 1)
        })
    }

    suspend fun deleteEvent(id: String): GenericResponse = postJson("app/delete_event", buildJsonObject { put("id", id) })

    suspend fun runEvent(payload: JsonObject): GenericResponse = postJson("app/run_event", payload)

    suspend fun flushEventQueue(id: String): GenericResponse = postJson("app/flush_event_queue", buildJsonObject { put("id", id) })

    suspend fun getEventToken(id: String, salt: String): GenericResponse {
        return postJson("app/get_event_token", buildJsonObject {
            put("id", id)
            put("salt", salt)
        })
    }

    suspend fun exportSchedule(): GenericResponse = postJson("app/export")

    suspend fun importSchedule(txt: String): ImportResponse {
        return postJson("app/import", buildJsonObject {
            put("txt", txt)
        })
    }

    // --- History & Jobs ---

    suspend fun getHistory(offset: Int = 0, limit: Int = 25): PaginatedJobsResponse {
        return postJson("app/get_history", buildJsonObject {
            put("offset", offset)
            put("limit", limit)
        })
    }

    suspend fun getErrors(
        offset: Int = 0,
        limit: Int = 25,
        eventId: String? = null,
        errorOnly: Boolean = false,
        arg: String? = null,
        max: Int? = null
    ): PaginatedJobsResponse {
        return postJson("app/get_errors", buildJsonObject {
            put("offset", offset)
            put("limit", limit)
            if (!eventId.isNullOrBlank()) put("id", eventId)
            if (errorOnly) put("error", 1)
            if (!arg.isNullOrBlank()) put("arg", arg)
            if (max != null && max > 0) put("max", max)
        })
    }

    suspend fun getEventHistory(eventId: String, offset: Int = 0, limit: Int = 25): PaginatedJobsResponse {
        return postJson("app/get_event_history", buildJsonObject {
            put("id", eventId)
            put("offset", offset)
            put("limit", limit)
        })
    }

    suspend fun getJobDetails(jobId: String, needLog: Boolean = false): JobDetailsResponse {
        return postJson("app/get_job_details", buildJsonObject {
            put("id", jobId)
            if (needLog) put("need_log", 1)
        })
    }

    suspend fun getJobStatus(jobId: String): JobDetailsResponse {
        return postJson("app/get_job_status", buildJsonObject {
            put("id", jobId)
        })
    }

    suspend fun getLiveConsole(jobId: String, offset: Long = 0, download: Boolean = false): LiveConsoleResponse {
        val dl = if (download) "&download=1" else ""
        return getJson("app/get_live_console?id=$jobId&offset=$offset$dl")
    }

    suspend fun getJobLogText(jobId: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(buildEndpointUrl("app/get_job_log?id=$jobId"))
            .withAuth()
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body.string()
            if (!resp.isSuccessful) {
                throw CronicleApiException(resp.code, body.ifBlank { "No log file found (HTTP ${resp.code})" })
            }
            body
        }
    }

    suspend fun abortJob(jobId: String): GenericResponse = postJson("app/abort_job", buildJsonObject { put("id", jobId) })

    suspend fun abortJobs(
        category: String? = null,
        plugin: String? = null,
        event: String? = null,
        noRewind: Boolean = false
    ): GenericResponse {
        return postJson("app/abort_jobs", buildJsonObject {
            if (!category.isNullOrBlank()) put("category", category)
            if (!plugin.isNullOrBlank()) put("plugin", plugin)
            if (!event.isNullOrBlank()) put("event", event)
            if (noRewind) put("no_rewind", 1)
        })
    }

    suspend fun deleteJob(jobId: String): GenericResponse = postJson("app/delete_job", buildJsonObject { put("id", jobId) })

    // --- Admin APIs ---

    suspend fun getActivity(offset: Int = 0, limit: Int = 25): ActivityResponse {
        return postJson("app/get_activity", buildJsonObject {
            put("offset", offset)
            put("limit", limit)
        })
    }

    suspend fun getConfKeys(): ConfKeysResponse = postJson("app/get_conf_keys")

    suspend fun getConfKey(id: String): ConfKeySingleResponse = postJson("app/get_conf_key", buildJsonObject { put("id", id) })

    suspend fun createConfKey(title: String, keyValue: String, description: String, type: String): GenericResponse {
        return postJson("app/create_conf_key", buildJsonObject {
            put("title", title)
            if (type == "bool") put("key", keyValue == "true" || keyValue == "1") else put("key", keyValue)
            put("description", description)
            put("type", type)
        })
    }

    suspend fun updateConfKey(id: String, title: String, keyValue: String, description: String, type: String): GenericResponse {
        return postJson("app/update_conf_key", buildJsonObject {
            put("id", id)
            put("title", title)
            if (type == "bool") put("key", keyValue == "true" || keyValue == "1") else put("key", keyValue)
            put("description", description)
            put("type", type)
        })
    }

    suspend fun deleteConfKey(id: String, title: String): GenericResponse {
        return postJson("app/delete_conf_key", buildJsonObject {
            put("id", id)
            put("title", title)
        })
    }

    suspend fun reloadConfKeys(): GenericResponse = postJson("app/reload_conf_key")

    suspend fun getFullConfig(): FullConfigResponse = postJson("app/get_config")

    suspend fun getSecret(id: String): SecretResponse = postJson("app/get_secret", buildJsonObject { put("id", id) })

    suspend fun createSecret(id: String, data: String, description: String, encrypted: Boolean): GenericResponse {
        return postJson("app/create_secret", buildJsonObject {
            put("id", id)
            put("data", data)
            put("description", description)
            put("encrypted", encrypted)
        })
    }

    suspend fun updateSecret(id: String, data: String, description: String, encrypted: Boolean): GenericResponse {
        return postJson("app/update_secret", buildJsonObject {
            put("id", id)
            put("data", data)
            put("description", description)
            put("encrypted", encrypted)
        })
    }

    suspend fun deleteSecret(id: String): GenericResponse = postJson("app/delete_secret", buildJsonObject { put("id", id) })

    suspend fun getApiKeys(): ApiKeysResponse = postJson("app/get_api_keys")

    suspend fun getApiKey(id: String): ApiKeySingleResponse = postJson("app/get_api_key", buildJsonObject { put("id", id) })

    suspend fun createApiKey(title: String, key: String, description: String, active: Boolean, privileges: JsonObject): GenericResponse {
        return postJson("app/create_api_key", buildJsonObject {
            put("title", title)
            put("key", key)
            put("description", description)
            put("active", if (active) 1 else 0)
            put("privileges", privileges)
        })
    }

    suspend fun updateApiKey(id: String, title: String, key: String, description: String, active: Boolean, privileges: JsonObject): GenericResponse {
        return postJson("app/update_api_key", buildJsonObject {
            put("id", id)
            put("title", title)
            put("key", key)
            put("description", description)
            put("active", if (active) 1 else 0)
            put("privileges", privileges)
        })
    }

    suspend fun deleteApiKey(id: String): GenericResponse = postJson("app/delete_api_key", buildJsonObject { put("id", id) })

    suspend fun createCategory(payload: JsonObject): GenericResponse = postJson("app/create_category", payload)

    suspend fun updateCategory(payload: JsonObject): GenericResponse = postJson("app/update_category", payload)

    suspend fun deleteCategory(id: String): GenericResponse = postJson("app/delete_category", buildJsonObject { put("id", id) })

    suspend fun createPlugin(payload: JsonObject): GenericResponse = postJson("app/create_plugin", payload)

    suspend fun updatePlugin(payload: JsonObject): GenericResponse = postJson("app/update_plugin", payload)

    suspend fun deletePlugin(id: String): GenericResponse = postJson("app/delete_plugin", buildJsonObject { put("id", id) })

    suspend fun getServers(): ServersResponse = postJson("app/get_servers")

    suspend fun addServer(hostname: String): GenericResponse = postJson("app/add_server", buildJsonObject { put("hostname", hostname) })

    suspend fun removeServer(hostname: String): GenericResponse = postJson("app/remove_server", buildJsonObject { put("hostname", hostname) })

    suspend fun restartServer(hostname: String): GenericResponse = postJson("app/restart_server", buildJsonObject { put("hostname", hostname) })

    suspend fun shutdownServer(hostname: String): GenericResponse = postJson("app/shutdown_server", buildJsonObject { put("hostname", hostname) })

    suspend fun createServerGroup(title: String, regexp: String, manager: Boolean): GenericResponse {
        return postJson("app/create_server_group", buildJsonObject {
            put("title", title)
            put("regexp", regexp)
            put("manager", if (manager) 1 else 0)
        })
    }

    suspend fun updateServerGroup(id: String, title: String, regexp: String, manager: Boolean): GenericResponse {
        return postJson("app/update_server_group", buildJsonObject {
            put("id", id)
            put("title", title)
            put("regexp", regexp)
            put("manager", if (manager) 1 else 0)
        })
    }

    suspend fun deleteServerGroup(id: String): GenericResponse = postJson("app/delete_server_group", buildJsonObject { put("id", id) })

    suspend fun adminGetUsers(offset: Int = 0, limit: Int = 50): UsersResponse {
        return postJson("user/admin_get_users", buildJsonObject {
            put("offset", offset)
            put("limit", limit)
        })
    }

    suspend fun adminGetUser(username: String): GenericResponse {
        return postJson("user/admin_get_user", buildJsonObject {
            put("username", username.trim().lowercase())
        })
    }

    suspend fun adminCreateUser(
        username: String,
        fullName: String,
        email: String,
        password: String,
        active: Boolean,
        extAuth: Boolean,
        sendEmail: Boolean = true,
        privileges: JsonObject
    ): GenericResponse {
        return postJson("user/admin_create", buildJsonObject {
            put("username", username.trim().lowercase())
            put("full_name", fullName.trim())
            put("email", email.trim())
            put("password", password)
            put("active", if (active) 1 else 0)
            if (extAuth) put("ext_auth", true)
            put("send_email", if (sendEmail) 1 else 0)
            put("privileges", privileges)
        })
    }

    suspend fun adminUpdateUser(
        username: String,
        fullName: String,
        email: String,
        newPassword: String?,
        active: Boolean,
        extAuth: Boolean,
        privileges: JsonObject
    ): GenericResponse {
        return postJson("user/admin_update", buildJsonObject {
            put("username", username)
            put("full_name", fullName.trim())
            put("email", email.trim())
            if (!newPassword.isNullOrBlank()) put("new_password", newPassword)
            put("active", if (active) 1 else 0)
            put("ext_auth", extAuth)
            put("privileges", privileges)
        })
    }

    suspend fun adminDeleteUser(username: String): GenericResponse {
        return postJson("user/admin_delete", buildJsonObject { put("username", username) })
    }
}
