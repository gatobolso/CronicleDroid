package com.gatobolso.cronicledroid.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.CronicleEvent
import com.gatobolso.cronicledroid.model.ImportResultItem
import com.gatobolso.cronicledroid.ui.components.CategoryBadge
import com.gatobolso.cronicledroid.ui.components.CroniclePullToRefreshBox
import com.gatobolso.cronicledroid.ui.components.PluginBadge
import com.gatobolso.cronicledroid.ui.components.RunEventDialog
import com.gatobolso.cronicledroid.ui.components.TargetBadge
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.ui.theme.categoryAccentColor
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ScheduleScreen(
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    onCreateEvent: () -> Unit,
    onEditEvent: (String) -> Unit,
    onOpenEventHistory: (String) -> Unit,
    onOpenJobDetails: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val groupBy by repository.scheduleGroupByFlow.collectAsState(initial = "category")
    val collapsedGroups by repository.scheduleCollapsedGroupsFlow.collectAsState(initial = emptySet())

    var searchQuery by remember { mutableStateOf("") }
    var groupMenuOpen by remember { mutableStateOf(false) }

    var runTarget by remember { mutableStateOf<CronicleEvent?>(null) }
    var deleteTarget by remember { mutableStateOf<CronicleEvent?>(null) }
    var showGraphModal by remember { mutableStateOf(false) }
    var exportData by remember { mutableStateOf<String?>(null) }
    val currentExportData by rememberUpdatedState(exportData)
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importReport by remember { mutableStateOf<List<ImportResultItem>?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = currentExportData
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open destination file")
                }
            }.onSuccess {
                repository.showMessage("Backup JSON saved")
            }.onFailure {
                repository.showError(it.message ?: "Failed to save backup JSON")
            }
        }
    }

    val loadImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Unable to read selected file")
                }
            }.onSuccess { loaded ->
                if (loaded.isBlank()) {
                    repository.showError("Selected file is empty")
                } else {
                    importText = loaded
                    repository.showMessage("Backup JSON loaded")
                }
            }.onFailure {
                repository.showError(it.message ?: "Failed to load backup JSON")
            }
        }
    }

    val catMap = remember(session.categories) { session.categories.associateBy { it.id } }
    val pluginMap = remember(session.plugins) { session.plugins.associateBy { it.id } }
    val groupMap = remember(session.serverGroups) { session.serverGroups.associateBy { it.id } }

    val filteredEvents = remember(session.schedule, searchQuery) {
        val q = searchQuery.trim().lowercase()
        session.schedule.filter { ev ->
            if (q.isEmpty()) true
            else {
                "${ev.title} ${ev.id} ${ev.notes} ${ev.target} ${catMap[ev.category]?.title.orEmpty()} ${pluginMap[ev.plugin]?.title.orEmpty()}"
                    .lowercase()
                    .contains(q)
            }
        }.sortedBy { it.title.lowercase() }
    }

    val groupedEvents = remember(filteredEvents, groupBy, catMap, pluginMap, groupMap) {
        when (groupBy) {
            "none" -> listOf(Triple("none:_all", "All Events", filteredEvents))
            "plugin" -> filteredEvents
                .groupBy { it.plugin.ifBlank { "_none" } }
                .map { (id, events) ->
                    val title = if (id == "_none") "(No Plugin)" else pluginMap[id]?.title ?: id
                    Triple("plugin:$id", title, events)
                }
                .sortedBy { it.second.lowercase() }
            "target" -> filteredEvents
                .groupBy { it.target.ifBlank { "_none" } }
                .map { (id, events) ->
                    val title = if (id == "_none") "(No Target)" else groupMap[id]?.title ?: id
                    Triple("target:$id", title, events)
                }
                .sortedBy { it.second.lowercase() }
            else -> filteredEvents
                .groupBy { it.category.ifBlank { "_none" } }
                .map { (id, events) ->
                    val title = if (id == "_none") "(No Category)" else catMap[id]?.title ?: id
                    Triple("category:$id", title, events)
                }
                .sortedBy { it.second.lowercase() }
        }
    }

    val canCreate = session.user?.hasPrivilege("create_events") == true
    val canEdit = session.user?.hasPrivilege("edit_events") == true
    val canToggle = session.user?.hasPrivilege("disable_enable_events") == true
    val canDelete = session.user?.hasPrivilege("delete_events") == true
    val canRun = session.user?.hasPrivilege("run_events") == true

    Box(modifier = Modifier.fillMaxSize()) {
        CroniclePullToRefreshBox(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding()),
            onRefresh = { repository.refreshAll() }
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(contentPadding),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = contentPadding.calculateBottomPadding() + 84.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Schedule (${filteredEvents.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            OutlinedButton(
                                onClick = { groupMenuOpen = true },
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Group: $groupBy", style = MaterialTheme.typography.labelSmall)
                            }
                            DropdownMenu(expanded = groupMenuOpen, onDismissRequest = { groupMenuOpen = false }) {
                                listOf(
                                    "category" to "By Category",
                                    "plugin" to "By Plugin",
                                    "target" to "By Target",
                                    "none" to "Flat List"
                                ).forEach { (id, title) ->
                                    DropdownMenuItem(
                                        text = { Text(title) },
                                        onClick = {
                                            groupMenuOpen = false
                                            scope.launch { repository.setScheduleGroupBy(id) }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search events...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showGraphModal = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Graph", style = MaterialTheme.typography.labelSmall)
                        }
                        if (session.user?.isAdmin == true) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { repository.api.exportSchedule() }
                                            .onSuccess { exportData = it.data ?: "" }
                                            .onFailure { repository.showError(it.message ?: "Export failed") }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Backup", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    importText = ""
                                    showImportDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Restore", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            groupedEvents.forEach { (groupKey, groupTitle, events) ->
                val isCollapsed = groupKey in collapsedGroups
                item(key = "hdr_$groupKey") {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    repository.setScheduleCollapsedGroup(groupKey, !isCollapsed)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$groupTitle (${events.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                                contentDescription = null
                            )
                        }
                    }
                }

                if (!isCollapsed) {
                    items(events, key = { it.id }) { ev ->
                        val cat = catMap[ev.category]
                        val plugin = pluginMap[ev.plugin]
                        val group = groupMap[ev.target]
                        val accent = categoryAccentColor(cat?.color)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditEvent(ev.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = accent?.let { BorderStroke(1.dp, it.copy(alpha = 0.35f)) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ev.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = CronTimingUtils.summarizeEventSchedule(ev, session.defaultTz),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Switch(
                                        checked = ev.enabled,
                                        enabled = canToggle,
                                        onCheckedChange = { newEnabled ->
                                            scope.launch {
                                                runCatching { repository.api.toggleEvent(ev.id, newEnabled) }
                                                    .onSuccess {
                                                        repository.showMessage(if (newEnabled) "Event enabled" else "Event disabled")
                                                        repository.refreshAllData()
                                                    }
                                                    .onFailure { repository.showError(it.message ?: "Update failed") }
                                            }
                                        }
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(cat)
                                    PluginBadge(plugin)
                                    TargetBadge(group, ev.target, ev.multiplex)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (canRun) {
                                        IconButton(onClick = { runTarget = ev }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Run", tint = StatusSuccess)
                                        }
                                    }
                                    IconButton(onClick = { onOpenEventHistory(ev.id) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Outlined.History, contentDescription = "History", tint = CronicleBlue)
                                    }
                                    if (canCreate) {
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    val rawObj = repository.api.json.encodeToJsonElement(
                                                        CronicleEvent.serializer(),
                                                        ev.copy(id = "", title = "${ev.title} (Copy)", enabled = false)
                                                    ).jsonObject
                                                    val clean = JsonObject(rawObj - "id" - "created" - "modified" - "salt" - "secret_preview")
                                                    runCatching { repository.api.createEvent(clean) }
                                                        .onSuccess {
                                                            repository.showMessage("Event cloned")
                                                            repository.refreshAllData()
                                                        }
                                                        .onFailure { repository.showError(it.message ?: "Clone failed") }
                                                }
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Clone")
                                        }
                                    }
                                    if (canEdit) {
                                        IconButton(onClick = { onEditEvent(ev.id) }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                                        }
                                    }
                                    if (canDelete) {
                                        IconButton(onClick = { deleteTarget = ev }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        if (canCreate) {
            FloatingActionButton(
                onClick = onCreateEvent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp
                    )
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New Event")
            }
        }
    }

    runTarget?.let { ev ->
        RunEventDialog(
            event = ev,
            isAdmin = session.user?.isAdmin == true,
            onDismiss = { runTarget = null },
            onConfirmRun = { arg, omitChain, omitNotify, tty, sudo ->
                runTarget = null
                scope.launch {
                    val payload = buildJsonObject {
                        put("id", ev.id)
                        if (arg.isNotBlank()) put("arg", arg)
                        if (omitChain) put("omit_chain", 1)
                        if (omitNotify) put("omit_notify", 1)
                        if (tty) put("tty", 1)
                        if (sudo) put("sudo", 1)
                    }
                    runCatching { repository.api.runEvent(payload) }
                        .onSuccess { resp ->
                            resp.ids.firstOrNull()?.let { onOpenJobDetails(it) }
                                ?: repository.showMessage("Event started")
                        }
                        .onFailure { repository.showError(it.message ?: "Run failed") }
                }
            }
        )
    }

    deleteTarget?.let { ev ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Event") },
            text = { Text("Are you sure you want to delete '${ev.title}'?") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        runCatching { repository.api.deleteEvent(ev.id) }
                            .onSuccess {
                                repository.showMessage("Event '${ev.title}' deleted")
                                repository.refreshAllData()
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) {
                    Text("Delete", color = StatusError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showGraphModal) {
        ScheduleGraphDialog(
            events = session.schedule,
            onDismiss = { showGraphModal = false },
            onEditEvent = { id ->
                showGraphModal = false
                onEditEvent(id)
            }
        )
    }

    exportData?.let { data ->
        val clipboard = LocalClipboardManager.current
        AlertDialog(
            onDismissRequest = { exportData = null },
            title = { Text("Backup Scheduler") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Copy or save this JSON lines backup to restore later.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = data,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 12,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val ts = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                            saveBackupLauncher.launch("cronicle-backup-$ts.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save JSON")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(data))
                    repository.showMessage("Backup copied to clipboard")
                    exportData = null
                }) { Text("Copy & Close") }
            },
            dismissButton = {
                TextButton(onClick = { exportData = null }) { Text("Close") }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                importText = ""
            },
            title = { Text("Restore Scheduler") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste Cronicle backup export text below or load a JSON file. Server and plugin data are excluded for safety.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        placeholder = { Text("# Paste backup data here") },
                        minLines = 6,
                        maxLines = 12,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            loadImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load JSON")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = importText.isNotBlank(),
                    onClick = {
                        val payload = importText
                        showImportDialog = false
                        importText = ""
                        scope.launch {
                            runCatching { repository.api.importSchedule(payload) }
                                .onSuccess { resp ->
                                    importReport = resp.result
                                    repository.refreshAllData()
                                }
                                .onFailure { repository.showError(it.message ?: "Import failed") }
                        }
                    }
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportDialog = false
                    importText = ""
                }) { Text("Cancel") }
            }
        )
    }

    importReport?.let { items ->
        AlertDialog(
            onDismissRequest = { importReport = null },
            title = { Text("Import Result") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (items.isEmpty()) {
                        Text("Nothing to report.")
                    } else {
                        items.forEach { r ->
                            val icon = when (r.code) {
                                0 -> "OK"
                                2 -> "WARN"
                                else -> "ERR"
                            }
                            Text(
                                text = "[$icon] ${r.key}: ${r.desc}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { importReport = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ScheduleGraphDialog(
    events: List<CronicleEvent>,
    onDismiss: () -> Unit,
    onEditEvent: (String) -> Unit
) {
    val textMeasurer: TextMeasurer = rememberTextMeasurer()
    var panOffset by remember { mutableStateOf(Offset(40f, 80f)) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var selectedEvent by remember { mutableStateOf<CronicleEvent?>(null) }

    // Detect chained nodes & cycles
    val chainedEvents = remember(events) {
        val linkedIds = mutableSetOf<String>()
        events.forEach { ev ->
            if (ev.chain.isNotBlank() || ev.chainError.isNotBlank()) {
                linkedIds.add(ev.id)
                if (ev.chain.isNotBlank()) linkedIds.add(ev.chain)
                if (ev.chainError.isNotBlank()) linkedIds.add(ev.chainError)
            }
        }
        val list = events.filter { it.id in linkedIds }
        if (list.isNotEmpty()) list else events.take(20)
    }

    val hasCycle = remember(chainedEvents) {
        val adj = chainedEvents.associate { ev ->
            ev.id to listOfNotNull(ev.chain.takeIf { it.isNotBlank() }, ev.chainError.takeIf { it.isNotBlank() })
        }
        val state = mutableMapOf<String, Int>()
        fun dfs(u: String): Boolean {
            state[u] = 1
            for (v in adj[u].orEmpty()) {
                if (state[v] == 1) return true
                if (state[v] == null && dfs(v)) return true
            }
            state[u] = 2
            return false
        }
        chainedEvents.any { state[it.id] == null && dfs(it.id) }
    }

    // Simple layered DAG layout
    val nodePositions = remember(chainedEvents) {
        val inDegree = chainedEvents.associate { it.id to 0 }.toMutableMap()
        chainedEvents.forEach { ev ->
            if (ev.chain.isNotBlank() && ev.chain in inDegree) inDegree[ev.chain] = (inDegree[ev.chain] ?: 0) + 1
            if (ev.chainError.isNotBlank() && ev.chainError in inDegree) inDegree[ev.chainError] = (inDegree[ev.chainError] ?: 0) + 1
        }
        val layers = mutableMapOf<String, Int>()
        val roots = chainedEvents.filter { (inDegree[it.id] ?: 0) == 0 }.ifEmpty { chainedEvents.take(1) }
        val queue = ArrayDeque<Pair<String, Int>>()
        roots.forEach { queue.add(it.id to 0) }
        val evMap = chainedEvents.associateBy { it.id }
        while (queue.isNotEmpty()) {
            val (id, depth) = queue.removeFirst()
            if ((layers[id] ?: -1) >= depth || depth > 12) continue
            layers[id] = depth
            val ev = evMap[id] ?: continue
            if (ev.chain.isNotBlank()) queue.add(ev.chain to depth + 1)
            if (ev.chainError.isNotBlank()) queue.add(ev.chainError to depth + 1)
        }
        chainedEvents.forEach { if (it.id !in layers) layers[it.id] = 0 }

        val byLayer = chainedEvents.groupBy { layers[it.id] ?: 0 }
        val map = mutableMapOf<String, Offset>()
        byLayer.forEach { (col, list) ->
            list.forEachIndexed { row, ev ->
                map[ev.id] = Offset(col * 300f, row * 120f)
            }
        }
        map
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Schedule Dependency Graph",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasCycle) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StatusError.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "Cycle detected",
                                color = StatusError,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                val nodeFill = MaterialTheme.colorScheme.surface
                val nodeStroke = CronicleBlue
                val textColor = MaterialTheme.colorScheme.onSurface
                val nodeW = 220f
                val nodeH = 72f

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    zoomScale = (zoomScale * zoom).coerceIn(0.4f, 2.5f)
                                    panOffset += pan
                                }
                            }
                            .pointerInput(chainedEvents, panOffset, zoomScale) {
                                detectTapGestures { tap ->
                                    val logical = (tap - panOffset) / zoomScale
                                    selectedEvent = chainedEvents.firstOrNull { ev ->
                                        val p = nodePositions[ev.id] ?: return@firstOrNull false
                                        logical.x in p.x..(p.x + nodeW) && logical.y in p.y..(p.y + nodeH)
                                    }
                                }
                            }
                    ) {
                        fun toScreen(pt: Offset) = pt * zoomScale + panOffset

                        fun drawArrow(from: Offset, to: Offset, color: Color) {
                            val start = toScreen(from)
                            val end = toScreen(to)
                            drawLine(color = color, start = start, end = end, strokeWidth = 3f * zoomScale)
                            val angle = atan2(end.y - start.y, end.x - start.x)
                            val arrowLen = 14f * zoomScale
                            val p1 = Offset(
                                end.x - arrowLen * cos(angle - 0.45f),
                                end.y - arrowLen * sin(angle - 0.45f)
                            )
                            val p2 = Offset(
                                end.x - arrowLen * cos(angle + 0.45f),
                                end.y - arrowLen * sin(angle + 0.45f)
                            )
                            val path = Path().apply {
                                moveTo(end.x, end.y)
                                lineTo(p1.x, p1.y)
                                lineTo(p2.x, p2.y)
                                close()
                            }
                            drawPath(path, color)
                        }

                        // Draw edges
                        chainedEvents.forEach { ev ->
                            val src = nodePositions[ev.id] ?: return@forEach
                            val srcOut = Offset(src.x + nodeW, src.y + nodeH / 2f)
                            if (ev.chain.isNotBlank()) {
                                nodePositions[ev.chain]?.let { dst ->
                                    drawArrow(srcOut, Offset(dst.x, dst.y + nodeH / 2f), StatusSuccess)
                                }
                            }
                            if (ev.chainError.isNotBlank()) {
                                nodePositions[ev.chainError]?.let { dst ->
                                    drawArrow(srcOut, Offset(dst.x, dst.y + nodeH / 2f + 10f), StatusError)
                                }
                            }
                        }

                        // Draw nodes
                        chainedEvents.forEach { ev ->
                            val pos = nodePositions[ev.id] ?: return@forEach
                            val tl = toScreen(pos)
                            val sz = Size(nodeW * zoomScale, nodeH * zoomScale)
                            val isSelected = selectedEvent?.id == ev.id

                            drawRoundRect(
                                color = nodeFill,
                                topLeft = tl,
                                size = sz,
                                cornerRadius = CornerRadius(12f * zoomScale, 12f * zoomScale)
                            )
                            drawRoundRect(
                                color = if (isSelected) StatusWarning else if (ev.enabled) nodeStroke else Color.Gray,
                                topLeft = tl,
                                size = sz,
                                cornerRadius = CornerRadius(12f * zoomScale, 12f * zoomScale),
                                style = Stroke(width = if (isSelected) 4f else 2.2f)
                            )

                            val measured = textMeasurer.measure(
                                text = ev.title,
                                style = TextStyle(
                                    color = textColor,
                                    fontSize = (12f * zoomScale).coerceIn(8f, 18f).sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                constraints = androidx.compose.ui.unit.Constraints(
                                    maxWidth = (sz.width - 16f * zoomScale).toInt().coerceAtLeast(20)
                                )
                            )
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(tl.x + 8f * zoomScale, tl.y + 10f * zoomScale)
                            )
                        }
                    }

                    selectedEvent?.let { ev ->
                        Card(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.title, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "On Success: ${ev.chain.ifBlank { "None" }} • On Error: ${ev.chainError.ifBlank { "None" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onEditEvent(ev.id) }) {
                                    Text("Edit")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
