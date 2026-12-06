package com.gatobolso.cronicledroid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.CronicleEvent
import com.gatobolso.cronicledroid.model.JobInfo
import com.gatobolso.cronicledroid.ui.components.CategoryBadge
import com.gatobolso.cronicledroid.ui.components.CroniclePullToRefreshBox
import com.gatobolso.cronicledroid.ui.components.EventFlowChartCard
import com.gatobolso.cronicledroid.ui.components.PluginBadge
import com.gatobolso.cronicledroid.ui.components.RunEventDialog
import com.gatobolso.cronicledroid.ui.components.TargetBadge
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.ui.theme.categoryAccentColor
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

@Composable
fun HomeScreen(
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    onOpenJobDetails: (String) -> Unit,
    onEditEvent: (String) -> Unit,
    onOpenErrorHistory: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val chartLimit by repository.chartLimitFlow.collectAsState(initial = 50)
    val chartScale by repository.chartScaleFlow.collectAsState(initial = "linear")
    val upcomingView by repository.upcomingViewFlow.collectAsState(initial = "grid")

    var chartJobs by remember { mutableStateOf<List<JobInfo>>(emptyList()) }
    var chartRefreshTick by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedPlugin by remember { mutableStateOf("") }
    var selectedTarget by remember { mutableStateOf("") }

    var catMenuOpen by remember { mutableStateOf(false) }
    var plugMenuOpen by remember { mutableStateOf(false) }
    var targetMenuOpen by remember { mutableStateOf(false) }
    var viewMenuOpen by remember { mutableStateOf(false) }
    var runTargetEvent by remember { mutableStateOf<CronicleEvent?>(null) }

    LaunchedEffect(session.isLoggedIn, chartLimit, chartRefreshTick) {
        if (session.isLoggedIn && chartLimit > 1) {
            runCatching { repository.api.getHistory(offset = 0, limit = chartLimit) }
                .onSuccess { chartJobs = it.rows }
        }
    }

    val stats = session.state.stats
    val servers = session.servers
    val activeEventsCount = remember(session.schedule) { session.schedule.count { it.enabled } }
    val managerServer = session.serverConfig?.managerHostname?.let { servers[it] }
        ?: servers.values.firstOrNull { it.manager }
    val totalCpu = remember(servers, session.activeJobs) {
        servers.values.filter { !it.disabled }.sumOf { it.data?.cpu ?: 0.0 } +
            session.activeJobs.values.sumOf { it.cpu?.current ?: 0.0 }
    }
    val totalMem = remember(servers, session.activeJobs) {
        servers.values.filter { !it.disabled }.sumOf { it.data?.mem ?: 0L } +
            session.activeJobs.values.sumOf { it.mem?.current?.toLong() ?: 0L }
    }
    val errThreshold = session.serverConfig?.config?.ui?.errRate ?: 0.03
    val highErrorRate = stats.jobsCompleted > 0 && (stats.jobsFailed.toDouble() / stats.jobsCompleted) > errThreshold
    val successPct = if (stats.jobsCompleted > 0) {
        val ok = (stats.jobsCompleted - stats.jobsFailed).coerceAtLeast(0)
        "%.1f%%".format(Locale.US, ok * 100.0 / stats.jobsCompleted)
    } else "100%"
    val avgLogSize = if (stats.jobsCompleted > 0) stats.jobsLogSize / stats.jobsCompleted else 0L

    val catMap = remember(session.categories) { session.categories.associateBy { it.id } }
    val pluginMap = remember(session.plugins) { session.plugins.associateBy { it.id } }
    val groupMap = remember(session.serverGroups) { session.serverGroups.associateBy { it.id } }

    // Deduplicate upcoming runs when in "grid" or "compact" view
    val filteredUpcoming = remember(
        session.upcomingRuns,
        upcomingView,
        searchQuery,
        selectedCategory,
        selectedPlugin,
        selectedTarget
    ) {
        val counts = mutableMapOf<String, Int>()
        val list = mutableListOf<Pair<com.gatobolso.cronicledroid.model.UpcomingRun, Int>>()
        for (run in session.upcomingRuns) {
            val ev = run.event
            if (selectedCategory.isNotBlank() && ev.category != selectedCategory) continue
            if (selectedPlugin.isNotBlank() && ev.plugin != selectedPlugin) continue
            if (selectedTarget.isNotBlank() && ev.target != selectedTarget) continue
            if (searchQuery.isNotBlank()) {
                val hay = "${ev.title} ${ev.username} ${ev.notes} ${ev.target}".lowercase()
                if (!hay.contains(searchQuery.trim().lowercase())) continue
            }
            val c = (counts[ev.id] ?: 0) + 1
            counts[ev.id] = c
            if (upcomingView != "all" && c > 1) continue
            list.add(run to c)
        }
        // patch totals for collapsed rows
        if (upcomingView != "all") {
            list.map { (r, _) -> r to (counts[r.event.id] ?: 1) }
        } else {
            list
        }
    }

    val activeJobsList = remember(session.activeJobs) { session.activeJobs.values.toList() }
    val nonZeroQueues = remember(session.eventQueue) { session.eventQueue.filterValues { it > 0 } }

    CroniclePullToRefreshBox(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
        onRefresh = {
            chartRefreshTick++
            repository.refreshAll()
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // 10 KPI Stats Row/Grid
        item {
            val kpis = listOf(
                Triple("EVENTS", activeEventsCount.toString(), null),
                Triple("CATS", session.categories.size.toString(), null),
                Triple("JOBS", stats.jobsCompleted.toString(), null),
                Triple("FAILED", stats.jobsFailed.toString(), if (highErrorRate) StatusError else null),
                Triple("SUCCESS", successPct, StatusSuccess),
                Triple("LOG SIZE", CronTimingUtils.formatBytes(avgLogSize), null),
                Triple("UPTIME", CronTimingUtils.formatDuration(managerServer?.uptime ?: 0.0, short = true), null),
                Triple("CPU", "%.1f%%".format(Locale.US, totalCpu), null),
                Triple("MEMORY", CronTimingUtils.formatBytes(totalMem), null),
                Triple("SERVERS", servers.size.toString(), null)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(kpis) { (label, value, highlight) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            highlight?.copy(alpha = 0.4f) ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = if (label == "FAILED") {
                            Modifier.clickable { onOpenErrorHistory(stats.jobsFailed) }
                        } else Modifier
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = highlight ?: MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Event Flow Chart
        item {
            EventFlowChartCard(
                jobs = chartJobs,
                chartLimit = chartLimit,
                chartScale = chartScale,
                hh24 = session.hh24,
                defaultTz = session.defaultTz,
                onChangeLimit = { scope.launch { repository.setChartLimit(it) } },
                onChangeScale = { scope.launch { repository.setChartScale(it) } },
                onRefresh = {
                    chartRefreshTick++
                    repository.refreshAllData()
                },
                onOpenJobDetails = onOpenJobDetails
            )
        }

        // Active Jobs Section
        item {
            Text(
                text = "Active Jobs (${activeJobsList.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (activeJobsList.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No active jobs running.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(activeJobsList, key = { it.id }) { job ->
                val cat = catMap[job.category]
                val canAbort = session.user?.hasPrivilege("abort_events") == true
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenJobDetails(job.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                                    text = job.eventTitle.ifBlank { job.event },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "#${job.id} • ${job.hostname} • CPU %.1f%% • %s".format(
                                        Locale.US,
                                        job.cpu?.current ?: 0.0,
                                        CronTimingUtils.formatBytes(job.mem?.current?.toLong() ?: 0L)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onOpenJobDetails(job.id) }) {
                                Icon(Icons.Outlined.Terminal, contentDescription = "Live Console", tint = CronicleBlue)
                            }
                            if (canAbort) {
                                IconButton(onClick = {
                                    scope.launch {
                                        runCatching { repository.api.abortJob(job.id) }
                                            .onSuccess { repository.showMessage("Abort signal sent to #${job.id}") }
                                            .onFailure { repository.showError(it.message ?: "Abort failed") }
                                    }
                                }) {
                                    Icon(Icons.Outlined.StopCircle, contentDescription = "Abort", tint = StatusError)
                                }
                            }
                        }

                        if (job.progress > 0.0) {
                            LinearProgressIndicator(
                                progress = { job.progress.toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(cat, job.categoryTitle)
                            Text(
                                text = "Elapsed ${CronTimingUtils.formatDuration((session.epoch - job.timeStart).coerceAtLeast(0.0), short = true)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Event Queues Section
        if (nonZeroQueues.isNotEmpty()) {
            item {
                Text(
                    text = "Event Queues (${nonZeroQueues.values.sum()})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(nonZeroQueues.entries.toList(), key = { it.key }) { (eventId, count) ->
                val ev = session.schedule.firstOrNull { it.id == eventId }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ev?.title ?: eventId,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$count queued job(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarning
                            )
                        }
                        if (session.user?.hasPrivilege("abort_events") == true) {
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching { repository.api.flushEventQueue(eventId) }
                                        .onSuccess {
                                            repository.showMessage("Queue flushed")
                                            repository.refreshAllData()
                                        }
                                        .onFailure { repository.showError(it.message ?: "Flush failed") }
                                }
                            }) {
                                Icon(Icons.Outlined.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Flush")
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Events Header + Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upcoming Events (${filteredUpcoming.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        OutlinedButton(
                            onClick = { viewMenuOpen = true },
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                text = when (upcomingView) {
                                    "compact" -> "Compact"
                                    "all" -> "Show All"
                                    else -> "Grid"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        DropdownMenu(expanded = viewMenuOpen, onDismissRequest = { viewMenuOpen = false }) {
                            listOf("grid" to "Grid View", "compact" to "Compact View", "all" to "Show All").forEach { (id, title) ->
                                DropdownMenuItem(
                                    text = { Text(title) },
                                    onClick = {
                                        viewMenuOpen = false
                                        scope.launch { repository.setUpcomingView(id) }
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Find upcoming events...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box {
                        FilterChip(
                            selected = selectedCategory.isNotBlank(),
                            onClick = { catMenuOpen = true },
                            label = {
                                Text(
                                    catMap[selectedCategory]?.title ?: "All Categories",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                            DropdownMenuItem(text = { Text("All Categories") }, onClick = {
                                selectedCategory = ""; catMenuOpen = false
                            })
                            session.categories.sortedBy { it.title.lowercase() }.forEach { cat ->
                                DropdownMenuItem(text = { Text(cat.title) }, onClick = {
                                    selectedCategory = cat.id; catMenuOpen = false
                                })
                            }
                        }
                    }

                    Box {
                        FilterChip(
                            selected = selectedPlugin.isNotBlank(),
                            onClick = { plugMenuOpen = true },
                            label = {
                                Text(
                                    pluginMap[selectedPlugin]?.title ?: "All Plugins",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        DropdownMenu(expanded = plugMenuOpen, onDismissRequest = { plugMenuOpen = false }) {
                            DropdownMenuItem(text = { Text("All Plugins") }, onClick = {
                                selectedPlugin = ""; plugMenuOpen = false
                            })
                            session.plugins.sortedBy { it.title.lowercase() }.forEach { p ->
                                DropdownMenuItem(text = { Text(p.title) }, onClick = {
                                    selectedPlugin = p.id; plugMenuOpen = false
                                })
                            }
                        }
                    }

                    Box {
                        FilterChip(
                            selected = selectedTarget.isNotBlank(),
                            onClick = { targetMenuOpen = true },
                            label = {
                                Text(
                                    groupMap[selectedTarget]?.title ?: selectedTarget.ifBlank { "All Targets" },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        DropdownMenu(expanded = targetMenuOpen, onDismissRequest = { targetMenuOpen = false }) {
                            DropdownMenuItem(text = { Text("All Targets") }, onClick = {
                                selectedTarget = ""; targetMenuOpen = false
                            })
                            session.serverGroups.forEach { g ->
                                DropdownMenuItem(text = { Text(g.title) }, onClick = {
                                    selectedTarget = g.id; targetMenuOpen = false
                                })
                            }
                            session.servers.keys.sorted().forEach { host ->
                                DropdownMenuItem(text = { Text(host) }, onClick = {
                                    selectedTarget = host; targetMenuOpen = false
                                })
                            }
                        }
                    }
                }
            }
        }

        if (filteredUpcoming.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = if (session.state.enabled) "No upcoming scheduled runs in the next 24 hours."
                        else "Scheduler is currently disabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(filteredUpcoming.take(100), key = { "${it.first.event.id}_${it.first.epochSeconds}" }) { (run, count) ->
                val ev = run.event
                val cat = catMap[ev.category]
                val plugin = pluginMap[ev.plugin]
                val group = groupMap[ev.target]
                val nowSec = session.epoch.toLong()
                val diff = run.epochSeconds - nowSec
                val accent = categoryAccentColor(cat?.color)
                val tz = ev.timezone.ifBlank { session.defaultTz }
                val canRun = session.user?.hasPrivilege("run_events") == true
                val canEdit = session.user?.hasPrivilege("edit_events") == true

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (canEdit) onEditEvent(ev.id)
                            else if (canRun) runTargetEvent = ev
                        },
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (count > 1) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (upcomingView == "grid") "+${count - 1}" else "$count×",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${CronTimingUtils.formatTime(run.epochSeconds.toDouble(), session.hh24, tz, includeSeconds = false)} ($tz)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (upcomingView == "grid") {
                                if (canRun) {
                                    IconButton(
                                        onClick = { runTargetEvent = ev },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Run", tint = StatusSuccess)
                                    }
                                }
                                if (canEdit) {
                                    IconButton(
                                        onClick = { onEditEvent(ev.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    diff <= 60 -> StatusError.copy(alpha = 0.14f)
                                    diff <= 300 -> StatusWarning.copy(alpha = 0.14f)
                                    else -> CronicleBlue.copy(alpha = 0.12f)
                                }
                            ) {
                                Text(
                                    text = CronTimingUtils.formatRelativeCountdown(run.epochSeconds, nowSec),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        diff <= 60 -> StatusError
                                        diff <= 300 -> StatusWarning
                                        else -> CronicleBlue
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (upcomingView != "grid") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(cat)
                                PluginBadge(plugin)
                                TargetBadge(group, ev.target, ev.multiplex)
                                Spacer(modifier = Modifier.weight(1f))
                                if (canRun) {
                                    IconButton(
                                        onClick = { runTargetEvent = ev },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Run", tint = StatusSuccess)
                                    }
                                }
                                if (canEdit) {
                                    IconButton(
                                        onClick = { onEditEvent(ev.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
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

    runTargetEvent?.let { ev ->
        RunEventDialog(
            event = ev,
            isAdmin = session.user?.isAdmin == true,
            onDismiss = { runTargetEvent = null },
            onConfirmRun = { arg, omitChain, omitNotify, tty, sudo ->
                runTargetEvent = null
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
                            val jobId = resp.ids.firstOrNull()
                            if (!jobId.isNullOrBlank()) {
                                onOpenJobDetails(jobId)
                            } else {
                                repository.showMessage("Event '${ev.title}' started")
                            }
                        }
                        .onFailure { repository.showError(it.message ?: "Run failed") }
                }
            }
        )
    }
}
