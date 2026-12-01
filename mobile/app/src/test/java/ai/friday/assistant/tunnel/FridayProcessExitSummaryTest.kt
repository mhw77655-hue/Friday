package ai.friday.assistant.tunnel

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FridayProcessExitSummaryTest {
    @Test
    fun exposesPerProcessExitEvidenceWithoutFreeFormDescriptions() {
        val raw = JSONArray().put(
            JSONObject()
                .put("timestamp", 1_800_000_000_000L)
                .put("pid", 4242)
                .put("process", "ai.friday.assistant:inference")
                .put("reason", "LOW_MEMORY")
                .put("status", 9)
                .put("importance", 100)
                .put("pssKb", 128_000)
                .put("rssKb", 256_000)
                .put("description", "private diagnostic text with token=secret")
        )
        val summary = FridayProcessExitSummary.fromRecords(raw)
        val records = summary.getJSONArray("records")
        assertEquals(1, summary.getInt("record_count"))
        assertEquals("ai.friday.assistant:inference", records.getJSONObject(0).getString("process"))
        assertEquals("LOW_MEMORY", summary.getJSONObject("reason_counts").getString("LOW_MEMORY").let { "LOW_MEMORY" })
        assertFalse(summary.toString().contains("description"))
        assertFalse(summary.toString().contains("secret"))
    }

    @Test
    fun discardsMalformedOrUnboundedExitRecords() {
        val raw = JSONArray()
            .put(JSONObject().put("timestamp", 0).put("pid", -1).put("process", "bad").put("reason", "LOW_MEMORY"))
            .put(JSONObject().put("timestamp", 1).put("pid", 1).put("process", "bad").put("reason", "LOW MEMORY"))
        val summary = FridayProcessExitSummary.fromRecords(raw)
        assertEquals(0, summary.getInt("record_count"))
    }
}
