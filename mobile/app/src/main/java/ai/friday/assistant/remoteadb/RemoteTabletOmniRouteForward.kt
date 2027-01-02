package ai.friday.assistant.remoteadb

import com.flyfishxu.kadb.forwarding.TcpForwardLease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** A validated phone-local endpoint for the tablet's independent OmniRoute server. */
internal interface RemoteTabletOmniRouteEndpoint {
    val baseUrl: String
}

/**
 * Temporary access to the Galaxy Tab A7's OWN OmniRoute instance.
 *
 * The endpoint is a phone-local ADB forward, not Friday's embedded phone
 * OmniRoute endpoint. The lease is invalidated when the paired ADB transport
 * disconnects and must never be persisted as a stable port.
 */
internal class RemoteTabletOmniRouteForward internal constructor(
    val deviceId: String,
    val remotePort: Int,
    val localPort: Int,
    private val lease: TcpForwardLease
) : AutoCloseable, RemoteTabletOmniRouteEndpoint {
    override val baseUrl: String = "http://127.0.0.1:$localPort"

    init {
        require(deviceId == "galaxy-tab-a7")
        require(remotePort in 1024..65535)
        require(localPort in 1..65535)
        require(lease.localAddress.hostAddress == "127.0.0.1")
        require(lease.localAddress.isLoopbackAddress)
        require(lease.localPort == localPort)
    }

    /**
     * Probe the tablet's own unauthenticated health route through this temporary
     * forward. This is a reachability check only; inference routes still require
     * the tablet's separate API key.
     */
    suspend fun healthStatus(timeoutMs: Int = 3_000): Int = withContext(Dispatchers.IO) {
        require(timeoutMs in 250..10_000)
        val connection = URL("$baseUrl/api/health/ping").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = false
            connection.responseCode
        } finally {
            connection.disconnect()
        }
    }

    override fun close() = lease.close()
}
