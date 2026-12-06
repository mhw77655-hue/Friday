package ai.friday.assistant.livecontrol

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayLiveControlStatusTest {
    @Test
    fun classifiesDisconnectCauses() {
        assertEquals(FridayLiveControlStatus.DNS_FAILURE, FridayLiveControlStatus.classify(UnknownHostException("secret.host")))
        assertEquals(FridayLiveControlStatus.TLS_FAILURE, FridayLiveControlStatus.classify(SSLHandshakeException("x")))
        assertEquals(FridayLiveControlStatus.TIMEOUT, FridayLiveControlStatus.classify(SocketTimeoutException()))
        assertEquals(FridayLiveControlStatus.TLS_FAILURE, FridayLiveControlStatus.classify(IOException(SSLHandshakeException("wrapped"))))
        assertEquals(FridayLiveControlStatus.NETWORK_FAILURE, FridayLiveControlStatus.classify(IOException("boom")))
    }

    @Test
    fun mapsServerCloseCodes() {
        assertEquals(FridayLiveControlStatus.REVOKED, FridayLiveControlStatus.fromCloseCode(4001))
        assertEquals(FridayLiveControlStatus.AUTH_REJECTED, FridayLiveControlStatus.fromCloseCode(4003))
        assertEquals(FridayLiveControlStatus.REPLACED, FridayLiveControlStatus.fromCloseCode(4004))
        assertEquals(FridayLiveControlStatus.DISCONNECTED, FridayLiveControlStatus.fromCloseCode(1006))
    }

    @Test
    fun backoffIsBoundedAndGrows() {
        val backoff = FridayLiveControlBackoff(random = { 0.5 })
        val delays = (0..30).map { backoff.delayMs(it) }
        assertTrue(delays.all { it in 500L..60_000L })
        assertTrue(delays[3] > delays[0])
        assertEquals(60_000L, delays.last())
    }
}
