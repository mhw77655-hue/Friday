package ai.friday.assistant.android

import ai.friday.assistant.cognitive.execution.ActionRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidInstalledPackageInventoryCapabilityTest {
    private fun snapshot(packages: List<String>, uid: Int = 2000, includeSystem: Boolean = false): String {
        val metadata = packages.joinToString(",") { name ->
            """{"package_name":"$name","version_code":1,"version_name":"1","system_app":false,"enabled":true}"""
        }
        return """{"schema":1,"status":"verified","backend":"ipackage_manager_binder","evidence_scope":"installed_package_metadata","uid":$uid,"sdk":35,"include_system_apps":$includeSystem,"count":${packages.size},"truncated":false,"packages":[${packages.joinToString(",") { "\"$it\"" }}],"metadata":[$metadata]}"""
    }

    private fun request(includeSystem: String? = null) = ActionRequest(
        planId = "plan-1",
        stepId = "step-1",
        action = AndroidInstalledPackageInventoryCapability.OPERATION,
        context = includeSystem?.let { mapOf("arg:include_system_apps" to it) } ?: emptyMap()
    )

    @Test
    fun readsVerifiedInventoryThroughTheTypedProvider() = runBlocking {
        val capability = AndroidInstalledPackageInventoryCapability { includeSystem ->
            assertFalse(includeSystem)
            snapshot(listOf("com.example.alpha", "com.example.beta"))
        }
        val result = capability.invoke(request())

        assertTrue(result.success)
        assertEquals("2", result.output["count"])
        assertTrue(result.output["packages_json"]!!.contains("com.example.alpha"))
        assertEquals("ipackage_manager_binder", result.evidence["backend"])
        assertTrue(capability.verifyPostcondition(request(), result))
    }

    @Test
    fun rejectsUntrustedUidAndMalformedPackageNames() = runBlocking {
        val untrusted = AndroidInstalledPackageInventoryCapability { snapshot(listOf("com.example.app"), uid = 10_000) }
        assertFalse(untrusted.invoke(request()).success)

        val malformed = AndroidInstalledPackageInventoryCapability { snapshot(listOf("../private")) }
        assertFalse(malformed.invoke(request()).success)
    }

    @Test
    fun systemPackagesAreOptInAndVerifiedAgain() = runBlocking {
        var calls = 0
        val capability = AndroidInstalledPackageInventoryCapability { includeSystem ->
            calls++
            if (includeSystem) {
                """{"status":"verified","backend":"ipackage_manager_binder","evidence_scope":"installed_package_metadata","uid":2000,"sdk":35,"include_system_apps":true,"count":1,"truncated":false,"packages":["com.android.settings"],"metadata":[{"package_name":"com.android.settings","version_code":1,"version_name":"1","system_app":true,"enabled":true}]}"""
            } else snapshot(listOf("com.example.app"))
        }
        val req = request("true")
        val result = capability.invoke(req)

        assertTrue(result.success)
        assertTrue(capability.verifyPostcondition(req, result))
        assertEquals(2, calls)
        assertEquals("true", result.output["include_system_apps"])
    }

    @Test
    fun rejectsChangedInventoryDuringIndependentVerification() = runBlocking {
        var calls = 0
        val capability = AndroidInstalledPackageInventoryCapability {
            calls++
            if (calls == 1) snapshot(listOf("com.example.before"))
            else snapshot(listOf("com.example.after"))
        }
        val req = request()
        val result = capability.invoke(req)
        assertTrue(result.success)
        assertFalse(capability.verifyPostcondition(req, result))
    }
}
