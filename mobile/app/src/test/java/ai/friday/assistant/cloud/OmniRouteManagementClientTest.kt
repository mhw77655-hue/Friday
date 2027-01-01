package ai.friday.assistant.cloud

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmniRouteManagementClientTest {
    @Test
    fun `revokes a legacy inference key through the local management session`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "auth_token=owner-session; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":true}""")
        )
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"csrf-value"}""")
        )
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val client = OmniRouteManagementClient()
            assertTrue(client.login(server.url("/").toString(), "owner-password") is OmniRouteManagementLoginResult.Authenticated)
            assertTrue(client.isAuthenticated())
            assertTrue(client.revokeBuilderInferenceKey("key-123"))
            assertEquals("/api/auth/login", server.takeRequest().path)
            assertEquals("/api/auth/csrf", server.takeRequest().path)
            val delete = server.takeRequest()
            assertEquals("DELETE", delete.method)
            assertEquals("/api/keys/key-123", delete.path)
            assertEquals("csrf-value", delete.getHeader("x-omniroute-csrf"))
            assertTrue(delete.getHeader("Cookie").orEmpty().contains("auth_token=owner-session"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rejectsNonLoopbackManagementEndpointBeforeNetworkAccess() {
        val server = MockWebServer()
        server.start()
        try {
            val result = OmniRouteManagementClient().login("https://192.0.2.1", "fixture")
            assertTrue(result is OmniRouteManagementLoginResult.Failed)
            assertFalse(OmniRouteManagementClient().isAuthenticated())
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
