package ai.friday.assistant

import ai.friday.assistant.voice.accessibilityConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayShellServiceParsingTest {
    @Test
    fun `accessibility activation distinguishes enabled settings from a bound service`() {
        assertEquals("disabled", accessibilityConnectionState(systemEnabled = false, connected = false))
        assertEquals("enabled_but_not_bound", accessibilityConnectionState(systemEnabled = true, connected = false))
        assertEquals("connected", accessibilityConnectionState(systemEnabled = false, connected = true))
        assertEquals("connected", accessibilityConnectionState(systemEnabled = true, connected = true))
    }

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
    fun `virtual display flags are public presentation and never mirror the default display`() {
        val flags = fridayVirtualDisplayFlags(sdk = 34)
        assertTrue((flags and android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC) != 0)
        assertTrue((flags and android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION) != 0)
        assertTrue((flags and android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) != 0)
        assertEquals(0, flags and android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR)
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_SUPPORTS_TOUCH) != 0)
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_ROTATES_WITH_CONTENT) != 0)
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_DESTROY_CONTENT_ON_REMOVAL) != 0)
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_TRUSTED) != 0)
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP) != 0)
        assertEquals(0, flags and VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED) // Preserve the physical device lock state.
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_TOUCH_FEEDBACK_DISABLED) != 0)
        assertTrue((flags and VIRTUAL_DISPLAY_FLAG_OWN_FOCUS) != 0)
        assertEquals(0, flags and VIRTUAL_DISPLAY_FLAG_DEVICE_DISPLAY_GROUP) // Keep the virtual display isolated.

        val api30 = fridayVirtualDisplayFlags(sdk = 30, trusted = true)
        assertEquals(0, api30 and VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP)
        assertEquals(0, api30 and VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED)
        assertEquals(0, api30 and VIRTUAL_DISPLAY_FLAG_DEVICE_DISPLAY_GROUP)
        assertEquals(0, api30 and VIRTUAL_DISPLAY_FLAG_OWN_FOCUS)
        assertTrue((api30 and VIRTUAL_DISPLAY_FLAG_TRUSTED) != 0)

        val untrusted = fridayVirtualDisplayFlags(sdk = 34, trusted = false)
        assertEquals(0, untrusted and VIRTUAL_DISPLAY_FLAG_TRUSTED)
        val api35 = fridayVirtualDisplayFlags(sdk = 35)
        assertTrue((api35 and VIRTUAL_DISPLAY_FLAG_STEAL_TOP_FOCUS_DISABLED) != 0)
        assertEquals(0, api35 and VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED)
        assertEquals(0, api35 and VIRTUAL_DISPLAY_FLAG_DEVICE_DISPLAY_GROUP)
        assertFalse(supportsPerDisplayWakeLock(30))
        assertTrue(supportsPerDisplayWakeLock(31))
        assertTrue(supportsPerDisplayWakeLock(34))
    }

    @Test
    fun `stale helper cleanup targets only other Friday shell service processes`() {
        val output = """
            USER PID PPID VSZ RSS WCHAN ADDR S NAME
            shell 21959 1 1000 80000 0 0 S ai.friday.assistant:device-capability
            shell 22000 1 1000 80000 0 0 S ai.friday.assistant
            shell 22001 1 1000 80000 0 0 S com.example.other
            u0_a100 22002 1 1000 80000 0 0 S ai.friday.assistant:device-capability
        """.trimIndent()
        assertEquals(listOf(21959), parseOrphanedFridayHelperPids(output, currentPid = 21958))
        assertEquals(emptyList<Int>(), parseOrphanedFridayHelperPids(output, currentPid = 21959))
    }

    @Test
    fun `Shizuku UserService destroy transaction matches the platform contract`() {
        assertEquals(16777115, IFridayShellService.Stub.SHIZUKU_DESTROY_TRANSACTION)
    }

    @Test
    fun `accessibility service merge preserves existing services and is idempotent`() {
        val friday = "ai.friday.assistant/ai.friday.assistant.voice.FridayAccessibilityService"
        val existing = "com.example.one/.OneService:com.example.two/com.example.two.TwoService"
        val merged = mergeEnabledAccessibilityServices(existing, friday)
        assertTrue(accessibilityServiceListContains(merged, friday))
        assertTrue(merged.contains("com.example.one/.OneService"))
        assertTrue(merged.contains("com.example.two/com.example.two.TwoService"))
        assertEquals(merged, mergeEnabledAccessibilityServices(merged, friday))
    }

    @Test
    fun `accessibility activation asks before reactivating existing services`() {
        assertTrue(shouldRequireExistingAccessibilityConsent("0", 1, false))
        assertFalse(shouldRequireExistingAccessibilityConsent("1", 1, false))
        assertFalse(shouldRequireExistingAccessibilityConsent("0", 0, false))
        assertFalse(shouldRequireExistingAccessibilityConsent("0", 1, true))
    }

    @Test
    fun `other accessibility service count excludes Friday and deduplicates entries`() {
        val friday = "ai.friday.assistant/ai.friday.assistant.voice.FridayAccessibilityService"
        val existing = "com.example.one/.OneService:com.example.one/.OneService:$friday"
        assertEquals(1, countOtherEnabledAccessibilityServices(existing, friday))
        assertEquals(0, countOtherEnabledAccessibilityServices(friday, friday))
        assertEquals(0, countOtherEnabledAccessibilityServices(null, friday))
    }

    @Test
    fun `accessibility service merge handles null and empty settings safely`() {
        val friday = "ai.friday.assistant/ai.friday.assistant.voice.FridayAccessibilityService"
        assertEquals(friday, mergeEnabledAccessibilityServices(null, friday))
        assertEquals(friday, mergeEnabledAccessibilityServices("null", friday))
        assertEquals(friday, mergeEnabledAccessibilityServices("", friday))
    }

    @Test
    fun \`accessibility refresh removes only Friday and preserves every other enabled service\`() {
        val friday = "ai.friday.assistant/ai.friday.assistant.voice.FridayAccessibilityService"
        val other = "com.example.one/.OneService:com.example.two/com.example.two.TwoService"
        assertEquals(other, removeEnabledAccessibilityService("$other:$friday:$friday", friday))
        assertEquals("", removeEnabledAccessibilityService(friday, friday))
        assertEquals(other, removeEnabledAccessibilityService(other, friday))
    }

    @Test
    fun `accessibility component validation rejects arbitrary settings payloads`() {
        val invalid = "ai.friday.assistant/Friday;settings put secure accessibility_enabled 0"
        assertFalse(runCatching { mergeEnabledAccessibilityServices("", invalid) }.isSuccess)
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
            buildInstalledPackageMetadataJson(
                uid = 2000,
                sdk = 35,
                includeSystemApps = true,
                packages = records + InstalledPackageMetadata(
                    packageName = "com.android.updated",
                    versionCode = 14L,
                    versionName = "14",
                    systemApp = true,
                    enabled = true,
                    updatedSystemApp = true,
                    uid = 10_014,
                    targetSdkVersion = 35,
                    firstInstallTime = 100L,
                    lastUpdateTime = 200L,
                    requestedPermissionCount = 9,
                    grantedPermissionCount = 4,
                    activityCount = 2,
                    serviceCount = 3,
                    receiverCount = 1,
                    providerCount = 1
                ),
                truncated = false
            )
        )
        assertEquals(3, allPackages.getInt("count"))
        assertEquals("com.android.settings", allPackages.getJSONArray("packages").getString(0))
        val updated = (0 until allPackages.getJSONArray("metadata").length())
            .map { allPackages.getJSONArray("metadata").getJSONObject(it) }
            .first { it.getString("package_name") == "com.android.updated" }
        assertEquals("updated_system", updated.getString("classification"))
        assertEquals(35, updated.getInt("target_sdk"))
        assertEquals(9, updated.getInt("requested_permission_count"))
        assertEquals(4, updated.getInt("granted_permission_count"))
        assertEquals(3, updated.getInt("services_count"))
        assertEquals(2, updated.getInt("activities_count"))
        assertEquals(1, updated.getInt("receivers_count"))
        assertEquals(1, updated.getInt("providers_count"))
        assertEquals(100L, updated.getLong("first_install_time"))
        assertEquals(200L, updated.getLong("last_update_time"))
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
