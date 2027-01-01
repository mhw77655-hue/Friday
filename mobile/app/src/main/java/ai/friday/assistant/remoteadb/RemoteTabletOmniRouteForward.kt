package ai.friday.assistant.remoteadb

import com.flyfishxu.kadb.forwarding.TcpForwardLease

/**
 * Temporary access to the Galaxy Tab A7's OWN OmniRoute instance.
 *
 * The endpoint is a phone-local ADB forward, not Friday's embedded phone
 * OmniRoute endpoint. The lease is invalidated when the paired ADB transport
 * disconnects and must never be persisted as a stable port.
 */
internal class RemoteTabletOmniRouteForward internal constructor(
    val deviceId: String,
    val localPort: Int,
    private val lease: TcpForwardLease
) : AutoCloseable {
    val baseUrl: String = "http://127.0.0.1:$localPort"

    init {
        require(deviceId == "galaxy-tab-a7")
        require(localPort in 1..65535)
        require(lease.localAddress.hostAddress == "127.0.0.1")
        require(lease.localAddress.isLoopbackAddress)
        require(lease.localPort == localPort)
    }

    override fun close() = lease.close()
}
