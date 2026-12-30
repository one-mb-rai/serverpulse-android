package dev.serverpulse.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class ServerRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadServers(): List<ServerProfile> {
        val raw = prefs.getString(KEY_SERVERS, null) ?: return emptyList()
        var needsMigration = false
        val servers = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val storedToken = o.optString("token", "")
                    val plainToken = if (SecureTokenStore.isEncrypted(storedToken)) {
                        SecureTokenStore.decrypt(storedToken)
                    } else {
                        if (storedToken.isNotBlank()) needsMigration = true
                        storedToken
                    }
                    add(
                        ServerProfile(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            primaryUrl = o.getString("primaryUrl"),
                            fallbackUrl = o.optString("fallbackUrl", ""),
                            token = plainToken
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        // Automatically migrate legacy plaintext tokens to Android Keystore encryption.
        if (needsMigration && servers.isNotEmpty()) {
            runCatching { saveServers(servers) }
        }
        return servers
    }

    fun saveServers(servers: List<ServerProfile>) {
        val arr = JSONArray()
        servers.forEach { s ->
            val encryptedToken = runCatching {
                SecureTokenStore.encrypt(s.token.trim())
            }.getOrDefault(s.token.trim())
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("primaryUrl", normalizeUrl(s.primaryUrl))
                    .put("fallbackUrl", normalizeUrl(s.fallbackUrl))
                    .put("token", encryptedToken)
            )
        }
        prefs.edit { putString(KEY_SERVERS, arr.toString()) }
    }

    fun loadSelectedServerId(): String? = prefs.getString(KEY_SELECTED_ID, null)

    fun saveSelectedServerId(id: String?) {
        prefs.edit { putString(KEY_SELECTED_ID, id) }
    }

    fun getLastWorkingEndpoint(serverId: String): String? =
        prefs.getString(KEY_ENDPOINT_PREFIX + serverId, null)

    private fun saveLastWorkingEndpoint(serverId: String, label: String) {
        prefs.edit { putString(KEY_ENDPOINT_PREFIX + serverId, label) }
    }

    suspend fun testConnection(profile: ServerProfile): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val (json, via) = requestWithFallback(profile, "GET", "/api/status")
                val name = json.optString("server_name", json.optString("hostname", "Server"))
                ConnectionTestResult(true, "Connected to $name ($via)")
            }.getOrElse { e ->
                ConnectionTestResult(false, e.message ?: "Connection failed")
            }
        }

    suspend fun fetchStatus(profile: ServerProfile): ServerStatus = withContext(Dispatchers.IO) {
        val (o, via) = requestWithFallback(profile, "GET", "/api/status")
        parseStatusJson(o, profile.name, via)
    }

    suspend fun fetchRemoteTargets(profile: ServerProfile): List<RemoteNasStatus> =
        withContext(Dispatchers.IO) {
            val (o, _) = requestWithFallback(profile, "GET", "/api/remote")
            parseRemoteTargetsJson(o)
        }

    suspend fun fetchBackup(profile: ServerProfile): BackupStatus = withContext(Dispatchers.IO) {
        val (o, _) = requestWithFallback(profile, "GET", "/api/backup")
        if (!o.optBoolean("enabled", false)) {
            return@withContext BackupStatus(enabled = false)
        }
        BackupStatus(
            enabled = true,
            service = o.optString("service", ""),
            state = o.optString("state", "unknown"),
            result = o.optString("result", ""),
            nextRun = o.optString("next_run", ""),
            lastRun = o.optString("last_run", ""),
            logTail = o.optString("log_tail", "")
        )
    }

    suspend fun postAction(profile: ServerProfile, path: String): ActionResult =
        withContext(Dispatchers.IO) {
            val (o, _) = requestWithFallback(profile, "POST", path, readTimeoutMs = 15_000)
            val ok = o.optBoolean("ok", true)
            val msg = o.optString("message", o.optString("error", if (ok) "Done" else "Failed"))
            ActionResult(ok = ok, message = msg)
        }

    suspend fun fetchDockerContainers(profile: ServerProfile): List<DockerContainer> =
        withContext(Dispatchers.IO) {
            val (o, _) = requestWithFallback(profile, "GET", "/api/docker")
            if (!o.optBoolean("enabled", false)) return@withContext emptyList()
            val arr = o.optJSONArray("containers") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    add(
                        DockerContainer(
                            name = c.optString("name", ""),
                            image = c.optString("image", ""),
                            state = c.optString("state", "unknown"),
                            health = c.optString("health", ""),
                            status = c.optString("status", ""),
                            cpuPercent = c.optDouble("cpu_pct", 0.0),
                            memUsage = c.optString("mem_usage", ""),
                            ports = c.optString("ports", "")
                        )
                    )
                }
            }
        }

    suspend fun fetchDockerLogs(profile: ServerProfile, name: String, lines: Int = 100): String =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(name, "UTF-8")
            val (o, _) = requestWithFallback(profile, "GET", "/api/docker/$encoded/logs?lines=$lines")
            o.optString("logs", "")
        }

    suspend fun postDockerAction(profile: ServerProfile, name: String, action: String): ActionResult =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(name, "UTF-8")
            val (o, _) = requestWithFallback(
                profile,
                "POST",
                "/api/docker/$encoded/$action",
                readTimeoutMs = 20_000
            )
            val ok = o.optBoolean("ok", true)
            val msg = o.optString("message", o.optString("error", if (ok) "Done" else "Failed"))
            ActionResult(ok = ok, message = msg)
        }

    suspend fun fetchQuickLinks(profile: ServerProfile): List<QuickLink> =
        withContext(Dispatchers.IO) {
            val (o, _) = requestWithFallback(profile, "GET", "/api/links")
            val arr = o.optJSONArray("links") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val l = arr.getJSONObject(i)
                    val url = l.optString("url", "")
                    val name = l.optString("name", "")
                    if (name.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                        add(
                            QuickLink(
                                name = name,
                                url = url,
                                category = l.optString("category", "General")
                            )
                        )
                    }
                }
            }
        }

    suspend fun fetchHistory(profile: ServerProfile): List<HistorySample> =
        withContext(Dispatchers.IO) {
            val (o, _) = requestWithFallback(profile, "GET", "/api/history")
            val arr = o.optJSONArray("samples") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    add(
                        HistorySample(
                            timestamp = s.optLong("ts", 0L),
                            cpuPercent = s.optDouble("cpu_percent", 0.0),
                            ramPercent = s.optDouble("ram_percent", 0.0),
                            maxTempC = s.optNullableDouble("max_temp_c")
                        )
                    )
                }
            }
        }

    suspend fun fetchSystemLogs(profile: ServerProfile, unit: String, lines: Int = 80): String =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(unit, "UTF-8")
            val (o, _) = requestWithFallback(profile, "GET", "/api/system/logs?unit=$encoded&lines=$lines")
            o.optString("logs", "")
        }

    suspend fun postPowerAction(profile: ServerProfile, action: String): ActionResult =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(action, "UTF-8")
            val (o, _) = requestWithFallback(profile, "POST", "/api/nas/power?action=$encoded")
            val ok = o.optBoolean("ok", true)
            val msg = o.optString("message", o.optString("error", if (ok) "Done" else "Failed"))
            ActionResult(ok = ok, message = msg)
        }

    suspend fun fetchApps(profile: ServerProfile): Triple<Boolean, Boolean, List<ServerApp>> =
        withContext(Dispatchers.IO) {
            val (o, _) = requestWithFallback(profile, "GET", "/api/apps", readTimeoutMs = 15_000)
            if (!o.optBoolean("enabled", false)) {
                return@withContext Triple(false, false, emptyList())
            }
            val allowStartStop = o.optBoolean("allow_start_stop", false)
            val allowUninstall = o.optBoolean("allow_uninstall", false)
            Triple(allowStartStop, allowUninstall, parseAppsJson(o))
        }

    suspend fun postAppAction(
        profile: ServerProfile,
        type: String,
        name: String,
        action: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val encType = URLEncoder.encode(type, "UTF-8")
        val encName = URLEncoder.encode(name, "UTF-8")
        val encAction = URLEncoder.encode(action, "UTF-8")
        val timeout = if (action == "uninstall") 90_000 else 20_000
        val (o, _) = requestWithFallback(
            profile,
            "POST",
            "/api/apps/$encType/$encName/$encAction",
            readTimeoutMs = timeout
        )
        val ok = o.optBoolean("ok", true)
        val msg = o.optString("message", o.optString("error", if (ok) "Done" else "Failed"))
        ActionResult(ok = ok, message = msg)
    }

    private fun requestWithFallback(
        profile: ServerProfile,
        method: String,
        path: String,
        readTimeoutMs: Int = 10_000
    ): Pair<JSONObject, String> {
        val baseCandidates = orderCandidates(
            primaryUrl = profile.primaryUrl,
            fallbackUrl = profile.fallbackUrl,
            preferredLabel = getLastWorkingEndpoint(profile.id)
        )
        if (baseCandidates.isEmpty()) throw IOException("No server URL configured")

        var lastError: Exception? = null
        for ((base, label) in baseCandidates) {
            try {
                val res = doRequest(base + path, method, profile.token, readTimeoutMs)
                if (label != getLastWorkingEndpoint(profile.id)) {
                    saveLastWorkingEndpoint(profile.id, label)
                }
                return res to label
            } catch (e: AuthException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Server unreachable")
    }

    private fun doRequest(
        fullUrl: String,
        method: String,
        token: String,
        readTimeoutMs: Int
    ): JSONObject {
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5_000
            readTimeout = readTimeoutMs
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
            setRequestProperty("Accept", "application/json")
            if (method == "POST") {
                doOutput = true
                setFixedLengthStreamingMode(0)
            }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 401 || code == 403) {
                throw AuthException("Authentication failed (HTTP $code): check bearer token")
            }
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()
                throw IOException(if (!msg.isNullOrBlank()) msg else "HTTP $code")
            }
            return if (body.isBlank()) JSONObject() else JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    class AuthException(message: String) : IOException(message)

    companion object {
        private const val PREFS_NAME = "serverpulse_prefs"
        private const val KEY_SERVERS = "servers_json"
        private const val KEY_SELECTED_ID = "selected_server_id"
        private const val KEY_ENDPOINT_PREFIX = "last_endpoint_"

        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
        }

        internal fun orderCandidates(
            primaryUrl: String,
            fallbackUrl: String,
            preferredLabel: String?
        ): List<Pair<String, String>> {
            val baseCandidates = buildList {
                val p = normalizeUrl(primaryUrl)
                if (p.isNotBlank()) add(p to "Primary")
                val f = normalizeUrl(fallbackUrl)
                if (f.isNotBlank() && f != p) add(f to "Fallback")
            }
            return if (preferredLabel != null && baseCandidates.size > 1) {
                baseCandidates.sortedByDescending { it.second == preferredLabel }
            } else {
                baseCandidates
            }
        }

        internal fun parseStatusJson(
            o: JSONObject,
            fallbackName: String = "Server",
            connectedVia: String = ""
        ): ServerStatus {
            val mem = o.optJSONObject("memory") ?: JSONObject()
            val loadsArr = o.optJSONArray("load_avg") ?: JSONArray()
            val loads = buildList {
                for (i in 0 until loadsArr.length()) add(loadsArr.optDouble(i, 0.0))
            }
            val thermalsArr = o.optJSONArray("thermals") ?: JSONArray()
            val thermals = buildList {
                for (i in 0 until thermalsArr.length()) {
                    val t = thermalsArr.getJSONObject(i)
                    add(
                        ThermalInfo(
                            name = t.optString("name", "Sensor"),
                            source = t.optString("source", ""),
                            tempC = t.optDouble("temp_c", 0.0)
                        )
                    )
                }
            }
            val gpuObj = if (o.isNull("gpu")) null else o.optJSONObject("gpu")
            val gpu = gpuObj?.let { g ->
                GpuInfo(
                    name = g.optString("name", "GPU"),
                    tempC = g.optNullableDouble("temp_c"),
                    fanPercent = g.optNullableDouble("fan_percent"),
                    utilPercent = g.optNullableDouble("util_percent"),
                    powerWatts = g.optNullableDouble("power_watts"),
                    memUsedMiB = g.optNullableDouble("mem_used_mib"),
                    memTotalMiB = g.optNullableDouble("mem_total_mib")
                )
            }
            val fsArr = o.optJSONArray("filesystems") ?: JSONArray()
            val filesystems = buildList {
                for (i in 0 until fsArr.length()) {
                    add(parseFilesystem(fsArr.getJSONObject(i)))
                }
            }
            val drivesArr = o.optJSONArray("drives") ?: JSONArray()
            val drives = buildList {
                for (i in 0 until drivesArr.length()) {
                    val d = drivesArr.getJSONObject(i)
                    add(
                        DriveInfo(
                            label = d.optString("label", "Drive"),
                            device = d.optString("device", ""),
                            model = d.optString("model", ""),
                            state = d.optString("state", "unknown")
                        )
                    )
                }
            }
            val capObj = o.optJSONObject("capabilities") ?: JSONObject()
            val logUnitsArr = capObj.optJSONArray("log_units") ?: JSONArray()
            val logUnits = buildList {
                for (i in 0 until logUnitsArr.length()) {
                    val u = logUnitsArr.optString(i, "").trim()
                    if (u.isNotEmpty()) add(u)
                }
            }
            return ServerStatus(
                serverName = o.optString("server_name", fallbackName),
                hostname = o.optString("hostname", ""),
                uptimeSeconds = o.optLong("uptime_seconds", 0L),
                loadAvg = loads,
                cpuPercent = o.optDouble("cpu_percent", 0.0),
                memory = MemoryInfo(
                    totalBytes = mem.optLong("total_bytes", 0L),
                    usedBytes = mem.optLong("used_bytes", 0L),
                    availableBytes = mem.optLong("available_bytes", 0L),
                    usedPercent = mem.optDouble("used_percent", 0.0),
                    swapTotalBytes = mem.optLong("swap_total_bytes", 0L),
                    swapUsedBytes = mem.optLong("swap_used_bytes", 0L)
                ),
                thermals = thermals,
                gpu = gpu,
                filesystems = filesystems,
                drives = drives,
                capabilities = Capabilities(
                    gpu = capObj.optBoolean("gpu", gpu != null),
                    standby = capObj.optBoolean("standby", drives.isNotEmpty()),
                    backup = capObj.optBoolean("backup", false),
                    remoteNas = capObj.optBoolean("remote_nas", false),
                    docker = capObj.optBoolean("docker", false),
                    links = capObj.optBoolean("links", false),
                    power = capObj.optBoolean("power", false),
                    systemLogs = capObj.optBoolean("system_logs", logUnits.isNotEmpty()),
                    logUnits = logUnits,
                    apps = capObj.optBoolean("apps", false),
                    appUninstall = capObj.optBoolean("app_uninstall", false)
                ),
                connectedVia = connectedVia
            )
        }

        internal fun parseAppsJson(o: JSONObject): List<ServerApp> {
            val arr = o.optJSONArray("apps") ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val a = arr.getJSONObject(i)
                    val name = a.optString("name", "")
                    if (name.isBlank()) continue
                    add(
                        ServerApp(
                            id = a.optString("id", "${a.optString("type", "service")}:$name"),
                            name = name,
                            displayName = a.optString("display_name", name),
                            type = a.optString("type", "service"),
                            state = a.optString("state", "unknown"),
                            subState = a.optString("sub_state", ""),
                            description = a.optString("description", ""),
                            canStartStop = a.optBoolean("can_start_stop", false),
                            canUninstall = a.optBoolean("can_uninstall", false),
                            isSystem = a.optBoolean("is_system", false)
                        )
                    )
                }
            }
        }

        internal fun parseRemoteTargetsJson(o: JSONObject): List<RemoteNasStatus> {
            val targetsArr = o.optJSONArray("targets")
            if (targetsArr != null && targetsArr.length() > 0) {
                return buildList {
                    for (i in 0 until targetsArr.length()) {
                        add(parseSingleRemote(targetsArr.getJSONObject(i)))
                    }
                }
            }
            return listOf(parseSingleRemote(o))
        }

        private fun parseSingleRemote(o: JSONObject): RemoteNasStatus {
            if (!o.optBoolean("enabled", false)) {
                return RemoteNasStatus(enabled = false)
            }
            val fsObj = if (o.isNull("filesystem")) null else o.optJSONObject("filesystem")
            return RemoteNasStatus(
                id = o.optString("id", ""),
                enabled = true,
                online = o.optBoolean("online", false),
                name = o.optString("name", "Remote NAS"),
                hostname = o.optString("hostname", ""),
                host = o.optString("host", ""),
                uptimeSeconds = o.optLong("uptime_seconds", 0L),
                socTempC = o.optNullableDouble("soc_temp_c"),
                boardTempC = o.optNullableDouble("board_temp_c"),
                hdIdle = o.optString("hd_idle", "unknown"),
                disk = o.optString("disk", ""),
                diskState = o.optString("disk_state", "unknown"),
                filesystem = fsObj?.let(::parseFilesystem)
            )
        }

        private fun parseFilesystem(o: JSONObject): FilesystemInfo = FilesystemInfo(
            path = o.optString("path", "/"),
            totalBytes = o.optLong("total_bytes", 0L),
            usedBytes = o.optLong("used_bytes", 0L),
            freeBytes = o.optLong("free_bytes", 0L),
            usedPercent = o.optDouble("used_percent", 0.0),
            cached = o.optBoolean("cached", false)
        )

        fun exportServersJson(servers: List<ServerProfile>, includeTokens: Boolean): String {
            val arr = JSONArray()
            servers.forEach { s ->
                arr.put(
                    JSONObject()
                        .put("name", s.name)
                        .put("primaryUrl", normalizeUrl(s.primaryUrl))
                        .put("fallbackUrl", normalizeUrl(s.fallbackUrl))
                        .put("token", if (includeTokens) s.token else "")
                )
            }
            return JSONObject()
                .put("version", 1)
                .put("servers", arr)
                .toString(2)
        }

        fun importServersJson(rawJson: String): Result<List<ServerProfile>> = runCatching {
            val trimmed = rawJson.trim()
            val arr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).getJSONArray("servers")
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val primary = normalizeUrl(o.optString("primaryUrl", ""))
                    if (primary.isBlank()) continue
                    add(
                        ServerProfile(
                            id = UUID.randomUUID().toString(),
                            name = o.optString("name", "Imported Server").ifBlank { "Imported Server" },
                            primaryUrl = primary,
                            fallbackUrl = normalizeUrl(o.optString("fallbackUrl", "")),
                            token = o.optString("token", "").trim()
                        )
                    )
                }
            }
        }

        private fun JSONObject.optNullableDouble(key: String): Double? {
            if (!has(key) || isNull(key)) return null
            val v = optDouble(key, Double.NaN)
            return if (v.isNaN()) null else v
        }
    }
}
