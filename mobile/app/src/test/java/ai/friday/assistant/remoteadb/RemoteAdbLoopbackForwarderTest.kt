package ai.friday.assistant.remoteadb

import com.flyfishxu.kadb.Kadb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbLoopbackForwarderTest {
    @Test
    fun tabletServiceForwarderBindsOnlyToIpv4LoopbackAndSupportsEphemeralPort() {
        val adb = Kadb("127.0.0.1", 1)
        val lease = adb.tcpForwardLoopback(hostPort = 0, targetPort = 20128)
        try {
            assertEquals("127.0.0.1", lease.localAddress.hostAddress)
            assertTrue(lease.localAddress.isLoopbackAddress)
            assertTrue(lease.localPort in 1..65535)
        } finally {
            lease.close()
            adb.close()
        }
    }

    @Test
    fun loopbackForwardRejectsInvalidDevicePortBeforeOpeningListener() {
        val adb = Kadb("127.0.0.1", 1)
        try {
            val failure = runCatching {
                adb.tcpForwardLoopback(hostPort = 0, targetPort = 0)
            }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
        } finally {
            adb.close()
        }
    }
}
