package ai.friday.assistant.livecontrol

import androidx.work.Data
import androidx.work.WorkInfo
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class BuilderWorkDiagnosticsTest {
    @Test
    fun `summary exposes task outcome without arbitrary provider payloads`() {
        val info = WorkInfo.Builder(UUID.randomUUID(), WorkInfo.State.FAILED)
            .setInputData(Data.Builder().putString("task_id", "objective-B-assess-12345678").build())
            .setOutputData(
                Data.Builder()
                    .putString("status", "deferred_or_blocked")
                    .putString("reason", "IOException")
                    .putBoolean("automatic_retry_scheduled", true)
                    .putInt("total_failure_attempts", 2)
                    .putString("provider_response", "PRIVATE PROVIDER RESPONSE")
                    .build()
            )
            .build()

        val summary = BuilderWorkDiagnostics.summarize(info)

        assertEquals("FAILED", summary.getString("state"))
        assertEquals("objective-B-assess-12345678", summary.getString("task_id"))
        assertEquals("deferred_or_blocked", summary.getString("status"))
        assertEquals("IOException", summary.getString("reason"))
        assertTrue(summary.getBoolean("automatic_retry_scheduled"))
        assertEquals(2, summary.getInt("total_failure_attempts"))
        assertFalse(summary.toString().contains("PRIVATE PROVIDER RESPONSE"))
        assertFalse(summary.has("provider_response"))
    }

    @Test
    fun `missing output fields remain explicit and attempts never go negative`() {
        val info = WorkInfo.Builder(UUID.randomUUID(), WorkInfo.State.SUCCEEDED)
            .setInputData(Data.Builder().putString("task_id", "objective-C-assess-12345678").build())
            .setOutputData(Data.Builder().putInt("total_failure_attempts", -7).build())
            .build()

        val summary = BuilderWorkDiagnostics.summarize(info)

        assertEquals(JSONObject.NULL, summary.get("status"))
        assertEquals(JSONObject.NULL, summary.get("reason"))
        assertFalse(summary.getBoolean("automatic_retry_scheduled"))
        assertEquals(0, summary.getInt("total_failure_attempts"))
    }
}
