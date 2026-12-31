package ai.friday.assistant.remoteadb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbTransportEndpointPolicyTest {
    private val hosts = setOf("192.168.1.42", "fe80::1234")

    @Test fun acceptsOnlyThePakeDiscoveredHostAndCurrentConnectPort() {
        assertTrue(RemoteAdbTransportEndpointPolicy.accepts("192.168.1.42", 37123, 37123, hosts))
        assertTrue(RemoteAdbTransportEndpointPolicy.accepts(" FE80::1234 ", 37123, 37123, hosts))
    }

    @Test fun rejectsDifferentHostOrPort() {
        assertFalse(RemoteAdbTransportEndpointPolicy.accepts("192.168.1.43", 37123, 37123, hosts))
        assertFalse(RemoteAdbTransportEndpointPolicy.accepts("192.168.1.42", 37124, 37123, hosts))
    }

    @Test fun rejectsLegacyAdbPort5555AndEmptyHost() {
        assertFalse(RemoteAdbTransportEndpointPolicy.accepts("192.168.1.42", 5555, 5555, hosts))
        assertFalse(RemoteAdbTransportEndpointPolicy.accepts("", 37123, 37123, hosts))
    }

    @Test fun rejectsPortsOutsideTheWirelessDebuggingRange() {
        assertFalse(RemoteAdbTransportEndpointPolicy.accepts("192.168.1.42", 0, 0, hosts))
        assertFalse(RemoteAdbTransportEndpointPolicy.accepts("192.168.1.42", 65536, 65536, hosts))
    }
}
