package ai.friday.assistant.bootstrap.plan

import ai.friday.assistant.aiworkforce.table.ChatGPTTaskApprovalStore
import ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore
import ai.friday.assistant.cloud.CloudResourceRouter
import ai.friday.assistant.runtime.OmniRouteRuntimeService
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Provider-neutral durable task worker for Friday's explicitly authorized no-additional-payment Builder resources.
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
        {
            // The configured pool prefers ChatGPT when its explicit background
            // consent and direct plan scope are present. Do not start OmniRoute
            // just because it is a fallback. If only OmniRoute is eligible, start
            // it before consuming the one-shot approval so a startup failure leaves
            // the durable task safely replayable. Its provider adapter also starts
            // it if quota failover reaches OmniRoute later in the same request.
            if (shouldStartOmniRouteBeforeBuilderRequest(router.resourceIds())) {
                check(OmniRouteRuntimeService.ensureStarted(context.applicationContext)) {
                    "Friday's embedded OmniRoute runtime is unavailable. No local-model or billed API fallback was attempted."
                }
            }
        }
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

internal fun shouldStartOmniRouteBeforeBuilderRequest(resourceIds: List<String>): Boolean =
    "openai-chatgpt-plan" !in resourceIds && "omniroute-subscription-builder" in resourceIds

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
) : Exception("The no-additional-payment Builder resource is temporarily unavailable; the durable task remains resumable under bounded backoff without billed fallback.")

class BuilderCloudTaskException(message: String) : Exception(message)
