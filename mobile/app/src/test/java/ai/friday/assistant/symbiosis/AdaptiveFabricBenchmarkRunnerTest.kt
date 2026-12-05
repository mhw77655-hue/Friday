package ai.friday.assistant.symbiosis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveFabricBenchmarkRunnerTest {
    @Test
    fun `suite requires two architecture classes and unique workload IDs`() {
        val runner = AdaptiveFabricBenchmarkRunner(warmupRuns = 0, measuredRuns = 3)
        val workload = AdaptiveBenchmarkWorkload(
            "dense", "dense-transformer",
            { AdaptiveBenchmarkOutcome(true, 0.99, 100, 20) },
            { AdaptiveBenchmarkOutcome(true, 0.99, 90, 18) }
        )
        assertThrows(IllegalArgumentException::class.java) { runner.runSuite(listOf(workload)) }
        assertThrows(IllegalArgumentException::class.java) {
            runner.runSuite(listOf(workload, workload.copy(id = "ssm", architectureClass = "dense-transformer")))
        }
    }

    @Test
    fun `paired measurements report real outcomes and baseline improvements`() {
        var tick = 0L
        val runner = AdaptiveFabricBenchmarkRunner(
            warmupRuns = 1,
            measuredRuns = 5,
            nanoTime = { tick.also { tick += 10L } }
        )
        val dense = AdaptiveBenchmarkWorkload(
            "dense", "dense-transformer",
            { AdaptiveBenchmarkOutcome(true, 0.98, 1_000, 500) },
            { AdaptiveBenchmarkOutcome(true, 0.98, 800, 400) }
        )
        val stateSpace = AdaptiveBenchmarkWorkload(
            "ssm", "state-space",
            { AdaptiveBenchmarkOutcome(true, 0.95, 700, 300) },
            { AdaptiveBenchmarkOutcome(false, 0.90, 600, 250) }
        )
        val reports = runner.runSuite(listOf(dense, stateSpace))
        assertEquals(2, reports.size)
        assertEquals(5, reports.first().baseline.trials.size)
        assertEquals(10L, reports.first().baseline.medianLatencyNanos)
        assertEquals(20.0, reports.first().memoryImprovementPercent, 0.0001)
        assertEquals(20.0, reports.first().energyImprovementPercent, 0.0001)
        assertEquals(1.0, reports.first().adaptive.successRate, 0.0)
        assertTrue(reports.last().successRateDelta < 0.0)
    }
}
