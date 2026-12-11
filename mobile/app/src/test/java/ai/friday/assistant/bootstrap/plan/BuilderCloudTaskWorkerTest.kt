package ai.friday.assistant.bootstrap.plan

import ai.friday.assistant.aiworkforce.table.ChatGPTTaskResultStore
import ai.friday.assistant.cloud.CloudModelRouter
import ai.friday.assistant.cloud.CloudProvider
import ai.friday.assistant.cloud.CloudReasoningRequest
import ai.friday.assistant.cloud.CloudResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class BuilderCloudTaskWorkerTest {
    @Test
    fun anonymousProviderReservationsAreSerializedWithSafeSpacing() {
        val first = BuilderCloudRequestPacer.reserve(nowMs = 10_000L, nextAllowedAtMs = 0L)
        assertEquals(0L, first.delayMs)
        assertEquals(70_000L, first.nextAllowedAtMs)

        val concurrent = BuilderCloudRequestPacer.reserve(
            nowMs = 10_000L,
            nextAllowedAtMs = first.nextAllowedAtMs
        )
        assertEquals(60_000L, concurrent.delayMs)
        assertEquals(130_000L, concurrent.nextAllowedAtMs)

        val afterCooldown = BuilderCloudRequestPacer.reserve(
            nowMs = 100_000L,
            nextAllowedAtMs = concurrent.nextAllowedAtMs
        )
        assertEquals(30_000L, afterCooldown.delayMs)
        assertEquals(190_000L, afterCooldown.nextAllowedAtMs)
    }

    @Test
    fun explicitQuotaCooldownOutlivesRequestSpacingAndProcessRestarts() {
        assertEquals(
            70_000L,
            BuilderCloudRequestPacer.extendCooldown(
                nowMs = 10_000L,
                nextAllowedAtMs = 45_000L
            )
        )
        assertEquals(
            90_000L,
            BuilderCloudRequestPacer.extendCooldown(
                nowMs = 10_000L,
                nextAllowedAtMs = 90_000L
            )
        )
        val deferred = BuilderCloudRequestPacer.reserve(
            nowMs = 10_000L,
            nextAllowedAtMs = BuilderCloudRequestPacer.extendCooldown(10_000L, 45_000L)
        )
        assertEquals(60_000L, deferred.delayMs)
    }

    @Test
    fun completedOutputIsRecoveredWithoutAnotherProviderCall() {
        val calls = AtomicInteger()
        val provider = FakeProvider {
            calls.incrementAndGet()
            CloudResult.Success(
                text = """{"title":"candidate","files":[]}""",
                providerId = "free-test",
                requestId = "response-1",
                model = "test-model"
            )
        }
        val journal = FakeJournal()
        val worker = worker(provider, journal)
        val projection = projection()
        worker.authorizeDispatch(projection)

        val first = kotlinx.coroutines.runBlocking { worker.execute(projection) }
        val second = kotlinx.coroutines.runBlocking { worker.execute(projection) }

        assertEquals(ChatGPTTaskResultStore.State.COMPLETED, first.state)
        assertEquals(first.output, second.output)
        assertEquals(1, calls.get())
    }

    @Test
    fun explicitFreeQuotaRejectionCanResumeWithoutLosingTask() {
        val calls = AtomicInteger()
        val provider = FakeProvider {
            if (calls.incrementAndGet() == 1) {
                CloudResult.Failure(
                    providerId = "free-test",
                    reason = "rate limited",
                    rateLimited = true,
                    fallbackAllowed = true
                )
            } else {
                CloudResult.Success(
                    text = """{"work_items":[]}""",
                    providerId = "free-test",
                    requestId = "response-2",
                    model = "test-model"
                )
            }
        }
        val journal = FakeJournal()
        val worker = worker(provider, journal)
        val projection = projection()
        worker.authorizeDispatch(projection)

        val failure = assertThrows(BuilderCloudRateLimitedException::class.java) {
            kotlinx.coroutines.runBlocking { worker.execute(projection) }
        }
        assertTrue(failure.providers.contains("free-test"))
        assertEquals(
            ChatGPTTaskResultStore.State.RETRYABLE,
            worker.latestCheckpoint(projection.taskId)?.state
        )

        worker.authorizeDispatch(projection)
        val completed = kotlinx.coroutines.runBlocking { worker.execute(projection) }
        assertEquals(ChatGPTTaskResultStore.State.COMPLETED, completed.state)
        assertEquals(2, calls.get())
    }

    @Test
    fun ambiguousProviderFailureIsNeverRepeatedAutomatically() {
        val calls = AtomicInteger()
        val provider = FakeProvider {
            calls.incrementAndGet()
            CloudResult.Failure(
                providerId = "free-test",
                reason = "request outcome unknown",
                rateLimited = false,
                fallbackAllowed = false
            )
        }
        val journal = FakeJournal()
        val worker = worker(provider, journal)
        val projection = projection()
        worker.authorizeDispatch(projection)

        assertThrows(BuilderCloudTaskException::class.java) {
            kotlinx.coroutines.runBlocking { worker.execute(projection) }
        }
        assertEquals(
            ChatGPTTaskResultStore.State.INCOMPLETE,
            worker.latestCheckpoint(projection.taskId)?.state
        )
        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking { worker.execute(projection) }
        }
        assertEquals(1, calls.get())
    }

    private fun worker(provider: CloudProvider, journal: FakeJournal): BuilderCloudTaskWorker =
        BuilderCloudTaskWorker(
            router = CloudModelRouter(
                providers = listOf(provider),
                preferredProviderId = provider.id,
                onOperationObserved = { _ -> },
                nowMs = { 1_000L }
            ),
            journal = journal,
            nowMs = { 1_000L }
        )

    private fun projection() = BuilderCloudTaskProjection(
        taskId = "builder-task-123",
        goal = "Implement one bounded public repository change.",
        instructions = "Return a JSON candidate.",
        context = "Public source context only.",
        sourceRevision = "a".repeat(40),
        acceptanceCriteria = listOf("Candidate is valid JSON."),
        classification = BuilderCloudTaskProjection.Classification.PUBLIC,
        expiresAtEpochMs = 1_000L + 30 * 60 * 1_000L
    )

    private class FakeProvider(
        private val response: () -> CloudResult
    ) : CloudProvider {
        override val id: String = "free-test"
        override fun generate(prompt: String): CloudResult {
            assertTrue(prompt.contains("PUBLIC CONTEXT"))
            return response()
        }
    }

    private class FakeJournal : BuilderCloudTaskJournal {
        private val checkpoints = mutableMapOf<String, ChatGPTTaskResultStore.Checkpoint>()
        private val approvals = mutableSetOf<Pair<String, String>>()

        override fun authorizeOnce(taskId: String, digest: String, expiresAtEpochMs: Long) {
            approvals += taskId to digest
        }

        override fun consume(taskId: String, digest: String, nowEpochMs: Long): Boolean =
            approvals.remove(taskId to digest)

        override fun latest(taskId: String): ChatGPTTaskResultStore.Checkpoint? =
            checkpoints[taskId]

        override fun checkpoint(taskId: String, digest: String): ChatGPTTaskResultStore.Checkpoint? =
            checkpoints[taskId]?.takeIf { it.contextDigest == digest }

        override fun save(checkpoint: ChatGPTTaskResultStore.Checkpoint) {
            checkpoints[checkpoint.taskId] = checkpoint
        }
    }
}
