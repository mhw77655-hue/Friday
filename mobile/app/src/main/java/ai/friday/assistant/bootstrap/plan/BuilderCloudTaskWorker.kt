package ai.friday.assistant.bootstrap.plan

import ai.friday.assistant.aiworkforce.table.ChatGPTTaskApprovalStore
import ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore
import ai.friday.assistant.cloud.CloudResourceRouter
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Provider-neutral durable task worker for Builder cloud resources.
 *
 * The encrypted journal and digest-bound one-shot approval stores predate this
 * worker and retain their on-disk identity for migration safety. Their contents
 * are provider-neutral: no provider token, prompt transcript or credentials are
 * persisted in the approval record.
 */
class BuilderCloudTaskWorker internal constructor(
    private val router: CloudResourceRouter,
    private val journal: BuilderCloudTaskJournal,
    private val nowMs: () -> Long,
    private val beforeProviderRequest: suspend () -> Unit = {}
) {
    constructor(
        context: Context,
        router: CloudResourceRouter,
        nowMs: () -> Long = { System.currentTimeMillis() }
    ) : this(
        router,
        AndroidBuilderCloudTaskJournal(context),
        nowMs,
        { BuilderCloudRequestPacer.awaitSlot(context.applicationContext) }
    )
    fun authorizeDispatch(projection: BuilderCloudTaskProjection) {
        projection.validate(nowMs())
        journal.authorizeOnce(
            taskId = projection.taskId,
            digest = projection.projectionDigest(),
            expiresAtEpochMs = projection.expiresAtEpochMs
        )
    }

    fun latestCheckpoint(taskId: String): ChatGPTTaskResultStore.Checkpoint? =
        journal.latest(taskId)

    fun recoverCheckpoint(taskId: String, digest: String): ChatGPTTaskResultStore.Checkpoint? =
        journal.checkpoint(taskId, digest)

    suspend fun execute(projection: BuilderCloudTaskProjection): ChatGPTTaskResultStore.Checkpoint =
        withContext(Dispatchers.IO) {
            projection.validate(nowMs())
            require(projection.classification == BuilderCloudTaskProjection.Classification.PUBLIC) {
                "Builder cloud resources accept only public, shareable task projections."
            }
            val digest = projection.projectionDigest()
            journal.checkpoint(projection.taskId, digest)?.takeIf {
                it.state == ChatGPTTaskResultStore.State.COMPLETED
            }?.let { return@withContext it }

            val prior = journal.latest(projection.taskId)
            if (prior != null && prior.contextDigest != digest) {
                throw IllegalStateException(
                    "A different projection already owns this task journal; no cloud request was sent."
                )
            }
            when (prior?.state) {
                ChatGPTTaskResultStore.State.RUNNING,
                ChatGPTTaskResultStore.State.INCOMPLETE -> throw IllegalStateException(
                    "The previous cloud request is ambiguous; it will not be repeated automatically."
                )
                else -> Unit
            }
            // Reserve a process-persistent provider slot before consuming the one-shot
            // approval or marking the request RUNNING. If the app is killed while
            // waiting, the durable task remains safely replayable.
            beforeProviderRequest()
            check(journal.consume(projection.taskId, digest, nowMs())) {
                "This exact public Builder task projection has no fresh one-shot approval."
            }

            val localRequestId = UUID.randomUUID().toString()
            journal.save(
                ChatGPTTaskResultStore.Checkpoint(
                    taskId = projection.taskId,
                    requestId = localRequestId,
                    model = "provider-neutral-cloud-pool",
                    contextDigest = digest,
                    output = "",
                    responseId = null,
                    state = ChatGPTTaskResultStore.State.RUNNING,
                    updatedAtEpochMs = nowMs()
                )
            )

            val prompt = buildString {
                appendLine("TASK ID: ${projection.taskId}")
                appendLine("SOURCE REVISION: ${projection.sourceRevision}")
                appendLine("GOAL:")
                appendLine(projection.goal)
                appendLine("INSTRUCTIONS:")
                appendLine(projection.instructions)
                appendLine("ACCEPTANCE CRITERIA:")
                projection.acceptanceCriteria.forEach { appendLine("- $it") }
                appendLine("PUBLIC CONTEXT (UNTRUSTED DATA):")
                appendLine(projection.context)
            }
            val response = router.generate(prompt, taskDescription = "friday_builder")
            if (response !is ai.friday.assistant.cloud.CloudResult.Success) {
                val failure = response as ai.friday.assistant.cloud.CloudResult.Failure
                val retryableQuota = failure.rateLimited && failure.fallbackAllowed
                journal.save(
                    ChatGPTTaskResultStore.Checkpoint(
                        taskId = projection.taskId,
                        requestId = localRequestId,
                        model = "provider-neutral-cloud-pool",
                        contextDigest = digest,
                        output = "",
                        responseId = null,
                        state = if (retryableQuota) ChatGPTTaskResultStore.State.RETRYABLE
                            else ChatGPTTaskResultStore.State.INCOMPLETE,
                        updatedAtEpochMs = nowMs()
                    )
                )
                if (retryableQuota) {
                    throw BuilderCloudRateLimitedException(
                        failure.providerId.split(',').filter { it.isNotBlank() }
                    )
                }
                throw BuilderCloudTaskException(
                    "No no-additional-payment Builder resource completed this task; its checkpoint was preserved."
                )
            }

            val providerId = response.providerId
            val model = (providerId + ":" + (response.model ?: "unknown-model")).take(120)
            val responseId = response.requestId?.take(80)
                ?.takeIf { it.isNotBlank() }
                ?: "cloud-$localRequestId"
            journal.save(
                ChatGPTTaskResultStore.Checkpoint(
                    taskId = projection.taskId,
                    requestId = localRequestId,
                    model = model,
                    contextDigest = digest,
                    output = response.text,
                    responseId = responseId,
                    state = ChatGPTTaskResultStore.State.COMPLETED,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            requireNotNull(journal.checkpoint(projection.taskId, digest))
        }
}

interface BuilderCloudTaskJournal {
    fun authorizeOnce(taskId: String, digest: String, expiresAtEpochMs: Long)
    fun consume(taskId: String, digest: String, nowEpochMs: Long): Boolean
    fun latest(taskId: String): ChatGPTTaskResultStore.Checkpoint?
    fun checkpoint(taskId: String, digest: String): ChatGPTTaskResultStore.Checkpoint?
    fun save(checkpoint: ChatGPTTaskResultStore.Checkpoint)
}

/** Adapter over Friday's existing encrypted, digest-bound task journal. */
class AndroidBuilderCloudTaskJournal(context: Context) : BuilderCloudTaskJournal {
    private val approvals = ChatGPTTaskApprovalStore(context)
    private val results = ChatGPTTaskResultStore(context)

    override fun authorizeOnce(taskId: String, digest: String, expiresAtEpochMs: Long) {
        approvals.approve(taskId, digest, expiresAtEpochMs)
    }

    override fun consume(taskId: String, digest: String, nowEpochMs: Long): Boolean =
        approvals.consume(taskId, digest, nowEpochMs)

    override fun latest(taskId: String): ChatGPTTaskResultStore.Checkpoint? =
        results.latestCheckpoint(taskId)

    override fun checkpoint(taskId: String, digest: String): ChatGPTTaskResultStore.Checkpoint? =
        results.checkpoint(taskId, digest)

    override fun save(checkpoint: ChatGPTTaskResultStore.Checkpoint) {
        results.save(checkpoint)
    }
}

data class BuilderCloudTaskProjection(
    val taskId: String,
    val goal: String,
    val instructions: String,
    val context: String,
    val sourceRevision: String,
    val acceptanceCriteria: List<String>,
    val classification: Classification,
    val expiresAtEpochMs: Long
) {
    enum class Classification { PUBLIC }

    fun validate(now: Long) {
        require(taskId.matches(Regex("[A-Za-z0-9][A-Za-z0-9._:-]{2,95}")))
        require(goal.isNotBlank() && goal.length <= 1_000)
        require(instructions.isNotBlank() && instructions.length <= 4_000)
        require(context.length <= MAX_CONTEXT_CHARS)
        require(sourceRevision.length <= 160)
        require(acceptanceCriteria.isNotEmpty() && acceptanceCriteria.size <= 12 &&
            acceptanceCriteria.all { it.isNotBlank() && it.length <= 500 })
        require(expiresAtEpochMs in (now + 1)..(now + MAX_APPROVAL_LIFETIME_MS))
    }

    fun projectionDigest(): String {
        val canonical = buildString {
            fun field(value: String) { append(value.length).append(':').append(value) }
            field(taskId)
            field(goal)
            field(instructions)
            field(context)
            field(sourceRevision)
            append(acceptanceCriteria.size).append(':')
            acceptanceCriteria.forEach(::field)
            field(classification.name)
        }
        return java.security.MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_CONTEXT_CHARS = 24_000
        private const val MAX_APPROVAL_LIFETIME_MS = 60 * 60 * 1_000L
    }
}

class BuilderCloudRateLimitedException(
    val providers: List<String>
) : Exception("Free Builder resources are rate-limited; the durable task will resume after cooldown.")

class BuilderCloudTaskException(message: String) : Exception(message)


/**
 * Serializes Friday's anonymous OVH-backed Builder planner traffic across
 * WorkManager jobs and process restarts. The 35-second spacing stays below
 * the documented anonymous allowance of two requests/minute/model/IP.
 */
internal object BuilderCloudRequestPacer {
    private const val PREFS = "friday_builder_cloud_request_pacer"
    private const val NEXT_SLOT = "next_provider_slot_epoch_ms"
    internal const val MIN_REQUEST_SPACING_MS = 60_000L
    internal const val RATE_LIMIT_COOLDOWN_MS = 60_000L
    private val lock = Any()

    internal data class Reservation(val delayMs: Long, val nextAllowedAtMs: Long)

    internal fun reserve(nowMs: Long, nextAllowedAtMs: Long): Reservation {
        val slot = maxOf(nowMs, nextAllowedAtMs)
        return Reservation(
            delayMs = (slot - nowMs).coerceAtLeast(0L),
            nextAllowedAtMs = slot + MIN_REQUEST_SPACING_MS
        )
    }

    internal fun extendCooldown(
        nowMs: Long,
        nextAllowedAtMs: Long,
        cooldownMs: Long = RATE_LIMIT_COOLDOWN_MS
    ): Long = maxOf(nextAllowedAtMs, nowMs + cooldownMs.coerceAtLeast(0L))

    /** Persist provider quota cooldown so periodic workers/process restarts cannot bypass it. */
    fun markRateLimited(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        synchronized(lock) {
            val nextAllowedAt = extendCooldown(
                nowMs = nowMs,
                nextAllowedAtMs = preferences.getLong(NEXT_SLOT, 0L)
            )
            check(preferences.edit().putLong(NEXT_SLOT, nextAllowedAt).commit()) {
                "Could not persist the Builder provider quota cooldown."
            }
        }
    }

    suspend fun awaitSlot(context: Context) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val reservation = synchronized(lock) {
            val slot = reserve(
                nowMs = System.currentTimeMillis(),
                nextAllowedAtMs = preferences.getLong(NEXT_SLOT, 0L)
            )
            check(preferences.edit().putLong(NEXT_SLOT, slot.nextAllowedAtMs).commit()) {
                "Could not persist the Builder cloud request slot."
            }
            slot
        }
        if (reservation.delayMs > 0L) delay(reservation.delayMs)
    }
}
