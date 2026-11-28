package ai.friday.assistant.android

import ai.friday.assistant.cognitive.execution.ActionRequest
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidSystemServiceProbeCapabilityTest {
    private val names = listOf(
        "package", "activity", "user", "appops", "deviceidle", "power",
        "window", "audio", "connectivity", "batterystats", "thermalservice", "display"
    )

    private fun snapshot(uid: Int = 2000, invalidName: Boolean = false): String {
        val services = JSONArray()
        names.forEachIndexed { index, name ->
            services.put(
                JSONObject()
                    .put("name", if (invalidName && index == 0) "untrusted.service" else name)
                    .put("state", if (index == 3) "probe_error" else "reachable")
            )
        }
        return JSONObject()
            .put("schema", 1)
            .put("status", "partial")
            .put("evidence_scope", "binder_reachability_only")
            .put("uid", uid)
            .put("sdk", 35)
            .put("service_count", services.length())
            .put("probe_error_count", 1)
            .put("services", services)
            .toString()
    }

    private fun request() = ActionRequest("plan", "step", AndroidSystemServiceProbeCapability.OPERATION)

    @Test
    fun exposesAllowlistedBinderReachabilityAndRechecksIt() = runBlocking {
        var calls = 0
        val capability = AndroidSystemServiceProbeCapability {
            calls++
            snapshot()
        }
        val result = capability.invoke(request())
        assertTrue(result.success)
        assertEquals("binder_reachability_only", result.evidence["evidence_scope"])
        assertTrue(capability.verifyPostcondition(request(), result))
        assertEquals(2, calls)
    }

    @Test
    fun rejectsUntrustedIdentityAndUnknownServiceNames() = runBlocking {
        val untrusted = AndroidSystemServiceProbeCapability { snapshot(uid = 10_000) }
        assertFalse(untrusted.invoke(request()).success)
        val unknown = AndroidSystemServiceProbeCapability { snapshot(invalidName = true) }
        assertFalse(unknown.invoke(request()).success)
    }
}
