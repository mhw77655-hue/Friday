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
    fun `provisions a non-management inference key through the authenticated session`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "auth_token=owner-session; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":true}""")
        )
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "csrf_token=csrf-cookie; Path=/")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"csrf-value","expiresAt":"2099-01-01T00:00:00.000Z"}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"id":"key-123","key":"sk-friday-inference-key-1234567890","name":"Friday Android Builder","modelAccessMode":"restricted","allowedModels":["auto/subscription"],"noLog":true}""")
        )
        server.start()
        try {
            val client = OmniRouteManagementClient()
            assertTrue(client.login(server.url("/").toString(), "owner-password") is OmniRouteManagementLoginResult.Authenticated)
            val created = client.createBuilderInferenceKey().getOrThrow()
            assertEquals("key-123", created.id)
            assertEquals("sk-friday-inference-key-1234567890", created.secret)

            val login = server.takeRequest()
            assertEquals("/api/auth/login", login.path)
            assertTrue(login.body.readUtf8().contains("owner-password"))

            val csrf = server.takeRequest()
            assertEquals("/api/auth/csrf", csrf.path)
            assertTrue(csrf.getHeader("Cookie").orEmpty().contains("auth_token=owner-session"))

            val create = server.takeRequest()
            assertEquals("/api/keys", create.path)
            assertEquals("csrf-value", create.getHeader("x-omniroute-csrf"))
            assertTrue(create.getHeader("Cookie").orEmpty().contains("auth_token=owner-session"))
            val body = JSONObject(create.body.readUtf8())
            assertEquals("Friday Android Builder", body.getString("name"))
            assertEquals("restricted", body.getString("modelAccessMode"))
            assertEquals(1, body.getJSONArray("allowedModels").length())
            assertEquals("auto/subscription", body.getJSONArray("allowedModels").getString(0))
            assertTrue(body.getBoolean("noLog"))
            assertEquals(0, body.getJSONArray("scopes").length())

            val cookies = client.webViewCookies()
            assertTrue(cookies.any { it.startsWith("auth_token=owner-session") && it.contains("HttpOnly") })
            client.clearSession()
            assertTrue(client.webViewCookies().isEmpty())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `unexpected permissive key policy is rejected and revoked before secret can be used`() {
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
                .setBody("""{"token":"csrf-create"}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"id":"key-unsafe","key":"sk-friday-inference-key-1234567890","modelAccessMode":"all","allowedModels":[],"noLog":false}""")
        )
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"csrf-revoke"}""")
        )
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val client = OmniRouteManagementClient()
            assertTrue(client.login(server.url("/").toString(), "owner-password") is OmniRouteManagementLoginResult.Authenticated)
            val result = client.createBuilderInferenceKey()
            assertFalse("a permissive or logging-enabled key must never be returned", result.isSuccess)

            assertEquals("/api/auth/login", server.takeRequest().path)
            assertEquals("/api/auth/csrf", server.takeRequest().path)
            assertEquals("/api/keys", server.takeRequest().path)
            assertEquals("/api/auth/csrf", server.takeRequest().path)
            val revoke = server.takeRequest()
            assertEquals("DELETE", revoke.method)
            assertEquals("/api/keys/key-unsafe", revoke.path)
            assertEquals("csrf-revoke", revoke.getHeader("x-omniroute-csrf"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `unverified key policy is never returned when emergency revocation fails`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "auth_token=owner-session; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":true}""")
        )
        server.enqueue(MockResponse().setBody("""{"token":"csrf-create"}"""))
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody("""{"id":"key-unsafe-2","key":"sk-friday-inference-key-secret-1234567890","modelAccessMode":"all","allowedModels":[],"noLog":false}""")
        )
        server.enqueue(MockResponse().setBody("""{"token":"csrf-revoke"}"""))
        server.enqueue(MockResponse().setResponseCode(403))
        server.start()
        try {
            val client = OmniRouteManagementClient()
            assertTrue(client.login(server.url("/").toString(), "owner-password") is OmniRouteManagementLoginResult.Authenticated)
            val failure = client.createBuilderInferenceKey().exceptionOrNull()
            assertTrue("unsafe key policy must fail closed", failure != null)
            assertTrue(
                "owner must be told that the unexpected key needs manual revocation",
                failure?.message.orEmpty().contains("revoke the unexpected key")
            )
            assertFalse(
                "the one-time secret must not appear in the failure message",
                failure?.message.orEmpty().contains("sk-friday-inference-key-secret-1234567890")
            )
            assertEquals("/api/auth/login", server.takeRequest().path)
            assertEquals("/api/auth/csrf", server.takeRequest().path)
            assertEquals("/api/keys", server.takeRequest().path)
            assertEquals("/api/auth/csrf", server.takeRequest().path)
            val revoke = server.takeRequest()
            assertEquals("DELETE", revoke.method)
            assertEquals("/api/keys/key-unsafe-2", revoke.path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `mfa is completed before inference key provisioning`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "omniroute_mfa_pending=pending-session; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":false,"mfaRequired":true}""")
        )
        server.enqueue(
            MockResponse()
                .addHeader("Set-Cookie", "auth_token=owner-session; Path=/; HttpOnly")
                .addHeader("Set-Cookie", "omniroute_mfa_pending=; Max-Age=0; Path=/; HttpOnly")
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":true,"method":"totp"}""")
        )
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"csrf-value"}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"id":"key-456","key":"sk-friday-inference-key-0987654321","modelAccessMode":"restricted","allowedModels":["auto/subscription"],"noLog":true}""")
        )
        server.start()
        try {
            val client = OmniRouteManagementClient()
            assertTrue(client.login(server.url("/").toString(), "owner-password") is OmniRouteManagementLoginResult.MfaRequired)
            val mfa = client.completeMfa("123456")
            assertTrue(mfa is OmniRouteManagementLoginResult.Authenticated)
            assertEquals("key-456", client.createBuilderInferenceKey().getOrThrow().id)
            assertFalse(client.webViewCookies().any { it.startsWith("omniroute_mfa_pending=") })

            assertEquals("/api/auth/login", server.takeRequest().path)
            val verify = server.takeRequest()
            assertEquals("/api/auth/mfa/verify", verify.path)
            assertTrue(verify.getHeader("Cookie").orEmpty().contains("omniroute_mfa_pending=pending-session"))
            assertEquals("123456", JSONObject(verify.body.readUtf8()).getString("code"))
            assertEquals("/api/auth/csrf", server.takeRequest().path)
            assertEquals("/api/keys", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `revokes the generated inference key through the authenticated management session`() {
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
    fun `rejected password never reaches key creation`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"Invalid password"}""")
        )
        server.start()
        try {
            val client = OmniRouteManagementClient()
            val result = client.login(server.url("/").toString(), "wrong-password")
            assertTrue(result is OmniRouteManagementLoginResult.Failed)
            assertFalse(client.createBuilderInferenceKey().isSuccess)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
