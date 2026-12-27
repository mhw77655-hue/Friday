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
    fun ownerAuthorizedChatGptPlanDoesNotRequireOmniRouteStartup() {
        assertEquals(
            false,
            shouldStartOmniRouteBeforeBuilderRequest(
                listOf("openai-chatgpt-plan", "omniroute-subscription-builder")
            )
        )
    }

    @Test
    fun omniRouteStartsOnlyWhenItIsTheEligiblePrimaryResource() {
        assertEquals(
            true,
            shouldStartOmniRouteBeforeBuilderRequest(listOf("omniroute-subscription-builder"))
        )
        assertEquals(false, shouldStartOmniRouteBeforeBuilderRequest(emptyList()))
        assertEquals(false, shouldStartOmniRouteBeforeBuilderRequest(listOf("openai-chatgpt-plan")))
    }

    @Test
    fun completedOutputIsRecoveredWithoutAnotherProviderCall() {
        val calls = AtomicInteger()
        val provider = FakeProvider {
            calls.incrementAndGet()
            CloudResult.Success(
                text = """{"title":"candidate","files":[]}""",
                providerId = "omniroute-subscription",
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
    fun subscriptionQuotaRejectionCanResumeWithoutLosingTask() {
        val calls = AtomicInteger()
        val provider = FakeProvider {
            if (calls.incrementAndGet() == 1) {
                CloudResult.Failure(
                    providerId = "omniroute-subscription",
                    reason = "subscription quota temporarily unavailable",
                    rateLimited = true,
                    fallbackAllowed = true
                )
            } else {
                CloudResult.Success(
                    text = """{"work_items":[]}""",
                    providerId = "omniroute-subscription",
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
        assertTrue(failure.providers.contains("omniroute-subscription"))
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
                providerId = "omniroute-subscription",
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
        override val id: String = "omniroute-subscription"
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
