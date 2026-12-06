package ai.friday.assistant.livecontrol

import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Closed vocabulary of Live Control connection states. Only these codes (and
 * an optional numeric HTTP status) are persisted or shown: never keys,
 * signatures, nonces, URLs with credentials, exception text, or any
 * conversation or personal content.
 */
enum class FridayLiveControlStatus(val code: String, val label: String) {
    DISABLED("disabled", "Live Control is off"),
    NOT_STARTED("not_started", "Live Control is authorized but has not started yet"),
    MISSING_ENROLLMENT("missing_enrollment", "This phone is not paired with the Live Control service"),
    MISSING_SERVER_URL("missing_server_url", "No Live Control server address is stored"),
    MISSING_DEVICE_KEY("missing_device_key", "The phone's device identity key is unavailable"),
    CONNECTING("connecting", "Connecting to Live Control"),
    DNS_FAILURE("dns_failure", "Could not resolve the Live Control server name"),
    TLS_FAILURE("tls_failure", "Secure connection to Live Control failed"),
    TIMEOUT("timeout", "Live Control connection timed out"),
    NETWORK_FAILURE("network_failure", "Live Control server unreachable"),
    HANDSHAKE_REJECTED("websocket_http_rejected", "Live Control server rejected the WebSocket handshake"),
    AUTH_REJECTED("auth_rejected", "Live Control server rejected this device's signed proof"),
    REPLACED("replaced_by_new_session", "Another session from this device replaced this one"),
    REVOKED("revoked", "Live Control access was revoked by the server"),
    AUTHENTICATED("authenticated_awaiting_manifest", "Authenticated; sending capability manifest"),
    MANIFEST_UNAVAILABLE("manifest_unavailable", "Authenticated; packaged capability manifest is unavailable"),
    MANIFEST_REJECTED("manifest_rejected", "Authenticated; server rejected the capability manifest"),
    CONNECTED("connected", "Connected; capability manifest accepted"),
    DISCONNECTED("disconnected", "Disconnected from Live Control"),
    FOREGROUND_SERVICE_BLOCKED("foreground_service_blocked", "Android blocked the background connection service");

    companion object {
        fun fromCode(code: String?): FridayLiveControlStatus? = entries.firstOrNull { it.code == code }

        /** Classify a transport failure without retaining its message text. */
        fun classify(failure: Throwable): FridayLiveControlStatus {
            var current: Throwable? = failure
            var depth = 0
            while (current != null && depth++ < 8) {
                when (current) {
                    is UnknownHostException -> return DNS_FAILURE
                    is SSLException -> return TLS_FAILURE
                    is SocketTimeoutException -> return TIMEOUT
                }
                current = current.cause
            }
            return NETWORK_FAILURE
        }

        /** Classify a WebSocket close code sent by the Live Control service. */
        fun fromCloseCode(code: Int): FridayLiveControlStatus = when (code) {
            4001 -> REVOKED
            4003 -> AUTH_REJECTED
            4004 -> REPLACED
            else -> DISCONNECTED
        }
    }
}

/** Reconnect delay policy: bounded exponential backoff with jitter. */
class FridayLiveControlBackoff(
    private val initialMs: Long = 1_000L,
    private val maxMs: Long = 60_000L,
    private val jitterFraction: Double = 0.2,
    private val random: () -> Double = { Math.random() }
) {
    fun delayMs(attempt: Int): Long {
        val exponent = attempt.coerceIn(0, 20)
        val base = (initialMs shl exponent).coerceIn(initialMs, maxMs)
        val jitter = (base * jitterFraction * (random() * 2.0 - 1.0)).toLong()
        return (base + jitter).coerceIn(initialMs / 2, maxMs)
    }
}
