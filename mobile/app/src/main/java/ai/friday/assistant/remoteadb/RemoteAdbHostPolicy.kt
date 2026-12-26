package ai.friday.assistant.remoteadb

import java.net.Inet6Address
import java.net.InetAddress
import java.util.Locale

/**
 * Wireless-debugging host validation.
 *
 * Do not accept DNS names: resolving a hostname once for private-LAN validation and
 * resolving it again inside the ADB socket client creates a DNS-rebinding/TOCTOU gap.
 * Samsung's Wireless debugging screen supplies an IP literal, so require one here.
 */
internal object RemoteAdbHostPolicy {
    fun resolvePrivateHosts(host: String): Set<String> {
        val candidate = host.trim()
        require(candidate.isNotEmpty() && candidate.length <= 253 &&
            candidate.none { it.isWhitespace() } && !candidate.contains('%')) {
            "remote_adb_host_invalid"
        }
        val ipv4Literal = IPV4_PATTERN.matches(candidate)
        val ipv6Literal = candidate.contains(':') && IPV6_CHARS.matches(candidate)
        require(ipv4Literal || ipv6Literal) { "remote_adb_host_must_be_ip_literal" }

        val address = runCatching { InetAddress.getByName(candidate) }.getOrNull()
            ?: throw IllegalArgumentException("remote_adb_host_invalid")
        require(isPrivateLanAddress(address)) { "remote_adb_host_must_be_private_lan" }
        return setOf(normalizeHost(candidate), normalizeHost(address.hostAddress))
    }

    private fun isPrivateLanAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isMulticastAddress) return false
        if (address.isSiteLocalAddress || address.isLinkLocalAddress) return true
        if (address is Inet6Address) {
            val first = address.address.firstOrNull()?.toInt()?.and(0xff) ?: return false
            return (first and 0xfe) == 0xfc // IPv6 unique-local fc00::/7
        }
        return false
    }

    private fun normalizeHost(host: String): String = host.trim().lowercase(Locale.ROOT)

    private val IPV4_OCTET = "(?:25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])"
    private val IPV4_PATTERN = Regex("^$IPV4_OCTET(?:\\.$IPV4_OCTET){3}$")
    private val IPV6_CHARS = Regex("^[0-9a-fA-F:.]+$")
}
