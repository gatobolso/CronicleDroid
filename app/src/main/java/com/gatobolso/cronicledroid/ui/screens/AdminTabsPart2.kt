package com.gatobolso.cronicledroid.ui.screens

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateListOf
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
import com.gatobolso.cronicledroid.model.Category
import com.gatobolso.cronicledroid.model.DEFAULT_CRONICLE_PRIVILEGES
import com.gatobolso.cronicledroid.model.Plugin
import com.gatobolso.cronicledroid.model.PluginParam
import com.gatobolso.cronicledroid.model.ServerGroup
import com.gatobolso.cronicledroid.model.ServerInfo
import com.gatobolso.cronicledroid.model.UserRecord
import com.gatobolso.cronicledroid.model.boolOrInt
import com.gatobolso.cronicledroid.ui.components.CategoryBadge
import com.gatobolso.cronicledroid.ui.components.CroniclePullToRefreshBox
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.Locale
import java.util.UUID

private val prettyPluginJson = Json { prettyPrint = true; encodeDefaults = true }

// 5. Categories Tab
@Composable
fun AdminCategoriesTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp,
    onOpenSecrets: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deletingCat by remember { mutableStateOf<Category?>(null) }
    var abortCatJobsPrompt by remember { mutableStateOf<Pair<Category, Int>?>(null) }

    val sortedCats = remember(session.categories) { session.categories.sortedBy { it.title.lowercase() } }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = { repository.refreshAll() }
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
                Text("Add Category...")
            }
        }
        items(sortedCats, key = { it.id }) { cat ->
            val evCount = session.schedule.count { it.category == cat.id }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CategoryBadge(cat)
                            if (!cat.enabled) {
                                Text("(Disabled)", style = MaterialTheme.typography.labelSmall, color = StatusError)
                            }
                        }
                        Text(
                            text = "${cat.description.ifBlank { "(No description)" }} • $evCount event(s) • max ${if (cat.maxChildren > 0) cat.maxChildren else "unlimited"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editing = cat }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = {
                        if (evCount > 0) {
                            repository.showError("Sorry, you cannot delete a category that has events assigned to it.")
                        } else {
                            deletingCat = cat
                        }
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                    }
                }
            }
        }
        }
    }

    deletingCat?.let { cat ->
        AlertDialog(
            onDismissRequest = { deletingCat = null },
            title = { Text("Delete Category", color = StatusError) },
            text = { Text("Are you sure you want to delete the category \"${cat.title}\"? There is no way to undo this action.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingCat = null
                    scope.launch {
                        runCatching { repository.api.deleteCategory(cat.id) }
                            .onSuccess {
                                repository.showMessage("The category '${cat.title}' was deleted successfully.")
                                repository.refreshAllData()
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCat = null }) { Text("Cancel") }
            }
        )
    }

    abortCatJobsPrompt?.let { (cat, count) ->
        AlertDialog(
            onDismissRequest = { abortCatJobsPrompt = null },
            title = { Text("Abort Jobs", color = StatusError) },
            text = {
                Text("There ${if (count != 1) "are" else "is"} currently still $count active job(s) using the disabled category \"${cat.title}\". Do you want to abort?")
            },
            confirmButton = {
                TextButton(onClick = {
                    abortCatJobsPrompt = null
                    scope.launch {
                        runCatching { repository.api.abortJobs(category = cat.id) }
                            .onSuccess { resp ->
                                val aborted = resp.count ?: 0
                                if (aborted > 0) repository.showMessage("Aborted $aborted job(s) successfully.")
                                else repository.showMessage("No jobs were aborted (they may have already completed).")
                                repository.refreshAllData()
                            }
                            .onFailure { repository.showError(it.message ?: "Abort failed") }
                    }
                }) { Text("Abort", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { abortCatJobsPrompt = null }) { Text("Keep Running") }
            }
        )
    }

    if (creating || editing != null) {
        val cur = editing
        val secretMeta = cur?.let { c -> session.secrets.firstOrNull { it.id == c.id } }
        CategoryEditorDialog(
            cur = cur,
            secretVarCount = secretMeta?.size ?: 0,
            onOpenSecrets = { catId ->
                creating = false
                editing = null
                onOpenSecrets(catId)
            },
            onDismiss = { creating = false; editing = null },
            onSave = { payload, wasEnabled ->
                scope.launch {
                    val res = runCatching {
                        if (cur == null) repository.api.createCategory(payload)
                        else repository.api.updateCategory(payload)
                    }
                    res.onSuccess {
                        creating = false
                        editing = null
                        repository.refreshAllData()
                        repository.showMessage("The category was saved successfully.")
                        if (cur != null && !wasEnabled) {
                            val activeCount = session.activeJobs.values.count { it.category == cur.id && !it.detached }
                            if (activeCount > 0) {
                                abortCatJobsPrompt = cur to activeCount
                            }
                        }
                    }.onFailure { repository.showError(it.message ?: "Save failed") }
                }
            }
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    cur: Category?,
    secretVarCount: Int,
    onOpenSecrets: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (JsonObject, Boolean) -> Unit
) {
    var title by remember(cur?.id) { mutableStateOf(cur?.title.orEmpty()) }
    var desc by remember(cur?.id) { mutableStateOf(cur?.description.orEmpty()) }
    var enabled by remember(cur?.id) { mutableStateOf(cur?.enabled ?: true) }
    var color by remember(cur?.id) { mutableStateOf(cur?.color.orEmpty()) }
    var gcolor by remember(cur?.id) { mutableStateOf(cur?.gcolor?.ifBlank { "#3f7ed5" } ?: "#3f7ed5") }
    var maxChildren by remember(cur?.id) { mutableStateOf((cur?.maxChildren ?: 0).toString()) }
    var notifySuccess by remember(cur?.id) { mutableStateOf(cur?.notifySuccess.orEmpty()) }
    var notifyFail by remember(cur?.id) { mutableStateOf(cur?.notifyFail.orEmpty()) }
    var webHook by remember(cur?.id) { mutableStateOf(cur?.webHook.orEmpty()) }
    var cpuLimit by remember(cur?.id) { mutableStateOf((cur?.cpuLimit ?: 0).toString()) }
    var cpuSustain by remember(cur?.id) { mutableStateOf((cur?.cpuSustain ?: 0).toString()) }
    var memoryLimit by remember(cur?.id) { mutableStateOf((cur?.memoryLimit ?: 0L).toString()) }
    var memorySustain by remember(cur?.id) { mutableStateOf((cur?.memorySustain ?: 0).toString()) }
    var logMaxSize by remember(cur?.id) { mutableStateOf((cur?.logMaxSize ?: 0L).toString()) }
    var colorMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (cur == null) "Add New Category" else "Editing \"${cur.title}\"",
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cur != null) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Category ID: ${cur.id}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
                            Text("Cannot be changed.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { onOpenSecrets(cur.id) }) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (secretVarCount > 0) "Edit Secrets ($secretVarCount)" else "Attach Secrets",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Category Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Category Enabled")
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maxChildren, onValueChange = { maxChildren = it }, label = { Text("Max Concurrent Jobs (0=No Limit)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { colorMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Highlight Color: ${color.ifBlank { "plain" }}")
                    }
                    DropdownMenu(expanded = colorMenu, onDismissRequest = { colorMenu = false }) {
                        listOf("", "red", "green", "blue", "skyblue", "yellow", "purple", "orange").forEach { c ->
                            DropdownMenuItem(text = { Text(c.ifBlank { "plain (default)" }) }, onClick = { color = c; colorMenu = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = gcolor,
                    onValueChange = { gcolor = it },
                    label = { Text("Graph Group Color (hex)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Default Notification Options", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = notifySuccess, onValueChange = { notifySuccess = it }, label = { Text("Default Email on Success") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notifyFail, onValueChange = { notifyFail = it }, label = { Text("Default Email on Failure") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = webHook, onValueChange = { webHook = it }, label = { Text("Default Web Hook URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Default Resource Limits", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cpuLimit, onValueChange = { cpuLimit = it }, label = { Text("CPU %") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cpuSustain, onValueChange = { cpuSustain = it }, label = { Text("CPU Sustain (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = memoryLimit, onValueChange = { memoryLimit = it }, label = { Text("Mem Limit (B)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = memorySustain, onValueChange = { memorySustain = it }, label = { Text("Mem Sustain (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = logMaxSize, onValueChange = { logMaxSize = it }, label = { Text("Log Max Size (bytes, 0=none)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val payload = buildJsonObject {
                    if (cur != null) put("id", cur.id)
                    put("title", title.trim())
                    put("description", desc)
                    put("enabled", if (enabled) 1 else 0)
                    put("color", color)
                    put("gcolor", gcolor.trim().ifBlank { "#3f7ed5" })
                    put("max_children", maxChildren.toIntOrNull() ?: 0)
                    put("notify_success", notifySuccess.trim())
                    put("notify_fail", notifyFail.trim())
                    put("web_hook", webHook.trim())
                    put("cpu_limit", cpuLimit.toIntOrNull() ?: 0)
                    put("cpu_sustain", cpuSustain.toIntOrNull() ?: 0)
                    put("memory_limit", memoryLimit.toLongOrNull() ?: 0L)
                    put("memory_sustain", memorySustain.toIntOrNull() ?: 0)
                    put("log_max_size", logMaxSize.toLongOrNull() ?: 0L)
                }
                onSave(payload, enabled)
            }) { Text(if (cur == null) "Add Category" else "Save Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// 6. Plugins Tab
@Composable
fun AdminPluginsTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp,
    onOpenSecrets: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var editing by remember { mutableStateOf<Plugin?>(null) }
    var copyTemplate by remember { mutableStateOf<Plugin?>(null) }
    var creating by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var exportingPluginJson by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deletingPlugin by remember { mutableStateOf<Plugin?>(null) }
    var abortPluginJobsPrompt by remember { mutableStateOf<Pair<Plugin, Int>?>(null) }

    val sortedPlugins = remember(session.plugins) { session.plugins.sortedBy { it.title.lowercase() } }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = { repository.refreshAll() }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { copyTemplate = null; creating = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add New Plugin")
                }
                OutlinedButton(onClick = { showImport = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("From JSON")
                }
            }
        }

        items(sortedPlugins, key = { it.id }) { p ->
            val evCount = session.schedule.count { it.plugin == p.id }
            val createdStr = p.created?.let { CronTimingUtils.formatDate(it, session.defaultTz) }.orEmpty()
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(p.title + if (!p.enabled) " (Disabled)" else "", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${p.command} • ${p.params.size} param(s) • $evCount event(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                        Text(
                            text = buildString {
                                append("Author: ${p.username.ifBlank { "system" }}")
                                if (createdStr.isNotBlank()) append(" • Created: $createdStr")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        val cleanJson = buildJsonObject {
                            put("title", p.title)
                            put("enabled", if (p.enabled) 1 else 0)
                            put("wf", if (p.wf) 1 else 0)
                            put("ipc", if (p.ipc) 1 else 0)
                            put("stdin", if (p.stdin) 1 else 0)
                            if (p.script.isNotBlank()) put("script", p.script)
                            put("command", p.command)
                            if (p.cwd.isNotBlank()) put("cwd", p.cwd)
                            if (p.uid.isNotBlank()) put("uid", p.uid)
                            if (p.gid.isNotBlank()) put("gid", p.gid)
                            put("params", repository.api.json.encodeToJsonElement(ListSerializer(PluginParam.serializer()), p.params))
                        }
                        exportingPluginJson = p.title to prettyPluginJson.encodeToString(JsonObject.serializer(), cleanJson)
                    }) {
                        Icon(Icons.Outlined.Code, contentDescription = "Export JSON")
                    }
                    IconButton(onClick = {
                        copyTemplate = p.copy(id = "", title = "Copy of ${p.title}")
                        creating = true
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Plugin")
                    }
                    IconButton(onClick = { editing = p }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = {
                        if (evCount > 0) {
                            repository.showError("Sorry, you cannot delete a plugin that has events assigned to it.")
                        } else {
                            deletingPlugin = p
                        }
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                    }
                }
            }
        }
        }
    }

    deletingPlugin?.let { p ->
        AlertDialog(
            onDismissRequest = { deletingPlugin = null },
            title = { Text("Delete Plugin", color = StatusError) },
            text = { Text("Are you sure you want to delete the plugin \"${p.title}\"? There is no way to undo this action.") },
            confirmButton = {
                TextButton(onClick = {
                    deletingPlugin = null
                    scope.launch {
                        runCatching { repository.api.deletePlugin(p.id) }
                            .onSuccess {
                                repository.showMessage("The Plugin '${p.title}' was deleted successfully.")
                                repository.refreshAllData()
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlugin = null }) { Text("Cancel") }
            }
        )
    }

    abortPluginJobsPrompt?.let { (plugin, count) ->
        AlertDialog(
            onDismissRequest = { abortPluginJobsPrompt = null },
            title = { Text("Abort Jobs", color = StatusError) },
            text = {
                Text("There ${if (count != 1) "are" else "is"} currently still $count active job(s) using the disabled plugin \"${plugin.title}\". Do you want to abort?")
            },
            confirmButton = {
                TextButton(onClick = {
                    abortPluginJobsPrompt = null
                    scope.launch {
                        runCatching { repository.api.abortJobs(plugin = plugin.id) }
                            .onSuccess { resp ->
                                val aborted = resp.count ?: 0
                                if (aborted > 0) repository.showMessage("Aborted $aborted job(s) successfully.")
                                else repository.showMessage("No jobs were aborted (they may have already completed).")
                                repository.refreshAllData()
                            }
                            .onFailure { repository.showError(it.message ?: "Abort failed") }
                    }
                }) { Text("Abort", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { abortPluginJobsPrompt = null }) { Text("Keep Running") }
            }
        )
    }

    exportingPluginJson?.let { (pluginTitle, jsonStr) ->
        AlertDialog(
            onDismissRequest = { exportingPluginJson = null },
            title = { Text("Export Plugin: $pluginTitle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonStr,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 15,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Use this output to import plugin via \"From JSON\" on another Cronicle instance.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(jsonStr))
                    repository.showMessage("Plugin JSON copied")
                }) { Text("Copy") }
                TextButton(onClick = { exportingPluginJson = null }) { Text("Close") }
            }
        )
    }

    if (creating || editing != null) {
        val cur = editing
        val secretMeta = cur?.let { p -> session.secrets.firstOrNull { it.id == p.id } }
        PluginEditorDialog(
            cur = cur,
            initialTemplate = cur ?: copyTemplate,
            secretVarCount = secretMeta?.size ?: 0,
            repository = repository,
            onOpenSecrets = { pluginId ->
                creating = false
                editing = null
                copyTemplate = null
                onOpenSecrets(pluginId)
            },
            onCopyPlugin = { copied ->
                editing = null
                copyTemplate = copied
                creating = true
            },
            onDismiss = { creating = false; editing = null; copyTemplate = null },
            onSave = { payload, isNowEnabled ->
                scope.launch {
                    val res = runCatching {
                        if (cur == null) repository.api.createPlugin(payload)
                        else repository.api.updatePlugin(payload)
                    }
                    res.onSuccess {
                        creating = false
                        editing = null
                        copyTemplate = null
                        repository.refreshAllData()
                        repository.showMessage("The plugin was saved successfully.")
                        if (cur != null && !isNowEnabled) {
                            val activeCount = session.activeJobs.values.count { it.plugin == cur.id && !it.detached }
                            if (activeCount > 0) {
                                abortPluginJobsPrompt = cur to activeCount
                            }
                        }
                    }.onFailure { repository.showError(it.message ?: "Save failed") }
                }
            }
        )
    }

    if (showImport) {
        var jsonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("Import Plugin from JSON") },
            text = {
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    minLines = 6,
                    maxLines = 12,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val obj = runCatching { repository.api.json.parseToJsonElement(jsonText).jsonObject }.getOrNull()
                    if (obj == null) {
                        repository.showError("Invalid JSON object.")
                        return@TextButton
                    }
                    scope.launch {
                        runCatching { repository.api.createPlugin(JsonObject(obj - "id" - "created" - "modified" - "username")) }
                            .onSuccess {
                                showImport = false
                                repository.refreshAllData()
                                repository.showMessage("Plugin imported")
                            }
                            .onFailure { repository.showError(it.message ?: "Import failed") }
                    }
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImport = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PluginEditorDialog(
    cur: Plugin?,
    initialTemplate: Plugin?,
    secretVarCount: Int,
    repository: CronicleRepository,
    onOpenSecrets: (String) -> Unit,
    onCopyPlugin: (Plugin) -> Unit,
    onDismiss: () -> Unit,
    onSave: (JsonObject, Boolean) -> Unit
) {
    var title by remember(cur?.id, initialTemplate?.title) { mutableStateOf(initialTemplate?.title.orEmpty()) }
    var command by remember(cur?.id, initialTemplate?.command) { mutableStateOf(initialTemplate?.command.orEmpty()) }
    var cwd by remember(cur?.id, initialTemplate?.cwd) { mutableStateOf(initialTemplate?.cwd.orEmpty()) }
    var uid by remember(cur?.id, initialTemplate?.uid) { mutableStateOf(initialTemplate?.uid.orEmpty()) }
    var gid by remember(cur?.id, initialTemplate?.gid) { mutableStateOf(initialTemplate?.gid.orEmpty()) }
    var enabled by remember(cur?.id, initialTemplate?.enabled) { mutableStateOf(initialTemplate?.enabled ?: true) }
    var wf by remember(cur?.id, initialTemplate?.wf) { mutableStateOf(initialTemplate?.wf ?: false) }
    var ipc by remember(cur?.id, initialTemplate?.ipc) { mutableStateOf(initialTemplate?.ipc ?: false) }
    var stdin by remember(cur?.id, initialTemplate?.stdin) { mutableStateOf(initialTemplate?.stdin ?: false) }
    var script by remember(cur?.id, initialTemplate?.script) { mutableStateOf(initialTemplate?.script.orEmpty()) }

    val paramsList = remember(cur?.id, initialTemplate?.title) {
        mutableStateListOf<PluginParam>().apply { addAll(initialTemplate?.params.orEmpty()) }
    }
    var rawJsonMode by remember { mutableStateOf(false) }
    var paramsJson by remember(cur?.id, initialTemplate?.title) {
        mutableStateOf(
            repository.api.json.encodeToString(ListSerializer(PluginParam.serializer()), initialTemplate?.params.orEmpty())
        )
    }
    var editingParamIdx by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (cur == null) "Add New Plugin" else "Editing Plugin \"${cur.title}\"") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cur != null) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Plugin ID: ${cur.id}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
                            Text("Cannot be changed.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { onOpenSecrets(cur.id) }) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (secretVarCount > 0) "Edit Secrets ($secretVarCount)" else "Attach Secrets",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Plugin Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("Executable *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Plugin Enabled")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = wf, onCheckedChange = { wf = it })
                    Text("Workflow Enabled (WF_SIGNATURE)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ipc, onCheckedChange = { ipc = it })
                    Text("Connect process with IPC", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = stdin, onCheckedChange = { stdin = it })
                    Text("Pipe script to stdin", style = MaterialTheme.typography.bodySmall)
                }
                if (stdin || script.isNotBlank()) {
                    OutlinedTextField(
                        value = script,
                        onValueChange = { script = it },
                        label = { Text("Script") },
                        minLines = 4,
                        maxLines = 10,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(value = cwd, onValueChange = { cwd = it }, label = { Text("Working Directory (CWD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("UID") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = gid, onValueChange = { gid = it }, label = { Text("GID") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Parameters (${paramsList.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        if (!rawJsonMode) {
                            paramsJson = repository.api.json.encodeToString(ListSerializer(PluginParam.serializer()), paramsList.toList())
                            rawJsonMode = true
                        } else {
                            val parsed = runCatching {
                                repository.api.json.decodeFromString(ListSerializer(PluginParam.serializer()), paramsJson)
                            }.getOrNull()
                            if (parsed == null) {
                                repository.showError("Invalid params JSON")
                            } else {
                                paramsList.clear()
                                paramsList.addAll(parsed)
                                rawJsonMode = false
                            }
                        }
                    }) {
                        Text(if (rawJsonMode) "Visual Builder" else "Raw JSON")
                    }
                }

                if (rawJsonMode) {
                    OutlinedTextField(
                        value = paramsJson,
                        onValueChange = { paramsJson = it },
                        label = { Text("Params JSON Array") },
                        minLines = 4,
                        maxLines = 8,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    paramsList.forEachIndexed { idx, param ->
                        Surface(
                            tonalElevation = 1.dp,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${param.id} (${param.type})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (param.title.isNotBlank()) {
                                        Text(param.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val item = paramsList.removeAt(idx)
                                            paramsList.add(idx - 1, item)
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = {
                                        if (idx < paramsList.lastIndex) {
                                            val item = paramsList.removeAt(idx)
                                            paramsList.add(idx + 1, item)
                                        }
                                    },
                                    enabled = idx < paramsList.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Outlined.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = { editingParamIdx = idx },
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Outlined.Edit, contentDescription = "Edit Param", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = { paramsList.removeAt(idx) },
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Outlined.Delete, contentDescription = "Remove Param", tint = StatusError, modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                    OutlinedButton(onClick = { editingParamIdx = -1 }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Parameter...", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (cur != null) {
                    OutlinedButton(
                        onClick = {
                            onCopyPlugin(
                                cur.copy(
                                    id = "",
                                    title = "Copy of ${title.trim().ifBlank { cur.title }}",
                                    command = command.trim(),
                                    enabled = enabled,
                                    wf = wf,
                                    ipc = ipc,
                                    stdin = stdin,
                                    script = script,
                                    cwd = cwd.trim(),
                                    uid = uid.trim(),
                                    gid = gid.trim(),
                                    params = paramsList.toList()
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Plugin...", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank() || command.isBlank()) {
                    repository.showError("Title and Command are required.")
                    return@TextButton
                }
                val parsedParams = if (rawJsonMode) {
                    runCatching { repository.api.json.parseToJsonElement(paramsJson) }.getOrNull()
                } else {
                    repository.api.json.encodeToJsonElement(ListSerializer(PluginParam.serializer()), paramsList.toList())
                }
                if (parsedParams == null) {
                    repository.showError("Invalid params JSON array.")
                    return@TextButton
                }
                val payload = buildJsonObject {
                    if (cur != null) put("id", cur.id)
                    put("title", title.trim())
                    put("command", command.trim())
                    put("enabled", if (enabled) 1 else 0)
                    put("wf", if (wf) 1 else 0)
                    put("ipc", if (ipc) 1 else 0)
                    put("stdin", if (stdin) 1 else 0)
                    if (script.isNotBlank() || stdin) put("script", script)
                    if (cwd.isNotBlank()) put("cwd", cwd.trim())
                    if (uid.isNotBlank()) put("uid", uid.trim())
                    if (gid.isNotBlank()) put("gid", gid.trim())
                    put("params", parsedParams)
                }
                onSave(payload, enabled)
            }) { Text(if (cur == null) "Create Plugin" else "Save Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    editingParamIdx?.let { idx ->
        val existingParam = if (idx >= 0) paramsList.getOrNull(idx) else null
        PluginParamEditorDialog(
            existing = existingParam,
            onDismiss = { editingParamIdx = null },
            onSave = { newParam ->
                if (newParam.id.isBlank()) {
                    repository.showError("Parameter ID is required.")
                    return@PluginParamEditorDialog
                }
                if (idx >= 0) {
                    paramsList[idx] = newParam
                } else {
                    if (paramsList.any { it.id == newParam.id }) {
                        repository.showError("Parameter ID '${newParam.id}' already exists.")
                        return@PluginParamEditorDialog
                    }
                    paramsList.add(newParam)
                }
                editingParamIdx = null
            }
        )
    }
}

@Composable
private fun PluginParamEditorDialog(
    existing: PluginParam?,
    onDismiss: () -> Unit,
    onSave: (PluginParam) -> Unit
) {
    var id by remember { mutableStateOf(existing?.id.orEmpty()) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: "text") }
    var sizeStr by remember { mutableStateOf((existing?.size ?: 20).toString()) }
    var rowsStr by remember { mutableStateOf((existing?.rows ?: 5).toString()) }
    var defaultVal by remember { mutableStateOf(existing?.defaultStringValue().orEmpty()) }
    var itemsText by remember { mutableStateOf(existing?.items?.joinToString(", ").orEmpty()) }
    var fileTheme by remember { mutableStateOf(existing?.theme ?: "default") }
    var typeMenu by remember { mutableStateOf(false) }
    var themeMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Parameter" else "Edit Parameter") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = id, onValueChange = { id = it }, label = { Text("Parameter ID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Control Type: $type")
                    }
                    DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                        listOf("text", "textarea", "checkbox", "select", "hidden", "eventlist", "filelist").forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { type = t; typeMenu = false })
                        }
                    }
                }
                when (type) {
                    "text" -> {
                        OutlinedTextField(value = sizeStr, onValueChange = { sizeStr = it }, label = { Text("Size (1-40)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = defaultVal, onValueChange = { defaultVal = it }, label = { Text("Default Value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    "textarea" -> {
                        OutlinedTextField(value = rowsStr, onValueChange = { rowsStr = it }, label = { Text("Rows (1-50)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = defaultVal, onValueChange = { defaultVal = it }, label = { Text("Default Text") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                    "checkbox" -> {
                        val checked = defaultVal == "1" || defaultVal.equals("true", ignoreCase = true)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { defaultVal = if (it) "1" else "0" })
                            Text("Checked by default")
                        }
                    }
                    "select" -> {
                        OutlinedTextField(value = itemsText, onValueChange = { itemsText = it }, label = { Text("Menu Items (comma separated)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = defaultVal, onValueChange = { defaultVal = it }, label = { Text("Selected Item") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    "hidden" -> {
                        OutlinedTextField(value = defaultVal, onValueChange = { defaultVal = it }, label = { Text("Value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    "filelist" -> {
                        Box {
                            OutlinedButton(onClick = { themeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Editor Theme: $fileTheme")
                            }
                            DropdownMenu(expanded = themeMenu, onDismissRequest = { themeMenu = false }) {
                                listOf("default", "darcula", "gruvbox-dark", "solarized light", "solarized dark").forEach { th ->
                                    DropdownMenuItem(text = { Text(th) }, onClick = { fileTheme = th; themeMenu = false })
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedItems = if (type == "select") itemsText.split(",").map { it.trim() }.filter { it.isNotEmpty() } else emptyList()
                val valueElem = when (type) {
                    "checkbox" -> JsonPrimitive(if (defaultVal == "1" || defaultVal.equals("true", ignoreCase = true)) 1 else 0)
                    else -> JsonPrimitive(defaultVal)
                }
                onSave(
                    PluginParam(
                        id = id.trim(),
                        type = type,
                        title = title.trim(),
                        size = (sizeStr.toIntOrNull() ?: 20).coerceIn(1, 40),
                        rows = (rowsStr.toIntOrNull() ?: 5).coerceIn(1, 50),
                        value = valueElem,
                        items = parsedItems,
                        theme = fileTheme
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// 7. Servers & Server Groups Tab
@Composable
fun AdminServersTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp
) {
    val scope = rememberCoroutineScope()
    var showAddServer by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<ServerGroup?>(null) }
    var creatingGroup by remember { mutableStateOf(false) }
    var confirmRestartServer by remember { mutableStateOf<ServerInfo?>(null) }
    var confirmShutdownServer by remember { mutableStateOf<ServerInfo?>(null) }
    var confirmRemoveServer by remember { mutableStateOf<ServerInfo?>(null) }
    var confirmDeleteGroup by remember { mutableStateOf<ServerGroup?>(null) }

    val serverList = remember(session.servers) { session.servers.values.sortedBy { it.hostname } }
    val nearbyList = remember(session.nearbyServers, session.servers) {
        session.nearbyServers.values.filter { !session.servers.containsKey(it.hostname) }.sortedBy { it.hostname }
    }
    val groupList = remember(session.serverGroups) { session.serverGroups.sortedBy { it.title.lowercase() } }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = { repository.refreshAll() }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Server Cluster (${serverList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { showAddServer = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Server...")
                }
            }
        }

        items(serverList, key = { it.hostname }) { srv ->
            val activeJobs = session.activeJobs.values.count { it.hostname == srv.hostname }
            val cpu = (srv.data?.cpu ?: 0.0) + session.activeJobs.values.filter { it.hostname == srv.hostname }.sumOf { it.cpu?.current ?: 0.0 }
            val mem = (srv.data?.mem ?: 0L) + session.activeJobs.values.filter { it.hostname == srv.hostname }.sumOf { it.mem?.current?.toLong() ?: 0L }

            val matchedGroups = remember(srv.hostname, session.serverGroups) {
                session.serverGroups.filter { grp ->
                    runCatching { Regex(grp.regexp, RegexOption.IGNORE_CASE).containsMatchIn(srv.hostname) }.getOrDefault(false)
                }
            }
            val backupEligible = matchedGroups.any { it.manager }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(srv.hostname, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${srv.ip.removePrefix("::ffff:")} • ${srv.platform} ${srv.release} • PID ${srv.pid} • Node ${srv.nodev}" +
                                    if (srv.engine.isNotBlank()) " • ${srv.engine}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = when {
                                srv.disabled -> "Offline"
                                srv.manager -> "Manager"
                                backupEligible -> "Backup"
                                else -> "Worker"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                srv.disabled -> StatusError
                                srv.manager -> StatusSuccess
                                backupEligible -> MaterialTheme.colorScheme.tertiary
                                else -> CronicleBlue
                            }
                        )
                    }
                    Text(
                        text = "Groups: ${if (matchedGroups.isEmpty()) "(None)" else matchedGroups.joinToString(", ") { it.title }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Jobs: ${if (activeJobs > 0) activeJobs else "(None)"} • Uptime: ${CronTimingUtils.formatDuration(srv.uptime, short = true)} • CPU: %.1f%% • Mem: %s".format(
                            Locale.US, cpu, CronTimingUtils.formatBytes(mem)
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (!srv.disabled) {
                            TextButton(onClick = { confirmRestartServer = srv }) {
                                Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Restart")
                            }
                            TextButton(onClick = { confirmShutdownServer = srv }) {
                                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Shutdown", color = StatusWarning)
                            }
                        }
                        if (!srv.manager) {
                            TextButton(onClick = {
                                if (activeJobs > 0) {
                                    repository.showError("Sorry, you cannot remove a server that has active jobs running on it.")
                                } else {
                                    confirmRemoveServer = srv
                                }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Remove", color = StatusError)
                            }
                        }
                    }
                }
            }
        }

        if (nearbyList.isNotEmpty()) {
            items(nearbyList, key = { "nearby_${it.hostname}" }) { nearby ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CronicleBlue.copy(alpha = 0.08f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${nearby.hostname} (Nearby)", fontWeight = FontWeight.Bold, color = CronicleBlue)
                            Text(nearby.ip.removePrefix("::ffff:").ifBlank { "n/a" }, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = {
                            scope.launch {
                                val target = nearby.ip.ifBlank { nearby.hostname }
                                runCatching { repository.api.addServer(target) }
                                    .onSuccess { repository.showMessage("Server added"); repository.refreshAllData() }
                                    .onFailure { repository.showError(it.message ?: "Add failed") }
                            }
                        }) {
                            Text("Add Server")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Server Groups (${groupList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { creatingGroup = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Group...")
                }
            }
        }

        items(groupList, key = { it.id }) { grp ->
            val numServers = remember(grp.regexp, session.servers) {
                val re = runCatching { Regex(grp.regexp, RegexOption.IGNORE_CASE) }.getOrNull()
                if (re == null) 0 else session.servers.keys.count { re.containsMatchIn(it) }
            }
            val numEvents = remember(grp.id, session.schedule) {
                session.schedule.count { it.target == grp.id }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(grp.title, fontWeight = FontWeight.Bold)
                        Text(
                            text = "/${grp.regexp}/ • ${if (grp.manager) "Manager Eligible" else "Worker Only"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Servers: ${if (numServers > 0) numServers else "(None)"} • Events: ${if (numEvents > 0) numEvents else "(None)"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingGroup = grp }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = {
                        if (grp.manager && groupList.count { it.manager } <= 1) {
                            repository.showError("Sorry, you cannot delete the last Manager Eligible server group.")
                        } else if (numEvents > 0) {
                            repository.showError("Sorry, you cannot delete a group that has events assigned to it.")
                        } else {
                            confirmDeleteGroup = grp
                        }
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                    }
                }
            }
        }
        }
    }

    confirmRestartServer?.let { srv ->
        AlertDialog(
            onDismissRequest = { confirmRestartServer = null },
            title = { Text("Restart Server", color = StatusError) },
            text = { Text("Are you sure you want to restart the server \"${srv.hostname}\"? All server jobs will be aborted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestartServer = null
                    scope.launch {
                        runCatching { repository.api.restartServer(srv.hostname) }
                            .onSuccess { repository.showMessage("Server ${srv.hostname} is restarting in the background.") }
                            .onFailure { repository.showError(it.message ?: "Restart failed") }
                    }
                }) { Text("Restart", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmRestartServer = null }) { Text("Cancel") } }
        )
    }

    confirmShutdownServer?.let { srv ->
        AlertDialog(
            onDismissRequest = { confirmShutdownServer = null },
            title = { Text("Shutdown Server", color = StatusError) },
            text = { Text("Are you sure you want to shutdown the server \"${srv.hostname}\"? All server jobs will be aborted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmShutdownServer = null
                    scope.launch {
                        runCatching { repository.api.shutdownServer(srv.hostname) }
                            .onSuccess { repository.showMessage("Server ${srv.hostname} is shutting down in the background.") }
                            .onFailure { repository.showError(it.message ?: "Shutdown failed") }
                    }
                }) { Text("Shutdown", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmShutdownServer = null }) { Text("Cancel") } }
        )
    }

    confirmRemoveServer?.let { srv ->
        AlertDialog(
            onDismissRequest = { confirmRemoveServer = null },
            title = { Text("Remove Server", color = StatusError) },
            text = { Text("Are you sure you want to remove the server \"${srv.hostname}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoveServer = null
                    scope.launch {
                        runCatching { repository.api.removeServer(srv.hostname) }
                            .onSuccess { repository.showMessage("Server removed successfully."); repository.refreshAllData() }
                            .onFailure { repository.showError(it.message ?: "Remove failed") }
                    }
                }) { Text("Remove", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveServer = null }) { Text("Cancel") } }
        )
    }

    confirmDeleteGroup?.let { grp ->
        AlertDialog(
            onDismissRequest = { confirmDeleteGroup = null },
            title = { Text("Delete Server Group", color = StatusError) },
            text = { Text("Are you sure you want to delete the server group \"${grp.title}\"? There is no way to undo this action.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteGroup = null
                    scope.launch {
                        runCatching { repository.api.deleteServerGroup(grp.id) }
                            .onSuccess {
                                repository.removeLocalServerGroup(grp.id)
                                repository.showMessage("Server group was deleted successfully.")
                                repository.refreshAllData()
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteGroup = null }) { Text("Cancel") } }
        )
    }

    if (showAddServer) {
        var hostname by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddServer = false },
            title = { Text("Add Server") },
            text = {
                OutlinedTextField(
                    value = hostname,
                    onValueChange = { hostname = it },
                    label = { Text("Hostname or IP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = hostname.trim().lowercase()
                    if (clean.isBlank()) {
                        repository.showError("Please enter a server hostname or IP address.")
                        return@TextButton
                    }
                    scope.launch {
                        runCatching { repository.api.addServer(clean) }
                            .onSuccess {
                                showAddServer = false
                                repository.refreshAllData()
                                repository.showMessage("Server was added successfully.")
                            }
                            .onFailure { repository.showError(it.message ?: "Add failed") }
                    }
                }) { Text("Add Server") }
            },
            dismissButton = {
                TextButton(onClick = { showAddServer = false }) { Text("Cancel") }
            }
        )
    }

    if (creatingGroup || editingGroup != null) {
        val cur = editingGroup
        var title by remember(cur?.id) { mutableStateOf(cur?.title.orEmpty()) }
        var regexp by remember(cur?.id) { mutableStateOf(cur?.regexp ?: ".+") }
        var manager by remember(cur?.id) { mutableStateOf(cur?.manager ?: false) }

        AlertDialog(
            onDismissRequest = { creatingGroup = false; editingGroup = null },
            title = { Text(if (cur == null) "Add Server Group" else "Edit Server Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cur != null) {
                        Text("Group ID: ${cur.id}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Group Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = regexp,
                        onValueChange = { regexp = it },
                        label = { Text("Hostname Match (regexp)") },
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = manager, onCheckedChange = { manager = it })
                        Text(if (manager) "Server Class: Manager Eligible" else "Server Class: Worker Only")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleanTitle = title.trim()
                    val cleanRegexp = regexp.trim().removeSurrounding("/")
                    if (cleanTitle.isBlank() || cleanRegexp.isBlank()) {
                        repository.showError("Group Title and Hostname Match regexp are required.")
                        return@TextButton
                    }
                    val validRegex = runCatching { Regex(cleanRegexp) }.isSuccess
                    if (!validRegex) {
                        repository.showError("Invalid regular expression: $cleanRegexp")
                        return@TextButton
                    }
                    scope.launch {
                        val res = runCatching {
                            if (cur == null) repository.api.createServerGroup(cleanTitle, cleanRegexp, manager)
                            else repository.api.updateServerGroup(cur.id, cleanTitle, cleanRegexp, manager)
                        }
                        res.onSuccess { resp ->
                            val savedId = cur?.id ?: resp.id.orEmpty()
                            if (savedId.isNotBlank()) {
                                repository.upsertLocalServerGroup(ServerGroup(id = savedId, title = cleanTitle, regexp = cleanRegexp, manager = manager))
                            }
                            creatingGroup = false
                            editingGroup = null
                            repository.refreshAllData()
                            repository.showMessage("Server group was saved successfully.")
                        }.onFailure { repository.showError(it.message ?: "Save failed") }
                    }
                }) { Text(if (cur == null) "Add Group" else "Save Changes") }
            },
            dismissButton = {
                TextButton(onClick = { creatingGroup = false; editingGroup = null }) { Text("Cancel") }
            }
        )
    }
}

// 8. Users Tab
@Composable
fun AdminUsersTab(
    repository: CronicleRepository,
    session: AppSessionState,
    bottomPadding: Dp,
    initialUsername: String? = null
) {
    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf<List<UserRecord>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<UserRecord?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deletingUser by remember { mutableStateOf<UserRecord?>(null) }

    val externalUsers = session.serverConfig?.config?.externalUsers == true

    LaunchedEffect(tick) {
        runCatching { repository.api.adminGetUsers(0, 100) }
            .onSuccess { users = it.rows }
            .onFailure { repository.showError(it.message ?: "Failed to load users") }
    }

    LaunchedEffect(initialUsername) {
        if (!initialUsername.isNullOrBlank()) {
            runCatching { repository.api.adminGetUser(initialUsername) }
                .onSuccess { resp ->
                    resp.user?.let { editing = it }
                }
        }
    }

    val filtered = remember(users, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) users
        else users.filter { "${it.username} ${it.fullName} ${it.email}".lowercase().contains(q) }
    }

    CroniclePullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        onRefresh = {
            runCatching { repository.api.adminGetUsers(0, 100) }
                .onSuccess { users = it.rows }
                .onFailure { repository.showError(it.message ?: "Failed to load users") }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Find username...") },
                    trailingIcon = {
                        if (search.isNotBlank()) {
                            IconButton(onClick = {
                                scope.launch {
                                    runCatching { repository.api.adminGetUser(search) }
                                        .onSuccess { resp ->
                                            if (resp.user != null) editing = resp.user
                                            else repository.showError("User not found: $search")
                                        }
                                        .onFailure { repository.showError("User not found: $search") }
                                }
                            }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Lookup User")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (externalUsers) {
                            repository.showError("Users are managed by an external system, so you cannot add users from here.")
                        } else {
                            creating = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add User...")
                }
            }
        }
        items(filtered, key = { it.username }) { u ->
            val userType = remember(u) {
                buildString {
                    append(if (u.isAdmin) "Admin" else if (u.extAuth) "External" else "Standard")
                    if (u.groupAuth) append(" | Group")
                }
            }
            val createdStr = u.created?.let { CronTimingUtils.formatDate(it, session.defaultTz) }.orEmpty()
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${u.username} (${u.fullName})", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${u.email} • $userType • ${if (u.active) "Active" else "Suspended"}" +
                                if (createdStr.isNotBlank()) " • Created: $createdStr" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editing = u }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    if (u.username != session.user?.username) {
                        IconButton(onClick = { deletingUser = u }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                        }
                    }
                }
            }
        }
        }
    }

    deletingUser?.let { u ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            title = { Text("Delete Account", color = StatusError) },
            text = {
                Text(
                    if (externalUsers) {
                        "Are you sure you want to delete the user account \"${u.username}\"? Users are managed by an external system, so this will have little effect here."
                    } else {
                        "Are you sure you want to permanently delete the user account \"${u.username}\"? There is no way to undo this action, and no way to recover the data."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deletingUser = null
                    scope.launch {
                        runCatching { repository.api.adminDeleteUser(u.username) }
                            .onSuccess {
                                tick++
                                repository.showMessage("The user account '${u.username}' was deleted successfully.")
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) { Text("Delete", color = StatusError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) { Text("Cancel") }
            }
        )
    }

    if (creating || editing != null) {
        UserEditorDialog(
            cur = editing,
            session = session,
            repository = repository,
            onDismiss = { creating = false; editing = null },
            onSave = { username, fullName, email, password, active, extAuth, sendEmail, privJson ->
                scope.launch {
                    val res = runCatching {
                        if (editing == null) {
                            repository.api.adminCreateUser(username, fullName, email, password, active, extAuth, sendEmail, privJson)
                        } else {
                            repository.api.adminUpdateUser(editing!!.username, fullName, email, password.ifBlank { null }, active, extAuth, privJson)
                        }
                    }
                    res.onSuccess { resp ->
                        if (editing != null && editing!!.username == session.user?.username) {
                            resp.user?.let { repository.updateCurrentUser(it) }
                        }
                        creating = false
                        editing = null
                        tick++
                        repository.showMessage("The user was saved successfully.")
                    }.onFailure { repository.showError(it.message ?: "Save failed") }
                }
            }
        )
    }
}

@Composable
private fun UserEditorDialog(
    cur: UserRecord?,
    session: AppSessionState,
    repository: CronicleRepository,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean, Boolean, Boolean, JsonObject) -> Unit
) {
    val scope = rememberCoroutineScope()
    val externalUsers = session.serverConfig?.config?.externalUsers == true
    var username by remember(cur?.username) { mutableStateOf(cur?.username.orEmpty()) }
    var availabilityMsg by remember(cur?.username) { mutableStateOf<String?>(null) }
    var fullName by remember(cur?.username) { mutableStateOf(cur?.fullName.orEmpty()) }
    var email by remember(cur?.username) { mutableStateOf(cur?.email.orEmpty()) }
    var password by remember(cur?.username) { mutableStateOf("") }
    var active by remember(cur?.username) { mutableStateOf(cur?.active ?: true) }
    var extAuth by remember(cur?.username) { mutableStateOf(cur?.extAuth ?: false) }
    var sendEmail by remember(cur?.username) { mutableStateOf(true) }

    val privDefs = remember(session.serverConfig) {
        session.serverConfig?.config?.privilegeList?.takeIf { it.isNotEmpty() } ?: DEFAULT_CRONICLE_PRIVILEGES
    }
    val privs = remember(cur?.username, privDefs) {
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
    val isAdminUser = privs["admin"] == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (cur == null) "Add New User" else "Editing User \"${cur.username}\"") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cur != null && externalUsers) {
                    Surface(
                        color = StatusWarning.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Users are managed by an external system, so making changes here may have little effect.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (cur == null) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; availabilityMsg = null },
                        label = { Text("Username") },
                        trailingIcon = {
                            TextButton(onClick = {
                                if (username.isNotBlank()) {
                                    scope.launch {
                                        runCatching { repository.api.checkUserExists(username) }
                                            .onSuccess { resp ->
                                                availabilityMsg = if (resp.userExists == true) "Username taken" else "Available"
                                            }
                                    }
                                }
                            }) { Text("Check", style = MaterialTheme.typography.labelSmall) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    availabilityMsg?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg == "Available") StatusSuccess else StatusError
                        )
                    }
                } else {
                    Text("Username: ${cur.username}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    enabled = !extAuth,
                    label = { Text(if (cur == null) "Password" else "Change Password (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!extAuth) {
                    OutlinedButton(onClick = {
                        password = UUID.randomUUID().toString().replace("-", "").take(10)
                    }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Generate Random Password", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = active, onCheckedChange = { active = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (active) "Account Status: Active" else "Account Status: Suspended")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = extAuth,
                        enabled = cur == null,
                        onCheckedChange = { checked ->
                            extAuth = checked
                            if (checked) password = ""
                        }
                    )
                    Text("Use external authentication (cannot be changed after creation)", style = MaterialTheme.typography.bodySmall)
                }
                if (cur == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sendEmail, onCheckedChange = { sendEmail = it })
                        Text("Send Welcome Email", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Privileges", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                privDefs.forEach { priv ->
                    if (priv.id == "admin" || !isAdminUser) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = privs[priv.id] == true, onCheckedChange = { privs[priv.id] = it })
                            Text("${priv.title} (${priv.id})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (!isAdminUser) {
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
                if (cur == null) {
                    if (username.isBlank() || email.isBlank() || fullName.isBlank()) {
                        repository.showError("Username, Full Name, and Email are required.")
                        return@TextButton
                    }
                    if (!extAuth && password.isBlank()) {
                        repository.showError("Please enter a password for the account.")
                        return@TextButton
                    }
                }
                if (!isAdminUser && privs["cat_limit"] == true && session.categories.none { privs["cat_${it.id}"] == true }) {
                    repository.showError("Select at least one category when cat_limit is enabled.")
                    return@TextButton
                }
                if (!isAdminUser && privs["grp_limit"] == true && session.serverGroups.none { privs["grp_${it.id}"] == true }) {
                    repository.showError("Select at least one server group when grp_limit is enabled.")
                    return@TextButton
                }
                val effectivePassword = if (cur == null && extAuth) {
                    UUID.randomUUID().toString().replace("-", "").take(12)
                } else {
                    password
                }
                val privJson = buildJsonObject {
                    if (isAdminUser) {
                        put("admin", 1)
                    } else {
                        privs.forEach { (k, v) -> if (v && k != "admin") put(k, 1) }
                    }
                }
                onSave(username, fullName, email, effectivePassword, active, extAuth, sendEmail, privJson)
            }) { Text(if (cur == null) "Create User" else "Save Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
