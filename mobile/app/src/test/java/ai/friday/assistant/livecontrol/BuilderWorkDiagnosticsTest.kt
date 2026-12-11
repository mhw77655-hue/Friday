package ai.friday.assistant.livecontrol

import androidx.work.Data
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuilderWorkDiagnosticsTest {
    @Test
    fun `summary exposes task outcome without arbitrary provider payloads`() {
        val output = Data.Builder()
            .putString("status", "deferred_or_blocked")
            .putString("reason", "IOException")
            .putBoolean("automatic_retry_scheduled", true)
            .putInt("total_failure_attempts", 2)
            .putString("provider_response", "PRIVATE PROVIDER RESPONSE")
            .build()

        val summary = BuilderWorkDiagnostics.summarize(
            state = "FAILED",
            taskId = "objective-B-assess-12345678",
            output = output
        )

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
        val summary = BuilderWorkDiagnostics.summarize(
            state = "SUCCEEDED",
            taskId = null,
            output = Data.Builder().putInt("total_failure_attempts", -7).build()
        )

        assertEquals(JSONObject.NULL, summary.get("task_id"))
        assertEquals(JSONObject.NULL, summary.get("status"))
        assertEquals(JSONObject.NULL, summary.get("reason"))
        assertFalse(summary.getBoolean("automatic_retry_scheduled"))
        assertEquals(0, summary.getInt("total_failure_attempts"))
    }

    @Test
    fun `unknown status and freeform reason are redacted`() {
        val summary = BuilderWorkDiagnostics.summarize(
            state = "SUCCEEDED",
            taskId = "objective-D-assess-12345678",
            output = Data.Builder()
                .putString("status", "provider returned private text")
                .putString("reason", "Bearer abcdefghijklmnopqrstuvwxyz123456")
                .build()
        )

        assertEquals("unknown", summary.getString("status"))
        assertEquals("unknown", summary.getString("reason"))
        assertFalse(summary.toString().contains("private text"))
        assertFalse(summary.toString().contains("abcdefghijklmnopqrstuvwxyz"))
    }

    @Test
    fun `summary bounds all externally supplied labels`() {
        val summary = BuilderWorkDiagnostics.summarize(
            state = "S".repeat(100),
            taskId = "T".repeat(300),
            output = Data.Builder()
                .putString("status", "decomposed")
                .putString("reason", "R".repeat(80))
                .build()
        )

        assertEquals(32, summary.getString("state").length)
        assertEquals(160, summary.getString("task_id").length)
        assertEquals("decomposed".length, summary.getString("status").length)
        assertEquals(80, summary.getString("reason").length)
    }
}
