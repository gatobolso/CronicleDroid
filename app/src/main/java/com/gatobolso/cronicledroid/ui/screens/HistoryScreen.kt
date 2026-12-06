package com.gatobolso.cronicledroid.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.data.AppSessionState
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.model.JobInfo
import com.gatobolso.cronicledroid.ui.components.CategoryBadge
import com.gatobolso.cronicledroid.ui.components.CroniclePullToRefreshBox
import com.gatobolso.cronicledroid.ui.components.JobStatusPill
import com.gatobolso.cronicledroid.ui.components.PluginBadge
import com.gatobolso.cronicledroid.ui.theme.CronicleBlue
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.util.AnsiParser
import com.gatobolso.cronicledroid.util.CronTimingUtils
import java.util.Locale

enum class HistorySubTab(val label: String) {
    COMPLETED("All Completed"),
    QUERY_ERRORS("Query / Errors"),
    EVENT_HISTORY("Event & Stats")
}

@Composable
fun HistoryScreen(
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    initialSubTab: HistorySubTab = HistorySubTab.COMPLETED,
    initialEventId: String? = null,
    initialErrorOnly: Boolean = false,
    initialMaxFailed: Int? = null,
    onSubTabChanged: (HistorySubTab, String?, Boolean) -> Unit = { _, _, _ -> },
    onOpenJobDetails: (String) -> Unit
) {
    var activeTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var selectedEventId by remember(initialEventId) { mutableStateOf(initialEventId.orEmpty()) }
    var lastOccLimit by remember { mutableIntStateOf(0) } // 0 = all, 1/2/3/5/10
    var offset by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(0) }

    var errorOnly by remember(initialErrorOnly) { mutableStateOf(initialErrorOnly) }
    var argFilter by remember { mutableStateOf("") }

    var rows by remember { mutableStateOf<List<JobInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var occMenuOpen by remember { mutableStateOf(false) }
    var eventMenuOpen by remember { mutableStateOf(false) }

    val pageSize = 25
    val catMap = remember(session.categories) { session.categories.associateBy { it.id } }
    val pluginMap = remember(session.plugins) { session.plugins.associateBy { it.id } }

    suspend fun loadHistoryRows(showSpinner: Boolean) {
        if (showSpinner) isLoading = true
        val res = runCatching {
            when (activeTab) {
                HistorySubTab.COMPLETED -> {
                    val fetchLimit = if (lastOccLimit > 0) lastOccLimit * 100 else pageSize
                    val resp = repository.api.getHistory(offset = offset, limit = fetchLimit)
                    totalCount = resp.list.length
                    val completed = resp.rows.filter { it.action == "job_complete" }
                    if (lastOccLimit > 0) {
                        val seen = mutableMapOf<String, Int>()
                        completed.filter { job ->
                            val c = (seen[job.event] ?: 0) + 1
                            seen[job.event] = c
                            c <= lastOccLimit
                        }
                    } else completed
                }
                HistorySubTab.QUERY_ERRORS -> {
                    val resp = repository.api.getErrors(
                        offset = offset,
                        limit = pageSize,
                        eventId = selectedEventId.ifBlank { null },
                        errorOnly = errorOnly,
                        arg = argFilter.ifBlank { null },
                        max = initialMaxFailed
                    )
                    totalCount = resp.list.length
                    resp.rows.filter { it.action == "job_complete" }
                }
                HistorySubTab.EVENT_HISTORY -> {
                    if (selectedEventId.isBlank()) {
                        totalCount = 0
                        emptyList()
                    } else {
                        val resp = repository.api.getEventHistory(selectedEventId, offset = offset, limit = 50)
                        totalCount = resp.list.length
                        resp.rows.filter { it.action == "job_complete" }
                    }
                }
            }
        }
        res.onSuccess { rows = it }
            .onFailure { repository.showError(it.message ?: "Failed to load history") }
        if (showSpinner) isLoading = false
    }

    LaunchedEffect(activeTab, selectedEventId, lastOccLimit, offset, errorOnly, refreshTrigger) {
        loadHistoryRows(showSpinner = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SecondaryTabRow(selectedTabIndex = activeTab.ordinal) {
            HistorySubTab.entries.forEach { tab ->
                Tab(
                    selected = activeTab == tab,
                    onClick = {
                        activeTab = tab
                        offset = 0
                        onSubTabChanged(tab, selectedEventId.ifBlank { null }, errorOnly)
                    },
                    text = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        CroniclePullToRefreshBox(
            modifier = Modifier.fillMaxSize(),
            onRefresh = {
                repository.refreshAll()
                loadHistoryRows(showSpinner = false)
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            // Controls row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Event filter dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { eventMenuOpen = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val label = session.schedule.firstOrNull { it.id == selectedEventId }?.title
                                    ?: if (activeTab == HistorySubTab.EVENT_HISTORY) "Select Event..." else "All Events"
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            DropdownMenu(expanded = eventMenuOpen, onDismissRequest = { eventMenuOpen = false }) {
                                if (activeTab != HistorySubTab.EVENT_HISTORY) {
                                    DropdownMenuItem(text = { Text("All Events") }, onClick = {
                                        selectedEventId = ""; offset = 0; eventMenuOpen = false
                                        onSubTabChanged(activeTab, null, errorOnly)
                                    })
                                }
                                session.schedule.sortedBy { it.title.lowercase() }.forEach { ev ->
                                    DropdownMenuItem(text = { Text(ev.title) }, onClick = {
                                        selectedEventId = ev.id
                                        offset = 0
                                        if (activeTab == HistorySubTab.COMPLETED) {
                                            activeTab = HistorySubTab.EVENT_HISTORY
                                        }
                                        eventMenuOpen = false
                                        onSubTabChanged(activeTab, ev.id, errorOnly)
                                    })
                                }
                            }
                        }

                        if (activeTab == HistorySubTab.COMPLETED) {
                            Box {
                                OutlinedButton(onClick = { occMenuOpen = true }) {
                                    Text(if (lastOccLimit == 0) "All Runs" else "Last $lastOccLimit/ev")
                                }
                                DropdownMenu(expanded = occMenuOpen, onDismissRequest = { occMenuOpen = false }) {
                                    listOf(0, 1, 2, 3, 5, 10).forEach { n ->
                                        DropdownMenuItem(
                                            text = { Text(if (n == 0) "All occurrences" else "Last $n per event") },
                                            onClick = { lastOccLimit = n; offset = 0; occMenuOpen = false }
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(onClick = { refreshTrigger++ }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                        }
                    }

                    if (activeTab == HistorySubTab.QUERY_ERRORS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = argFilter,
                                onValueChange = { argFilter = it },
                                placeholder = { Text("Filter by argument...") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { offset = 0; refreshTrigger++ }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Run Query")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = errorOnly,
                                onCheckedChange = {
                                    errorOnly = it
                                    offset = 0
                                    onSubTabChanged(activeTab, selectedEventId.ifBlank { null }, it)
                                }
                            )
                            Text("Errors only (code != 0)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Event Stats summary & duration chart when in EVENT_HISTORY
            if (activeTab == HistorySubTab.EVENT_HISTORY && rows.isNotEmpty()) {
                item {
                    val okCount = rows.count { it.code == 0 }
                    val avgDur = rows.map { it.elapsed }.average()
                    val maxDur = rows.maxOfOrNull { it.elapsed } ?: 1.0
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Event Stats (Last ${rows.size} runs)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Success Rate: %.1f%% • Avg Duration: %s • Max: %s".format(
                                    Locale.US,
                                    okCount * 100.0 / rows.size,
                                    CronTimingUtils.formatDuration(avgDur, short = true),
                                    CronTimingUtils.formatDuration(maxDur, short = true)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val chronological = rows.reversed()
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp)
                            ) {
                                val slot = size.width / chronological.size.coerceAtLeast(1)
                                val bw = (slot * 0.78f).coerceAtLeast(2f)
                                chronological.forEachIndexed { idx, j ->
                                    val ratio = ((j.elapsed + 0.5) / (maxDur + 0.5)).toFloat().coerceIn(0.08f, 1f)
                                    val h = size.height * ratio
                                    val col = when (j.code) {
                                        0 -> StatusSuccess
                                        255 -> StatusWarning
                                        else -> StatusError
                                    }
                                    drawRoundRect(
                                        color = col,
                                        topLeft = Offset(idx * slot, size.height - h),
                                        size = Size(bw, h),
                                        cornerRadius = CornerRadius(2f, 2f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (rows.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = if (activeTab == HistorySubTab.EVENT_HISTORY && selectedEventId.isBlank())
                                "Choose an event above to view its history and stats."
                            else "No matching completed jobs found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(rows, key = { "${it.id}_${it.timeStart}" }) { job ->
                    val expired = job.expiresAt != null && session.epoch > job.expiresAt
                    val cat = catMap[job.category]
                    val plugin = pluginMap[job.plugin]

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = job.id.isNotBlank() && !expired) {
                                onOpenJobDetails(job.id)
                            },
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
                                        text = job.eventTitle.ifBlank { job.event.ifBlank { "(Unknown Event)" } },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "#${job.id} • ${job.hostname} • ${CronTimingUtils.formatDateTime(job.timeStart, session.hh24, session.defaultTz)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                JobStatusPill(code = job.code, abortReason = job.abortReason)
                            }

                            if (!job.arg.isNullOrBlank()) {
                                Text(
                                    text = "Arg: ${job.arg}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CronicleBlue
                                )
                            }
                            if (job.description.isNotBlank() && job.code != 0) {
                                Text(
                                    text = AnsiParser.strip(job.description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusError,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(cat, job.categoryTitle)
                                PluginBadge(plugin, job.pluginTitle)
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = CronTimingUtils.formatDuration(job.elapsed, short = true),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Pagination footer
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { offset = (offset - pageSize).coerceAtLeast(0) },
                            enabled = offset > 0
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.NavigateBefore, contentDescription = null)
                            Text("Prev")
                        }
                        Text(
                            text = "${offset + 1} - ${offset + rows.size} of $totalCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { offset += pageSize },
                            enabled = offset + pageSize < totalCount
                        ) {
                            Text("Next")
                            Icon(Icons.AutoMirrored.Outlined.NavigateNext, contentDescription = null)
                        }
                    }
                }
            }
        }
        }
    }
}
