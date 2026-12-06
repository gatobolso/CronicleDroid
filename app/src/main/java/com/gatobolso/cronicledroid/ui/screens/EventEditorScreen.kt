package com.gatobolso.cronicledroid.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.CronicleEvent
import com.gatobolso.cronicledroid.model.EventTiming
import com.gatobolso.cronicledroid.ui.components.RunEventDialog
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Stable
private class EventEditorFormState(
    existing: CronicleEvent?,
    session: AppSessionState
) {
    private val initialTz = existing?.timezone?.ifBlank { session.defaultTz } ?: session.defaultTz

    var title by mutableStateOf(existing?.title.orEmpty())
    var enabled by mutableStateOf(existing?.enabled ?: true)
    var abortJobsOnDisable by mutableStateOf(false)
    var categoryId by mutableStateOf(
        existing?.category?.takeIf { it.isNotBlank() }
            ?: session.categories.firstOrNull { session.user?.hasCategoryAccess(it.id) != false }?.id.orEmpty()
    )
    var target by mutableStateOf(
        existing?.target?.takeIf { it.isNotBlank() }
            ?: session.serverGroups.firstOrNull { session.user?.hasGroupAccess(it.id, session.serverGroups) != false }?.id.orEmpty()
    )
    var multiplex by mutableStateOf(existing?.multiplex ?: false)
    var algo by mutableStateOf(existing?.algo?.ifBlank { "random" } ?: "random")
    var stagger by mutableStateOf((existing?.stagger ?: 0).toString())
    var pluginId by mutableStateOf(
        existing?.plugin?.takeIf { it.isNotBlank() } ?: session.plugins.firstOrNull()?.id.orEmpty()
    )

    var scheduleMode by mutableStateOf(
        when {
            existing == null -> "timing"
            existing.interval > 0 -> "interval"
            existing.repeat > 0 -> "repeat"
            existing.timing != null -> "timing"
            else -> "ondemand"
        }
    )
    var timingState by mutableStateOf(existing?.timing ?: EventTiming(minutes = listOf(0)))
    var intervalSec by mutableStateOf((existing?.interval?.takeIf { it > 0 } ?: 300).toString())
    var intervalStartInput by mutableStateOf(
        if ((existing?.intervalStart ?: 0L) > 0L) formatEpochSecInput(existing!!.intervalStart, initialTz) else ""
    )
    var repeatSec by mutableStateOf((existing?.repeat?.takeIf { it > 0 } ?: 300).toString())
    var ticks by mutableStateOf(existing?.ticks.orEmpty())
    var startTimeInput by mutableStateOf(
        if ((existing?.startTime ?: 0L) > 0L) formatEpochMsInput(existing!!.startTime, initialTz) else ""
    )
    var endTimeInput by mutableStateOf(
        if ((existing?.endTime ?: 0L) > 0L) formatEpochMsInput(existing!!.endTime, initialTz) else ""
    )
    var timezone by mutableStateOf(existing?.timezone.orEmpty())

    var maxChildren by mutableStateOf((existing?.maxChildren ?: 0).toString())
    var timeoutSec by mutableStateOf((existing?.timeout ?: 0).toString())
    var retries by mutableStateOf((existing?.retries ?: 0).toString())
    var retryDelay by mutableStateOf((existing?.retryDelay ?: 0).toString())
    var logExpireDays by mutableStateOf(
        ((existing?.logExpireDays?.takeIf { it > 0 } ?: existing?.expireDays) ?: 0).toString()
    )
    var catchUp by mutableStateOf(existing?.catchUp ?: false)
    var resetCursorEnabled by mutableStateOf(false)
    var resetCursorInput by mutableStateOf(
        existing?.id?.let { id ->
            val cur = session.state.cursors[id]?.toLong() ?: (System.currentTimeMillis() / 1000L)
            formatEpochSecInput(cur, initialTz)
        } ?: formatEpochSecInput(System.currentTimeMillis() / 1000L, initialTz)
    )
    var detached by mutableStateOf(existing?.detached ?: false)
    var queue by mutableStateOf(existing?.queue ?: false)
    var queueMax by mutableStateOf((existing?.queueMax ?: 0).toString())
    var silent by mutableStateOf(existing?.silent ?: false)
    var concurrentArg by mutableStateOf(existing?.concurrentArg ?: false)
    var debugFlag by mutableStateOf(existing?.debug ?: false)

    var chain by mutableStateOf(existing?.chain.orEmpty())
    var chainError by mutableStateOf(existing?.chainError.orEmpty())
    var notifySuccess by mutableStateOf(existing?.notifySuccess.orEmpty())
    var notifyFail by mutableStateOf(existing?.notifyFail.orEmpty())
    var webHookStart by mutableStateOf(existing?.webHookStart.orEmpty())
    var webHook by mutableStateOf(existing?.webHook.orEmpty())
    var webHookError by mutableStateOf(existing?.webHookError ?: false)

    var cpuLimit by mutableStateOf((existing?.cpuLimit ?: 0).toString())
    var cpuSustain by mutableStateOf((existing?.cpuSustain ?: 0).toString())
    var memoryLimit by mutableStateOf((existing?.memoryLimit ?: 0L).toString())
    var memorySustain by mutableStateOf((existing?.memorySustain ?: 0).toString())
    var logMaxSize by mutableStateOf((existing?.logMaxSize ?: 0L).toString())
    var secretValue by mutableStateOf("")
    var notes by mutableStateOf(existing?.notes.orEmpty())

    var showCrontabDialog by mutableStateOf(false)
    var showRunDialog by mutableStateOf(false)
    var showDeleteConfirm by mutableStateOf(false)
    var eventTokenText by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    var catMenu by mutableStateOf(false)
    var targetMenu by mutableStateOf(false)
    var algoMenu by mutableStateOf(false)
    var pluginMenu by mutableStateOf(false)
    var chainMenu by mutableStateOf(false)
    var chainErrMenu by mutableStateOf(false)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventEditorScreen(
    eventId: String?,
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenJobDetails: (String) -> Unit = {},
    onOpenEventHistory: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val existing = remember(eventId, session.schedule) {
        eventId?.let { id -> session.schedule.firstOrNull { it.id == id } }
    }
    val existingId = existing?.id.orEmpty()
    val isEdit = existing != null
    val form = remember(existingId) { EventEditorFormState(existing, session) }

    val isAdmin = session.user?.isAdmin == true
    val canCreate = session.user?.hasPrivilege("create_events") == true
    val canEdit = session.user?.hasPrivilege("edit_events") == true
    val canToggle = session.user?.hasPrivilege("disable_enable_events") == true
    val canDelete = isEdit && session.user?.hasPrivilege("delete_events") == true
    val canRun = isEdit && session.user?.hasPrivilege("run_events") == true
    val canAbort = isEdit && session.user?.hasPrivilege("abort_events") == true
    val canSave = if (isEdit) canEdit else canCreate

    val effectiveTz = form.timezone.ifBlank { session.defaultTz }.ifBlank { TimeZone.getDefault().id }

    // Dynamic plugin params
    val paramValues = remember(existingId, form.pluginId) {
        val map = mutableStateMapOf<String, String>()
        val selectedPlugin = session.plugins.firstOrNull { it.id == form.pluginId }
        selectedPlugin?.params?.forEach { p ->
            val existingVal = existing?.params?.get(p.id) as? JsonPrimitive
            val initial = existingVal?.content ?: p.defaultStringValue()
            map[p.id] = initial
        }
        existing?.params?.forEach { (k, v) ->
            if (k !in map && v is JsonPrimitive) map[k] = v.content
        }
        map
    }

    val selectedPlugin = session.plugins.firstOrNull { it.id == form.pluginId }
    val allowedCategories = remember(session.categories, session.user) {
        session.categories
            .filter { session.user?.hasCategoryAccess(it.id) != false }
            .sortedBy { it.title.lowercase() }
    }
    val allowedGroups = remember(session.serverGroups, session.user) {
        session.serverGroups
            .filter { session.user?.hasGroupAccess(it.id, session.serverGroups) != false }
            .sortedBy { it.title.lowercase() }
    }
    val allowedServers = remember(session.servers, session.serverGroups, session.user) {
        session.servers.keys
            .filter { session.user?.hasGroupAccess(it, session.serverGroups) != false }
            .sorted()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = when {
                    !isEdit -> "New Event"
                    canSave -> "Edit Event"
                    else -> "View Event"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (canRun) {
                IconButton(onClick = { form.showRunDialog = true }) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Run Event", tint = StatusSuccess)
                }
            }
            if (isEdit) {
                IconButton(onClick = { onOpenEventHistory(existing.id) }) {
                    Icon(Icons.Outlined.History, contentDescription = "Event History", tint = CronicleBlue)
                }
            }
            if (canDelete) {
                IconButton(onClick = { form.showDeleteConfirm = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Event", tint = StatusError)
                }
            }
            Switch(
                checked = form.enabled,
                enabled = canSave || (isEdit && canToggle),
                onCheckedChange = { nextEnabled ->
                    if (canSave) {
                        form.enabled = nextEnabled
                        if (nextEnabled) form.abortJobsOnDisable = false
                    } else if (isEdit && canToggle) {
                        scope.launch {
                            runCatching { repository.api.toggleEvent(existing!!.id, nextEnabled) }
                                .onSuccess {
                                    form.enabled = nextEnabled
                                    repository.showMessage(if (nextEnabled) "Event enabled" else "Event disabled")
                                    repository.refreshAllData()
                                }
                                .onFailure { repository.showError(it.message ?: "Toggle failed") }
                        }
                    }
                }
            )
        }

        if (!canSave) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = StatusWarning.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isEdit && canToggle) {
                        "Read-only mode: your account can toggle/run this event but cannot save edits."
                    } else {
                        "Read-only mode: you do not have permission to modify this event."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (isEdit && !form.enabled && canSave && canAbort) {
            CheckRow("Abort any active jobs for this event on save", form.abortJobsOnDisable) {
                form.abortJobsOnDisable = it
            }
        }

        // Core Metadata
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { form.title = it },
                    enabled = canSave,
                    label = { Text("Event Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Category dropdown
                Box {
                    OutlinedButton(
                        onClick = { if (canSave) form.catMenu = true },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Category: " + (session.categories.firstOrNull { it.id == form.categoryId }?.title ?: form.categoryId.ifBlank { "Select" })
                        )
                    }
                    DropdownMenu(expanded = form.catMenu, onDismissRequest = { form.catMenu = false }) {
                        allowedCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.title) },
                                onClick = { form.categoryId = cat.id; form.catMenu = false }
                            )
                        }
                    }
                }

                // Target dropdown
                Box {
                    OutlinedButton(
                        onClick = { if (canSave) form.targetMenu = true },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val tLabel = session.serverGroups.firstOrNull { it.id == form.target }?.title
                            ?: form.target.ifBlank { "Select Target" }
                        Text("Target: $tLabel")
                    }
                    DropdownMenu(expanded = form.targetMenu, onDismissRequest = { form.targetMenu = false }) {
                        allowedGroups.forEach { g ->
                            DropdownMenuItem(text = { Text("Group: ${g.title}") }, onClick = {
                                form.target = g.id; form.targetMenu = false
                            })
                        }
                        allowedServers.forEach { h ->
                            DropdownMenuItem(text = { Text("Server: $h") }, onClick = {
                                form.target = h; form.targetMenu = false
                            })
                        }
                    }
                }

                CheckRow("Multiplex (run on all group servers)", form.multiplex, enabled = canSave) { checked ->
                    form.multiplex = checked
                    if (!checked && form.algo == "multiplex") {
                        form.algo = "random"
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { if (canSave) form.algoMenu = true },
                            enabled = canSave,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Algo: ${form.algo}", style = MaterialTheme.typography.labelSmall)
                        }
                        DropdownMenu(expanded = form.algoMenu, onDismissRequest = { form.algoMenu = false }) {
                            listOf("random", "round_robin", "least_cpu", "least_mem", "prefer_first", "prefer_last", "multiplex").forEach { a ->
                                DropdownMenuItem(text = { Text(a) }, onClick = {
                                    form.algo = a
                                    if (a == "multiplex") form.multiplex = true
                                    form.algoMenu = false
                                })
                            }
                        }
                    }
                    if (form.multiplex || form.algo == "multiplex") {
                        OutlinedTextField(
                            value = form.stagger,
                            onValueChange = { form.stagger = it },
                            enabled = canSave,
                            label = { Text("Stagger (s)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Plugin dropdown
                Box {
                    OutlinedButton(
                        onClick = { if (canSave) form.pluginMenu = true },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Plugin: " + (selectedPlugin?.title ?: form.pluginId.ifBlank { "Select Plugin" }))
                    }
                    DropdownMenu(expanded = form.pluginMenu, onDismissRequest = { form.pluginMenu = false }) {
                        session.plugins.sortedBy { it.title.lowercase() }.forEach { p ->
                            DropdownMenuItem(text = { Text(p.title) }, onClick = {
                                form.pluginId = p.id; form.pluginMenu = false
                            })
                        }
                    }
                }
            }
        }

        // Plugin Parameters
        if (selectedPlugin != null && selectedPlugin.params.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${selectedPlugin.title} Parameters",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    selectedPlugin.params.forEach { param ->
                        val cur = paramValues[param.id] ?: ""
                        when (param.type) {
                            "checkbox" -> {
                                val checked = cur == "1" || cur.equals("true", ignoreCase = true)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = canSave,
                                        onCheckedChange = { paramValues[param.id] = if (it) "1" else "0" }
                                    )
                                    Text(param.title.ifBlank { param.id }, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            "select" -> {
                                var selOpen by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(
                                        onClick = { if (canSave) selOpen = true },
                                        enabled = canSave,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("${param.title.ifBlank { param.id }}: $cur")
                                    }
                                    DropdownMenu(expanded = selOpen, onDismissRequest = { selOpen = false }) {
                                        param.items.forEach { item ->
                                            DropdownMenuItem(text = { Text(item) }, onClick = {
                                                paramValues[param.id] = item; selOpen = false
                                            })
                                        }
                                    }
                                }
                            }
                            "textarea", "filelist" -> {
                                OutlinedTextField(
                                    value = cur,
                                    onValueChange = { paramValues[param.id] = it },
                                    enabled = canSave,
                                    label = { Text(param.title.ifBlank { param.id }) },
                                    minLines = param.rows.coerceIn(3, 8),
                                    maxLines = 16,
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            "eventlist" -> {
                                var evListOpen by remember { mutableStateOf(false) }
                                val selectedTitle = session.schedule.firstOrNull { it.id == cur }?.title ?: cur.ifBlank { "(Select Event)" }
                                Box {
                                    OutlinedButton(
                                        onClick = { if (canSave) evListOpen = true },
                                        enabled = canSave,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("${param.title.ifBlank { param.id }}: $selectedTitle")
                                    }
                                    DropdownMenu(expanded = evListOpen, onDismissRequest = { evListOpen = false }) {
                                        session.schedule.sortedBy { it.title.lowercase() }.forEach { ev ->
                                            DropdownMenuItem(text = { Text(ev.title) }, onClick = {
                                                paramValues[param.id] = ev.id; evListOpen = false
                                            })
                                        }
                                    }
                                }
                            }
                            "hidden" -> Unit
                            else -> {
                                OutlinedTextField(
                                    value = cur,
                                    onValueChange = { paramValues[param.id] = it },
                                    enabled = canSave,
                                    label = { Text(param.title.ifBlank { param.id }) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Schedule & Timing Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Schedule Timing",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (canSave) {
                        OutlinedButton(onClick = { form.showCrontabDialog = true }) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Crontab", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("timing" to "Calendar", "interval" to "Interval", "repeat" to "Repeat", "ondemand" to "On Demand").forEach { (id, label) ->
                        FilterChip(
                            selected = form.scheduleMode == id,
                            onClick = { if (canSave) form.scheduleMode = id },
                            label = { Text(label) }
                        )
                    }
                }

                when (form.scheduleMode) {
                    "interval" -> {
                        OutlinedTextField(
                            value = form.intervalSec,
                            onValueChange = { form.intervalSec = it },
                            enabled = canSave,
                            label = { Text("Interval (seconds, min 60)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        DateTimeHelperField(
                            label = "Interval Start (yyyy-MM-dd HH:mm, blank = epoch)",
                            value = form.intervalStartInput,
                            enabled = canSave,
                            tzId = effectiveTz,
                            onValueChange = { form.intervalStartInput = it }
                        )
                    }
                    "repeat" -> {
                        OutlinedTextField(
                            value = form.repeatSec,
                            onValueChange = { form.repeatSec = it },
                            enabled = canSave,
                            label = { Text("Repeat delay after completion (seconds)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    "timing" -> {
                        Text(
                            text = CronTimingUtils.summarizeEventTiming(form.timingState, effectiveTz, form.ticks),
                            style = MaterialTheme.typography.bodySmall,
                            color = CronicleBlue
                        )
                        TimingNumberField(
                            label = "Minutes (0-59, comma separated or empty=all)",
                            values = form.timingState.minutes,
                            enabled = canSave,
                            onChange = { form.timingState = form.timingState.copy(minutes = it) }
                        )
                        TimingNumberField(
                            label = "Hours (0-23, comma separated or empty=all)",
                            values = form.timingState.hours,
                            enabled = canSave,
                            onChange = { form.timingState = form.timingState.copy(hours = it) }
                        )
                        TimingNumberField(
                            label = "Days of Month (1-31)",
                            values = form.timingState.days,
                            enabled = canSave,
                            onChange = { form.timingState = form.timingState.copy(days = it) }
                        )
                        TimingNumberField(
                            label = "Weekdays (0=Sun..6=Sat)",
                            values = form.timingState.weekdays,
                            enabled = canSave,
                            onChange = { form.timingState = form.timingState.copy(weekdays = it) }
                        )
                        TimingNumberField(
                            label = "Months (1-12)",
                            values = form.timingState.months,
                            enabled = canSave,
                            onChange = { form.timingState = form.timingState.copy(months = it) }
                        )
                        TimingNumberField(
                            label = "Years (e.g. 2026,2027, empty=all)",
                            values = form.timingState.years,
                            enabled = canSave,
                            onChange = { form.timingState = form.timingState.copy(years = it) }
                        )
                    }
                }

                OutlinedTextField(
                    value = form.ticks,
                    onValueChange = { form.ticks = it },
                    enabled = canSave,
                    label = { Text("Extra Ticks (HH:MM or YYYY-MM-DD HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                DateTimeHelperField(
                    label = "Schedule Start Time (yyyy-MM-dd HH:mm, optional)",
                    value = form.startTimeInput,
                    enabled = canSave,
                    tzId = effectiveTz,
                    onValueChange = { form.startTimeInput = it }
                )

                DateTimeHelperField(
                    label = "Schedule End Time (yyyy-MM-dd HH:mm, optional)",
                    value = form.endTimeInput,
                    enabled = canSave,
                    tzId = effectiveTz,
                    onValueChange = { form.endTimeInput = it }
                )

                OutlinedTextField(
                    value = form.timezone,
                    onValueChange = { form.timezone = it },
                    enabled = canSave,
                    label = { Text("Timezone (empty = server default ${session.defaultTz})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Concurrency, Retries, Flags
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Execution Options", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.maxChildren,
                        onValueChange = { form.maxChildren = it },
                        enabled = canSave,
                        label = { Text("Max Concurrent") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.timeoutSec,
                        onValueChange = { form.timeoutSec = it },
                        enabled = canSave,
                        label = { Text("Timeout (sec)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.retries,
                        onValueChange = { form.retries = it },
                        enabled = canSave,
                        label = { Text("Retries") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.retryDelay,
                        onValueChange = { form.retryDelay = it },
                        enabled = canSave,
                        label = { Text("Retry Delay (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.logExpireDays,
                        onValueChange = { form.logExpireDays = it },
                        enabled = canSave,
                        label = { Text("Log Days") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                CheckRow("Catch-Up (Run missed events)", form.catchUp, enabled = canSave) { form.catchUp = it }
                if (isEdit && form.catchUp) {
                    CheckRow("Time Machine: Reset Event Cursor", form.resetCursorEnabled, enabled = canSave) {
                        form.resetCursorEnabled = it
                    }
                    if (form.resetCursorEnabled) {
                        DateTimeHelperField(
                            label = "Reset Cursor To (yyyy-MM-dd HH:mm)",
                            value = form.resetCursorInput,
                            enabled = canSave,
                            tzId = effectiveTz,
                            onValueChange = { form.resetCursorInput = it }
                        )
                    }
                }
                CheckRow("Detached (Uninterruptible)", form.detached, enabled = canSave) { form.detached = it }
                CheckRow("Allow Queued Jobs", form.queue, enabled = canSave) { form.queue = it }
                if (form.queue) {
                    OutlinedTextField(
                        value = form.queueMax,
                        onValueChange = { form.queueMax = it },
                        enabled = canSave,
                        label = { Text("Queue Max (0 = unlimited)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CheckRow("Silent (Hide from common reporting)", form.silent, enabled = canSave) { form.silent = it }
                CheckRow("Argument Concurrency", form.concurrentArg, enabled = canSave) { form.concurrentArg = it }
                CheckRow("Debug Logs", form.debugFlag, enabled = canSave) { form.debugFlag = it }
            }
        }

        // Chaining & Notifications & Secrets
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chaining, Notifications & Secrets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                Box {
                    OutlinedButton(
                        onClick = { if (canSave) form.chainMenu = true },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Chain on Success: " + (session.schedule.firstOrNull { it.id == form.chain }?.title ?: "(None)"))
                    }
                    DropdownMenu(expanded = form.chainMenu, onDismissRequest = { form.chainMenu = false }) {
                        DropdownMenuItem(text = { Text("(None)") }, onClick = { form.chain = ""; form.chainMenu = false })
                        session.schedule.filter { it.id != existingId }.sortedBy { it.title.lowercase() }.forEach { ev ->
                            DropdownMenuItem(text = { Text(ev.title) }, onClick = { form.chain = ev.id; form.chainMenu = false })
                        }
                    }
                }

                Box {
                    OutlinedButton(
                        onClick = { if (canSave) form.chainErrMenu = true },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Chain on Failure: " + (session.schedule.firstOrNull { it.id == form.chainError }?.title ?: "(None)"))
                    }
                    DropdownMenu(expanded = form.chainErrMenu, onDismissRequest = { form.chainErrMenu = false }) {
                        DropdownMenuItem(text = { Text("(None)") }, onClick = { form.chainError = ""; form.chainErrMenu = false })
                        session.schedule.filter { it.id != existingId }.sortedBy { it.title.lowercase() }.forEach { ev ->
                            DropdownMenuItem(text = { Text(ev.title) }, onClick = { form.chainError = ev.id; form.chainErrMenu = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = form.notifySuccess,
                    onValueChange = { form.notifySuccess = it },
                    enabled = canSave,
                    label = { Text("Email on Success") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.notifyFail,
                    onValueChange = { form.notifyFail = it },
                    enabled = canSave,
                    label = { Text("Email on Failure") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.webHookStart,
                    onValueChange = { form.webHookStart = it },
                    enabled = canSave,
                    label = { Text("Webhook URL (Start)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.webHook,
                    onValueChange = { form.webHook = it },
                    enabled = canSave,
                    label = { Text("Webhook URL (Complete)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CheckRow("Fire webhook on failure only", form.webHookError, enabled = canSave) { form.webHookError = it }

                OutlinedTextField(
                    value = form.secretValue,
                    onValueChange = { form.secretValue = it },
                    enabled = canSave,
                    label = { Text("Event Secret Env (KEY=VAL, leave blank to keep current)") },
                    placeholder = { Text(existing?.secretPreview?.takeIf { it.isNotBlank() } ?: "KEY=VALUE") },
                    minLines = 2,
                    maxLines = 6,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (existing != null && canSave) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            runCatching { repository.api.getEventToken(existing.id, existing.salt) }
                                .onSuccess { form.eventTokenText = it.token ?: "" }
                                .onFailure { repository.showError(it.message ?: "Failed to get event token") }
                        }
                    }) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Webhook Event Token")
                    }
                }
            }
        }

        // Limits & Notes
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Resource Limits & Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.cpuLimit,
                        onValueChange = { form.cpuLimit = it },
                        enabled = canSave,
                        label = { Text("CPU % Limit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.cpuSustain,
                        onValueChange = { form.cpuSustain = it },
                        enabled = canSave,
                        label = { Text("CPU Sustain (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = form.memoryLimit,
                        onValueChange = { form.memoryLimit = it },
                        enabled = canSave,
                        label = { Text("Mem Limit (bytes)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = form.memorySustain,
                        onValueChange = { form.memorySustain = it },
                        enabled = canSave,
                        label = { Text("Mem Sustain (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = form.logMaxSize,
                    onValueChange = { form.logMaxSize = it },
                    enabled = canSave,
                    label = { Text("Log Max Size (bytes, 0=none)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.notes,
                    onValueChange = { form.notes = it },
                    enabled = canSave,
                    label = { Text("Notes") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (canSave) {
            Button(
                enabled = !form.busy,
                onClick = {
                    if (form.title.isBlank()) {
                        repository.showError("Event title is required.")
                        return@Button
                    }
                    val parsedStartMs = if (form.startTimeInput.isNotBlank()) {
                        parseDateTimeInputToMillis(form.startTimeInput, effectiveTz) ?: run {
                            repository.showError("Invalid Start Time format. Use yyyy-MM-dd HH:mm")
                            return@Button
                        }
                    } else 0L
                    val parsedEndMs = if (form.endTimeInput.isNotBlank()) {
                        parseDateTimeInputToMillis(form.endTimeInput, effectiveTz) ?: run {
                            repository.showError("Invalid End Time format. Use yyyy-MM-dd HH:mm")
                            return@Button
                        }
                    } else 0L
                    val parsedIntervalStartSec = if (form.scheduleMode == "interval" && form.intervalStartInput.isNotBlank()) {
                        parseDateTimeInputToSeconds(form.intervalStartInput, effectiveTz) ?: run {
                            repository.showError("Invalid Interval Start format. Use yyyy-MM-dd HH:mm")
                            return@Button
                        }
                    } else 0L
                    val parsedResetCursorSec = if (isEdit && form.catchUp && form.resetCursorEnabled) {
                        val sec = parseDateTimeInputToSeconds(form.resetCursorInput, effectiveTz) ?: run {
                            repository.showError("Invalid Reset Cursor date. Use yyyy-MM-dd HH:mm")
                            return@Button
                        }
                        (sec / 60L) * 60L
                    } else null

                    form.busy = true
                    scope.launch {
                        val paramsJson = buildJsonObject {
                            selectedPlugin?.params?.forEach { p ->
                                val raw = paramValues[p.id] ?: ""
                                if (p.type == "checkbox") {
                                    put(p.id, raw == "1" || raw.equals("true", ignoreCase = true))
                                } else {
                                    put(p.id, raw)
                                }
                            }
                            paramValues.forEach { (k, v) ->
                                if (selectedPlugin?.params?.none { it.id == k } == true) {
                                    put(k, v)
                                }
                            }
                        }

                        val logDays = form.logExpireDays.toIntOrNull() ?: 0
                        val payload = buildJsonObject {
                            if (existing != null) put("id", existing.id)
                            put("title", form.title.trim())
                            put("enabled", if (form.enabled) 1 else 0)
                            if (existing != null && !form.enabled && form.abortJobsOnDisable) {
                                put("abort_jobs", 1)
                            }
                            put("category", form.categoryId)
                            put("target", form.target)
                            put("multiplex", if (form.multiplex) 1 else 0)
                            put("algo", form.algo)
                            put("stagger", form.stagger.toIntOrNull() ?: 0)
                            put("plugin", form.pluginId)
                            put("params", paramsJson)

                            when (form.scheduleMode) {
                                "interval" -> {
                                    put("timing", false)
                                    put("interval", (form.intervalSec.toIntOrNull() ?: 60).coerceAtLeast(60))
                                    put("interval_start", parsedIntervalStartSec)
                                    put("repeat", 0)
                                }
                                "repeat" -> {
                                    put("timing", false)
                                    put("interval", 0)
                                    put("interval_start", 0)
                                    put("repeat", (form.repeatSec.toIntOrNull() ?: 60).coerceAtLeast(1))
                                }
                                "ondemand" -> {
                                    put("timing", false)
                                    put("interval", 0)
                                    put("interval_start", 0)
                                    put("repeat", 0)
                                }
                                else -> {
                                    put("interval", 0)
                                    put("interval_start", 0)
                                    put("repeat", 0)
                                    put("timing", buildJsonObject {
                                        if (form.timingState.minutes.isNotEmpty()) put("minutes", buildJsonArray { form.timingState.minutes.forEach { add(JsonPrimitive(it)) } })
                                        if (form.timingState.hours.isNotEmpty()) put("hours", buildJsonArray { form.timingState.hours.forEach { add(JsonPrimitive(it)) } })
                                        if (form.timingState.days.isNotEmpty()) put("days", buildJsonArray { form.timingState.days.forEach { add(JsonPrimitive(it)) } })
                                        if (form.timingState.weekdays.isNotEmpty()) put("weekdays", buildJsonArray { form.timingState.weekdays.forEach { add(JsonPrimitive(it)) } })
                                        if (form.timingState.months.isNotEmpty()) put("months", buildJsonArray { form.timingState.months.forEach { add(JsonPrimitive(it)) } })
                                        if (form.timingState.years.isNotEmpty()) put("years", buildJsonArray { form.timingState.years.forEach { add(JsonPrimitive(it)) } })
                                    })
                                }
                            }

                            put("ticks", form.ticks.trim())
                            put("start_time", parsedStartMs)
                            put("end_time", parsedEndMs)
                            put("timezone", form.timezone.trim())
                            put("max_children", form.maxChildren.toIntOrNull() ?: 0)
                            put("timeout", form.timeoutSec.toIntOrNull() ?: 0)
                            put("retries", form.retries.toIntOrNull() ?: 0)
                            put("retry_delay", form.retryDelay.toIntOrNull() ?: 0)
                            put("log_expire_days", logDays)
                            put("expire_days", logDays)
                            put("catch_up", if (form.catchUp) 1 else 0)
                            if (parsedResetCursorSec != null) {
                                put("reset_cursor", parsedResetCursorSec)
                            }
                            put("detached", if (form.detached) 1 else 0)
                            put("queue", if (form.queue) 1 else 0)
                            put("queue_max", form.queueMax.toIntOrNull() ?: 0)
                            put("silent", if (form.silent) 1 else 0)
                            put("concurrent_arg", if (form.concurrentArg) 1 else 0)
                            put("debug", if (form.debugFlag) 1 else 0)
                            put("chain", form.chain)
                            put("chain_error", form.chainError)
                            put("notify_success", form.notifySuccess.trim())
                            put("notify_fail", form.notifyFail.trim())
                            put("web_hook_start", form.webHookStart.trim())
                            put("web_hook", form.webHook.trim())
                            put("web_hook_error", if (form.webHookError) 1 else 0)
                            put("cpu_limit", form.cpuLimit.toIntOrNull() ?: 0)
                            put("cpu_sustain", form.cpuSustain.toIntOrNull() ?: 0)
                            put("memory_limit", form.memoryLimit.toLongOrNull() ?: 0L)
                            put("memory_sustain", form.memorySustain.toIntOrNull() ?: 0)
                            put("log_max_size", form.logMaxSize.toLongOrNull() ?: 0L)
                            put("notes", form.notes)
                            if (form.secretValue.isNotBlank()) put("secret_value", form.secretValue)
                        }

                        val res = runCatching {
                            if (isEdit) repository.api.updateEvent(payload)
                            else repository.api.createEvent(payload)
                        }
                        form.busy = false
                        res.onSuccess {
                            repository.showMessage(if (isEdit) "Event saved" else "Event created")
                            repository.refreshAllData()
                            onSaved()
                        }.onFailure {
                            repository.showError(it.message ?: "Save failed")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isEdit) "Save Changes" else "Create Event")
            }
        }
    }

    if (form.showCrontabDialog) {
        var cronExpr by remember { mutableStateOf("0 * * * *") }
        var cronErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { form.showCrontabDialog = false },
            title = { Text("Import from Crontab") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "5-field expression: min hour day month weekday (e.g. 30 4 1 * *)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = cronExpr,
                        onValueChange = { cronExpr = it; cronErr = null },
                        label = { Text("Crontab") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    cronErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { CronTimingUtils.parseCrontab(cronExpr) }
                        .onSuccess {
                            form.timingState = it
                            form.scheduleMode = "timing"
                            form.showCrontabDialog = false
                        }
                        .onFailure { cronErr = it.message ?: "Invalid crontab" }
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { form.showCrontabDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (form.showRunDialog && existing != null) {
        RunEventDialog(
            event = existing,
            isAdmin = isAdmin,
            onDismiss = { form.showRunDialog = false },
            onConfirmRun = { arg, omitChain, omitNotify, tty, sudo ->
                form.showRunDialog = false
                scope.launch {
                    val payload = buildJsonObject {
                        put("id", existing.id)
                        if (arg.isNotBlank()) put("arg", arg)
                        if (omitChain) put("omit_chain", 1)
                        if (omitNotify) put("omit_notify", 1)
                        if (tty) put("tty", 1)
                        if (sudo) put("sudo", 1)
                    }
                    runCatching { repository.api.runEvent(payload) }
                        .onSuccess { resp ->
                            val jid = resp.ids.firstOrNull()
                            if (!jid.isNullOrBlank()) {
                                onOpenJobDetails(jid)
                            } else {
                                repository.showMessage("Event '${existing.title}' started")
                            }
                        }
                        .onFailure { repository.showError(it.message ?: "Run failed") }
                }
            }
        )
    }

    if (form.showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { form.showDeleteConfirm = false },
            title = { Text("Delete Event") },
            text = { Text("Are you sure you want to delete '${existing.title}'?") },
            confirmButton = {
                TextButton(onClick = {
                    form.showDeleteConfirm = false
                    scope.launch {
                        runCatching { repository.api.deleteEvent(existing.id) }
                            .onSuccess {
                                repository.showMessage("Event deleted")
                                repository.refreshAllData()
                                onSaved()
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) {
                    Text("Delete", color = StatusError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { form.showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    form.eventTokenText?.let { tok ->
        AlertDialog(
            onDismissRequest = { form.eventTokenText = null },
            title = { Text("Webhook Event Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tok,
                        onValueChange = {},
                        readOnly = true,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(tok))
                        repository.showMessage("Event token copied")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Token")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { form.eventTokenText = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun TimingNumberField(
    label: String,
    values: List<Int>,
    enabled: Boolean = true,
    onChange: (List<Int>) -> Unit
) {
    var raw by remember(values) { mutableStateOf(values.joinToString(", ")) }
    OutlinedTextField(
        value = raw,
        onValueChange = { next ->
            raw = next
            val parsed = next.split(",", " ").mapNotNull { it.trim().toIntOrNull() }.distinct().sorted()
            onChange(parsed)
        },
        enabled = enabled,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DateTimeHelperField(
    label: String,
    value: String,
    enabled: Boolean,
    tzId: String,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text("2026-12-31 23:59") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        if (enabled) {
            TextButton(onClick = {
                onValueChange(formatEpochMsInput(System.currentTimeMillis(), tzId))
            }) {
                Text("Now")
            }
            if (value.isNotEmpty()) {
                TextButton(onClick = { onValueChange("") }) {
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatEpochSecInput(epochSec: Long, tzId: String): String =
    formatEpochMsInput(epochSec * 1000L, tzId)

private fun formatEpochMsInput(epochMs: Long, tzId: String): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    if (tzId.isNotBlank()) sdf.timeZone = TimeZone.getTimeZone(tzId)
    return sdf.format(Date(epochMs))
}

private fun parseDateTimeInputToMillis(raw: String, tzId: String): Long? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0L
    trimmed.toLongOrNull()?.let { num ->
        return if (num < 10_000_000_000L) num * 1000L else num
    }
    val formats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd")
    for (fmt in formats) {
        val sdf = SimpleDateFormat(fmt, Locale.US).apply {
            isLenient = false
            if (tzId.isNotBlank()) timeZone = TimeZone.getTimeZone(tzId)
        }
        val parsed = runCatching { sdf.parse(trimmed) }.getOrNull()
        if (parsed != null) return parsed.time
    }
    return null
}

private fun parseDateTimeInputToSeconds(raw: String, tzId: String): Long? =
    parseDateTimeInputToMillis(raw, tzId)?.let { it / 1000L }
