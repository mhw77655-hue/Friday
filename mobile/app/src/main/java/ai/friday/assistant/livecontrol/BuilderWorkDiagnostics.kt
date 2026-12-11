package ai.friday.assistant.livecontrol

import androidx.work.Data
import org.json.JSONObject

/**
 * Exposes only bounded, allowlisted WorkManager output metadata for cloud
 * Builder diagnostics. Never serializes arbitrary output Data or provider text.
 */
internal object BuilderWorkDiagnostics {
    private val allowedStatuses = setOf(
        "waiting_for_builder_resource",
        "waiting_for_repository_visibility_verification",
        "blocked_non_public_or_unverified_repository",
        "no_queued_parent",
        "superseded_parent_not_next",
        "blocked_checkpoint_digest_mismatch",
        "blocked_ambiguous_prior_request",
        "decomposed",
        "safe_retry_scheduled",
        "deferred_or_blocked"
    )
    private val safeReasonClass = Regex("[A-Za-z0-9_]{1,80}")

    fun summarize(state: String, taskId: String?, output: Data): JSONObject {
        val status = output.getString("status")
        val reason = output.getString("reason")
        return JSONObject()
            .put("state", state.take(32))
            .put("task_id", taskId?.take(160) ?: JSONObject.NULL)
            .put("status", when {
                status == null -> JSONObject.NULL
                status in allowedStatuses -> status
                else -> "unknown"
            })
            .put("reason", when {
                reason == null -> JSONObject.NULL
                safeReasonClass.matches(reason) -> reason
                else -> "unknown"
            })
            .put("automatic_retry_scheduled", output.getBoolean("automatic_retry_scheduled", false))
            .put("total_failure_attempts", output.getInt("total_failure_attempts", 0).coerceAtLeast(0))
    }
}
