package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbHostPolicyTest {
    @Test
    fun acceptsPrivateIpv4AndIpv6Literals() {
        val ipv4 = RemoteAdbHostPolicy.resolvePrivateHosts("192.168.1.42")
        assertTrue(ipv4.contains("192.168.1.42"))
        assertTrue(RemoteAdbHostPolicy.resolvePrivateHosts("10.0.0.8").contains("10.0.0.8"))

        val ipv6 = RemoteAdbHostPolicy.resolvePrivateHosts("fd12:3456::42")
        assertTrue(ipv6.any { it.startsWith("fd12:3456:") })
    }

    @Test
    fun rejectsDnsNamesBeforeAnyResolutionCanOccur() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbHostPolicy.resolvePrivateHosts("galaxy-tab-a7.local")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbHostPolicy.resolvePrivateHosts("example.com")
        }
    }

    @Test
    fun rejectsPublicLoopbackAndLinkLocalHostTargets() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbHostPolicy.resolvePrivateHosts("8.8.8.8")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbHostPolicy.resolvePrivateHosts("127.0.0.1")
        }
    }

    @Test
    fun rejectsScopedIpv6LiteralsToAvoidInterfaceScopeAmbiguity() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbHostPolicy.resolvePrivateHosts("fe80::1%wlan0")
        }
    }
}
