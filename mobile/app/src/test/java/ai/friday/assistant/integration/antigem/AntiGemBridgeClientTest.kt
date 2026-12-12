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

    @Test fun fetchesOnDemandReportWithoutLogsAndKeepsOnlyRedactedMetadata() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{
              "success":true,
              "report_version":1,
              "bridge":{"version":"2.0.9-beta.4","os":"android","arch":"aarch64","uptime_s":44,"agents_off":false,"hub_enabled":true,"home":"/secret/home"},
              "system":{"memtotal_mb":4096,"memavailable_mb":1024,"home_disk_free_mb":2000},
              "ports":{"bridge":{"open":true,"ms":3},"hub":{"open":true,"ms":4}},
              "hub":{"running":true,"status":"online","last_error":"private-error","crash_lines":["private-log"],"agy_bin":"/secret/agy"},
              "processes":[{"args":"token=private"}],
              "log":["private-log"]
            }"""
        ))
        server.start()
        try {
            val client = AntiGemBridgeClient(
                baseUrl = "http://127.0.0.1:" + server.port,
                framedHeader = header,
                http = OkHttpClient.Builder().readTimeout(2, TimeUnit.SECONDS).build()
            )
            val report = client.fetchDiagnosticReport()
            val request = server.takeRequest()
            assertEquals("/api/debug/report?log=0", request.path)
            assertEquals("true", request.getHeader(header))
            assertEquals("2.0.9-beta.4", report.bridgeVersion)
            assertEquals(1024L, report.availableMemoryMb)
            assertTrue(report.bridgePortOpen == true)
            val safe = report.toBuilderEvidence()
            assertFalse(safe.contains("secret"))
            assertFalse(safe.contains("private"))
            assertFalse(safe.contains("processes"))
            assertFalse(safe.contains("agy_bin"))
        } finally {
            server.shutdown()
        }
    }
}
