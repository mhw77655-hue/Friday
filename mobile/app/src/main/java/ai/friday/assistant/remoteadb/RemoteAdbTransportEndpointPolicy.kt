package ai.friday.assistant.remoteadb

import java.util.Locale

/**
 * Restricts an ADB TLS socket to the PAKE-discovered private endpoint.
 *
 * This deliberately does not validate the adbd server certificate: AOSP's ADB
 * host implementation accepts that certificate and authenticates itself to
 * adbd with the persistent client certificate enrolled during PAKE pairing.
 */
internal object RemoteAdbTransportEndpointPolicy {
    private const val LEGACY_ADB_PORT = 5555

    fun accepts(
        peerHost: String,
        peerPort: Int,
        expectedPort: Int,
        acceptedHosts: Set<String>
    ): Boolean {
        if (peerPort != expectedPort || expectedPort !in 1024..65535 || expectedPort == LEGACY_ADB_PORT) return false
        val normalized = peerHost.trim().lowercase(Locale.ROOT)
        return normalized.isNotEmpty() && normalized in acceptedHosts
    }
}
