package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbQrPairingPayloadTest {
    @Test
    fun createsAospQrEnvelopeWithCorrelatedServiceAndSecret() {
        val payload = AdbQrPairingPayload.create()
        assertTrue(payload.serviceName.startsWith("studio-"))
        assertEquals(17, payload.serviceName.length)
        assertEquals(10, payload.secret.length)
        val now = System.currentTimeMillis()
        assertTrue(payload.expiresAtEpochMs in (now + 118_000L)..(now + 120_000L))
        assertEquals(
            "WIFI:T:ADB;S:${payload.serviceName};P:${payload.secret};;",
            payload.wifiQrText
        )
        assertTrue(payload.secret.matches(Regex("^\\\\d{10}$")))
    }

    @Test
    fun createsFreshPairingCredentialsForEveryAttempt() {
        val first = AdbQrPairingPayload.create()
        val second = AdbQrPairingPayload.create()
        assertTrue(first.serviceName != second.serviceName)
        assertTrue(first.secret != second.secret)
    }

    @Test
    fun escapesWifiSpecialCharacters() {
        assertEquals("a\\;b\\,c\\:d\\\\e\\\"f", AdbQrPairingPayload.escapeWifiField("a;b,c:d\\e\"f"))
    }
}
