package ai.friday.assistant.diagnostics

import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * A ChatGPT-originated task is untrusted proposal data, never an executable command.
 * This parser accepts only the closed v1 envelope and binds it to this exact app build.
 */
internal data class FridayTaskProposal(
    val taskId: String,
    val taskKey: String,
    val goal: String,
    val instructions: String,
    val acceptanceCriteria: List<String>,
    val sourceRevision: String,
    val createdAtEpochMs: Long,
    val expiresAtEpochMs: Long
) {
    /**
     * Canonical inbox identity intentionally excludes delivery timestamps so same-content retries
     * remain idempotent while changed content under the same task ID is rejected by submitOnce.
     */
    fun identitySha256(): String = identityDigest(
        taskId, taskKey, goal, instructions, acceptanceCriteria, sourceRevision, expiresAtEpochMs
    )

    fun inboxArguments(): Map<String, Any> = mapOf(
        "task_key" to taskKey,
        "goal" to goal,
        "instructions" to instructions,
        "acceptance_criteria" to acceptanceCriteria,
        "source_revision" to sourceRevision,
        "expires_at_epoch_ms" to expiresAtEpochMs
    )

    companion object {
        private val TASK_ID = Regex("^chatgpt-[0-9a-f]{32}$")
        private val TASK_KEY = Regex("^[A-Za-z0-9][A-Za-z0-9._:-]{7,127}$")
        private val REVISION = Regex("^[0-9a-f]{40}$")

        /** Stable proposal identity excludes createdAt, which may change on transport retry. */
        fun identitySha256(input: JSONObject): String {
            val criteria = input.getJSONArray("acceptance_criteria")
            return identityDigest(
                input.getString("task_id"),
                input.getString("task_key"),
                input.getString("goal").trim(),
                input.getString("instructions").trim(),
                (0 until criteria.length()).map { criteria.getString(it).trim() },
                input.getString("source_revision").lowercase(),
                input.getLong("expires_at_epoch_ms")
            )
        }

        private fun identityDigest(
            taskId: String,
            taskKey: String,
            goal: String,
            instructions: String,
            criteria: List<String>,
            sourceRevision: String,
            expiresAtEpochMs: Long
        ): String {
            val digest = MessageDigest.getInstance("SHA-256")
            fun field(value: String) {
                val bytes = value.toByteArray(Charsets.UTF_8)
                digest.update(ByteBuffer.allocate(8).putLong(bytes.size.toLong()).array())
                digest.update(bytes)
            }
            field(taskId)
            field(taskKey)
            field(goal.trim())
            field(instructions.trim())
            field(criteria.size.toString())
            criteria.forEach { field(it.trim()) }
            field(sourceRevision.lowercase())
            field(expiresAtEpochMs.toString())
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun parse(
            input: JSONObject,
            expectedSourceRevision: String,
            now: Long = System.currentTimeMillis()
        ): FridayTaskProposal {
            val expectedKeys = setOf(
                "task_id", "task_key", "goal", "instructions",
                "acceptance_criteria", "source_revision",
                "created_at_epoch_ms", "expires_at_epoch_ms"
            )
            val actualKeys = mutableSetOf<String>()
            val iterator = input.keys()
            while (iterator.hasNext()) actualKeys += iterator.next()
            require(actualKeys == expectedKeys) { "task_proposal_fields_invalid" }

            fun requiredString(key: String): String = input.get(key) as? String
                ?: throw IllegalArgumentException("task_proposal_content_invalid")
            fun requiredLong(key: String): Long {
                val value = input.get(key) as? Number
                    ?: throw IllegalArgumentException("task_proposal_expiry_invalid")
                val number = value.toDouble()
                require(number.isFinite() && number >= Long.MIN_VALUE.toDouble() &&
                    number <= Long.MAX_VALUE.toDouble() && number % 1.0 == 0.0) {
                    "task_proposal_expiry_invalid"
                }
                return value.toLong()
            }
            val taskId = requiredString("task_id")
            val taskKey = requiredString("task_key")
            val goal = requiredString("goal").trim()
            val instructions = requiredString("instructions").trim()
            val sourceRevision = requiredString("source_revision").lowercase()
            val createdAt = requiredLong("created_at_epoch_ms")
            val expiresAt = requiredLong("expires_at_epoch_ms")
            val criteriaJson = input.getJSONArray("acceptance_criteria")
            require(TASK_ID.matches(taskId) && TASK_KEY.matches(taskKey)) {
                "task_proposal_identity_invalid"
            }
            require(goal.isNotEmpty() && goal.length <= 1_000 &&
                instructions.isNotEmpty() && instructions.length <= 4_000) {
                "task_proposal_content_invalid"
            }
            require(criteriaJson.length() in 1..12) { "task_proposal_criteria_invalid" }
            val criteria = (0 until criteriaJson.length()).map { index ->
                (criteriaJson.get(index) as? String
                    ?: throw IllegalArgumentException("task_proposal_criteria_invalid")).trim().also {
                    require(it.isNotEmpty() && it.length <= 500) {
                        "task_proposal_criteria_invalid"
                    }
                }
            }
            require(REVISION.matches(sourceRevision) &&
                sourceRevision == expectedSourceRevision.lowercase()) {
                "task_proposal_source_revision_mismatch"
            }
            require(createdAt >= now - 30_000L && createdAt <= now + 30_000L &&
                expiresAt > now &&
                expiresAt <= now + 24L * 60L * 60L * 1_000L &&
                expiresAt > createdAt) {
                "task_proposal_expiry_invalid"
            }
            require(input.toString().toByteArray(Charsets.UTF_8).size <= 8 * 1024) {
                "task_proposal_too_large"
            }
            return FridayTaskProposal(
                taskId = taskId,
                taskKey = taskKey,
                goal = goal,
                instructions = instructions,
                acceptanceCriteria = criteria,
                sourceRevision = sourceRevision,
                createdAtEpochMs = createdAt,
                expiresAtEpochMs = expiresAt
            )
        }
    }
}
