package ai.friday.assistant.cloud

import org.junit.Assert.*
import org.junit.Test

class ModelOperationalMemoryTest {
    private fun task() = OperationalTask(
        category = "summarization",
        requiredSkills = setOf(ModelSkill.SUMMARIZATION),
        estimatedInputTokens = 1200,
        estimatedOutputTokens = 200,
        latencyBudgetMs = 5_000,
        qualityFloor = 0.75
    )

    @Test fun coldStartNeverClaimsAutomaticAuthority() {
        val memory = ModelOperationalMemory(minimumVerifiedSamples = 3)
        memory.register(ModelProfile("small", "local-cloud", setOf(ModelSkill.SUMMARIZATION), 4096))
        val recommendation = memory.recommend(task(), allowAutomaticControl = true)
        assertEquals(ExecutionStrategy.MODEL, recommendation.strategy)
        assertEquals("small", recommendation.modelId)
        assertFalse(recommendation.eligibleForAutomaticUse)
        assertTrue(recommendation.reasons.any { it.contains("Cold start") })
    }

    @Test fun verifiedNoModelRouteCanOutrankModelInvocation() {
        val memory = ModelOperationalMemory(minimumVerifiedSamples = 3)
        memory.register(ModelProfile("large", "provider", setOf(ModelSkill.SUMMARIZATION), 8192))
        repeat(5) { index ->
            memory.observe(ModelOperationObservation(
                taskCategory = "summarization",
                strategy = ExecutionStrategy.CACHED_PROCEDURE,
                success = true,
                quality = 0.94,
                latencyMs = 30,
                evidenceQuality = EvidenceQuality.REGRESSION_VERIFIED,
                timestampMs = index.toLong() + 1
            ))
        }
        repeat(5) { index ->
            memory.observe(ModelOperationObservation(
                taskCategory = "summarization",
                strategy = ExecutionStrategy.MODEL,
                modelId = "large",
                exercisedSkills = setOf(ModelSkill.SUMMARIZATION),
                success = true,
                quality = 0.85,
                latencyMs = 1500,
                estimatedCost = 0.15,
                evidenceQuality = EvidenceQuality.SYSTEM_VERIFIED,
                timestampMs = index.toLong() + 10
            ))
        }
        val recommendation = memory.recommend(task(), allowAutomaticControl = true)
        assertEquals(ExecutionStrategy.CACHED_PROCEDURE, recommendation.strategy)
        assertNull(recommendation.modelId)
        assertTrue(recommendation.eligibleForAutomaticUse)
    }

    @Test fun userCorrectionIsNegativeEvidenceEvenIfExecutorSaysSuccess() {
        val memory = ModelOperationalMemory(minimumVerifiedSamples = 1)
        memory.register(ModelProfile("model-a", "provider", setOf(ModelSkill.SUMMARIZATION), 4096))
        memory.observe(ModelOperationObservation(
            taskCategory = "summarization",
            strategy = ExecutionStrategy.MODEL,
            modelId = "model-a",
            exercisedSkills = setOf(ModelSkill.SUMMARIZATION),
            success = true,
            quality = 1.0,
            latencyMs = 100,
            evidenceQuality = EvidenceQuality.USER_CONFIRMED,
            userCorrection = true
        ))
        val stats = memory.snapshot().performance.values.single()
        assertEquals(0L, stats.successes)
        assertTrue(stats.qualityEwma <= 0.25)
    }

    @Test fun snapshotRestorePreservesLearnedExperienceAcrossRestarts() {
        val first = ModelOperationalMemory(minimumVerifiedSamples = 2)
        first.register(ModelProfile("model-a", "provider", setOf(ModelSkill.SUMMARIZATION), 4096))
        repeat(3) {
            first.observe(ModelOperationObservation(
                taskCategory = "summarization",
                strategy = ExecutionStrategy.MODEL,
                modelId = "model-a",
                exercisedSkills = setOf(ModelSkill.SUMMARIZATION),
                success = true,
                quality = 0.92,
                latencyMs = 700,
                evidenceQuality = EvidenceQuality.SYSTEM_VERIFIED
            ))
        }
        val restored = ModelOperationalMemory(minimumVerifiedSamples = 2)
        restored.restore(first.snapshot())
        assertEquals(first.snapshot(), restored.snapshot())
        assertTrue(restored.recommend(task(), allowAutomaticControl = true).eligibleForAutomaticUse)
    }


    @Test fun unverifiedSuccessDoesNotInflateLearnedQualityOrSuccessProbability() {
        val memory = ModelOperationalMemory()
        memory.register(ModelProfile("model-a", "provider", setOf(ModelSkill.SUMMARIZATION), 4096))
        repeat(10) {
            memory.observe(ModelOperationObservation(
                taskCategory = "summarization",
                strategy = ExecutionStrategy.MODEL,
                modelId = "model-a",
                exercisedSkills = setOf(ModelSkill.SUMMARIZATION),
                success = true,
                quality = 1.0,
                latencyMs = 100,
                evidenceQuality = EvidenceQuality.UNVERIFIED
            ))
        }
        val stats = memory.snapshot().performance.values.single()
        assertEquals(10L, stats.attempts)
        assertEquals(0L, stats.successes)
        assertEquals(0L, stats.verifiedAttempts)
        assertEquals(0.5, stats.successProbability, 0.0001)
        assertEquals(0.5, stats.qualityEwma, 0.0001)
    }

    @Test fun incompatibleModelsAreNeverSelected() {
        val memory = ModelOperationalMemory()
        memory.register(ModelProfile("vision-only", "provider", setOf(ModelSkill.VISION), 8192))
        val recommendation = memory.recommend(task())
        assertEquals(ExecutionStrategy.DEFER, recommendation.strategy)
        assertNull(recommendation.modelId)
    }

    @Test fun unverifiedExperienceDoesNotUnlockAutomaticRouting() {
        val memory = ModelOperationalMemory(minimumVerifiedSamples = 2)
        memory.register(ModelProfile("model-a", "provider", setOf(ModelSkill.SUMMARIZATION), 4096))
        repeat(10) {
            memory.observe(ModelOperationObservation(
                taskCategory = "summarization",
                strategy = ExecutionStrategy.MODEL,
                modelId = "model-a",
                exercisedSkills = setOf(ModelSkill.SUMMARIZATION),
                success = true,
                quality = 0.99,
                latencyMs = 100,
                evidenceQuality = EvidenceQuality.UNVERIFIED
            ))
        }
        assertFalse(memory.recommend(task(), allowAutomaticControl = true).eligibleForAutomaticUse)
    }
}
