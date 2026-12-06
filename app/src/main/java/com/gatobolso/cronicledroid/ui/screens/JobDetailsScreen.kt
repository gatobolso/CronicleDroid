package com.gatobolso.cronicledroid.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import java.util.Locale

@Composable
fun JobDetailsScreen(
    jobId: String,
    repository: CronicleRepository,
    session: AppSessionState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenJobDetails: (String) -> Unit,
    onEditEvent: (String) -> Unit,
    onOpenEventHistory: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val liveJob = session.activeJobs[jobId]
    var archivedJob by remember(jobId) { mutableStateOf<JobInfo?>(null) }
    var isLoading by remember(jobId) { mutableStateOf(true) }
    var errorMsg by remember(jobId) { mutableStateOf<String?>(null) }
    var logText by remember(jobId) { mutableStateOf("") }
    var liveOffset by remember(jobId) { mutableLongStateOf(0L) }
    var autoScrollLog by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val job = liveJob ?: archivedJob
    val isLive = liveJob != null && !liveJob.complete

    // Load initial job details or poll live console
    LaunchedEffect(jobId, isLive, refreshTrigger) {
        if (isLive) {
            isLoading = false
            while (isActive) {
                runCatching { repository.api.getLiveConsole(jobId, liveOffset) }
                    .onSuccess { resp ->
                        if (!resp.data.isNullOrEmpty()) {
                            logText += resp.data
                            if (logText.length > 180_000) {
                                logText = logText.takeLast(160_000)
                            }
                        }
                        if (resp.next > liveOffset) {
                            liveOffset = resp.next
                        }
                    }
                delay(1200L)
            }
        } else {
            isLoading = true
            errorMsg = null
            var loaded: JobInfo? = null
            repeat(3) { attempt ->
                if (loaded == null) {
                    runCatching { repository.api.getJobDetails(jobId) }
                        .onSuccess { loaded = it.job }
                        .onFailure {
                            if (attempt == 2) errorMsg = it.message ?: "Failed to load job details"
                        }
                    if (loaded == null && attempt < 2) delay(900L)
                }
            }
            archivedJob = loaded
            if (loaded != null) {
                runCatching { repository.api.getJobLogText(jobId) }
                    .onSuccess { logText = it }
                    .onFailure { logText = it.message ?: "No log output available." }
            }
            isLoading = false
        }
    }

    val cat = job?.category?.let { cid -> session.categories.firstOrNull { it.id == cid } }
    val plugin = job?.plugin?.let { pid -> session.plugins.firstOrNull { it.id == pid } }
    val event = job?.event?.let { eid -> session.schedule.firstOrNull { it.id == eid } }

    CroniclePullToRefreshBox(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
        onRefresh = {
            repository.refreshAll()
            refreshTrigger++
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isLive) "Live Job #$jobId" else "Job Details #$jobId",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    job?.let {
                        Text(
                            text = it.eventTitle.ifBlank { it.event },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (job != null) {
                    JobStatusPill(code = job.code, abortReason = job.abortReason, isRunning = isLive)
                }
            }
        }

        if (isLoading) {
            item {
                BoxRowLoading()
            }
        } else if (errorMsg != null && job == null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StatusError.copy(alpha = 0.12f))) {
                    Text(
                        text = errorMsg!!,
                        color = StatusError,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else if (job != null) {
            // Result Banner
            item {
                val bannerColor = when {
                    isLive -> CronicleBlue
                    job.abortReason.isNotBlank() || job.code == 255 -> StatusWarning
                    job.code != 0 -> StatusError
                    else -> StatusSuccess
                }
                val bannerText = when {
                    isLive -> "Running on ${job.hostname} (PID ${job.pid})"
                    job.description.isNotBlank() -> AnsiParser.strip(job.description)
                    job.code == 0 -> "Job completed successfully at ${CronTimingUtils.formatDateTime(job.timeEnd, session.hh24, session.defaultTz)}"
                    else -> "Job failed with exit code ${job.code}"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bannerColor.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bannerText,
                        color = bannerColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Action Toolbar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLive && session.user?.hasPrivilege("abort_events") == true) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                runCatching { repository.api.abortJob(job.id) }
                                    .onSuccess { repository.showMessage("Abort signal sent") }
                                    .onFailure { repository.showError(it.message ?: "Abort failed") }
                            }
                        }) {
                            Icon(Icons.Outlined.StopCircle, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Abort", color = StatusError)
                        }
                    }

                    if (!isLive && event != null && !event.multiplex && session.user?.hasPrivilege("run_events") == true) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                val payload = buildJsonObject {
                                    put("id", event.id)
                                    if (!job.arg.isNullOrBlank()) put("arg", job.arg)
                                }
                                runCatching { repository.api.runEvent(payload) }
                                    .onSuccess { resp ->
                                        resp.ids.firstOrNull()?.let { onOpenJobDetails(it) }
                                    }
                                    .onFailure { repository.showError(it.message ?: "Run failed") }
                            }
                        }) {
                            Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Run Again")
                        }
                    }

                    if (event != null) {
                        if (session.user?.hasPrivilege("edit_events") == true) {
                            OutlinedButton(onClick = { onEditEvent(event.id) }) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit Event")
                            }
                        }
                        OutlinedButton(onClick = { onOpenEventHistory(event.id) }) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Event History")
                        }
                    }

                    if (!isLive && session.user?.isAdmin == true) {
                        OutlinedButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = StatusError)
                        }
                    }
                }
            }

            // Metrics & Metadata Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isLive) {
                            Text(
                                text = "Progress (${(job.progress * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { job.progress.toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(cat, job.categoryTitle)
                            PluginBadge(plugin, job.pluginTitle)
                        }

                        MetaRow("Server", job.hostname.ifBlank { job.target })
                        MetaRow("Started", CronTimingUtils.formatDateTime(job.timeStart, session.hh24, session.defaultTz))
                        if (!isLive && job.timeEnd > 0) {
                            MetaRow("Completed", CronTimingUtils.formatDateTime(job.timeEnd, session.hh24, session.defaultTz))
                        }
                        val elapsed = if (isLive) (session.epoch - job.timeStart).coerceAtLeast(0.0) else job.elapsed
                        MetaRow("Elapsed", CronTimingUtils.formatDuration(elapsed))
                        if (!job.arg.isNullOrBlank()) {
                            MetaRow("Argument", job.arg)
                        }
                        if (job.memo.isNotBlank()) {
                            MetaRow("Memo", job.memo)
                        }
                        if (job.source.isNotBlank()) {
                            MetaRow("Source", job.source + if (job.username.isNotBlank()) " (${job.username})" else "")
                        }
                        job.cpu?.let { cpu ->
                            MetaRow(
                                "CPU",
                                "cur %.1f%% / min %.1f%% / max %.1f%%".format(Locale.US, cpu.current, cpu.min, cpu.max)
                            )
                        }
                        job.mem?.let { mem ->
                            MetaRow(
                                "Memory",
                                "cur ${CronTimingUtils.formatBytes(mem.current.toLong())} / max ${CronTimingUtils.formatBytes(mem.max.toLong())}"
                            )
                        }
                        MetaRow("Log Size", CronTimingUtils.formatBytes(job.logFileSize))
                    }
                }
            }

            // Performance Metrics (job.perf)
            job.perf?.let { perfElem ->
                val perfPairs = extractPerfMetrics(perfElem)
                if (perfPairs.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Performance Metrics",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                perfPairs.forEach { (k, v) ->
                                    MetaRow(k, v)
                                }
                            }
                        }
                    }
                }
            }

            // Custom Data Table (job.table)
            job.table?.let { tableObj ->
                val rowsArr = tableObj["rows"] as? JsonArray
                if (rowsArr != null && rowsArr.isNotEmpty()) {
                    item {
                        JobCustomTableCard(tableObj = tableObj)
                    }
                }
            }

            // Custom HTML Report (job.html)
            job.html?.let { htmlObj ->
                val contentStr = (htmlObj["content"] as? JsonPrimitive)?.content.orEmpty()
                if (contentStr.isNotBlank()) {
                    item {
                        val title = (htmlObj["title"] as? JsonPrimitive)?.content ?: "Job Report"
                        val caption = (htmlObj["caption"] as? JsonPrimitive)?.content
                        val cleanText = remember(contentStr) {
                            android.text.Html.fromHtml(
                                AnsiParser.strip(contentStr),
                                android.text.Html.FROM_HTML_MODE_COMPACT
                            ).toString().trim()
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = cleanText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!caption.isNullOrBlank()) {
                                    Text(
                                        text = caption,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Console / Log Output Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isLive) "Live Console" else "Job Log",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (isLive) {
                                Text("Auto", style = MaterialTheme.typography.labelSmall)
                                Switch(
                                    checked = autoScrollLog,
                                    onCheckedChange = { autoScrollLog = it },
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            } else {
                                IconButton(onClick = {
                                    scope.launch {
                                        runCatching { repository.api.getJobLogText(jobId) }
                                            .onSuccess { logText = it }
                                    }
                                }) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Reload log")
                                }
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(AnsiParser.strip(logText)))
                                repository.showMessage("Log copied to clipboard")
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy log")
                            }
                            IconButton(onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Cronicle Job #$jobId Log")
                                    putExtra(Intent.EXTRA_TEXT, AnsiParser.strip(logText))
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Job Log"))
                            }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share log")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val consoleBg = Color(0xFF0F172A)
                        val defaultText = Color(0xFFE2E8F0)
                        val parsedLog = remember(logText) {
                            AnsiParser.parse(logText.ifBlank { "(No log output yet)" }, defaultText)
                        }
                        Text(
                            text = parsedLog,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(consoleBg, RoundedCornerShape(8.dp))
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }
            }
        }
        }
    }

    if (confirmDelete && job != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Job") },
            text = { Text("Delete log and history for job #${job.id}?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        runCatching { repository.api.deleteJob(job.id) }
                            .onSuccess {
                                repository.showMessage("Job #${job.id} deleted")
                                onBack()
                            }
                            .onFailure { repository.showError(it.message ?: "Delete failed") }
                    }
                }) {
                    Text("Delete", color = StatusError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BoxRowLoading() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun extractPerfMetrics(perfElem: JsonElement): List<Pair<String, String>> {
    val obj = when (perfElem) {
        is JsonObject -> perfElem
        is JsonPrimitive -> {
            // Cronicle perf can sometimes be a JSON string or query-like string "total=1.23&db=0.4"
            val s = perfElem.content.trim()
            if (s.startsWith("{")) {
                runCatching { kotlinx.serialization.json.Json.parseToJsonElement(s) as? JsonObject }.getOrNull()
            } else if (s.contains("=")) {
                return s.split("&", ";", "\n").mapNotNull { part ->
                    val eq = part.indexOf('=')
                    if (eq <= 0) null
                    else {
                        val k = part.substring(0, eq).trim()
                        val v = part.substring(eq + 1).trim()
                        val d = v.toDoubleOrNull()
                        k to if (d != null) String.format(Locale.US, "%.3f", d) else v
                    }
                }
            } else null
        }
        else -> null
    } ?: return emptyList()

    val perfObj = (obj["perf"] as? JsonObject) ?: obj
    return perfObj.entries.mapNotNull { (k, v) ->
        if (k == "scale") return@mapNotNull null
        val display = when (v) {
            is JsonPrimitive -> {
                val d = v.doubleOrNull
                if (d != null) String.format(Locale.US, "%.3f", d) else v.content
            }
            else -> v.toString()
        }
        k to display
    }
}

@Composable
private fun JobCustomTableCard(tableObj: JsonObject) {
    val title = (tableObj["title"] as? JsonPrimitive)?.content ?: "Job Stats"
    val caption = (tableObj["caption"] as? JsonPrimitive)?.content
    val headers = (tableObj["header"] as? JsonArray)?.map {
        (it as? JsonPrimitive)?.content ?: it.toString()
    }.orEmpty()
    val rows = (tableObj["rows"] as? JsonArray)?.mapNotNull { rowElem ->
        (rowElem as? JsonArray)?.map { cell ->
            val raw = (cell as? JsonPrimitive)?.content ?: cell.toString()
            raw.replace(Regex("^filter:\\w+\\((.+)\\)$"), "$1")
        }
    }.orEmpty()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (headers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        headers.forEach { h ->
                            Text(
                                text = h,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(110.dp)
                            )
                        }
                    }
                }
                rows.forEach { cols ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        cols.forEach { c ->
                            Text(
                                text = c,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(110.dp)
                            )
                        }
                    }
                }
            }
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

