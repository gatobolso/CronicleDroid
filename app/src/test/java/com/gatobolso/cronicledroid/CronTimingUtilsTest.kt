package com.gatobolso.cronicledroid

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.gatobolso.cronicledroid.model.Category
import com.gatobolso.cronicledroid.model.CronicleEvent
import com.gatobolso.cronicledroid.model.ManagerState
import com.gatobolso.cronicledroid.model.Plugin
import com.gatobolso.cronicledroid.util.AnsiParser
import com.gatobolso.cronicledroid.util.CronTimingUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CronTimingUtilsTest {

    @Test
    fun parseCrontab_standardExpression() {
        val timing = CronTimingUtils.parseCrontab("30 4 1,15 */3 1-5")
        assertEquals(listOf(30), timing.minutes)
        assertEquals(listOf(4), timing.hours)
        assertEquals(listOf(1, 15), timing.days)
        assertEquals(listOf(1, 4, 7, 10), timing.months)
        assertEquals(listOf(1, 2, 3, 4, 5), timing.weekdays)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseCrontab_invalidFieldCountThrows() {
        CronTimingUtils.parseCrontab("0 * *")
    }

    @Test
    fun computeUpcomingRuns_returnsEnabledIntervalRuns() {
        val nowSec = System.currentTimeMillis() / 1000L
        val event = CronicleEvent(
            id = "ev_interval",
            title = "Every 5m",
            enabled = true,
            category = "cat1",
            plugin = "plug1",
            interval = 300,
            intervalStart = nowSec - 60
        )
        val runs = CronTimingUtils.computeUpcomingRuns(
            schedule = listOf(event),
            state = ManagerState(enabled = true),
            categories = listOf(Category(id = "cat1", title = "General", enabled = true)),
            plugins = listOf(Plugin(id = "plug1", title = "Shell", enabled = true)),
            defaultTz = "UTC",
            maxResults = 10
        )
        assertTrue(runs.isNotEmpty())
        assertTrue(runs.first().epochSeconds > nowSec - 60)
    }

    @Test
    fun formatBytes_andDuration_produceExpectedStrings() {
        assertEquals("0 B", CronTimingUtils.formatBytes(0))
        assertEquals("1.0 KB", CronTimingUtils.formatBytes(1024))
        assertEquals("45s", CronTimingUtils.formatDuration(45.0, short = true))
        assertEquals("1h 1m 5s", CronTimingUtils.formatDuration(3665.0, short = true))
    }

    @Test
    fun ansiParser_stripAndParseStyles() {
        val raw = "\u001B[1;32mOK\u001B[0m done"
        assertEquals("OK done", AnsiParser.strip(raw))
        val parsed = AnsiParser.parse(raw, defaultColor = Color.White)
        assertEquals("OK done", parsed.text)
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }
}
