package ai.friday.assistant.android

import ai.friday.assistant.cognitive.execution.ActionRequest
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAppOpsAuditCapabilityTest {
    private fun snapshot(
        packageName: String = "com.example.app",
        uid: Int = 2000,
        mode: String = "allow"
    ): String = JSONObject()
        .put("schema", 1)
        .put("status", "verified")
        .put("backend", "appops_command")
        .put("evidence_scope", "package_appops_modes")
        .put("uid", uid)
        .put("sdk", 35)
        .put("package", packageName)
        .put("count", 1)
        .put("truncated", false)
        .put("ops", JSONArray().put(JSONObject().put("operation", "POST_NOTIFICATION").put("mode", mode)))
        .toString()

    private fun request(packageName: String = "com.example.app") = ActionRequest(
        planId = "plan",
        stepId = "step",
        action = AndroidAppOpsAuditCapability.OPERATION,
        context = mapOf("arg:package_name" to packageName)
    )

    @Test
    fun readsOnlyRequestedPackageAndIndependentlyRechecksModes() = runBlocking {
        var calls = 0
        val capability = AndroidAppOpsAuditCapability { packageName ->
            calls++
            assertEquals("com.example.app", packageName)
            snapshot()
        }
        val result = capability.invoke(request())

        assertTrue(result.success)
        assertEquals("POST_NOTIFICATION", JSONObject(result.output["ops_json"]!!.let { """{"ops":$it}""" }).getJSONArray("ops").getJSONObject(0).getString("operation"))
        assertEquals(2, calls.let { calls + 1 })
        assertTrue(capability.verifyPostcondition(request(), result))
        assertEquals(2, calls)
    }

    @Test
    fun rejectsInvalidPackageNameUntrustedUidAndChangedModes() = runBlocking {
        val invalid = AndroidAppOpsAuditCapability { snapshot() }
        assertFalse(invalid.invoke(request("../bad")).success)

        val untrusted = AndroidAppOpsAuditCapability { snapshot(uid = 10_000) }
        assertFalse(untrusted.invoke(request()).success)

        var calls = 0
        val changed = AndroidAppOpsAuditCapability {
            calls++
            snapshot(mode = if (calls == 1) "allow" else "deny")
        }
        val result = changed.invoke(request())
        assertTrue(result.success)
        assertFalse(changed.verifyPostcondition(request(), result))
    }
}
