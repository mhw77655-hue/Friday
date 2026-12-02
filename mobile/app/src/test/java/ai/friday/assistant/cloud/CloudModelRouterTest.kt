package ai.friday.assistant.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudModelRouterTest {

    private class FakeCloudProvider(
        override val id: String,
        override val operationalProfile: ModelProfile? = null,
        private val behavior: (String) -> CloudResult
    ) : CloudProvider {
        var calls: Int = 0
        override fun generate(prompt: String): CloudResult {
            calls++
            return behavior(prompt)
        }
    }

    private fun failing(id: String, reason: String = "provider down", rateLimited: Boolean = false) =
        FakeCloudProvider(id) { CloudResult.Failure(id, reason, rateLimited) }

    private fun succeeding(id: String, echo: String) =
        FakeCloudProvider(id) { CloudResult.Success("[$echo] reply to request", id) }

    @Test
    fun `pool tries members in order`() {
        val p1 = failing("pool-a")
        val p2 = succeeding("pool-b", "poolB")
        val router = CloudModelRouter(listOf(p1, p2))

        val result = router.submit(CloudReasoningRequest("hello"))

        assertEquals(1, p1.calls)
        assertEquals(1, p2.calls)
        assertEquals("pool-b", result.succeededProviderId)
        assertTrue(result.succeeded)
    }

    @Test
    fun `rotates on rate limiting`() {
        val p1 = failing("pool-a", reason = "rate limit exceeded", rateLimited = true)
        val p2 = succeeding("pool-b", "poolB")
        val router = CloudModelRouter(listOf(p1, p2))

        val result = router.submit(CloudReasoningRequest("hello"))

        assertEquals("pool-a exhausted (rate limit) -> must rotate to pool-b", "pool-b", result.succeededProviderId)
        assertTrue(result.failures.single().rateLimited)
    }

    @Test
    fun `preferred provider remains primary on every request`() {
        val p1 = succeeding("pool-a", "poolA")
        val p2 = succeeding("pool-b", "poolB")
        val router = CloudModelRouter(listOf(p1, p2), preferredProviderId = "pool-b")

        assertEquals("pool-b", router.submit(CloudReasoningRequest("first")).succeededProviderId)
        assertEquals("pool-b", router.submit(CloudReasoningRequest("second")).succeededProviderId)
        assertEquals(0, p1.calls)
        assertEquals(2, p2.calls)
    }

    @Test
    fun `provider can forbid failover to prevent an unapproved paid fallback`() {
        val primary = FakeCloudProvider("chatgpt-plan") {
            CloudResult.Failure(
                providerId = "chatgpt-plan",
                reason = "ChatGPT plan usage is rate-limited.",
                rateLimited = true,
                fallbackAllowed = false
            )
        }
        val paidFallback = succeeding("anthropic-claude", "claude")
        val router = CloudModelRouter(
            listOf(primary, paidFallback),
            preferredProviderId = "chatgpt-plan"
        )

        val result = router.submit(CloudReasoningRequest("hello"))

        assertFalse(result.succeeded)
        assertEquals(listOf("chatgpt-plan"), result.failures.map { it.providerId })
        assertEquals(0, paidFallback.calls)
    }

    @Test
    fun `returns aggregate failure when entire pool fails`() {
        val p1 = failing("pool-a")
        val p2 = failing("pool-b")
        val router = CloudModelRouter(listOf(p1, p2))

        val result = router.submit(CloudReasoningRequest("hello"))

        assertFalse(result.succeeded)
        assertNull(result.succeededProviderId)
        assertEquals(2, result.failures.size)
        assertEquals(listOf("pool-a", "pool-b"), result.failures.map { it.providerId })
    }

    @Test
    fun `all-failure request advances the starting provider for the next request`() {
        val order = mutableListOf<String>()
        val p1 = FakeCloudProvider("pool-a") {
            order += "pool-a"
            CloudResult.Failure("pool-a", "provider down", false)
        }
        val p2 = FakeCloudProvider("pool-b") {
            order += "pool-b"
            CloudResult.Failure("pool-b", "provider down", false)
        }
        val router = CloudModelRouter(listOf(p1, p2))

        val first = router.submit(CloudReasoningRequest("first"))
        assertFalse(first.succeeded)
        assertEquals(listOf("pool-a", "pool-b"), order)

        order.clear()
        val second = router.submit(CloudReasoningRequest("second"))
        assertFalse(second.succeeded)
        assertEquals("the next request must start at pool-b", listOf("pool-b", "pool-a"), order)
    }

    @Test
    fun `empty pool returns an explicit configuration failure`() {
        val result = CloudModelRouter(emptyList()).submit(CloudReasoningRequest("hello"))
        assertFalse(result.succeeded)
        assertEquals(1, result.failures.size)
        assertEquals("cloud-pool", result.failures.single().providerId)
        assertTrue(result.failures.single().reason.contains("No cloud providers"))
    }

    @Test
    fun `blank or mismatched provider success is rejected`() {
        val blank = FakeCloudProvider("pool-a") { CloudResult.Success("", "pool-a") }
        val wrongIdentity = FakeCloudProvider("pool-b") { CloudResult.Success("answer", "other-provider") }
        val router = CloudModelRouter(listOf(blank, wrongIdentity))

        val result = router.submit(CloudReasoningRequest("hello"))

        assertFalse(result.succeeded)
        assertEquals(2, result.failures.size)
        assertTrue(result.failures.all { !it.rateLimited })
    }

    @Test
    fun `rotation cursor advances round-robin per submit like ralph sh iterations`() {
        val p1 = succeeding("pool-a", "poolA")
        val p2 = succeeding("pool-b", "poolB")
        val router = CloudModelRouter(listOf(p1, p2))

        // Submit 1 starts at cursor 0 -> pool-a wins (no rotation needed).
        assertEquals("pool-a", router.submit(CloudReasoningRequest("first")).succeededProviderId)
        assertEquals(1, p1.calls)

        // Submit 2 starts at cursor 1 -> pool-b wins.
        assertEquals("pool-b", router.submit(CloudReasoningRequest("second")).succeededProviderId)
        assertEquals(1, p2.calls)

        // Submit 3 starts at cursor 0 again (round-robin) -> pool-a.
        assertEquals("pool-a", router.submit(CloudReasoningRequest("third")).succeededProviderId)
        assertEquals(2, p1.calls)
    }

    @Test
    fun `provider throwing is treated as a failure and rotates`() {
        val p1 = FakeCloudProvider("pool-a") { throw RuntimeException("boom") }
        val p2 = succeeding("pool-b", "poolB")
        val router = CloudModelRouter(listOf(p1, p2))

        val result = router.submit(CloudReasoningRequest("hello"))

        assertEquals("pool-b", result.succeededProviderId)
        assertEquals("boom", result.failures.single().reason)
    }


    @Test
    fun `records unverified provider telemetry without changing route outcome`() {
        val observations = mutableListOf<ModelOperationObservation>()
        val provider = FakeCloudProvider("provider-a") {
            CloudResult.Success("answer", "provider-a", usage = CloudTokenUsage(inputTokens = 12, outputTokens = 8), model = "model-x")
        }
        val router = CloudModelRouter(
            listOf(provider),
            onOperationObserved = { observations.add(it) }
        )

        val result = router.submit(CloudReasoningRequest(
            "hello",
            taskDescription = "summarization",
            requiredSkills = setOf(ModelSkill.SUMMARIZATION)
        ))

        assertTrue(result.succeeded)
        assertEquals(1, observations.size)
        assertEquals("summarization", observations.single().taskCategory)
        assertEquals("model-x", observations.single().modelId)
        assertEquals("provider-a", observations.single().providerId)
        assertEquals(12, observations.single().inputTokens)
        assertEquals(8, observations.single().outputTokens)
        assertEquals(setOf(ModelSkill.SUMMARIZATION), observations.single().exercisedSkills)
        assertEquals(EvidenceQuality.UNVERIFIED, observations.single().evidenceQuality)
    }


    @Test
    fun `provider profile supplies model identity when completion omits it`() {
        val observations = mutableListOf<ModelOperationObservation>()
        val profile = ModelProfile(
            modelId = "declared-model",
            providerId = "provider-a",
            skills = setOf(ModelSkill.SUMMARIZATION),
            contextTokens = 4096
        )
        val provider = FakeCloudProvider(
            "provider-a",
            operationalProfile = profile
        ) { CloudResult.Success("answer", "provider-a", model = null) }
        val router = CloudModelRouter(
            listOf(provider),
            onOperationObserved = observations::add
        )

        assertTrue(router.submit(CloudReasoningRequest("summarize", taskDescription = "summarization")).succeeded)
        assertEquals("declared-model", observations.single().modelId)
    }

    private fun learnedSummarizationMemory(): ModelOperationalMemory {
        val memory = ModelOperationalMemory(minimumVerifiedSamples = 3)
        memory.register(
            ModelProfile(
                modelId = "model-a",
                providerId = "provider-a",
                skills = setOf(ModelSkill.SUMMARIZATION),
                contextTokens = 4096
            )
        )
        memory.register(
            ModelProfile(
                modelId = "model-b",
                providerId = "provider-b",
                skills = setOf(ModelSkill.SUMMARIZATION),
                contextTokens = 4096
            )
        )
        repeat(4) { index ->
            memory.observe(
                ModelOperationObservation(
                    taskCategory = "summarization",
                    strategy = ExecutionStrategy.MODEL,
                    modelId = "model-b",
                    providerId = "provider-b",
                    exercisedSkills = setOf(ModelSkill.SUMMARIZATION),
                    success = true,
                    quality = 0.95,
                    latencyMs = 80,
                    evidenceQuality = EvidenceQuality.SYSTEM_VERIFIED,
                    timestampMs = index.toLong() + 1L
                )
            )
        }
        return memory
    }

    @Test
    fun `operational recommendation is visible in shadow without changing the configured route`() {
        val memory = learnedSummarizationMemory()
        val providerA = succeeding("provider-a", "configured-primary")
        val providerB = succeeding("provider-b", "learned-better-model")
        val profileA = ModelProfile("model-a", "provider-a", setOf(ModelSkill.SUMMARIZATION), 4096)
        val profileB = ModelProfile("model-b", "provider-b", setOf(ModelSkill.SUMMARIZATION), 4096)
        val a = FakeCloudProvider(providerA.id, profileA) { providerA.generate(it) }
        val b = FakeCloudProvider(providerB.id, profileB) { providerB.generate(it) }
        val router = CloudModelRouter(
            listOf(a, b),
            preferredProviderId = "provider-a",
            operationalMemory = memory,
            automaticModelSelectionEnabled = false
        )

        val result = router.submit(
            CloudReasoningRequest(
                "summarize this",
                taskDescription = "summarization",
                requiredSkills = setOf(ModelSkill.SUMMARIZATION)
            )
        )

        assertEquals("provider-a", result.succeededProviderId)
        assertEquals("model-b", result.recommendation?.modelId)
        assertFalse(result.recommendation?.eligibleForAutomaticUse == true)
        assertEquals(1, a.calls)
        assertEquals(0, b.calls)
    }

    @Test
    fun `verified operational evidence can select a better model when automatic policy is explicitly enabled`() {
        val memory = learnedSummarizationMemory()
        val profileA = ModelProfile("model-a", "provider-a", setOf(ModelSkill.SUMMARIZATION), 4096)
        val profileB = ModelProfile("model-b", "provider-b", setOf(ModelSkill.SUMMARIZATION), 4096)
        val a = FakeCloudProvider("provider-a", profileA) {
            CloudResult.Success("answer from configured primary", "provider-a", model = "model-a")
        }
        val b = FakeCloudProvider("provider-b", profileB) {
            CloudResult.Success("answer from evidence-selected model", "provider-b", model = "model-b")
        }
        val router = CloudModelRouter(
            listOf(a, b),
            preferredProviderId = "provider-a",
            operationalMemory = memory,
            automaticModelSelectionEnabled = true
        )

        val result = router.submit(
            CloudReasoningRequest(
                "summarize this",
                taskDescription = "summarization",
                requiredSkills = setOf(ModelSkill.SUMMARIZATION)
            )
        )

        assertTrue(result.recommendation?.eligibleForAutomaticUse == true)
        assertEquals("model-b", result.recommendation?.modelId)
        assertEquals("provider-b", result.succeededProviderId)
        assertEquals(0, a.calls)
        assertEquals(1, b.calls)
    }

    @Test
    fun `rate limit marker heuristic matches ralph sh markers`() {
        val router = CloudModelRouter(listOf<CloudProvider>())
        assertTrue(router.isRateLimited("Quota exceeded"))
        assertTrue(router.isRateLimited("rate limit reached"))
        assertTrue(router.isRateLimited("capacity is busy"))
        assertTrue(router.isRateLimited("Cannot connect to host"))
        assertTrue(router.isRateLimited("model exhausted"))
        assertTrue(router.isRateLimited("HTTP 429"))
        assertFalse(router.isRateLimited("normal completion"))
    }

    @Test
    fun `router preserves provider token usage for caller side metering`() {
        val usage = CloudTokenUsage(
            inputTokens = 100,
            outputTokens = 40,
            cacheCreationInputTokens = 20,
            cacheReadInputTokens = 60
        )
        val provider = FakeCloudProvider("anthropic-claude") {
            CloudResult.Success(
                text = "bounded result",
                providerId = "anthropic-claude",
                usage = usage,
                requestId = "req-123",
                model = "claude-opus-5-5"
            )
        }
        val result = CloudModelRouter(listOf(provider)).submit(CloudReasoningRequest("task"))

        assertEquals(usage, result.usage)
        assertEquals("req-123", result.requestId)
        assertEquals("claude-opus-5-5", result.model)
    }

    @Test
    fun `no capability execution path exists - router exposes only reasoning text`() {
        val router = CloudModelRouter(listOf(succeeding("pool-a", "poolA")))

        val methods = CloudModelRouter::class.java.methods.map { it.name }
        val poolResultMethods = CloudModelRouter.PoolResult::class.java.methods.map { it.name }

        assertTrue("router must not execute capabilities directly", methods.none {
            it.contains("execute") || it.contains("capability") || it.contains("dispatch")
        })
        assertTrue("pool result must carry no action / capability handles", poolResultMethods.none {
            it.contains("execute") || it.contains("action") || it.contains("capability")
        })

        // The result of a successful submit is plain text — a reasoning feed
        // into CognitiveEngine, never a capability invocation.
        val result = router.submit(CloudReasoningRequest("think"))
        assertTrue(result.succeeded)
        assertTrue(result.text!!.startsWith("[poolA]"))
    }
}