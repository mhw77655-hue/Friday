package ai.friday.assistant.android

import ai.friday.assistant.cognitive.execution.ActionRequest
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidDeviceHealthSnapshotCapabilityTest {
    private fun snapshot(uid: Int = 2000, capturedAt: Long = 1_000L, meminfo: String = "MemTotal: 8000000 kB") =
        JSONObject()
            .put("schema", 1)
            .put("uid", uid)
            .put("sdk", "35")
            .put("capturedAt", capturedAt)
            .put("meminfo", meminfo)
            .put("memoryPressure", "some avg10=0.10")
            .put("vmstat", "oom_kill 0")
            .put("memoryProcesses", "Total PSS by process")
            .put("dataFilesystem", "/data 1000 500 500")
            .put("battery", "level: 90")
            .toString()

    private fun request() = ActionRequest("plan", "step", AndroidDeviceHealthSnapshotCapability.OPERATION)

    @Test
    fun exposesVerifiedLocalMemoryAndDeviceSnapshot() = runBlocking {
        var calls = 0
        val capability = AndroidDeviceHealthSnapshotCapability {
            calls++
            snapshot(capturedAt = 1_000L + calls)
        }
        val result = capability.invoke(request())
        assertTrue(result.success)
        assertTrue(result.output["snapshot_json"]!!.contains("MemTotal"))
        assertTrue(capability.verifyPostcondition(request(), result))
        assertTrue(calls == 2)
    }

    @Test
    fun rejectsUntrustedUidAndMissingMemoryEvidence() = runBlocking {
        val untrusted = AndroidDeviceHealthSnapshotCapability { snapshot(uid = 10_000) }
        assertFalse(untrusted.invoke(request()).success)
        val missing = AndroidDeviceHealthSnapshotCapability { snapshot(meminfo = "") }
        assertFalse(missing.invoke(request()).success)
    }
}
