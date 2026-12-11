package ai.friday.assistant.livecontrol

import androidx.work.WorkInfo
import org.json.JSONObject

/**
 * Exposes only bounded, allowlisted WorkManager metadata for cloud Builder
 * diagnostics. Never serializes arbitrary input/output Data or provider text.
 */
internal object BuilderWorkDiagnostics {
    fun summarize(workInfo: WorkInfo): JSONObject {
        val input = workInfo.inputData
        val output = workInfo.outputData
        return JSONObject()
            .put("state", workInfo.state.name)
            .put("task_id", input.getString("task_id") ?: JSONObject.NULL)
            .put("status", output.getString("status") ?: JSONObject.NULL)
            .put("reason", output.getString("reason") ?: JSONObject.NULL)
            .put("automatic_retry_scheduled", output.getBoolean("automatic_retry_scheduled", false))
            .put("total_failure_attempts", output.getInt("total_failure_attempts", 0).coerceAtLeast(0))
    }
}
