package dev.serverpulse.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ServerRepositoryJsonTest {

    @Test
    fun parseStatusJson_handlesMinimalGenericServer() {
        val minimal = JSONObject()
            .put("hostname", "pi-node")
            .put("cpu_percent", 12.5)
            .put("memory", JSONObject().put("used_percent", 44.0))

        val status = ServerRepository.parseStatusJson(minimal, fallbackName = "Pi", connectedVia = "Primary")
        assertEquals("Pi", status.serverName)
        assertEquals("pi-node", status.hostname)
        assertEquals(12.5, status.cpuPercent, 0.01)
        assertEquals(44.0, status.memory.usedPercent, 0.01)
        assertNull(status.gpu)
        assertTrue(status.thermals.isEmpty())
        assertTrue(status.drives.isEmpty())
        assertFalse(status.capabilities.docker)
        assertFalse(status.capabilities.power)
    }

    @Test
    fun parseStatusJson_parsesCapabilitiesAndLogUnits() {
        val full = JSONObject()
            .put("server_name", "MainNAS")
            .put("hostname", "nas01")
            .put("uptime_seconds", 3600L)
            .put("cpu_percent", 25.0)
            .put("memory", JSONObject().put("total_bytes", 1000L).put("used_bytes", 500L).put("used_percent", 50.0))
            .put(
                "capabilities",
                JSONObject()
                    .put("docker", true)
                    .put("power", true)
                    .put("system_logs", true)
                    .put("log_units", JSONArray().put("hd-idle").put("nas-control-api"))
            )

        val status = ServerRepository.parseStatusJson(full, connectedVia = "Fallback")
        assertEquals("MainNAS", status.serverName)
        assertEquals("Fallback", status.connectedVia)
        assertTrue(status.capabilities.docker)
        assertTrue(status.capabilities.power)
        assertTrue(status.capabilities.systemLogs)
        assertEquals(listOf("hd-idle", "nas-control-api"), status.capabilities.logUnits)
    }

    @Test
    fun parseRemoteTargetsJson_supportsMultiTargetAndLegacy() {
        val multi = JSONObject().put(
            "targets",
            JSONArray()
                .put(JSONObject().put("id", "r1").put("enabled", true).put("online", true).put("name", "NAS-1"))
                .put(JSONObject().put("id", "r2").put("enabled", true).put("online", false).put("name", "NAS-2"))
        )
        val parsedMulti = ServerRepository.parseRemoteTargetsJson(multi)
        assertEquals(2, parsedMulti.size)
        assertEquals("NAS-1", parsedMulti[0].name)
        assertTrue(parsedMulti[0].online)
        assertEquals("NAS-2", parsedMulti[1].name)
        assertFalse(parsedMulti[1].online)

        val legacy = JSONObject()
            .put("enabled", true)
            .put("online", true)
            .put("name", "LegacyNAS")
            .put("disk_state", "standby")
        val parsedLegacy = ServerRepository.parseRemoteTargetsJson(legacy)
        assertEquals(1, parsedLegacy.size)
        assertEquals("LegacyNAS", parsedLegacy[0].name)
        assertEquals("standby", parsedLegacy[0].diskState)
    }

    @Test
    fun exportImportServers_respectsIncludeTokensFlag() {
        val servers = listOf(
            ServerProfile(
                id = "id-1",
                name = "Home",
                primaryUrl = "http://100.64.0.1:8787",
                fallbackUrl = "http://192.168.0.5:8787",
                token = "super-secret-token"
            )
        )

        val withoutTokens = ServerRepository.exportServersJson(servers, includeTokens = false)
        assertFalse(withoutTokens.contains("super-secret-token"))

        val withTokens = ServerRepository.exportServersJson(servers, includeTokens = true)
        assertTrue(withTokens.contains("super-secret-token"))

        val imported = ServerRepository.importServersJson(withTokens).getOrThrow()
        assertEquals(1, imported.size)
        assertEquals("Home", imported[0].name)
        assertEquals("http://100.64.0.1:8787", imported[0].primaryUrl)
        assertEquals("super-secret-token", imported[0].token)
    }
}
