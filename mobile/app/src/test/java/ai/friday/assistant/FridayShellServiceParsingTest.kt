package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayShellServiceParsingTest {
    @Test
    fun `window summary omits private text and returns structural evidence only`() {
        val privateXml = """<hierarchy><node text="bank balance 12345" package="com.bank.app"/><node text="private message"/></hierarchy>"""

        val summary = summarizeWindowHierarchy(privateXml)

        assertTrue(summary.contains("status=captured"))
        assertTrue(summary.contains("node_count=2"))
        assertTrue(summary.contains("text_omitted=true"))
        assertFalse(summary.contains("bank balance"))
        assertFalse(summary.contains("12345"))
        assertFalse(summary.contains("private message"))
    }

    @Test
    fun `empty window hierarchy is not reported as captured`() {
        assertTrue(summarizeWindowHierarchy("<hierarchy/>").contains("status=unavailable"))
    }

    @Test
    fun `doze whitelist matches exact package tokens only`() {
        assertTrue(outputContainsExactToken("""system,
ai.friday.assistant
com.android.systemui""", "ai.friday.assistant"))
        assertFalse(outputContainsExactToken("ai.friday.assistant.backup", "ai.friday.assistant"))
        assertFalse(outputContainsExactToken("xai.friday.assistant", "ai.friday.assistant"))
    }
    @Test
    fun `system service probe is fixed allowlisted and reports reachability only`() {
        val observations = SHIZUKU_SYSTEM_SERVICE_ALLOWLIST.associateWith { "missing" }.toMutableMap()
        observations["package"] = "reachable"
        observations["user"] = "unavailable"
        observations["untrusted.service"] = "reachable"

        val snapshot = org.json.JSONObject(buildSystemServiceProbeJson(2000, 35, observations))
        val services = snapshot.getJSONArray("services")
        assertEquals("observed", snapshot.getString("status"))
        assertEquals("binder_reachability_only", snapshot.getString("evidence_scope"))
        assertEquals(12, services.length())
        assertEquals(0, snapshot.getInt("probe_error_count"))

        val states = (0 until services.length()).associate { index ->
            val item = services.getJSONObject(index)
            item.getString("name") to item.getString("state")
        }
        assertEquals("reachable", states["package"])
        assertEquals("unavailable", states["user"])
        assertFalse(states.containsKey("untrusted.service"))
    }

    @Test
    fun `system service probe rejects an untrusted execution uid`() {
        val snapshot = org.json.JSONObject(buildSystemServiceProbeJson(10_000, 35, emptyMap()))
        assertEquals("rejected", snapshot.getString("status"))
        assertEquals("binder_reachability_only", snapshot.getString("evidence_scope"))
    }

    @Test
    fun `installed package inventory accepts only valid package identifiers`() {
        val output = """
            package:com.example.alpha
            package:ai.friday.assistant
            package:com.example.alpha
            package:../not-a-package
            random diagnostic text
            package:com.example.beta
        """.trimIndent()

        assertEquals(
            listOf("ai.friday.assistant", "com.example.alpha", "com.example.beta"),
            parseInstalledPackageList(output)
        )
    }

    @Test
    fun `installed package inventory respects a strict result bound`() {
        val output = (1..20).joinToString("\n") { "package:com.example.app$it" }
        assertEquals(5, parseInstalledPackageList(output, limit = 5).size)
    }

    @Test
    fun `installed package inventory rejects invalid bounds`() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            parseInstalledPackageList("package:com.example.app", limit = 0)
        }
    }

}
