package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbEndpointPolicyTest {
    @Test fun acceptsPrivateIpv4AndIpv6Literals() {
        assertEquals("192.168.1.42", RemoteAdbEndpointPolicy.requireHost("192.168.1.42"))
        assertEquals("fd12:3456::1", RemoteAdbEndpointPolicy.requireHost("fd12:3456::1"))
    }

    @Test fun rejectsHostnamesMalformedAddressesAndOutOfRangeIpv4() {
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requireHost("tablet.local") }
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requireHost("192.168.1.999") }
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requireHost("192.168.1") }
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requireHost("8.8.8.8") }
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requireHost("2001:db8::1") }
    }

    @Test fun validatesPortsAndSixDigitPairingCode() {
        assertEquals(37123, RemoteAdbEndpointPolicy.requirePort(37123))
        assertEquals("123456", RemoteAdbEndpointPolicy.requirePairingCode("123456"))
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requirePort(0) }
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requirePairingCode("12345") }
        assertThrows(IllegalArgumentException::class.java) { RemoteAdbEndpointPolicy.requirePairingCode("12a456") }
    }

    @Test fun rejectsPackageNamesThatCouldAlterShellCommandStructure() {
        assertEquals("com.google.android.apps.docs", RemoteAdbEndpointPolicy.requirePackageName("com.google.android.apps.docs"))
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbEndpointPolicy.requirePackageName("com.example; rm -rf /")
        }
    }
}
