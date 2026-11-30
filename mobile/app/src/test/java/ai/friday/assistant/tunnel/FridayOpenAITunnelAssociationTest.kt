package ai.friday.assistant.tunnel

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayOpenAITunnelAssociationTest {
    @Test
    fun addsPersonalOrganizationAndWorkspaceWithoutDroppingExistingAssociations() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody(
                """{"id":"tunnel_0123456789abcdef0123456789abcdef","organization_ids":["org-existing00000000"],"workspace_ids":["ws-existing000000"]}"""
            ))
            server.enqueue(MockResponse().setBody("""{"updated":true}"""))
            server.enqueue(MockResponse().setBody(
                """{"id":"tunnel_0123456789abcdef0123456789abcdef","organization_ids":["org-existing00000000","org-WBHny2fx55kAfLt1W8tnt5Aw"],"workspace_ids":["ws-existing000000","ws_personal_0123456789"]}"""
            ))

            val result = FridayOpenAITunnelAssociation.ensureAssociatedAt(
                server.url("/").toString(),
                "tunnel_0123456789abcdef0123456789abcdef",
                "org-WBHny2fx55kAfLt1W8tnt5Aw",
                "ws_personal_0123456789",
                "sk-admin-test-key-0123456789"
            )

            assertTrue(result.changed)
            assertEquals(
                listOf("org-existing00000000", "org-WBHny2fx55kAfLt1W8tnt5Aw"),
                result.organizationIds
            )
            assertEquals(
                listOf("ws-existing000000", "ws_personal_0123456789"),
                result.workspaceIds
            )

            val get = server.takeRequest()
            assertEquals("GET", get.method)
            assertEquals("Bearer sk-admin-test-key-0123456789", get.getHeader("Authorization"))
            assertEquals("org-WBHny2fx55kAfLt1W8tnt5Aw", get.getHeader("OpenAI-Organization"))

            val update = server.takeRequest()
            assertEquals("POST", update.method)
            val body = JSONObject(update.body.readUtf8())
            assertEquals(
                listOf("org-existing00000000", "org-WBHny2fx55kAfLt1W8tnt5Aw"),
                body.getJSONArray("organization_ids").toString().let {
                    (0 until body.getJSONArray("organization_ids").length()).map { index ->
                        body.getJSONArray("organization_ids").getString(index)
                    }
                }
            )
            assertEquals(
                listOf("ws-existing000000", "ws_personal_0123456789"),
                (0 until body.getJSONArray("workspace_ids").length()).map { index ->
                    body.getJSONArray("workspace_ids").getString(index)
                }
            )
            assertEquals("GET", server.takeRequest().method)
            assertEquals(0, server.requestCount - 3)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun doesNotMutateTunnelWhenBothAssociationsAlreadyExist() {
        val server = MockWebServer()
        server.start()
        try {
            val payload = """{"organization_ids":["org-WBHny2fx55kAfLt1W8tnt5Aw"],"workspace_ids":["ws_personal_0123456789"]}"""
            server.enqueue(MockResponse().setBody(payload))
            server.enqueue(MockResponse().setBody(payload))

            val result = FridayOpenAITunnelAssociation.ensureAssociatedAt(
                server.url("/").toString(),
                "tunnel_0123456789abcdef0123456789abcdef",
                "org-WBHny2fx55kAfLt1W8tnt5Aw",
                "ws_personal_0123456789",
                "sk-admin-test-key-0123456789"
            )

            assertFalse(result.changed)
            assertEquals(2, server.requestCount)
            assertEquals("GET", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }
}
