package ai.friday.assistant.remoteadb

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.net.InetAddress

class RemoteTabletOmniRouteClientTest {
    private class TestEndpoint(override val baseUrl: String) : RemoteTabletOmniRouteEndpoint

    @Test
    fun listsModelsWithTabletOnlyBearerKeyOverLoopback() = runBlocking {
        val server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody("""{"data":[{"id":"tablet-model-a"},{"id":"tablet-model-b"}]}""")
            )
            val client = RemoteTabletOmniRouteClient()
            val key = "tablet-omniroute-test-key-123456"
            val models = client.listModels(
                TestEndpoint("http://127.0.0.1:${server.port}"),
                key
            )

            assertEquals(listOf("tablet-model-a", "tablet-model-b"), models)
            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/v1/models", request.path)
            assertEquals("Bearer $key", request.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rejectsTabletCredentialOnAnyNonLoopbackEndpoint() = runBlocking {
        val client = RemoteTabletOmniRouteClient()
        try {
            client.listModels(TestEndpoint("http://192.0.2.10:20128"), "tablet-omniroute-test-key-123456")
            fail("A tablet API key must never be sent to a LAN or public host.")
        } catch (expected: IllegalArgumentException) {
            assertEquals("remote_tablet_omniroute_endpoint_must_be_phone_loopback", expected.message)
        }
    }

    @Test
    fun rejectsUnauthorizedTabletModelListing() = runBlocking {
        val server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        try {
            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"unauthorized"}"""))
            val client = RemoteTabletOmniRouteClient()
            try {
                client.listModels(
                    TestEndpoint("http://127.0.0.1:${server.port}"),
                    "tablet-omniroute-test-key-123456"
                )
                fail("Unauthenticated tablet OmniRoute must fail closed.")
            } catch (expected: SecurityException) {
                assertEquals("remote_tablet_omniroute_auth_rejected_http_401", expected.message)
            }
        } finally {
            server.shutdown()
        }
    }
}
