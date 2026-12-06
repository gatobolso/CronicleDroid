package com.gatobolso.cronicledroid.util

import com.gatobolso.cronicledroid.model.Category
import com.gatobolso.cronicledroid.model.CronicleEvent
import com.gatobolso.cronicledroid.model.EventTiming
import com.gatobolso.cronicledroid.model.ManagerState
import com.gatobolso.cronicledroid.model.Plugin
import com.gatobolso.cronicledroid.model.UpcomingRun
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

object CronTimingUtils {

    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val dayNames = listOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )

    fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.trim().lowercase().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun gravatarUrl(email: String, size: Int = 128): String {
        return "https://en.gravatar.com/avatar/${md5Hex(email)}.jpg?s=$size&d=mm"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var idx = 0
        while (value >= 1024.0 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        return if (idx == 0) "${value.toInt()} B" else "%.1f %s".format(Locale.US, value, units[idx])
    }

    fun formatDuration(seconds: Double, short: Boolean = false): String {
        val totalSec = seconds.toLong().coerceAtLeast(0)
        if (totalSec < 60) {
            return if (short) "${totalSec}s" else "$totalSec sec"
        }
        val days = totalSec / 86400
        val hours = (totalSec % 86400) / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0) append("${hours}h ")
            if (mins > 0) append("${mins}m ")
            if (secs > 0 && days == 0L) append("${secs}s")
        }.trim().ifEmpty { "0s" }
    }

    fun formatTime(epochSeconds: Double, hh24: Boolean, tzId: String? = null, includeSeconds: Boolean = true): String {
        val pattern = when {
            hh24 && includeSeconds -> "HH:mm:ss"
            hh24 -> "HH:mm"
            includeSeconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
        val sdf = SimpleDateFormat(pattern, Locale.US)
        if (!tzId.isNullOrBlank()) {
            sdf.timeZone = TimeZone.getTimeZone(tzId)
        }
        return sdf.format(Date((epochSeconds * 1000).toLong()))
    }

    fun formatDateTime(epochSeconds: Double, hh24: Boolean, tzId: String? = null): String {
        val pattern = if (hh24) "yyyy-MM-dd HH:mm:ss" else "yyyy-MM-dd h:mm:ss a"
        val sdf = SimpleDateFormat(pattern, Locale.US)
        if (!tzId.isNullOrBlank()) {
            sdf.timeZone = TimeZone.getTimeZone(tzId)
        }
        return sdf.format(Date((epochSeconds * 1000).toLong()))
    }

    fun formatDate(epochSeconds: Double, tzId: String? = null): String {
        if (epochSeconds <= 0.0) return ""
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        if (!tzId.isNullOrBlank()) {
            sdf.timeZone = TimeZone.getTimeZone(tzId)
        }
        return sdf.format(Date((epochSeconds * 1000).toLong()))
    }

    fun formatRelativeCountdown(targetEpochSec: Long, nowEpochSec: Long): String {
        val diff = (targetEpochSec - nowEpochSec).coerceAtLeast(0)
        if (diff < 60) return "in ${diff}s"
        val mins = diff / 60
        if (mins < 60) return "in ${mins}m"
        val hours = mins / 60
        val remMins = mins % 60
        return if (remMins > 0) "in ${hours}h ${remMins}m" else "in ${hours}h"
    }

    fun summarizeEventSchedule(event: CronicleEvent, defaultTz: String): String {
        if (event.interval > 0) {
            return when {
                event.interval % 86400 == 0 -> "Every ${event.interval / 86400} day(s)"
                event.interval % 3600 == 0 -> "Every ${event.interval / 3600} hour(s)"
                else -> "Every ${event.interval / 60} min(s)"
            }
        }
        if (event.repeat > 0) {
            return when {
                event.repeat % 86400 == 0 -> "Repeat every ${event.repeat / 86400}d"
                event.repeat % 3600 == 0 -> "Repeat every ${event.repeat / 3600}h"
                event.repeat % 60 == 0 -> "Repeat every ${event.repeat / 60}m"
                else -> "Repeat every ${event.repeat}s"
            }
        }
        return summarizeEventTiming(event.timing, event.timezone.ifBlank { defaultTz }, event.ticks)
    }

    fun summarizeEventTiming(timing: EventTiming?, timezone: String?, extraTicks: String): String {
        if (timing == null) {
            return if (extraTicks.isNotBlank()) "On Demand (+ ticks)" else "On demand"
        }
        val parts = mutableListOf<String>()
        if (timing.years.isNotEmpty()) parts.add("in ${timing.years.sorted().joinToString(", ")}")
        if (timing.months.isNotEmpty()) {
            parts.add("in ${timing.months.sorted().joinToString(", ") { monthNames.getOrElse(it - 1) { it.toString() } }}")
        }
        if (timing.days.isNotEmpty()) {
            parts.add("on day ${timing.days.sorted().joinToString(", ")}")
        }
        if (timing.weekdays.isNotEmpty()) {
            parts.add("on ${timing.weekdays.sorted().joinToString(", ") { dayNames.getOrElse(it) { it.toString() } }}")
        }
        if (timing.hours.isNotEmpty()) {
            parts.add("at ${timing.hours.sorted().joinToString(", ") { "%02d".format(it) }}h")
        }
        if (timing.minutes.isNotEmpty()) {
            parts.add(":${timing.minutes.sorted().joinToString(", :") { "%02d".format(it) }}")
        } else if (timing.hours.isEmpty()) {
            parts.add("every minute")
        }

        val summary = parts.joinToString(", ").replaceFirstChar { it.uppercase() }
        val withTicks = if (extraTicks.isNotBlank()) "$summary (+ ticks)" else summary
        return if (!timezone.isNullOrBlank()) "$withTicks ($timezone)" else withTicks
    }

    fun parseCrontab(raw: String): EventTiming {
        val parts = raw.trim().split(Regex("\\s+"))
        require(parts.size == 5) { "Crontab must have 5 fields: min hour day month weekday" }
        return EventTiming(
            minutes = parseCrontabField(parts[0], 0, 59),
            hours = parseCrontabField(parts[1], 0, 23),
            days = parseCrontabField(parts[2], 1, 31),
            months = parseCrontabField(parts[3], 1, 12),
            weekdays = parseCrontabField(parts[4], 0, 6)
        )
    }

    private fun parseCrontabField(token: String, min: Int, max: Int): List<Int> {
        if (token == "*") return emptyList()
        val values = sortedSetOf<Int>()
        for (part in token.split(",")) {
            when {
                part.matches(Regex("^\\d+$")) -> {
                    val v = part.toInt().coerceIn(min, max)
                    values.add(v)
                }
                part.matches(Regex("^\\*/(\\d+)$")) -> {
                    val step = part.substringAfter("*/").toInt().coerceAtLeast(1)
                    var v = min
                    while (v <= max) {
                        values.add(v)
                        v += step
                    }
                }
                part.matches(Regex("^(\\d+)-(\\d+)$")) -> {
                    val (a, b) = part.split("-").map { it.toInt() }
                    for (v in a..b) values.add(v.coerceIn(min, max))
                }
                part.matches(Regex("^(\\d+)-(\\d+)/(\\d+)$")) -> {
                    val rangePart = part.substringBefore("/")
                    val step = part.substringAfter("/").toInt().coerceAtLeast(1)
                    val (a, b) = rangePart.split("-").map { it.toInt() }
                    var v = a
                    while (v <= b) {
                        values.add(v.coerceIn(min, max))
                        v += step
                    }
                }
                else -> throw IllegalArgumentException("Invalid cron token: $part")
            }
        }
        return values.toList()
    }

    fun computeUpcomingRuns(
        schedule: List<CronicleEvent>,
        state: ManagerState,
        categories: List<Category>,
        plugins: List<Plugin>,
        defaultTz: String,
        maxResults: Int = 500
    ): List<UpcomingRun> {
        val nowSec = (System.currentTimeMillis() / 60_000L) * 60L
        val maxEpoch = nowSec + 86400L + 3600L
        val results = mutableListOf<UpcomingRun>()

        val catMap = categories.associateBy { it.id }
        val pluginMap = plugins.associateBy { it.id }

        for (item in schedule) {
            if (!item.enabled) continue
            if (catMap[item.category]?.enabled == false) continue
            if (pluginMap[item.plugin]?.enabled == false) continue

            val itemEnd = item.endTime / 1000L
            if (item.endTime > 0 && item.endTime > item.startTime && itemEnd < nowSec) continue

            val tzId = item.timezone.ifBlank { defaultTz }.ifBlank { TimeZone.getDefault().id }
            val tz = TimeZone.getTimeZone(tzId)
            val cursor = state.cursors[item.id]?.toLong() ?: nowSec
            val minEpoch = if (item.catchUp) cursor + 60L else nowSec + 60L

            // Interval events
            if (item.interval > 0) {
                val interval = item.interval.toLong()
                val start = item.intervalStart
                val passed = if (nowSec > start) ceil((nowSec - start).toDouble() / interval).toLong() else 0L
                var cur = start + passed * interval
                while (cur <= nowSec + 86400L) {
                    if (cur > nowSec && isWithinStartEnd(item, cur)) {
                        results.add(UpcomingRun(cur, item))
                    }
                    cur += interval
                    if (results.size >= maxResults * 2) break
                }
            }

            // Extra ticks
            if (item.ticks.isNotBlank()) {
                val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
                val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = tz }
                val today = dateFmt.format(Date(nowSec * 1000L))
                item.ticks.split(',', '|').map { it.trim() }.filter { it.isNotEmpty() }.forEach { t ->
                    val recurring = t.length < 9
                    val candidateStr = if (recurring) "$today $t" else t
                    val parsed = runCatching { dateTimeFmt.parse(candidateStr) }.getOrNull()
                    if (parsed != null) {
                        val tickEpoch = parsed.time / 1000L
                        if (tickEpoch in minEpoch until maxEpoch) {
                            results.add(UpcomingRun(tickEpoch, item))
                        }
                        if (recurring) {
                            val nextDay = tickEpoch + 86400L
                            if (nextDay in minEpoch until maxEpoch) {
                                results.add(UpcomingRun(nextDay, item))
                            }
                        }
                    }
                }
            }

            // Standard Cronicle timing
            val timing = item.timing ?: continue
            var hourStart = (nowSec / 3600L) * 3600L
            val cal = Calendar.getInstance(tz)

            while (hourStart < maxEpoch) {
                cal.timeInMillis = hourStart * 1000L
                if (checkEventHour(timing, cal)) {
                    val mins = if (timing.minutes.isNotEmpty()) timing.minutes else (0..59).toList()
                    for (min in mins) {
                        val actual = hourStart + min * 60L
                        if (actual in minEpoch until maxEpoch && isWithinStartEnd(item, actual)) {
                            results.add(UpcomingRun(actual, item))
                        }
                    }
                }
                hourStart += 3600L
                if (results.size >= maxResults * 2) break
            }
        }

        return results.sortedBy { it.epochSeconds }.take(maxResults)
    }

    private fun isWithinStartEnd(item: CronicleEvent, epochSec: Long): Boolean {
        if (item.startTime <= 0 && item.endTime <= 0) return true
        val start = if (item.startTime > 0) item.startTime / 1000L else 0L
        val end = if (item.endTime > 0) item.endTime / 1000L else Long.MAX_VALUE
        return if (end < start) {
            epochSec <= end || epochSec >= start
        } else {
            epochSec in start..end
        }
    }

    private fun checkEventHour(timing: EventTiming, cal: Calendar): Boolean {
        if (timing.hours.isNotEmpty() && cal.get(Calendar.HOUR_OF_DAY) !in timing.hours) return false
        val weekday = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sunday=0..Saturday=6
        if (timing.weekdays.isNotEmpty() && weekday !in timing.weekdays) return false
        if (timing.days.isNotEmpty() && cal.get(Calendar.DAY_OF_MONTH) !in timing.days) return false
        if (timing.months.isNotEmpty() && (cal.get(Calendar.MONTH) + 1) !in timing.months) return false
        if (timing.years.isNotEmpty() && cal.get(Calendar.YEAR) !in timing.years) return false
        return true
    }
}
