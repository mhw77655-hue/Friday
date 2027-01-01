package ai.friday.assistant.remoteadb

import com.flyfishxu.kadb.Kadb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class RemoteAdbLoopbackForwarderTest {
    @Test
    fun tabletServiceForwarderBindsOnlyToIpv4LoopbackAndSupportsEphemeralPort() {
        val adb = Kadb("127.0.0.1", 1)
        val lease = adb.tcpForwardLoopback(hostPort = 0, targetPort = 20128)
        try {
            assertTrue(lease.localAddress.isLoopbackAddress)
            assertEquals("127.0.0.1", lease.localAddress.hostAddress)
            assertTrue(lease.localPort in 1..65535)
            assertEquals(InetAddress.getByName("127.0.0.1"), lease.localAddress)
        } finally {
            lease.close()
            adb.close()
        }
    }
}
