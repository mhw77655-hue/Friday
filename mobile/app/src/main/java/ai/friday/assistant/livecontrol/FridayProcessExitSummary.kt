package ai.friday.assistant.livecontrol

import org.json.JSONArray
import org.json.JSONObject

/** Exposes only bounded, structured exit metadata; free-form descriptions never leave the device. */
internal object FridayProcessExitSummary {
    private const val MAX_RECORDS = 100
    private val REASON = Regex("^[A-Z_0-9]{1,48}$")

    fun fromRecords(rawRecords: JSONArray, lowMemoryKillReportSupport: String): JSONObject {
        val safeRecords = JSONArray()
        val reasonCounts = JSONObject()
        val start = maxOf(0, rawRecords.length() - MAX_RECORDS)
        for (index in start until rawRecords.length()) {
            val raw = rawRecords.optJSONObject(index) ?: continue
            val process = raw.optString("process").trim().take(120)
            val reason = raw.optString("reason").trim()
            val timestamp = raw.optLong("timestamp", 0L)
            val pid = raw.optInt("pid", -1)
            val pssKb = raw.optLong("pssKb", -1L)
            val rssKb = raw.optLong("rssKb", -1L)
            if (process.isBlank() || !REASON.matches(reason) || timestamp <= 0L || pid < 0 || pssKb < 0L || rssKb < 0L) {
                continue
            }
            safeRecords.put(
                JSONObject()
                    .put("timestamp", timestamp)
                    .put("pid", pid)
                    .put("process", process)
                    .put("reason", reason)
                    .put("status", raw.optInt("status", 0))
                    .put("importance", raw.optInt("importance", 0))
                    .put("pss_kb", pssKb)
                    .put("rss_kb", rssKb)
            )
            reasonCounts.put(reason, reasonCounts.optInt(reason, 0) + 1)
        }
        val support = lowMemoryKillReportSupport.takeIf {
            it == "SUPPORTED" || it == "UNSUPPORTED_DEVICE" || it == "UNAVAILABLE_API"
        } ?: "UNAVAILABLE_API"
        val classificationNote = when (support) {
            "SUPPORTED" ->
                "Android supports dedicated LOW_MEMORY exit reasons; OS_SIGNAL alone is not proof of memory pressure."
            "UNSUPPORTED_DEVICE" ->
                "Dedicated low-memory kill reporting is unsupported; OS_SIGNAL/SIGKILL may include memory-pressure kills, so the cause is indeterminate."
            else ->
                "This Android API level cannot report historical process-exit reasons reliably; the cause is unavailable."
        }
        return JSONObject()
            .put("schema", "friday-process-exit-summary-v2")
            .put("scope", "Friday application package processes only")
            .put("low_memory_kill_report_support", support)
            .put("classification_note", classificationNote)
            .put("record_count", safeRecords.length())
            .put("reason_counts", reasonCounts)
            .put("records", safeRecords)
    }
}
