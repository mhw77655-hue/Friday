package ai.friday.assistant.cloud

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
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
    @Test
    fun mfaCompletesLocalManagementSessionWithoutProvisioningAProviderKey() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "omniroute_mfa_pending=pending-fixture; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":false,"mfaRequired":true}""")
        )
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "auth_token=session-fixture; Path=/; HttpOnly")
                .addHeader("Set-Cookie", "omniroute_mfa_pending=; Max-Age=0; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":true,"method":"totp"}""")
        )
        server.start()
        try {
            val client = OmniRouteManagementClient()
            assertTrue(client.login(server.url("/").toString(), "fixture") is OmniRouteManagementLoginResult.MfaRequired)
            assertTrue(client.completeMfa("123456") is OmniRouteManagementLoginResult.Authenticated)
            assertTrue(client.isAuthenticated())
            assertEquals("/api/auth/login", server.takeRequest().path)
            val verify = server.takeRequest()
            assertEquals("/api/auth/mfa/verify", verify.path)
            assertTrue(verify.getHeader("Cookie").orEmpty().contains("omniroute_mfa_pending=pending-fixture"))
            assertEquals("123456", JSONObject(verify.body.readUtf8()).getString("code"))
            client.clearSession()
            assertFalse(client.isAuthenticated())
            assertEquals(2, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

}
