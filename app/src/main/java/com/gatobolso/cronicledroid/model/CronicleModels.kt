package com.gatobolso.cronicledroid.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Cronicle Node.js endpoints often mix 0/1 and false/true booleans.
 */
object FlexibleBooleanSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleBoolean", PrimitiveKind.BOOLEAN)

    override fun deserialize(decoder: Decoder): Boolean {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeBoolean()
        val elem = jsonDecoder.decodeJsonElement()
        return when (elem) {
            is JsonPrimitive -> {
                elem.booleanOrNull
                    ?: elem.intOrNull?.let { it != 0 }
                    ?: elem.doubleOrNull?.let { it != 0.0 }
                    ?: (elem.content.equals("true", ignoreCase = true) || elem.content == "1")
            }
            else -> false
        }
    }

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }
}

/**
 * Cronicle sets `timing` to `false` for interval/repeat/on-demand events or a JSON object when scheduled.
 */
object FlexibleTimingSerializer : KSerializer<EventTiming?> {
    override val descriptor: SerialDescriptor = EventTiming.serializer().descriptor

    override fun deserialize(decoder: Decoder): EventTiming? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        val elem = jsonDecoder.decodeJsonElement()
        if (elem is JsonObject) {
            return jsonDecoder.json.decodeFromJsonElement(EventTiming.serializer(), elem)
        }
        return null
    }

    override fun serialize(encoder: Encoder, value: EventTiming?) {
        if (value == null) {
            encoder.encodeBoolean(false)
        } else {
            encoder.encodeSerializableValue(EventTiming.serializer(), value)
        }
    }
}

/**
 * Cronicle error codes can be integer `0`, non-zero error codes, or string `"manager"`.
 */
object FlexibleCodeSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleCode", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeInt()
        val elem = jsonDecoder.decodeJsonElement()
        if (elem is JsonPrimitive) {
            return elem.intOrNull ?: if (elem.content == "0") 0 else -1
        }
        return 0
    }

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }
}

/**
 * Cronicle JS/Node endpoints can send `false`, `null`, `""`, doubles, or numeric strings for Int fields.
 */
object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeInt()
        val elem = jsonDecoder.decodeJsonElement()
        if (elem is JsonPrimitive) {
            elem.intOrNull?.let { return it }
            elem.doubleOrNull?.let { return it.toInt() }
            if (elem.booleanOrNull != null) return 0
            val s = elem.content.trim()
            return s.toIntOrNull() ?: s.toDoubleOrNull()?.toInt() ?: 0
        }
        return 0
    }

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }
}

/**
 * Cronicle JS/Node endpoints can send `false`, `null`, `""`, doubles, or numeric strings for Long fields.
 */
object FlexibleLongSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLong", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): Long {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeLong()
        val elem = jsonDecoder.decodeJsonElement()
        if (elem is JsonPrimitive) {
            elem.longOrNull?.let { return it }
            elem.doubleOrNull?.let { return it.toLong() }
            if (elem.booleanOrNull != null) return 0L
            val s = elem.content.trim()
            return s.toLongOrNull() ?: s.toDoubleOrNull()?.toLong() ?: 0L
        }
        return 0L
    }

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }
}

/**
 * Cronicle JS/Node endpoints can send `false`, `null`, `""`, or numeric strings for Double fields.
 */
object FlexibleDoubleSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeDouble()
        val elem = jsonDecoder.decodeJsonElement()
        if (elem is JsonPrimitive) {
            elem.doubleOrNull?.let { return it }
            if (elem.booleanOrNull != null) return 0.0
            return elem.content.trim().toDoubleOrNull() ?: 0.0
        }
        return 0.0
    }

    override fun serialize(encoder: Encoder, value: Double) {
        encoder.encodeDouble(value)
    }
}

/**
 * Cronicle JS/Node endpoints can send `false`, `null`, or numbers (e.g. `uid: 0`) for String fields.
 */
object FlexibleStringSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val elem = jsonDecoder.decodeJsonElement()
        return when (elem) {
            is JsonNull -> ""
            is JsonPrimitive -> {
                if (elem.isString) elem.content
                else if (elem.booleanOrNull != null) ""
                else elem.content
            }
            else -> ""
        }
    }

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }
}

object FlexibleNullableStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleNullableString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val elem = jsonDecoder.decodeJsonElement()
        return when (elem) {
            is JsonNull -> null
            is JsonPrimitive -> {
                if (elem.isString) elem.content
                else if (elem.booleanOrNull != null) null
                else elem.content
            }
            else -> null
        }
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}

object FlexibleJsonObjectSerializer : KSerializer<JsonObject> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): JsonObject {
        val jsonDecoder = decoder as? JsonDecoder ?: return JsonObject(emptyMap())
        return (jsonDecoder.decodeJsonElement() as? JsonObject) ?: JsonObject(emptyMap())
    }

    override fun serialize(encoder: Encoder, value: JsonObject) {
        encoder.encodeSerializableValue(JsonObject.serializer(), value)
    }
}

object FlexibleNullableJsonObjectSerializer : KSerializer<JsonObject?> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): JsonObject? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        return jsonDecoder.decodeJsonElement() as? JsonObject
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: JsonObject?) {
        if (value == null) encoder.encodeNull() else encoder.encodeSerializableValue(JsonObject.serializer(), value)
    }
}

object FlexibleIntListSerializer : KSerializer<List<Int>> {
    private val delegate = ListSerializer(Int.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<Int> {
        val jsonDecoder = decoder as? JsonDecoder ?: return emptyList()
        val arr = jsonDecoder.decodeJsonElement() as? JsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            val prim = elem as? JsonPrimitive ?: return@mapNotNull null
            prim.intOrNull ?: prim.doubleOrNull?.toInt() ?: prim.content.trim().toIntOrNull()
        }
    }

    override fun serialize(encoder: Encoder, value: List<Int>) {
        encoder.encodeSerializableValue(delegate, value)
    }
}

object FlexibleStringListSerializer : KSerializer<List<String>> {
    private val delegate = ListSerializer(String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<String> {
        val jsonDecoder = decoder as? JsonDecoder ?: return emptyList()
        val arr = jsonDecoder.decodeJsonElement() as? JsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            when (elem) {
                is JsonNull -> null
                is JsonPrimitive -> if (elem.isString) elem.content else if (elem.booleanOrNull != null) null else elem.content
                else -> null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>) {
        encoder.encodeSerializableValue(delegate, value)
    }
}

object FlexibleIntMapSerializer : KSerializer<Map<String, Int>> {
    private val delegate = MapSerializer(String.serializer(), Int.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): Map<String, Int> {
        val jsonDecoder = decoder as? JsonDecoder ?: return emptyMap()
        val obj = jsonDecoder.decodeJsonElement() as? JsonObject ?: return emptyMap()
        return obj.mapValues { (_, elem) ->
            val prim = elem as? JsonPrimitive
            prim?.intOrNull ?: prim?.doubleOrNull?.toInt() ?: prim?.content?.trim()?.toIntOrNull() ?: 0
        }
    }

    override fun serialize(encoder: Encoder, value: Map<String, Int>) {
        encoder.encodeSerializableValue(delegate, value)
    }
}

@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val baseUrl: String,
    val basePath: String = "/",
    val savedUsername: String = "",
    val apiKey: String = ""
)

@Serializable
data class AppConfigResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val version: String? = null,
    val config: ClientConfig = ClientConfig(),
    val port: Int? = null,
    @SerialName("manager_hostname")
    val managerHostname: String? = null,
    val servers: Map<String, ServerStub> = emptyMap()
)

@Serializable
data class ServerStub(
    val hostname: String = "",
    val ip: String = ""
)

@Serializable
data class PrivilegeDef(
    val id: String = "",
    val title: String = ""
)

val DEFAULT_CRONICLE_PRIVILEGES = listOf(
    PrivilegeDef("admin", "Administrator"),
    PrivilegeDef("create_events", "Create Events"),
    PrivilegeDef("edit_events", "Edit Events"),
    PrivilegeDef("delete_events", "Delete Events"),
    PrivilegeDef("run_events", "Run Events"),
    PrivilegeDef("abort_events", "Abort Events"),
    PrivilegeDef("state_update", "Toggle Scheduler"),
    PrivilegeDef("disable_enable_events", "Disable/Enable Events")
)

@Serializable
data class ClientConfig(
    val name: String = "Cronicle",
    val tz: String? = null,
    val debug: Int = 0,
    @SerialName("base_api_uri")
    val baseApiUri: String = "/api",
    @SerialName("base_path")
    val basePath: String = "/",
    @SerialName("free_accounts")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val freeAccounts: Boolean = false,
    @SerialName("external_users")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val externalUsers: Boolean = false,
    @SerialName("external_user_api")
    val externalUserApi: String = "",
    val ui: UiConfig = UiConfig(),
    @Serializable(with = FlexibleBooleanSerializer::class)
    val oauth: Boolean = false,
    @SerialName("oauth_button_label")
    val oauthButtonLabel: String = "SSO",
    @SerialName("oauth_only")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val oauthOnly: Boolean = false,
    @SerialName("oauth_auto_login")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val oauthAutoLogin: Boolean = false,
    @SerialName("live_log_page_size")
    val liveLogPageSize: Int = 8192,
    @SerialName("privilege_list")
    val privilegeList: List<PrivilegeDef> = emptyList()
)

@Serializable
data class UiConfig(
    @Serializable(with = FlexibleBooleanSerializer::class)
    val hh24: Boolean = false,
    @SerialName("job_chart_limit")
    val jobChartLimit: Int = 50,
    @SerialName("job_chart_scale")
    val jobChartScale: String = "linear",
    @SerialName("err_rate")
    val errRate: Double = 0.03
)

@Serializable
data class UserRecord(
    val username: String = "",
    @SerialName("full_name")
    val fullName: String = "",
    val email: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val active: Boolean = true,
    @SerialName("ext_auth")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val extAuth: Boolean = false,
    @SerialName("group_auth")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val groupAuth: Boolean = false,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val created: Double? = null,
    val modified: Double? = null,
    val privileges: JsonObject = JsonObject(emptyMap())
) {
    fun hasPrivilege(key: String): Boolean {
        val isAdmin = privileges.boolOrInt("admin")
        if (isAdmin) return true
        if (key == "disable_enable_events" && privileges.boolOrInt("edit_events")) return true
        return privileges.boolOrInt(key)
    }

    val isAdmin: Boolean
        get() = privileges.boolOrInt("admin")

    val isCategoryLimited: Boolean
        get() = !isAdmin && privileges.boolOrInt("cat_limit")

    val isGroupLimited: Boolean
        get() = !isAdmin && privileges.boolOrInt("grp_limit")

    fun hasCategoryAccess(catId: String): Boolean {
        if (isAdmin || !isCategoryLimited) return true
        return privileges.boolOrInt("cat_$catId")
    }

    fun hasGroupAccess(targetId: String, serverGroups: List<ServerGroup>): Boolean {
        if (isAdmin || !isGroupLimited) return true
        if (privileges.boolOrInt("grp_$targetId")) return true
        if (serverGroups.any { it.id == targetId }) return false
        return serverGroups.any { group ->
            runCatching { Regex(group.regexp).containsMatchIn(targetId) }.getOrDefault(false) &&
                privileges.boolOrInt("grp_${group.id}")
        }
    }
}

fun JsonObject.boolOrInt(key: String): Boolean {
    val prim = this[key] as? JsonPrimitive ?: return false
    return prim.booleanOrNull
        ?: prim.intOrNull?.let { it != 0 }
        ?: (prim.content == "1" || prim.content.equals("true", ignoreCase = true))
}

@Serializable
data class LoginResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val username: String? = null,
    @SerialName("session_id")
    val sessionId: String? = null,
    val user: UserRecord? = null,
    val epoch: Double? = null,
    val servers: Map<String, ServerInfo> = emptyMap(),
    val activeJobs: Map<String, JobInfo> = emptyMap(),
    @Serializable(with = FlexibleIntMapSerializer::class)
    val eventQueue: Map<String, Int> = emptyMap(),
    val state: ManagerState = ManagerState(),
    val schedule: List<CronicleEvent> = emptyList(),
    val categories: List<Category> = emptyList(),
    val plugins: List<Plugin> = emptyList(),
    val secrets: List<SecretItem> = emptyList(),
    @SerialName("server_groups")
    val serverGroups: List<ServerGroup> = emptyList(),
    val nearby: Map<String, ServerInfo> = emptyMap()
)

@Serializable
data class GenericResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val id: String? = null,
    @Serializable(with = FlexibleStringListSerializer::class)
    val ids: List<String> = emptyList(),
    @Serializable(with = FlexibleIntSerializer::class)
    val queue: Int? = null,
    val token: String? = null,
    @SerialName("user_exists")
    val userExists: Boolean? = null,
    val user: UserRecord? = null,
    val data: String? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val count: Int? = null
)

@Serializable
data class ManagerState(
    @Serializable(with = FlexibleBooleanSerializer::class)
    val enabled: Boolean = true,
    val cursors: Map<String, Double> = emptyMap(),
    val stats: ManagerStats = ManagerStats()
)

@Serializable
data class ManagerStats(
    @SerialName("jobs_completed")
    @Serializable(with = FlexibleIntSerializer::class)
    val jobsCompleted: Int = 0,
    @SerialName("jobs_failed")
    @Serializable(with = FlexibleIntSerializer::class)
    val jobsFailed: Int = 0,
    @SerialName("jobs_log_size")
    @Serializable(with = FlexibleLongSerializer::class)
    val jobsLogSize: Long = 0,
    @Serializable(with = FlexibleIntMapSerializer::class)
    val errorLog: Map<String, Int> = emptyMap()
)

@Serializable
data class EventTiming(
    @Serializable(with = FlexibleIntListSerializer::class)
    val years: List<Int> = emptyList(),
    @Serializable(with = FlexibleIntListSerializer::class)
    val months: List<Int> = emptyList(),
    @Serializable(with = FlexibleIntListSerializer::class)
    val days: List<Int> = emptyList(),
    @Serializable(with = FlexibleIntListSerializer::class)
    val weekdays: List<Int> = emptyList(),
    @Serializable(with = FlexibleIntListSerializer::class)
    val hours: List<Int> = emptyList(),
    @Serializable(with = FlexibleIntListSerializer::class)
    val minutes: List<Int> = emptyList()
)

@Serializable
data class CronicleEvent(
    @Serializable(with = FlexibleStringSerializer::class)
    val id: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val title: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val enabled: Boolean = true,
    @Serializable(with = FlexibleStringSerializer::class)
    val category: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val target: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val plugin: String = "",
    @Serializable(with = FlexibleTimingSerializer::class)
    val timing: EventTiming? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val interval: Int = 0,
    @SerialName("interval_start")
    @Serializable(with = FlexibleLongSerializer::class)
    val intervalStart: Long = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val repeat: Int = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val ticks: String = "",
    @SerialName("start_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val startTime: Long = 0,
    @SerialName("end_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val endTime: Long = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val timezone: String = "",
    @Serializable(with = FlexibleJsonObjectSerializer::class)
    val params: JsonObject = JsonObject(emptyMap()),
    @Serializable(with = FlexibleStringSerializer::class)
    val args: String = "",
    @SerialName("max_children")
    @Serializable(with = FlexibleIntSerializer::class)
    val maxChildren: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val timeout: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val retries: Int = 0,
    @SerialName("retry_delay")
    @Serializable(with = FlexibleIntSerializer::class)
    val retryDelay: Int = 0,
    @SerialName("catch_up")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val catchUp: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val detached: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val queue: Boolean = false,
    @SerialName("queue_max")
    @Serializable(with = FlexibleIntSerializer::class)
    val queueMax: Int = 0,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val silent: Boolean = false,
    @SerialName("concurrent_arg")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val concurrentArg: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val debug: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val multiplex: Boolean = false,
    @Serializable(with = FlexibleIntSerializer::class)
    val stagger: Int = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val algo: String = "random",
    @Serializable(with = FlexibleStringSerializer::class)
    val chain: String = "",
    @SerialName("chain_error")
    @Serializable(with = FlexibleStringSerializer::class)
    val chainError: String = "",
    @SerialName("notify_success")
    @Serializable(with = FlexibleStringSerializer::class)
    val notifySuccess: String = "",
    @SerialName("notify_fail")
    @Serializable(with = FlexibleStringSerializer::class)
    val notifyFail: String = "",
    @SerialName("web_hook_start")
    @Serializable(with = FlexibleStringSerializer::class)
    val webHookStart: String = "",
    @SerialName("web_hook")
    @Serializable(with = FlexibleStringSerializer::class)
    val webHook: String = "",
    @SerialName("web_hook_error")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val webHookError: Boolean = false,
    @SerialName("cpu_limit")
    @Serializable(with = FlexibleIntSerializer::class)
    val cpuLimit: Int = 0,
    @SerialName("cpu_sustain")
    @Serializable(with = FlexibleIntSerializer::class)
    val cpuSustain: Int = 0,
    @SerialName("memory_limit")
    @Serializable(with = FlexibleLongSerializer::class)
    val memoryLimit: Long = 0,
    @SerialName("memory_sustain")
    @Serializable(with = FlexibleIntSerializer::class)
    val memorySustain: Int = 0,
    @SerialName("log_max_size")
    @Serializable(with = FlexibleLongSerializer::class)
    val logMaxSize: Long = 0,
    @SerialName("expire_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val expireDays: Int = 0,
    @SerialName("log_expire_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val logExpireDays: Int = 0,
    @SerialName("graph_icon")
    @Serializable(with = FlexibleStringSerializer::class)
    val graphIcon: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val notes: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val salt: String = "",
    @SerialName("secret_preview")
    @Serializable(with = FlexibleStringSerializer::class)
    val secretPreview: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val username: String = "",
    val created: Double? = null,
    val modified: Double? = null
)

@Serializable
data class Category(
    @Serializable(with = FlexibleStringSerializer::class)
    val id: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val title: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val description: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val enabled: Boolean = true,
    @SerialName("max_children")
    @Serializable(with = FlexibleIntSerializer::class)
    val maxChildren: Int = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val color: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val gcolor: String = "",
    @SerialName("notify_success")
    @Serializable(with = FlexibleStringSerializer::class)
    val notifySuccess: String = "",
    @SerialName("notify_fail")
    @Serializable(with = FlexibleStringSerializer::class)
    val notifyFail: String = "",
    @SerialName("web_hook")
    @Serializable(with = FlexibleStringSerializer::class)
    val webHook: String = "",
    @SerialName("cpu_limit")
    @Serializable(with = FlexibleIntSerializer::class)
    val cpuLimit: Int = 0,
    @SerialName("cpu_sustain")
    @Serializable(with = FlexibleIntSerializer::class)
    val cpuSustain: Int = 0,
    @SerialName("memory_limit")
    @Serializable(with = FlexibleLongSerializer::class)
    val memoryLimit: Long = 0,
    @SerialName("memory_sustain")
    @Serializable(with = FlexibleIntSerializer::class)
    val memorySustain: Int = 0,
    @SerialName("log_max_size")
    @Serializable(with = FlexibleLongSerializer::class)
    val logMaxSize: Long = 0,
    val created: Double? = null,
    val modified: Double? = null
)

@Serializable
data class Plugin(
    @Serializable(with = FlexibleStringSerializer::class)
    val id: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val title: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val enabled: Boolean = true,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val wf: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ipc: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val stdin: Boolean = false,
    @Serializable(with = FlexibleStringSerializer::class)
    val script: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val command: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val cwd: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val uid: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val gid: String = "",
    val params: List<PluginParam> = emptyList(),
    @Serializable(with = FlexibleStringSerializer::class)
    val username: String = "",
    val created: Double? = null,
    val modified: Double? = null
)

@Serializable
data class PluginParam(
    @Serializable(with = FlexibleStringSerializer::class)
    val id: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val type: String = "text", // text, textarea, checkbox, select, hidden, filelist
    @Serializable(with = FlexibleStringSerializer::class)
    val title: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val size: Int = 20,
    @Serializable(with = FlexibleIntSerializer::class)
    val rows: Int = 5,
    val value: JsonElement? = null,
    @Serializable(with = FlexibleStringListSerializer::class)
    val items: List<String> = emptyList(),
    @Serializable(with = FlexibleStringSerializer::class)
    val theme: String = "default"
) {
    fun defaultStringValue(): String = when (val v = value) {
        is JsonPrimitive -> v.content
        else -> ""
    }

    fun defaultBoolValue(): Boolean = when (val v = value) {
        is JsonPrimitive -> v.booleanOrNull ?: (v.intOrNull == 1) || v.content == "1" || v.content == "true"
        else -> false
    }
}

@Serializable
data class ServerGroup(
    val id: String = "",
    val title: String = "",
    val regexp: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val manager: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val multiplex: Boolean = false
)

@Serializable
data class ServerInfo(
    @Serializable(with = FlexibleStringSerializer::class)
    val hostname: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val ip: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val manager: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val master: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val disabled: Boolean = false,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val uptime: Double = 0.0,
    @Serializable(with = FlexibleStringSerializer::class)
    val nodev: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val engine: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val pid: Int = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val platform: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val release: String = "",
    val data: ServerData? = null
)

@Serializable
data class ServerData(
    @Serializable(with = FlexibleDoubleSerializer::class)
    val cpu: Double = 0.0,
    @Serializable(with = FlexibleLongSerializer::class)
    val mem: Long = 0,
    val load: List<Double> = emptyList()
)

@Serializable
data class JobMetric(
    @Serializable(with = FlexibleDoubleSerializer::class)
    val current: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val min: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val max: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val total: Double = 0.0,
    @Serializable(with = FlexibleIntSerializer::class)
    val count: Int = 0
)

@Serializable
data class JobInfo(
    @Serializable(with = FlexibleStringSerializer::class)
    val id: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val action: String = "job_complete",
    @Serializable(with = FlexibleStringSerializer::class)
    val event: String = "",
    @SerialName("event_title")
    @Serializable(with = FlexibleStringSerializer::class)
    val eventTitle: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val category: String = "",
    @SerialName("category_title")
    @Serializable(with = FlexibleStringSerializer::class)
    val categoryTitle: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val plugin: String = "",
    @SerialName("plugin_title")
    @Serializable(with = FlexibleStringSerializer::class)
    val pluginTitle: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val target: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val hostname: String = "",
    @Serializable(with = FlexibleNullableStringSerializer::class)
    val arg: String? = null,
    @Serializable(with = FlexibleStringSerializer::class)
    val source: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val username: String = "",
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val description: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val memo: String = "",
    @Serializable(with = FlexibleDoubleSerializer::class)
    val progress: Double = 0.0,
    @SerialName("time_start")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val timeStart: Double = 0.0,
    @SerialName("time_end")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val timeEnd: Double = 0.0,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val elapsed: Double = 0.0,
    @SerialName("log_file_size")
    @Serializable(with = FlexibleLongSerializer::class)
    val logFileSize: Long = 0,
    @SerialName("expires_at")
    val expiresAt: Double? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val pid: Int = 0,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val detached: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val complete: Boolean = false,
    @SerialName("abort_reason")
    @Serializable(with = FlexibleStringSerializer::class)
    val abortReason: String = "",
    val cpu: JobMetric? = null,
    val mem: JobMetric? = null,
    val perf: JsonElement? = null,
    @Serializable(with = FlexibleNullableJsonObjectSerializer::class)
    val table: JsonObject? = null,
    @SerialName("html")
    @Serializable(with = FlexibleNullableJsonObjectSerializer::class)
    val html: JsonObject? = null
)

@Serializable
data class PaginatedJobsResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<JobInfo> = emptyList(),
    val list: ListMeta = ListMeta()
)

@Serializable
data class ListMeta(
    val length: Int = 0
)

@Serializable
data class JobDetailsResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val job: JobInfo? = null
)

@Serializable
data class LiveConsoleResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val error: JsonElement? = null,
    val description: String? = null,
    val data: String? = null,
    val fileSize: Long = 0,
    val skipBytes: Long = 0,
    val next: Long = 0,
    val dur: Long = 0,
    val hostname: String? = null,
    @SerialName("event_title")
    val eventTitle: String? = null
)

@Serializable
data class ActivityItem(
    @Serializable(with = FlexibleDoubleSerializer::class)
    val epoch: Double = 0.0,
    @Serializable(with = FlexibleStringSerializer::class)
    val action: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val username: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val ip: String = "",
    @Serializable(with = FlexibleStringSerializer::class)
    val description: String = "",
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val enabled: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val encrypted: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val manual: Boolean = false,
    val event: JsonElement? = null,
    val cat: JsonElement? = null,
    val plugin: JsonElement? = null,
    val group: JsonElement? = null,
    val user: JsonElement? = null,
    @SerialName("api_key")
    val apiKey: JsonElement? = null,
    @SerialName("conf_key")
    val confKey: JsonElement? = null,
    val secret: JsonElement? = null,
    val job: JsonElement? = null,
    val info: JsonElement? = null,
    val hostname: String? = null,
    val id: String? = null
)

@Serializable
data class ActivityResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<ActivityItem> = emptyList(),
    val list: ListMeta = ListMeta()
)

@Serializable
data class ApiKeyItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val key: String = "",
    @Serializable(with = FlexibleBooleanSerializer::class)
    val active: Boolean = true,
    val privileges: JsonObject = JsonObject(emptyMap()),
    val username: String = "",
    val created: Double? = null,
    val modified: Double? = null
)

@Serializable
data class ApiKeysResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<ApiKeyItem> = emptyList(),
    val list: ListMeta = ListMeta()
)

@Serializable
data class ApiKeySingleResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    @SerialName("api_key")
    val apiKey: ApiKeyItem? = null
)

@Serializable
data class ConfKeyItem(
    val id: String = "",
    val title: String = "",
    val key: JsonElement = JsonPrimitive(""),
    val description: String = "",
    val type: String = "string",
    val username: String = "",
    val created: Double? = null,
    val modified: Double? = null
) {
    fun valueAsString(): String = when (val k = key) {
        is JsonPrimitive -> k.content
        else -> k.toString()
    }
}

@Serializable
data class ConfKeySingleResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    @SerialName("conf_key")
    val confKey: ConfKeyItem? = null
)

@Serializable
data class ConfKeysResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<ConfKeyItem> = emptyList(),
    val list: ListMeta = ListMeta()
)

@Serializable
data class SecretItem(
    val id: String = "",
    val description: String = "",
    val data: String = "",
    val size: Int = 0,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val encrypted: Boolean = true,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val active: Boolean = true,
    val type: String = "prop",
    val username: String = "",
    val created: Double? = null,
    val modified: Double? = null
)

@Serializable
data class SecretResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val secret: SecretItem? = null
)

@Serializable
data class UsersResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<UserRecord> = emptyList(),
    val list: ListMeta = ListMeta()
)

@Serializable
data class CategoriesResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<Category> = emptyList()
)

@Serializable
data class PluginsResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<Plugin> = emptyList()
)

@Serializable
data class ServersResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val servers: Map<String, ServerInfo> = emptyMap(),
    val nearby: Map<String, ServerInfo> = emptyMap()
)

@Serializable
data class ScheduleResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val rows: List<CronicleEvent> = emptyList()
)

@Serializable
data class ActiveJobsResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val jobs: Map<String, JobInfo> = emptyMap()
)

@Serializable
data class ManagerStateResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val state: ManagerState = ManagerState()
)

@Serializable
data class FullConfigResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val config: JsonObject = JsonObject(emptyMap())
)

@Serializable
data class ImportResultItem(
    val key: String = "",
    val code: Int = 0,
    val desc: String = "",
    val count: JsonElement? = null
)

@Serializable
data class ImportResponse(
    @Serializable(with = FlexibleCodeSerializer::class)
    val code: Int = 0,
    val description: String? = null,
    val err: String? = null,
    val result: List<ImportResultItem> = emptyList(),
    val count: Int = 0
)

data class UpcomingRun(
    val epochSeconds: Long,
    val event: CronicleEvent
)
