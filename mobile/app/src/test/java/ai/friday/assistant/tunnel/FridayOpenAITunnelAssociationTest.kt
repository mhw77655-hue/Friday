package ai.friday.assistant.tunnel

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayOpenAITunnelAssociationTest {
    private val tunnelId = "tunnel_0123456789abcdef0123456789abcdef"
    private val organizationId = "org-WBHny2fx55kAfLt1W8tnt5Aw"
    private val workspaceId = "ws_personal_0123456789"
    private val runtimeKey = "sk-runtime-test-key-0123456789"
    private val adminKey = "sk-admin-test-key-0123456789"

    @Test
    fun alreadyAssociatedNeedsOnlyRuntimeKeyAndDoesNotMutateTunnel() {
        val server = MockWebServer()
        server.start()
        try {
            val payload = """{"organization_ids":["$organizationId"],"workspace_ids":["$workspaceId"]}"""
            server.enqueue(MockResponse().setBody(payload))
            server.enqueue(MockResponse().setBody(payload))
            val result = FridayOpenAITunnelAssociation.ensureAssociatedAt(
                localUrl(server), tunnelId, organizationId, workspaceId, runtimeKey, ""
            )
            assertFalse(result.changed)
            assertEquals(2, server.requestCount)
            repeat(2) {
                val request = server.takeRequest()
                assertEquals("GET", request.method)
                assertEquals("Bearer $runtimeKey", request.getHeader("Authorization"))
            }
        } finally { server.shutdown() }
    }

    @Test
    fun infersTheOnlyExistingWorkspaceWithoutAskingForWorkspaceIdOrAdminKey() {
        val server = MockWebServer()
        server.start()
        try {
            val payload = """{"organization_ids":["$organizationId"],"workspace_ids":["$workspaceId"]}"""
            server.enqueue(MockResponse().setBody(payload))
            server.enqueue(MockResponse().setBody(payload))
            val result = FridayOpenAITunnelAssociation.ensureAssociatedAt(
                localUrl(server), tunnelId, organizationId, "", runtimeKey, ""
            )
            assertFalse(result.changed)
            assertEquals(listOf(workspaceId), result.workspaceIds)
            assertEquals(2, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test
    fun missingAssociationUsesAdminOnlyForUpdateAndRuntimeKeyForVerification() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"organization_ids":["$organizationId"],"workspace_ids":[]}"""))
            server.enqueue(MockResponse().setBody("""{"updated":true}"""))
            server.enqueue(MockResponse().setBody("""{"organization_ids":["$organizationId"],"workspace_ids":["$workspaceId"]}"""))
            val result = FridayOpenAITunnelAssociation.ensureAssociatedAt(
                localUrl(server), tunnelId, organizationId, workspaceId, runtimeKey, adminKey
            )
            assertTrue(result.changed)
            val get = server.takeRequest()
            assertEquals("GET", get.method)
            assertEquals("Bearer $runtimeKey", get.getHeader("Authorization"))
            val update = server.takeRequest()
            assertEquals("POST", update.method)
            assertEquals("Bearer $adminKey", update.getHeader("Authorization"))
            val body = JSONObject(update.body.readUtf8())
            assertEquals(listOf(organizationId), listOf(body.getJSONArray("organization_ids").getString(0)))
            assertEquals(workspaceId, body.getJSONArray("workspace_ids").getString(0))
            val verify = server.takeRequest()
            assertEquals("GET", verify.method)
            assertEquals("Bearer $runtimeKey", verify.getHeader("Authorization"))
        } finally { server.shutdown() }
    }

    @Test
    fun missingAssociationWithoutAdminKeyExplainsWhyItIsNeeded() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"organization_ids":["$organizationId"],"workspace_ids":[]}"""))
            try {
                FridayOpenAITunnelAssociation.ensureAssociatedAt(
                    localUrl(server), tunnelId, organizationId, workspaceId, runtimeKey, ""
                )
                throw AssertionError("Expected admin authorization requirement.")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().contains("association change"))
            }
            assertEquals(1, server.requestCount)
        } finally { server.shutdown() }
    }

    private fun localUrl(server: MockWebServer) =
        server.url("/").newBuilder().host("127.0.0.1").build().toString()
}
