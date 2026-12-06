package com.gatobolso.cronicledroid.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.ActivityItem
import com.gatobolso.cronicledroid.model.ApiKeyItem
import com.gatobolso.cronicledroid.model.ConfKeyItem
import com.gatobolso.cronicledroid.model.DEFAULT_CRONICLE_PRIVILEGES
import com.gatobolso.cronicledroid.model.boolOrInt
import com.gatobolso.cronicledroid.ui.components.CroniclePullToRefreshBox
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.util.UUID

private val adminPrettyJson = Json { prettyPrint = true }
private val ansiEscapeRegex = Regex("\\x1B\\[[0-?]*[ -/]*[@-~]")

private sealed interface ActivityActionTarget {
    val label: String
    data class Job(val jobId: String) : ActivityActionTarget {
        override val label = "Job Details"
    }
    data class Event(val eventId: String) : ActivityActionTarget {
        override val label = "Edit Event"
    }
    data class ApiKey(val keyId: String) : ActivityActionTarget {
        override val label = "Edit Key"
    }
    data class ConfKey(val confId: String) : ActivityActionTarget {
        override val label = "Edit Config"
    }
    data class User(val username: String) : ActivityActionTarget {
        override val label = "Edit User"
    }
}

private data class FormattedActivity(
    val typeLabel: String,
    val description: String,
    val tone: String, // "", "red", "yellow"
    val target: ActivityActionTarget? = null
)

// 1. Activity Log Tab
@Composable
fun AdminActivityTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp,
    onOpenJobDetails: (String) -> Unit,
    onEditEvent: (String) -> Unit,
    onOpenApiKey: (String) -> Unit = {},
    onOpenConfKey: (String) -> Unit = {},
    onOpenUser: (String) -> Unit = {}
) {
    var offset by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<ActivityItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val pageSize = 25

    suspend fun loadActivity(showSpinner: Boolean) {
        if (showSpinner) loading = true
        runCatching { repository.api.getActivity(offset, pageSize) }
            .onSuccess { resp ->
                rows = resp.rows.filter { it.action != "job_complete_debug" && it.code != 255 }
                total = resp.list.length
            }
            .onFailure { repository.showError(it.message ?: "Failed to load activity") }
        if (showSpinner) loading = false
    }

    LaunchedEffect(offset, tick) {
        loadActivity(showSpinner = true)
    }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = { loadActivity(showSpinner = false) }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Activity Log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { tick++ }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
            }
        }
        if (loading) {
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            items(rows) { item ->
                val formatted = remember(item, session.schedule) { formatActivityItem(item, session) }
                val cardColor = when (formatted.tone) {
                    "red" -> StatusError.copy(alpha = 0.08f)
                    "yellow" -> StatusWarning.copy(alpha = 0.10f)
                    else -> MaterialTheme.colorScheme.surface
                }
                val titleColor = when (formatted.tone) {
                    "red" -> StatusError
                    "yellow" -> StatusWarning
                    else -> CronicleBlue
                }
                val cleanIp = (item.ip.ifBlank { "n/a" }).removePrefix("::ffff:")

                fun navigateTarget(target: ActivityActionTarget?) {
                    when (target) {
                        is ActivityActionTarget.Job -> onOpenJobDetails(target.jobId)
                        is ActivityActionTarget.Event -> onEditEvent(target.eventId)
                        is ActivityActionTarget.ApiKey -> onOpenApiKey(target.keyId)
                        is ActivityActionTarget.ConfKey -> onOpenConfKey(target.confId)
                        is ActivityActionTarget.User -> onOpenUser(target.username)
                        null -> Unit
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = formatted.target != null) {
                            navigateTarget(formatted.target)
                        },
                    colors = CardDefaults.cardColors(containerColor = cardColor)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatted.typeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = CronTimingUtils.formatDateTime(item.epoch, session.hh24, session.defaultTz),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(formatted.description, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val actor = item.username.ifBlank {
                                (item.apiKey as? JsonPrimitive)?.content?.take(8)?.let { "API Key ($it...)" } ?: "system"
                            }
                            Text(
                                text = "$actor • $cleanIp",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            formatted.target?.let { tgt ->
                                Text(
                                    text = tgt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CronicleBlue,
                                    modifier = Modifier.clickable { navigateTarget(tgt) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { offset = (offset - pageSize).coerceAtLeast(0) }, enabled = offset > 0) {
                        Icon(Icons.AutoMirrored.Outlined.NavigateBefore, contentDescription = null)
                        Text("Prev")
                    }
                    Text("${if (rows.isEmpty()) 0 else offset + 1} - ${offset + rows.size} / $total", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(onClick = { offset += pageSize }, enabled = offset + pageSize < total) {
                        Text("Next")
                        Icon(Icons.AutoMirrored.Outlined.NavigateNext, contentDescription = null)
                    }
                }
            }
        }
        }
    }
}

private fun JsonElement?.str(key: String): String =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.content
        ?: if (key == "id") (this as? JsonPrimitive)?.content.orEmpty() else ""

private fun formatActivityItem(item: ActivityItem, session: AppSessionState): FormattedActivity {
    val action = item.action.ifBlank { "unknown" }
    val typeLabel = when {
        action.startsWith("cat") -> "Category"
        action.startsWith("group") -> "Group"
        action.startsWith("plugin") -> "Plugin"
        action.startsWith("apikey") -> "API Key"
        action.startsWith("confkey") -> "Config"
        action.startsWith("secret") -> "Secret"
        action.startsWith("event") -> "Event"
        action.startsWith("user") -> "User"
        action.contains("server") -> "Server"
        action.startsWith("job") -> "Job"
        action.startsWith("state") -> "Scheduler"
        action.startsWith("error") -> "Error"
        action.startsWith("warning") -> "Warning"
        action.startsWith("restore") -> "Restore"
        action.startsWith("backup") -> "Backup"
        else -> action
    }

    val ktMap = mapOf(
        "application/json" to "[JSON]",
        "text/xml" to "[XML]",
        "text/x-sql" to "[SQL]",
        "text/plain" to "[TEXT]"
    )
    val confType = item.confKey.str("type")
    val confVal = ktMap[confType] ?: item.confKey.str("key")
    val secretName = (item.secret as? JsonPrimitive)?.content
        ?: (item.secret as? JsonObject)?.str("id").orEmpty()

    var tone = ""
    var target: ActivityActionTarget? = null
    val desc = when (action) {
        "cat_create" -> "New category created: ${item.cat.str("title")}"
        "cat_update" -> "Category updated: ${item.cat.str("title")}"
        "cat_delete" -> "Category deleted: ${item.cat.str("title")}"

        "group_create" -> "New server group created: ${item.group.str("title")}"
        "group_update" -> "Server group updated: ${item.group.str("title")}"
        "group_delete" -> "Server group deleted: ${item.group.str("title")}"

        "plugin_create" -> "New Plugin created: ${item.plugin.str("title")}"
        "plugin_update" -> "Plugin updated: ${item.plugin.str("title")}"
        "plugin_delete" -> "Plugin deleted: ${item.plugin.str("title")}"

        "apikey_create" -> {
            val id = item.apiKey.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.ApiKey(id)
            "New API Key created: ${item.apiKey.str("title")} (Key: ${item.apiKey.str("key")})"
        }
        "apikey_update" -> {
            val id = item.apiKey.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.ApiKey(id)
            "API Key updated: ${item.apiKey.str("title")} (Key: ${item.apiKey.str("key")})"
        }
        "apikey_delete" -> "API Key deleted: ${item.apiKey.str("title")} (Key: ${item.apiKey.str("key")})"

        "secret_create" -> "New Secret created: $secretName (encrypted: ${item.encrypted})"
        "secret_update" -> "Secret updated: $secretName (encrypted: ${item.encrypted})"
        "secret_delete" -> "Secret deleted: $secretName (encrypted: ${item.encrypted})"

        "confkey_create" -> {
            val id = item.confKey.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.ConfKey(id)
            "Config created: ${item.confKey.str("title")} : $confVal"
        }
        "confkey_update" -> {
            val id = item.confKey.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.ConfKey(id)
            "Config updated: ${item.confKey.str("title")} : $confVal"
        }
        "confkey_delete" -> "Config deleted: ${item.confKey.str("title")} : $confVal"

        "event_create" -> {
            val id = item.event.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.Event(id)
            "New event added: ${item.event.str("title")}"
        }
        "event_update" -> {
            val id = item.event.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.Event(id)
            "Event updated: ${item.event.str("title")}"
        }
        "event_enabled" -> {
            val id = item.event.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.Event(id)
            "Event enabled: ${item.event.str("title")}"
        }
        "event_disabled" -> {
            val id = item.event.str("id")
            if (id.isNotBlank()) target = ActivityActionTarget.Event(id)
            "Event disabled: ${item.event.str("title")}"
        }
        "event_delete" -> "Event deleted: ${item.event.str("title")}"

        "user_create" -> {
            val u = item.user.str("username")
            if (u.isNotBlank()) target = ActivityActionTarget.User(u)
            "New user account created: $u (${item.user.str("full_name")})"
        }
        "user_update" -> {
            val u = item.user.str("username")
            if (u.isNotBlank()) target = ActivityActionTarget.User(u)
            "User account updated: $u (${item.user.str("full_name")})"
        }
        "user_delete" -> "User account deleted: ${item.user.str("username")} (${item.user.str("full_name")})"
        "user_login" -> "User logged in: ${item.user.str("username")} (${item.user.str("full_name")})"

        "add_server", "server_add" ->
            "Server ${if (item.manual) "manually " else ""}added to cluster: ${item.hostname.orEmpty()}"
        "remove_server", "server_remove" ->
            "Server ${if (item.manual) "manually " else ""}removed from cluster: ${item.hostname.orEmpty()}"
        "manager_server", "server_manager" ->
            "Server has become manager: ${item.hostname.orEmpty()}"
        "server_restart" -> "Server restarted: ${item.hostname.orEmpty()}"
        "server_shutdown" -> "Server shut down: ${item.hostname.orEmpty()}"
        "server_sigterm" -> "Server shut down (sigterm): ${item.hostname.orEmpty()}"
        "server_disable" -> {
            tone = "yellow"
            "Lost connectivity to server: ${item.hostname.orEmpty()}"
        }
        "server_enable" -> "Reconnected to server: ${item.hostname.orEmpty()}"

        "job_run" -> {
            val jobId = item.id.orEmpty()
            val evId = item.event.str("id")
            val evTitle = session.schedule.firstOrNull { it.id == evId }?.title ?: "Unknown Event"
            if (jobId.isNotBlank()) target = ActivityActionTarget.Job(jobId)
            "Job #$jobId ($evTitle) manually started"
        }
        "job_complete" -> {
            val jobId = item.id.orEmpty()
            val evId = item.event.str("id")
            val evTitle = session.schedule.firstOrNull { it.id == evId }?.title ?: "Unknown Event"
            val host = item.hostname.orEmpty()
            if (jobId.isNotBlank()) target = ActivityActionTarget.Job(jobId)
            if (item.code == 0) {
                "Job #$jobId ($evTitle) on server $host completed successfully"
            } else {
                tone = "red"
                val cleanErr = item.description.ifBlank { "Unknown Error" }
                    .replace(ansiEscapeRegex, "")
                    .lineSequence().firstOrNull().orEmpty()
                "Job #$jobId ($evTitle) on server $host failed with error: $cleanErr"
            }
        }
        "job_failure" -> {
            val jobId = item.job.str("id")
            val evTitle = item.job.str("event_title").ifBlank { "Unknown Event" }
            val host = item.job.str("hostname")
            val errDesc = item.job.str("description").ifBlank { "Unknown Error" }
                .replace(ansiEscapeRegex, "")
                .lineSequence().firstOrNull().orEmpty()
            tone = "red"
            if (jobId.isNotBlank()) target = ActivityActionTarget.Job(jobId)
            "Job #$jobId ($evTitle) on server $host failed with error: $errDesc"
        }
        "job_delete" -> {
            val jobId = item.id.orEmpty()
            "Job #$jobId manually deleted"
        }

        "state_update" -> "Scheduler manager switch was ${if (item.enabled) "enabled" else "disabled"}"
        "error" -> {
            tone = "red"
            item.description
        }
        "warning" -> {
            tone = "yellow"
            item.description
        }
        "restore" -> {
            val info = item.info as? JsonObject
            if (info != null) {
                "Restored: " + info.entries.joinToString(", ") { (k, v) ->
                    "$k=${(v as? JsonPrimitive)?.intOrNull ?: v}"
                }
            } else {
                "Backup restored"
            }
        }
        "backup" -> "Schedule & configuration exported (Backup)"
        else -> item.description.ifBlank { action }
    }

    return FormattedActivity(
        typeLabel = typeLabel,
        description = desc.ifBlank { action },
        tone = tone,
        target = target
    )
}

// 2. Configs Tab
@Composable
fun AdminConfigsTab(
    repository: CronicleRepository,
    bottomPadding: Dp,
    initialEditId: String? = null
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var keys by remember { mutableStateOf<List<ConfKeyItem>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<ConfKeyItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deletingItem by remember { mutableStateOf<ConfKeyItem?>(null) }
    var fullConfigJson by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tick) {
        runCatching { repository.api.getConfKeys() }
            .onSuccess { keys = it.rows.sortedBy { k -> k.title.lowercase() } }
            .onFailure { repository.showError(it.message ?: "Failed to load configs") }
    }

    LaunchedEffect(initialEditId) {
        if (!initialEditId.isNullOrBlank()) {
            runCatching { repository.api.getConfKey(initialEditId) }
                .onSuccess { resp ->
                    resp.confKey?.let { editing = it }
                }
        }
    }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = {
            runCatching { repository.api.getConfKeys() }
                .onSuccess { keys = it.rows.sortedBy { k -> k.title.lowercase() } }
                .onFailure { repository.showError(it.message ?: "Failed to load configs") }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { creating = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Key", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            runCatching { repository.api.reloadConfKeys() }
                                .onSuccess { repository.showMessage("Configs were reloaded successfully.") }
                                .onFailure { repository.showError(it.message ?: "Reload failed") }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reload", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            runCatching { repository.api.getFullConfig() }
                                .onSuccess {
                                    fullConfigJson = adminPrettyJson.encodeToString(JsonObject.serializer(), it.config)
                                }
                                .onFailure { repository.showError(it.message ?: "Failed") }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Viewer", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        items(keys, key = { it.id }) { item ->
            val preview = remember(item) {
                when (item.type) {
                    "application/json" -> "[JSON]"
                    "text/xml" -> "[XML]"
                    "text/x-sql" -> "[SQL]"
                    "text/plain" -> "[TEXT]"
                    "bool" -> if (item.valueAsString() == "true" || item.valueAsString() == "1") "☑ true" else "☐ false"
                    else -> item.valueAsString()
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${item.type} = $preview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(onClick = { editing = item }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { deletingItem = item }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                    }
                }
            }
        }
        }
    }

    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("Delete Config Key", color = StatusError) },
            text = { Text("Are you sure you want to permanently delete the Config Key \"${item.title}\"? There is no way to undo this action.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingItem = null
                    scope.launch {
                        runCatching { repository.api.deleteConfKey(item.id, item.title) }
                            .onSuccess {
                                repository.showMessage("The Config Key '${item.title}' was deleted successfully.")
                                tick++
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) { Text("Cancel") }
            }
        )
    }

    if (creating || editing != null) {
        val cur = editing
        var title by remember(cur?.id) { mutableStateOf(cur?.title.orEmpty()) }
        var type by remember(cur?.id) { mutableStateOf(cur?.type?.ifBlank { "string" } ?: "string") }
        var keyVal by remember(cur?.id) { mutableStateOf(cur?.valueAsString() ?: "true") }
        var boolVal by remember(cur?.id) {
            mutableStateOf(
                cur?.valueAsString()?.let { it == "true" || it == "1" } ?: true
            )
        }
        var desc by remember(cur?.id) { mutableStateOf(cur?.description.orEmpty()) }
        var typeMenu by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(if (cur == null) "New Config Key" else "Editing Config Key \"${cur.title}\"") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        enabled = cur == null,
                        label = { Text("Config Title") },
                        supportingText = { Text("For nested properties use . (e.g. servers.worker1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box {
                        OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Type: $type")
                        }
                        DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                            listOf(
                                "string" to "String",
                                "bool" to "Boolean",
                                "text/plain" to "Text",
                                "text/x-sql" to "SQL",
                                "application/json" to "JSON",
                                "text/xml" to "XML"
                            ).forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text("$label ($value)") },
                                    onClick = { type = value; typeMenu = false }
                                )
                            }
                        }
                    }
                    when (type) {
                        "bool" -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = boolVal, onCheckedChange = { boolVal = it })
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (boolVal) "Value: true" else "Value: false")
                            }
                        }
                        "string" -> {
                            OutlinedTextField(
                                value = keyVal,
                                onValueChange = { keyVal = it },
                                label = { Text("Value") },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {
                            OutlinedTextField(
                                value = keyVal,
                                onValueChange = { keyVal = it },
                                label = { Text("Value ($type)") },
                                minLines = 4,
                                maxLines = 10,
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val effectiveVal = if (type == "bool") boolVal.toString() else keyVal
                    if (title.isBlank() || (type != "bool" && effectiveVal.isEmpty())) {
                        repository.showError("Please enter Config Title and Value.")
                        return@TextButton
                    }
                    scope.launch {
                        val res = runCatching {
                            if (cur == null) repository.api.createConfKey(title.trim(), effectiveVal, desc, type)
                            else repository.api.updateConfKey(cur.id, title.trim(), effectiveVal, desc, type)
                        }
                        res.onSuccess {
                            creating = false
                            editing = null
                            tick++
                            repository.showMessage("Config key saved")
                        }.onFailure { repository.showError(it.message ?: "Save failed") }
                    }
                }) { Text(if (cur == null) "Create Key" else "Save Changes") }
            },
            dismissButton = {
                TextButton(onClick = { creating = false; editing = null }) { Text("Cancel") }
            }
        )
    }

    fullConfigJson?.let { txt ->
        AlertDialog(
            onDismissRequest = { fullConfigJson = null },
            title = { Text("Server Config Viewer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = txt,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 16,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "This represents actual current config (config.json and config key combination).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(txt))
                    repository.showMessage("Config JSON copied")
                }) { Text("Copy") }
                TextButton(onClick = { fullConfigJson = null }) { Text("Close") }
            }
        )
    }
}

// 3. Secrets Tab
@Composable
fun AdminSecretsTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp,
    initialScopeId: String? = null
) {
    val scope = rememberCoroutineScope()
    var scopeId by remember(initialScopeId) { mutableStateOf(initialScopeId?.ifBlank { "globalenv" } ?: "globalenv") }
    var secretData by remember { mutableStateOf("") }
    var secretDesc by remember { mutableStateOf("") }
    var encrypted by remember { mutableStateOf(true) }
    var isVirtual by remember { mutableStateOf(true) }
    var scopeMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(scopeId) {
        runCatching { repository.api.getSecret(scopeId) }
            .onSuccess { resp ->
                val s = resp.secret
                secretData = s?.data.orEmpty()
                secretDesc = s?.description.orEmpty()
                encrypted = s?.encrypted ?: true
                isVirtual = s == null || s.created == null
            }
            .onFailure { repository.showError(it.message ?: "Failed to load secret") }
    }

    val varCount = remember(secretData) {
        secretData.lineSequence().count { line ->
            val trimmed = line.trim()
            trimmed.isNotEmpty() && !trimmed.startsWith("#") && trimmed.contains("=")
        }
    }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = {
            repository.refreshAll()
            runCatching { repository.api.getSecret(scopeId) }
                .onSuccess { resp ->
                    val s = resp.secret
                    secretData = s?.data.orEmpty()
                    secretDesc = s?.description.orEmpty()
                    encrypted = s?.encrypted ?: true
                    isVirtual = s == null || s.created == null
                }
                .onFailure { repository.showError(it.message ?: "Failed to load secret") }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(onClick = { scopeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    val label = when {
                        scopeId == "globalenv" -> "Scope: Global"
                        session.categories.any { it.id == scopeId } -> "cat: ${session.categories.first { it.id == scopeId }.title}"
                        session.plugins.any { it.id == scopeId } -> "plug: ${session.plugins.first { it.id == scopeId }.title}"
                        else -> scopeId
                    }
                    Text(label)
                }
                DropdownMenu(expanded = scopeMenu, onDismissRequest = { scopeMenu = false }) {
                    DropdownMenuItem(text = { Text("Global") }, onClick = { scopeId = "globalenv"; scopeMenu = false })
                    session.categories.sortedBy { it.title.lowercase() }.forEach { c ->
                        val sizeHint = session.secrets.firstOrNull { it.id == c.id }?.size
                        DropdownMenuItem(
                            text = { Text("cat: ${c.title}" + (if (sizeHint != null && sizeHint > 0) " ($sizeHint)" else "")) },
                            onClick = { scopeId = c.id; scopeMenu = false }
                        )
                    }
                    session.plugins.sortedBy { p -> p.title.lowercase() }.forEach { p ->
                        val sizeHint = session.secrets.firstOrNull { it.id == p.id }?.size
                        DropdownMenuItem(
                            text = { Text("plug: ${p.title}" + (if (sizeHint != null && sizeHint > 0) " ($sizeHint)" else "")) },
                            onClick = { scopeId = p.id; scopeMenu = false }
                        )
                    }
                }
            }

            OutlinedButton(onClick = { encrypted = !encrypted }) {
                Icon(
                    imageVector = if (encrypted) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (encrypted) "Decrypt" else "Encrypt")
            }
        }

        Text(
            text = "${if (encrypted) "Encrypted at rest" else "Stored unencrypted"} • $varCount variable(s)" + if (isVirtual) " • (unsaved)" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = secretDesc,
            onValueChange = { secretDesc = it },
            label = { Text("Description (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = secretData,
            onValueChange = { secretData = it },
            label = { Text("Dotenv Secrets (KEY=VALUE)") },
            placeholder = {
                Text("# set dotenv style KEY=VAL pairs, it will be mounted as env variables. Multiline values should be enquoted")
            },
            minLines = 10,
            maxLines = 20,
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isVirtual) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", color = StatusError)
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        val res = runCatching {
                            if (isVirtual) repository.api.createSecret(scopeId, secretData, secretDesc.trim(), encrypted)
                            else repository.api.updateSecret(scopeId, secretData, secretDesc.trim(), encrypted)
                        }
                        res.onSuccess {
                            isVirtual = false
                            repository.updateLocalSecretMeta(scopeId, removed = false, size = varCount, encrypted = encrypted)
                            repository.showMessage("Secret Data has been updated successfully.")
                        }.onFailure { repository.showError(it.message ?: "Secret save failed") }
                    }
                },
                modifier = Modifier.weight(2f)
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save")
            }
        }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Secret", color = StatusError) },
            text = { Text("Delete stored secret for scope '$scopeId'?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        runCatching { repository.api.deleteSecret(scopeId) }
                            .onSuccess {
                                secretData = ""
                                secretDesc = ""
                                isVirtual = true
                                repository.updateLocalSecretMeta(scopeId, removed = true)
                                repository.showMessage("Secret deleted")
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

// 4. API Keys Tab
@Composable
fun AdminApiKeysTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp,
    initialEditId: String? = null
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var keys by remember { mutableStateOf<List<ApiKeyItem>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<ApiKeyItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deletingKey by remember { mutableStateOf<ApiKeyItem?>(null) }

    LaunchedEffect(tick) {
        runCatching { repository.api.getApiKeys() }
            .onSuccess { keys = it.rows.sortedBy { k -> k.title.lowercase() } }
            .onFailure { repository.showError(it.message ?: "Failed to load API keys") }
    }

    LaunchedEffect(initialEditId) {
        if (!initialEditId.isNullOrBlank()) {
            runCatching { repository.api.getApiKey(initialEditId) }
                .onSuccess { resp ->
                    resp.apiKey?.let { editing = it }
                }
        }
    }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = {
            runCatching { repository.api.getApiKeys() }
                .onSuccess { keys = it.rows.sortedBy { k -> k.title.lowercase() } }
                .onFailure { repository.showError(it.message ?: "Failed to load API keys") }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add API Key...")
            }
        }
        items(keys, key = { it.id }) { item ->
            val masked = item.key.take(4) + "****************"
            val createdStr = item.created?.let { CronTimingUtils.formatDate(it, session.defaultTz) }.orEmpty()
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = (if (item.active) StatusSuccess else StatusError).copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = if (item.active) "Active" else "Suspended",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.active) StatusSuccess else StatusError,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = masked,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = buildString {
                                append("Author: ${item.username.ifBlank { "system" }}")
                                if (createdStr.isNotBlank()) append(" • Created: $createdStr")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(item.key))
                        repository.showMessage("API key copied")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy API Key")
                    }
                    IconButton(onClick = { editing = item }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { deletingKey = item }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                    }
                }
            }
        }
        }
    }

    deletingKey?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingKey = null },
            title = { Text("Delete API Key", color = StatusError) },
            text = { Text("Are you sure you want to permanently delete the API Key \"${item.title}\"? There is no way to undo this action.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingKey = null
                    scope.launch {
                        runCatching { repository.api.deleteApiKey(item.id) }
                            .onSuccess {
                                tick++
                                repository.showMessage("The API Key '${item.title}' was deleted successfully.")
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingKey = null }) { Text("Cancel") }
            }
        )
    }

    if (creating || editing != null) {
        val cur = editing
        var title by remember(cur?.id) { mutableStateOf(cur?.title.orEmpty()) }
        var keyStr by remember(cur?.id) { mutableStateOf(cur?.key ?: UUID.randomUUID().toString().replace("-", "")) }
        var desc by remember(cur?.id) { mutableStateOf(cur?.description.orEmpty()) }
        var active by remember(cur?.id) { mutableStateOf(cur?.active ?: true) }
        val privDefs = remember(session.serverConfig) {
            session.serverConfig?.config?.privilegeList?.takeIf { it.isNotEmpty() } ?: DEFAULT_CRONICLE_PRIVILEGES
        }
        val privs = remember(cur?.id, privDefs) {
            mutableStateMapOf<String, Boolean>().apply {
                privDefs.forEach { put(it.id, cur?.privileges?.boolOrInt(it.id) ?: false) }
                put("cat_limit", cur?.privileges?.boolOrInt("cat_limit") ?: false)
                session.categories.forEach { c ->
                    put("cat_${c.id}", cur?.privileges?.boolOrInt("cat_${c.id}") ?: false)
                }
                put("grp_limit", cur?.privileges?.boolOrInt("grp_limit") ?: false)
                session.serverGroups.forEach { g ->
                    put("grp_${g.id}", cur?.privileges?.boolOrInt("grp_${g.id}") ?: false)
                }
            }
        }
        val isAdminKey = privs["admin"] == true

        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(if (cur == null) "New API Key" else "Editing API Key \"${cur.title}\"") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = keyStr,
                        onValueChange = { keyStr = it },
                        label = { Text("API Key") },
                        supportingText = { Text("The API Key string is used to authenticate API calls.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            keyStr = UUID.randomUUID().toString().replace("-", "")
                        }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Generate Random", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(keyStr))
                            repository.showMessage("API key copied")
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = active, onCheckedChange = { active = it })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (active) "Status: Active" else "Status: Disabled")
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("App Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("App Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Privileges", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    privDefs.forEach { priv ->
                        if (priv.id == "admin" || !isAdminKey) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = privs[priv.id] == true, onCheckedChange = { privs[priv.id] = it })
                                Text("${priv.title} (${priv.id})", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (!isAdminKey) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = privs["cat_limit"] == true, onCheckedChange = { privs["cat_limit"] = it })
                            Text("Limit to Categories (cat_limit)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (privs["cat_limit"] == true) {
                            session.categories.sortedBy { it.title.lowercase() }.forEach { cat ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
                                    Checkbox(checked = privs["cat_${cat.id}"] == true, onCheckedChange = { privs["cat_${cat.id}"] = it })
                                    Text(cat.title, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = privs["grp_limit"] == true, onCheckedChange = { privs["grp_limit"] = it })
                            Text("Limit to Server Groups (grp_limit)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (privs["grp_limit"] == true) {
                            session.serverGroups.sortedBy { it.title.lowercase() }.forEach { grp ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
                                    Checkbox(checked = privs["grp_${grp.id}"] == true, onCheckedChange = { privs["grp_${grp.id}"] = it })
                                    Text(grp.title, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isBlank() || keyStr.isBlank()) {
                        repository.showError("App Title and API Key are required.")
                        return@TextButton
                    }
                    val privJson = buildJsonObject {
                        privs.forEach { (k, v) -> if (v) put(k, 1) }
                    }
                    scope.launch {
                        val res = runCatching {
                            if (cur == null) repository.api.createApiKey(title.trim(), keyStr.trim(), desc, active, privJson)
                            else repository.api.updateApiKey(cur.id, title.trim(), keyStr.trim(), desc, active, privJson)
                        }
                        res.onSuccess {
                            creating = false
                            editing = null
                            tick++
                            repository.showMessage("The API Key was saved successfully.")
                        }.onFailure { repository.showError(it.message ?: "Save failed") }
                    }
                }) { Text(if (cur == null) "Create Key" else "Save Changes") }
            },
            dismissButton = {
                TextButton(onClick = { creating = false; editing = null }) { Text("Cancel") }
            }
        )
    }
}
