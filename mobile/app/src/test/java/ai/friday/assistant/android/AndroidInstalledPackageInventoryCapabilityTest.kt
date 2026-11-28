package ai.friday.assistant.android

import ai.friday.assistant.cognitive.execution.ActionRequest
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidInstalledPackageInventoryCapabilityTest {
    private fun directSnapshot(
        packages: List<String>,
        uid: Int = 2000,
        includeSystem: Boolean = false
    ): String {
        val names = packages.sorted()
        val metadata = JSONArray()
        names.forEach { name ->
            metadata.put(
                JSONObject()
                    .put("package_name", name)
                    .put("version_code", 1)
                    .put("version_name", "1")
                    .put("system_app", includeSystem && name.startsWith("com.android."))
                    .put("enabled", true)
            )
        }
        return JSONObject()
            .put("schema", 1)
            .put("status", "verified")
            .put("backend", "ipackage_manager_binder")
            .put("evidence_scope", "installed_package_metadata")
            .put("uid", uid)
            .put("sdk", 35)
            .put("count", names.size)
            .put("truncated", false)
            .put("packages", JSONArray(names))
            .put("metadata", metadata)
            .toString()
    }

    private fun request(includeSystem: String? = null) = ActionRequest(
        planId = "plan-1",
        stepId = "step-1",
        action = AndroidInstalledPackageInventoryCapability.OPERATION,
        context = includeSystem?.let { mapOf("arg:include_system_apps" to it) } ?: emptyMap()
    )

    @Test
    fun readsVerifiedDirectPackageManagerInventoryAndRechecksDigest() = runBlocking {
        var calls = 0
        val raw = directSnapshot(listOf("com.example.alpha", "com.example.beta"))
        val capability = AndroidInstalledPackageInventoryCapability(
            directQuery = { calls++; raw },
            commandFallback = { error("fallback must not run for a verified direct result") },
            identityProvider = { "uid=2000;pid=123;started_at=100;instance=test" }
        )
        val result = capability.invoke(request())

        assertTrue(result.success)
        assertEquals("ipackage_manager_binder", result.output["backend"])
        assertEquals("2", result.output["count"])
        assertTrue(result.output["packages_json"]!!.contains("com.example.alpha"))
        assertEquals(result.output["inventory_sha256"], result.evidence["inventory_sha256"])
        assertTrue(capability.verifyPostcondition(request(), result))
        assertEquals(2, calls)
    }

    @Test
    fun rejectsUntrustedUidAndMalformedPackageNames() = runBlocking {
        val untrusted = AndroidInstalledPackageInventoryCapability(
            directQuery = { directSnapshot(listOf("com.example.app"), uid = 10_000) },
            identityProvider = { "uid=2000;pid=123;started_at=100;instance=test" }
        )
        assertFalse(untrusted.invoke(request()).success)

        val malformed = AndroidInstalledPackageInventoryCapability(
            directQuery = { directSnapshot(listOf("../private")) },
            identityProvider = { "uid=2000;pid=123;started_at=100;instance=test" }
        )
        assertFalse(malformed.invoke(request()).success)
    }

    @Test
    fun fallsBackToFixedPackageCommandOnlyForKnownDirectQueryGaps() = runBlocking {
        val fallback = JSONObject()
            .put("status", "verified")
            .put("scope", "third-party-packages")
            .put("count", 1)
            .put("truncated", false)
            .put("packages", JSONArray().put("com.example.app"))
            .toString()
        val capability = AndroidInstalledPackageInventoryCapability(
            directQuery = { """{"status":"unsupported","sdk":35}""" },
            commandFallback = { fallback },
            identityProvider = { "uid=2000;pid=123;started_at=100;instance=test" }
        )
        val result = capability.invoke(request())
        assertTrue(result.success)
        assertEquals("pm_command_fallback", result.output["backend"])
        assertEquals("[]", result.output["metadata_json"])
        assertTrue(capability.verifyPostcondition(request(), result))
    }

    @Test
    fun systemPackagesAreOptInAndArgumentIsStrict() = runBlocking {
        val capability = AndroidInstalledPackageInventoryCapability(
            directQuery = { directSnapshot(listOf("com.android.settings"), includeSystem = true) },
            identityProvider = { "uid=2000;pid=123;started_at=100;instance=test" }
        )
        val result = capability.invoke(request("true"))
        assertTrue(result.success)
        assertEquals("true", result.output["include_system_apps"])

        val invalid = capability.invoke(request("yes"))
        assertFalse(invalid.success)
    }
}
