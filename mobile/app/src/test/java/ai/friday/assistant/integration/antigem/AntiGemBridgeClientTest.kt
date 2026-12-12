package ai.friday.assistant.integration.antigem

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class AntiGemBridgeClientTest {
    private val header = "x-ag0123456789ab_9qx"

    @Test fun defaultsToTheStandaloneAntiGemReleasePorts() {
        assertEquals("http://127.0.0.1:1236", AntiGemBridgeClient.DEFAULT_BASE_URL)
        assertEquals("1237", AntiGemBridgeClient.DEFAULT_HUB_PORT)
    }

    @Test fun acceptsOnlyTheAntiGemFramedHeaderShape() {
        assertTrue(AntiGemCredentialStore.isValidFramedHeader(header))
        assertTrue(AntiGemCredentialStore.isValidFramedHeader(header.uppercase()))
        assertFalse(AntiGemCredentialStore.isValidFramedHeader("0123456789ab"))
        assertFalse(AntiGemCredentialStore.isValidFramedHeader("x-agshort_9qx"))
        assertFalse(AntiGemCredentialStore.isValidFramedHeader("x-ag0123456789ab_9qx\nX-Evil: yes"))
    }

    @Test fun restrictsConnectionToThisPhonesLoopbackBridge() {
        assertEquals("http://127.0.0.1:1236",
            AntiGemBridgeClient.normalizeBaseUrl("http://127.0.0.1:1236/"))
        assertTrue(runCatching { AntiGemBridgeClient.normalizeBaseUrl("http://192.168.1.5:1236") }.isFailure)
        assertTrue(runCatching { AntiGemBridgeClient.normalizeBaseUrl("https://127.0.0.1:1236") }.isFailure)
        assertTrue(runCatching { AntiGemBridgeClient.normalizeBaseUrl("http://127.0.0.1:1236/path") }.isFailure)
    }

    @Test fun healthThenAuthenticatedStatusUsesTheFramedHeaderAndDiscardsSecrets() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""{"status":"ok","version":"2.4.0"}"""))
        server.enqueue(MockResponse().setBody(
            """{"status":"ok","uptime":17,"hub":{"active":true,"status":"online","port":"1237","csrf_token":"must-not-escape","logs":["private"]}}"""
        ))
        server.start()
        try {
            val client = AntiGemBridgeClient(
                baseUrl = "http://127.0.0.1:${server.port}",
                framedHeader = header,
                http = OkHttpClient.Builder().readTimeout(2, TimeUnit.SECONDS).build()
            )
            val result = client.verifyConnection()
            assertEquals("2.4.0", result.bridgeVersion)
            assertEquals(17L, result.uptimeSeconds)
            assertTrue(result.hubActive)
            assertEquals("online", result.hubStatus)
            assertEquals("1237", result.hubPort)
            assertEquals(null, server.takeRequest().getHeader(header))
            assertEquals("true", server.takeRequest().getHeader(header))
            assertFalse(result.toString().contains("must-not-escape"))
            assertFalse(result.toString().contains("private"))
        } finally {
            server.shutdown()
        }
    }
}
