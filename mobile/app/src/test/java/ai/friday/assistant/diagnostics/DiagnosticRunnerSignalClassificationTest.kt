package ai.friday.assistant.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticRunnerSignalClassificationTest {
    @Test
    fun offlineNetworkIsInformationalAndNeverAnError() {
        assertEquals(
            DiagnosticSeverity.INFO,
            classifyNetworkReachability(hasInternetCapability = false, isValidated = false)
        )
    }

    @Test
    fun unvalidatedInternetIsWarningAndValidatedInternetIsPass() {
        assertEquals(
            DiagnosticSeverity.WARNING,
            classifyNetworkReachability(hasInternetCapability = true, isValidated = false)
        )
        assertEquals(
            DiagnosticSeverity.PASS,
            classifyNetworkReachability(hasInternetCapability = true, isValidated = true)
        )
    }

    @Test
    fun validatedFlagWithoutInternetCapabilityDoesNotProduceFalsePass() {
        assertEquals(
            DiagnosticSeverity.INFO,
            classifyNetworkReachability(hasInternetCapability = false, isValidated = true)
        )
    }

    @Test
    fun explicitEngineErrorIsNotDowngradedToInfo() {
        assertEquals(
            DiagnosticSeverity.ERROR,
            classifyFailureSurfaceSeverity("Failures: ERROR — ENGINE: ERROR x1")
        )
    }

    @Test
    fun downAndDegradedCountsRemainErrors() {
        assertEquals(DiagnosticSeverity.ERROR, classifyFailureSurfaceSeverity("1 down, 0 degraded"))
        assertEquals(DiagnosticSeverity.ERROR, classifyFailureSurfaceSeverity("0 down, 2 degraded"))
    }

    @Test
    fun warningsRemainWarnings() {
        assertEquals(
            DiagnosticSeverity.WARNING,
            classifyFailureSurfaceSeverity("Failures: WARNING — STORAGE x2")
        )
    }

    @Test
    fun cleanAndUnknownStatesAreNotConfused() {
        assertEquals(DiagnosticSeverity.PASS, classifyFailureSurfaceSeverity("Failures: none"))
        assertEquals(DiagnosticSeverity.INFO, classifyFailureSurfaceSeverity("FailureSurface status unavailable"))
    }
}


class DiagnosticExperimentPlannerTest {
    @Test
    fun ranksByInformationGainAdjustedForCostAndRisk() {
        val cheap = DiagnosticExperiment("cheap", "model", "Check model metadata", 0.8, 0.1, 0.05, true)
        val expensive = DiagnosticExperiment("expensive", "model", "Restart worker", 0.9, 0.8, 0.1, true)
        val plan = DiagnosticExperimentPlanner.plan(listOf(expensive, cheap))
        assertEquals("cheap", plan.ranked.first().id)
    }

    @Test
    fun blocksUnsafeOrUnreadyExperimentsAndKeepsThemVisible() {
        val safe = DiagnosticExperiment("safe", "model", "Read runtime status", 0.7, 0.1, 0.0, true)
        val gated = DiagnosticExperiment("gated", "system", "Restart privileged service", 1.0, 0.1, 0.9, true)
        val waiting = DiagnosticExperiment("waiting", "storage", "Inspect imported model", 0.8, 0.1, 0.0, false)
        val plan = DiagnosticExperimentPlanner.plan(listOf(safe, gated, waiting))
        assertEquals(listOf("safe"), plan.automatic.map { it.id })
        assertEquals(setOf("gated", "waiting"), plan.ownerGated.map { it.id }.toSet())
    }

    @Test
    fun groupsIndependentExperimentsInParallelWithoutOverlappingResourceLocks() {
        val candidates = listOf(
            DiagnosticExperiment("a", "model", "Read metadata", 0.9, 0.1, 0.0, true, resourceLocks = setOf("model-file")),
            DiagnosticExperiment("b", "memory", "Sample memory", 0.8, 0.1, 0.0, true, resourceLocks = setOf("memory")),
            DiagnosticExperiment("c", "model", "Load model", 0.7, 0.1, 0.0, true, resourceLocks = setOf("model-file"))
        )
        val plan = DiagnosticExperimentPlanner.plan(candidates, maxParallel = 3)
        assertEquals(listOf("a", "b"), plan.parallelBatches.first().map { it.id })
        assertEquals(listOf("c"), plan.parallelBatches[1].map { it.id })
    }
}
