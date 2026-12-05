package ai.friday.assistant.symbiosis

import kotlin.math.ceil

/** Actual result emitted by a workload adapter after executing its operation. */
data class AdaptiveBenchmarkOutcome(
    val succeeded: Boolean,
    val qualityScore: Double,
    val peakMemoryBytes: Long,
    val energyMicroJoules: Long
) {
    init {
        require(qualityScore.isFinite() && qualityScore in 0.0..1.0)
        require(peakMemoryBytes >= 0L && energyMicroJoules >= 0L)
    }
}

data class AdaptiveBenchmarkTrial(
    val latencyNanos: Long,
    val outcome: AdaptiveBenchmarkOutcome
) {
    init { require(latencyNanos >= 0L) }
}

data class AdaptiveBenchmarkSummary(
    val implementationId: String,
    val trials: List<AdaptiveBenchmarkTrial>,
    val successRate: Double,
    val medianLatencyNanos: Long,
    val p95LatencyNanos: Long,
    val medianPeakMemoryBytes: Long,
    val medianEnergyMicroJoules: Long,
    val medianQualityScore: Double
)

data class AdaptiveBenchmarkComparison(
    val workloadId: String,
    val architectureClass: String,
    val baseline: AdaptiveBenchmarkSummary,
    val adaptive: AdaptiveBenchmarkSummary,
    val latencyImprovementPercent: Double,
    val memoryImprovementPercent: Double,
    val energyImprovementPercent: Double,
    val qualityDelta: Double,
    val successRateDelta: Double
)

data class AdaptiveBenchmarkWorkload(
    val id: String,
    val architectureClass: String,
    val baseline: () -> AdaptiveBenchmarkOutcome,
    val adaptive: () -> AdaptiveBenchmarkOutcome
) {
    init { require(id.isNotBlank() && architectureClass.isNotBlank()) }
}

/**
 * Paired, warm-started benchmark runner. Workload closures must execute the real
 * baseline/adaptive adapters; resource counters and quality scores must come
 * from the host/model adapter, never from estimates or fabricated fixtures.
 *
 * This class records measurements. It does not itself make a device benchmark
 * result true: the caller must bind real process/energy/quality probes and retain
 * the device/build/model provenance alongside the returned report.
 */
class AdaptiveFabricBenchmarkRunner(
    private val warmupRuns: Int = 2,
    private val measuredRuns: Int = 9,
    private val nanoTime: () -> Long = System::nanoTime
) {
    init {
        require(warmupRuns >= 0)
        require(measuredRuns >= 3)
    }

    fun runSuite(workloads: List<AdaptiveBenchmarkWorkload>): List<AdaptiveBenchmarkComparison> {
        require(workloads.isNotEmpty())
        require(workloads.map { it.id }.distinct().size == workloads.size) {
            "Benchmark workload IDs must be unique."
        }
        require(workloads.map { it.architectureClass }.distinct().size >= 2) {
            "A universal-fabric benchmark suite requires at least two architecture classes."
        }
        return workloads.map(::run)
    }

    fun run(workload: AdaptiveBenchmarkWorkload): AdaptiveBenchmarkComparison {
        repeat(warmupRuns) {
            workload.baseline()
            workload.adaptive()
        }
        val baseline = ArrayList<AdaptiveBenchmarkTrial>(measuredRuns)
        val adaptive = ArrayList<AdaptiveBenchmarkTrial>(measuredRuns)
        repeat(measuredRuns) { index ->
            // Alternate order to reduce systematic thermal/order bias.
            if (index % 2 == 0) {
                baseline += measure(workload.baseline)
                adaptive += measure(workload.adaptive)
            } else {
                adaptive += measure(workload.adaptive)
                baseline += measure(workload.baseline)
            }
        }
        val baseSummary = summarize("baseline", baseline)
        val adaptiveSummary = summarize("adaptive", adaptive)
        return AdaptiveBenchmarkComparison(
            workloadId = workload.id,
            architectureClass = workload.architectureClass,
            baseline = baseSummary,
            adaptive = adaptiveSummary,
            latencyImprovementPercent = improvement(baseSummary.medianLatencyNanos.toDouble(), adaptiveSummary.medianLatencyNanos.toDouble()),
            memoryImprovementPercent = improvement(baseSummary.medianPeakMemoryBytes.toDouble(), adaptiveSummary.medianPeakMemoryBytes.toDouble()),
            energyImprovementPercent = improvement(baseSummary.medianEnergyMicroJoules.toDouble(), adaptiveSummary.medianEnergyMicroJoules.toDouble()),
            qualityDelta = adaptiveSummary.medianQualityScore - baseSummary.medianQualityScore,
            successRateDelta = adaptiveSummary.successRate - baseSummary.successRate
        )
    }

    private fun measure(operation: () -> AdaptiveBenchmarkOutcome): AdaptiveBenchmarkTrial {
        val start = nanoTime()
        val outcome = operation()
        val elapsed = (nanoTime() - start).coerceAtLeast(0L)
        return AdaptiveBenchmarkTrial(elapsed, outcome)
    }

    private fun summarize(id: String, trials: List<AdaptiveBenchmarkTrial>): AdaptiveBenchmarkSummary {
        fun median(values: List<Long>): Long {
            val sorted = values.sorted()
            return sorted[sorted.size / 2]
        }
        val latencies = trials.map { it.latencyNanos }
        val p95 = latencies.sorted()[ceil(latencies.size * 0.95).toInt().coerceAtMost(latencies.lastIndex)]
        return AdaptiveBenchmarkSummary(
            implementationId = id,
            trials = trials.toList(),
            successRate = trials.count { it.outcome.succeeded }.toDouble() / trials.size,
            medianLatencyNanos = median(latencies),
            p95LatencyNanos = p95,
            medianPeakMemoryBytes = median(trials.map { it.outcome.peakMemoryBytes }),
            medianEnergyMicroJoules = median(trials.map { it.outcome.energyMicroJoules }),
            medianQualityScore = trials.map { it.outcome.qualityScore }.sorted()[trials.size / 2]
        )
    }

    private fun improvement(baseline: Double, candidate: Double): Double =
        if (baseline <= 0.0) 0.0 else ((baseline - candidate) / baseline) * 100.0
}
