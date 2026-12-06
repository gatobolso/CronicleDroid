package com.gatobolso.cronicledroid

import com.gatobolso.cronicledroid.data.CronicleApiClient
import com.gatobolso.cronicledroid.model.ActivityResponse
import com.gatobolso.cronicledroid.model.CronicleEvent
import com.gatobolso.cronicledroid.model.LoginResponse
import com.gatobolso.cronicledroid.model.Plugin
import com.gatobolso.cronicledroid.model.ServerGroup
import com.gatobolso.cronicledroid.model.UserRecord
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CronicleModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun deserializeEvent_handlesBooleanFalseTimingAndNumericEnabled() {
        val raw = """
            {
              "id": "e1",
              "title": "Interval Job",
              "enabled": 1,
              "timing": false,
              "interval": 300,
              "catch_up": 0,
              "multiplex": true
            }
        """.trimIndent()
        val ev = json.decodeFromString<CronicleEvent>(raw)
        assertTrue(ev.enabled)
        assertNull(ev.timing)
        assertFalse(ev.catchUp)
        assertTrue(ev.multiplex)
    }

    @Test
    fun deserializeEvent_handlesFalseIntervalStartTimeNullAndNumericUid() {
        val raw = """
            {
              "id": "e2",
              "title": "Scheduled Job",
              "enabled": 1,
              "timing": {
                "hours": [2],
                "minutes": [0]
              },
              "start_time": null,
              "end_time": null,
              "interval": false,
              "interval_start": false,
              "repeat": false,
              "ticks": false,
              "timezone": null,
              "params": false,
              "max_children": "3",
              "timeout": 3600.0
            }
        """.trimIndent()
        val ev = json.decodeFromString<CronicleEvent>(raw)
        assertEquals("e2", ev.id)
        assertEquals(0, ev.interval)
        assertEquals(0L, ev.intervalStart)
        assertEquals(0, ev.repeat)
        assertEquals(0L, ev.startTime)
        assertEquals(0L, ev.endTime)
        assertEquals("", ev.ticks)
        assertEquals("", ev.timezone)
        assertEquals(3, ev.maxChildren)
        assertEquals(3600, ev.timeout)
        assertEquals(listOf(2), ev.timing?.hours)
    }

    @Test
    fun deserializeLoginResponse_handlesManagerStringCode() {
        val raw = """
            {
              "code": 0,
              "username": "admin",
              "session_id": "sess123",
              "state": { "enabled": 1 }
            }
        """.trimIndent()
        val resp = json.decodeFromString<LoginResponse>(raw)
        assertEquals(0, resp.code)
        assertEquals("admin", resp.username)
        assertTrue(resp.state.enabled)
    }

    @Test
    fun userRecord_rbacPrivilegesAndCategoryGroupChecks() {
        val admin = UserRecord(
            username = "root",
            privileges = buildJsonObject { put("admin", 1) }
        )
        assertTrue(admin.isAdmin)
        assertTrue(admin.hasPrivilege("create_events"))
        assertTrue(admin.hasCategoryAccess("any_cat"))

        val limited = UserRecord(
            username = "ops",
            privileges = buildJsonObject {
                put("run_events", 1)
                put("cat_limit", 1)
                put("cat_prod", 1)
                put("grp_limit", 1)
                put("grp_web", 1)
            }
        )
        val groups = listOf(
            ServerGroup(id = "web", title = "Web", regexp = "^web-.*"),
            ServerGroup(id = "db", title = "DB", regexp = "^db-.*")
        )
        assertFalse(limited.isAdmin)
        assertTrue(limited.hasPrivilege("run_events"))
        assertFalse(limited.hasPrivilege("delete_events"))
        assertTrue(limited.hasCategoryAccess("prod"))
        assertFalse(limited.hasCategoryAccess("dev"))
        assertTrue(limited.hasGroupAccess("web", groups))
        assertTrue(limited.hasGroupAccess("web-01", groups))
        assertFalse(limited.hasGroupAccess("db", groups))
        assertFalse(limited.hasGroupAccess("db-01", groups))
    }

    @Test
    fun configureEndpoint_handlesSubpathInUrlAndExplicitBasePath() {
        val api = CronicleApiClient()
        api.configureEndpoint("https://cronicle.example.com/ops/", "/")
        assertEquals("https://cronicle.example.com", api.baseUrl)
        assertEquals("/ops", api.basePath)
        assertEquals("/ops/api", api.baseApiUri)

        api.configureEndpoint("http://192.168.1.50:3012", "/cronicle")
        assertEquals("http://192.168.1.50:3012", api.baseUrl)
        assertEquals("/cronicle", api.basePath)
        assertEquals("/cronicle/api", api.baseApiUri)

        api.configureEndpoint("192.168.1.50:3012", "/")
        assertEquals("http://192.168.1.50:3012", api.baseUrl)
        assertEquals("/", api.basePath)
        assertEquals("/api", api.baseApiUri)
    }

    @Test
    fun userRecord_editEventsImpliesDisableEnableEvents() {
        val editor = UserRecord(
            username = "editor",
            privileges = buildJsonObject { put("edit_events", 1) }
        )
        assertTrue(editor.hasPrivilege("edit_events"))
        assertTrue(editor.hasPrivilege("disable_enable_events"))

        val toggler = UserRecord(
            username = "toggler",
            privileges = buildJsonObject { put("disable_enable_events", 1) }
        )
        assertFalse(toggler.hasPrivilege("edit_events"))
        assertTrue(toggler.hasPrivilege("disable_enable_events"))
    }

    @Test
    fun deserializePluginAndServerGroupAndLogExpireDays() {
        val pluginRaw = """
            {
              "id": "p1",
              "title": "Node Workflow",
              "enabled": 1,
              "wf": 1,
              "ipc": true,
              "stdin": 1,
              "script": "console.log('ok')",
              "command": "node"
            }
        """.trimIndent()
        val plugin = json.decodeFromString<Plugin>(pluginRaw)
        assertTrue(plugin.enabled)
        assertTrue(plugin.wf)
        assertTrue(plugin.ipc)
        assertTrue(plugin.stdin)
        assertEquals("console.log('ok')", plugin.script)

        val grpRaw = """
            {
              "id": "g1",
              "title": "Managers",
              "regexp": "^mgr-.*",
              "manager": 1,
              "multiplex": 0
            }
        """.trimIndent()
        val grp = json.decodeFromString<ServerGroup>(grpRaw)
        assertTrue(grp.manager)
        assertFalse(grp.multiplex)

        val evRaw = """
            {
              "id": "e3",
              "title": "Retention",
              "log_expire_days": 14
            }
        """.trimIndent()
        val ev = json.decodeFromString<CronicleEvent>(evRaw)
        assertEquals(14, ev.logExpireDays)
    }

    @Test
    fun deserializeActivityResponseWithStringApiKeyAndObjectApiKey() {
        val raw = """
            {
              "code": 0,
              "rows": [
                {
                  "epoch": 1700000001.0,
                  "action": "apikey_create",
                  "username": "admin",
                  "api_key": { "id": "k1", "title": "CI Key", "key": "abc123" }
                },
                {
                  "epoch": 1700000002.0,
                  "action": "job_run",
                  "id": "j99",
                  "api_key": "7eda37005cda759689ca18d7a6b9a000",
                  "event": { "id": "ev1", "title": "Backup" }
                }
              ],
              "list": { "length": 2 }
            }
        """.trimIndent()
        val resp = json.decodeFromString<ActivityResponse>(raw)
        assertEquals(0, resp.code)
        assertEquals(2, resp.rows.size)
        assertEquals("j99", resp.rows[1].id)
    }
}
