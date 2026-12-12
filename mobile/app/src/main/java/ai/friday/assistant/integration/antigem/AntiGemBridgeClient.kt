package ai.friday.assistant.integration.antigem

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

/** Read-only, loopback-only client for AntiGem's documented Go IDE bridge. */
class AntiGemBridgeClient(
    baseUrl: String = DEFAULT_BASE_URL,
    private val framedHeader: String,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()
) {
    private val root = normalizeBaseUrl(baseUrl)

    init {
        require(AntiGemCredentialStore.isValidFramedHeader(framedHeader)) {
            "AntiGem pairing header is malformed."
        }
    }

    data class ConnectionSnapshot(
        val bridgeVersion: String,
        val uptimeSeconds: Long,
        val hubActive: Boolean,
        val hubStatus: String,
        val hubPort: String
    )

    fun health(): JSONObject = get("/api/health", authenticated = false)

    /** Authenticated status; hub secrets and diagnostic logs are deliberately discarded. */
    fun verifyConnection(): ConnectionSnapshot {
        val health = health()
        if (health.optString("status") != "ok") throw IOException("AntiGem health check did not return ok.")
        val status = get("/api/status", authenticated = true)
        if (status.optString("status") != "ok") throw IOException("AntiGem rejected the paired status request.")
        val hub = status.optJSONObject("hub") ?: JSONObject()
        return ConnectionSnapshot(
            bridgeVersion = health.optString("version", status.optString("version", "unknown")),
            uptimeSeconds = status.optDouble("uptime", 0.0).toLong().coerceAtLeast(0L),
            hubActive = hub.optBoolean("active", false),
            hubStatus = hub.optString("status", "unknown"),
            hubPort = hub.optString("port", DEFAULT_HUB_PORT)
        )
    }

    /**
     * On-demand, read-only report request. It explicitly disables log collection and
     * never requests network probes or the optional large AGY binary scan.
     * The returned JSONObject is immediately reduced to an allowlisted data class.
     */
    fun fetchDiagnosticReport(): AntiGemDiagnosticReport {
        val raw = get("/api/debug/report?log=0", authenticated = true)
        return try {
            AntiGemDiagnosticReport.fromJson(raw)
        } catch (failure: Exception) {
            throw IOException("AntiGem diagnostic report could not be safely interpreted.", failure)
        }
    }

    fun claudeCodeAvailable(): Boolean =
        get("/api/claude/status", authenticated = true).optBoolean("installed", false)

    private fun get(path: String, authenticated: Boolean): JSONObject {
        val builder = Request.Builder().url(root + path).get()
        if (authenticated) builder.header(framedHeader.trim(), "true")
        http.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (body.length > MAX_RESPONSE_CHARS) throw IOException("AntiGem response exceeded the size limit.")
            if (!response.isSuccessful) {
                throw IOException(when (response.code) {
                    401 -> "AntiGem pairing was rejected. Copy its current security header again."
                    404 -> "This AntiGem bridge version does not expose the requested API."
                    else -> "AntiGem bridge returned HTTP ${response.code}."
                })
            }
            return runCatching { JSONObject(body) }
                .getOrElse { throw IOException("AntiGem returned invalid JSON.", it) }
        }
    }

    companion object {
        // AntiGem's standalone ai.antigem release uses 1236/1237.
        // Ports 1234/1235 belong to the legacy com.termux build.
        const val DEFAULT_BASE_URL = "http://127.0.0.1:1236"
        const val DEFAULT_HUB_PORT = "1237"
        private const val MAX_RESPONSE_CHARS = 256 * 1024

        internal fun normalizeBaseUrl(value: String): String {
            val uri = runCatching { URI(value.trim()) }
                .getOrElse { throw IllegalArgumentException("AntiGem address is invalid.", it) }
            require(uri.scheme == "http" && uri.host in setOf("127.0.0.1", "localhost") &&
                uri.userInfo == null && uri.query == null && uri.fragment == null &&
                uri.port in 1024..65535
            ) { "Friday only connects to AntiGem on this phone (127.0.0.1 or localhost, port 1024–65535)." }
            require(uri.path.isNullOrEmpty() || uri.path == "/") {
                "AntiGem address must be an origin, without an API path."
            }
            return "http://${uri.host}:${uri.port}"
        }
    }
}
