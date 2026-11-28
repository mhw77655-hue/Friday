package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayShellServiceParsingTest {
    @Test
    fun `AppOps parser reads uid modes and strips timing metadata`() {
        val modes = parseAppOpsModes(
            """
            Uid mode: COARSE_LOCATION: ignore
            FINE_LOCATION: deny; rejectTime=+18d22h24m34s647ms ago
            READ_CONTACTS: allow; duration=+2s
            MIUIOP(10000): foreground
            No operations are not parsed
            """.trimIndent()
        )

        assertEquals(
            listOf("COARSE_LOCATION", "FINE_LOCATION", "MIUIOP(10000)", "READ_CONTACTS"),
            modes.map { it.operation }
        )
        assertEquals("ignore", modes.first { it.operation == "COARSE_LOCATION" }.mode)
        assertEquals("deny", modes.first { it.operation == "FINE_LOCATION" }.mode)
        assertEquals("allow", modes.first { it.operation == "READ_CONTACTS" }.mode)
    }

    @Test
    fun `AppOps parser returns an empty bounded list for no operations`() {
        assertTrue(parseAppOpsModes("No operations.").isEmpty())
        val output = (1..300).joinToString("\n") { "OP_$it: allow" }
        assertEquals(256, parseAppOpsModes(output).size)
    }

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
    fun `direct package metadata is bounded deduplicated and system-filtered`() {
        val records = listOf(
            InstalledPackageMetadata("com.example.user", 7L, "7.0", false, true),
            InstalledPackageMetadata("com.android.settings", 12L, "12", true, true),
            InstalledPackageMetadata("com.example.user", 7L, "7.0", false, true),
            InstalledPackageMetadata("../invalid", 1L, "bad", false, true)
        )

        val thirdParty = org.json.JSONObject(
            buildInstalledPackageMetadataJson(2000, 35, false, records, truncated = false)
        )
        assertEquals("verified", thirdParty.getString("status"))
        assertEquals("ipackage_manager_binder", thirdParty.getString("backend"))
        assertEquals("installed_package_metadata", thirdParty.getString("evidence_scope"))
        assertEquals(1, thirdParty.getInt("count"))
        assertEquals("com.example.user", thirdParty.getJSONArray("packages").getString(0))
        assertFalse(thirdParty.getJSONArray("metadata").getJSONObject(0).getBoolean("system_app"))

        val allPackages = org.json.JSONObject(
            buildInstalledPackageMetadataJson(2000, 35, true, records, truncated = false)
        )
        assertEquals(2, allPackages.getInt("count"))
        assertEquals("com.android.settings", allPackages.getJSONArray("packages").getString(0))
    }

    @Test
    fun `direct package metadata caps serialized records and marks truncation`() {
        val records = (1..1_005).map { index ->
            InstalledPackageMetadata("com.example.app$index", index.toLong(), "1", false, true)
        }
        val result = org.json.JSONObject(
            buildInstalledPackageMetadataJson(
                uid = 2000,
                sdk = 35,
                includeSystemApps = false,
                packages = records,
                truncated = false
            )
        )

        assertEquals(1_000, result.getInt("count"))
        assertTrue(result.getBoolean("truncated"))
    }

    @Test
    fun `direct package metadata rejects untrusted execution identity`() {
        val result = org.json.JSONObject(
            buildInstalledPackageMetadataJson(
                uid = 10_000,
                sdk = 35,
                includeSystemApps = true,
                packages = listOf(InstalledPackageMetadata("com.example.app", 1L, "1", false, true)),
                truncated = false
            )
        )
        assertEquals("rejected", result.getString("status"))
        assertEquals(0, result.getInt("count"))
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


    @Test
    fun `AppOps bridge accepts package identifiers and rejects command-like input`() {
        assertTrue(isValidShizukuPackageName("com.example.app"))
        assertTrue(isValidShizukuPackageName("org.example_app.client2"))
        assertFalse(isValidShizukuPackageName("../com.example.app"))
        assertFalse(isValidShizukuPackageName("com.example.app;reboot"))
        assertFalse(isValidShizukuPackageName("com"))
    }
}
