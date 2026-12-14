package ai.friday.assistant.sandbox

import ai.friday.assistant.selfrepair.SourcePatch

/**
 * Gate 2: isolated stress-test sandbox between diagnose/repair and
 * [ai.friday.assistant.validation.PromotionGate].
 *
 * Takes a repaired candidate (a [SourcePatch] produced by
 * [ai.friday.assistant.selfrepair.SelfRepairLoop]) and runs a faithful executable
 * representation against deliberately adversarial inputs. A backend may
 * report pass only if the executed artifact is demonstrably derived from the
 * supplied patch. A synthetic always-successful spec is not verification.
 *
 * This gate is additional evidence, not a replacement for compiling and
 * testing the actual patched source in the repository's CI environment.
 *
 * Current implementations fail closed:
 *  - [LocalTestSandboxExecutor] rejects because the in-process spec harness
 *    cannot prove that an executable artifact was derived from the source patch.
 *  - [CloudVmSandboxExecutor] is a deprecated compatibility adapter and always
 *    rejects. Friday does not provision or depend on an external VM.
 *
 * A test-only fake may be injected in unit tests to verify gate ordering, but
 * that fake is not evidence that a real source patch is safe.
 *
 * This subsystem is TEST-AND-TOOLING-ONLY: not instantiated in the live
 * [ai.friday.assistant.FridayEngine].
 */
interface SandboxExecutor {

    /** Result of a stress test run. */
    data class StressResult(
        val passed: Boolean,
        val failures: List<StressFailure> = emptyList(),
        val log: List<String> = emptyList()
    )

    /** One adversarial-input failure. */
    data class StressFailure(
        val input: Map<String, Any>,
        val expected: String,
        val actual: String,
        val description: String
    )

    /**
     * Run the repaired candidate against adversarial inputs in isolation.
     *
     * @param patch the source patch produced by the repair step
     * @param candidateDescription human-readable description of what the
     *   candidate is supposed to do (used to select adversarial input
     *   patterns)
     * @return [StressResult] — [StressResult.passed] == true means the
     *   candidate survived the adversarial run; false means it was caught
     *   and must be rolled back before [PromotionGate] ever sees it.
     */
    suspend fun stressTest(
        patch: SourcePatch,
        candidateDescription: String
    ): StressResult
}
