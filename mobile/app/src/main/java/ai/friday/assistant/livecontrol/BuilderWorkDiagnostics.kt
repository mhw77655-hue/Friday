package ai.friday.assistant.livecontrol

import androidx.work.Data
import org.json.JSONObject

/**
 * Exposes only bounded, allowlisted WorkManager output metadata for cloud
 * Builder diagnostics. Never serializes arbitrary output Data or provider text.
 */
internal object BuilderWorkDiagnostics {
    fun summarize(state: String, taskId: String?, output: Data): JSONObject =
        JSONObject()
            .put("state", state.take(32))
            .put("task_id", taskId?.take(160) ?: JSONObject.NULL)
            .put("status", output.getString("status")?.take(64) ?: JSONObject.NULL)
            .put("reason", output.getString("reason")?.take(80) ?: JSONObject.NULL)
            .put("automatic_retry_scheduled", output.getBoolean("automatic_retry_scheduled", false))
            .put("total_failure_attempts", output.getInt("total_failure_attempts", 0).coerceAtLeast(0))
}
