package com.gatobolso.cronicledroid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gatobolso.cronicledroid.model.JobInfo
import com.gatobolso.cronicledroid.ui.theme.StatusError
import com.gatobolso.cronicledroid.ui.theme.StatusSuccess
import com.gatobolso.cronicledroid.ui.theme.StatusWarning
import com.gatobolso.cronicledroid.util.CronTimingUtils
import kotlin.math.log10
import kotlin.math.max

private val CHART_LIMIT_OPTIONS = listOf(1, 10, 25, 35, 50, 100, 120, 150, 250, 500)

@Composable
fun EventFlowChartCard(
    jobs: List<JobInfo>,
    chartLimit: Int,
    chartScale: String,
    hh24: Boolean,
    defaultTz: String,
    onChangeLimit: (Int) -> Unit,
    onChangeScale: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenJobDetails: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var limitMenuOpen by remember { mutableStateOf(false) }
    var scaleMenuOpen by remember { mutableStateOf(false) }
    var selectedJob by remember(jobs) { mutableStateOf<JobInfo?>(null) }

    val orderedJobs = remember(jobs) {
        jobs.filter { it.eventTitle.isNotBlank() }.reversed()
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Event Flow",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Box {
                    OutlinedButton(
                        onClick = { scaleMenuOpen = true },
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = chartScale,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    DropdownMenu(
                        expanded = scaleMenuOpen,
                        onDismissRequest = { scaleMenuOpen = false }
                    ) {
                        listOf("linear", "logarithmic").forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode) },
                                onClick = {
                                    scaleMenuOpen = false
                                    onChangeScale(mode)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box {
                    OutlinedButton(
                        onClick = { limitMenuOpen = true },
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = if (chartLimit <= 1) "Hide" else "Last $chartLimit",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    DropdownMenu(
                        expanded = limitMenuOpen,
                        onDismissRequest = { limitMenuOpen = false }
                    ) {
                        CHART_LIMIT_OPTIONS.forEach { limit ->
                            DropdownMenuItem(
                                text = { Text(if (limit <= 1) "Hide" else "Last $limit") },
                                onClick = {
                                    limitMenuOpen = false
                                    onChangeLimit(limit)
                                }
                            )
                        }
                    }
                }

                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh chart", modifier = Modifier.size(18.dp))
                }
            }

            if (chartLimit <= 1) {
                Text(
                    text = "Chart hidden (select Last N to display).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                return@Column
            }

            if (orderedJobs.size > 1) {
                val fromStr = CronTimingUtils.formatDateTime(orderedJobs.first().timeStart, hh24, defaultTz)
                val last = orderedJobs.last()
                val toStr = CronTimingUtils.formatDateTime(last.timeStart + last.elapsed, hh24, defaultTz)
                Text(
                    text = "$fromStr → $toStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (orderedJobs.isEmpty()) {
                Text(
                    text = "No completed jobs in this range.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                val values = remember(orderedJobs, chartScale) {
                    orderedJobs.map { j ->
                        val raw = max(1.0, j.elapsed + 1.0)
                        if (chartScale == "logarithmic") log10(raw).coerceAtLeast(0.15) else raw
                    }
                }
                val maxVal = remember(values) { (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0) }
                val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                val selectedId = selectedJob?.id

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .pointerInput(orderedJobs) {
                            detectTapGestures { offset ->
                                val step = size.width.toFloat() / orderedJobs.size.coerceAtLeast(1)
                                val idx = (offset.x / step).toInt().coerceIn(0, orderedJobs.lastIndex)
                                selectedJob = orderedJobs[idx]
                            }
                        }
                ) {
                    val count = orderedJobs.size
                    val slotWidth = size.width / count.toFloat()
                    val gap = (slotWidth * 0.18f).coerceIn(1f, 4f)
                    val barWidth = (slotWidth - gap).coerceAtLeast(2f)

                    // Horizontal baseline & mid guide
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        strokeWidth = 0.7f
                    )

                    orderedJobs.forEachIndexed { i, job ->
                        val ratio = (values[i] / maxVal).toFloat().coerceIn(0.06f, 1f)
                        val barHeight = size.height * ratio
                        val baseColor = when (job.code) {
                            0 -> StatusSuccess
                            255 -> StatusWarning
                            else -> StatusError
                        }
                        val barColor = if (selectedId == job.id) baseColor else baseColor.copy(alpha = 0.78f)
                        val left = i * slotWidth + gap / 2f
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }

                selectedJob?.let { job ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenJobDetails(job.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append(job.eventTitle)
                                        if (!job.arg.isNullOrBlank()) append(" @ ${job.arg}")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${job.hostname} • ${CronTimingUtils.formatDuration(job.elapsed, short = true)} • ${CronTimingUtils.formatDateTime(job.timeStart, hh24, defaultTz)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (job.description.isNotBlank()) {
                                    Text(
                                        text = job.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(onClick = { onOpenJobDetails(job.id) }) {
                                Text("Details")
                            }
                        }
                    }
                }
            }
        }
    }
}
