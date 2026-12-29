package ai.friday.assistant.symbiosis

import java.io.File
import java.util.Properties
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val PREDICTOR_ACTION_VERSION = "3"
private const val MIN_PREDICTOR_SAMPLES = 24L
private const val PREDICTOR_REQUIRED_ADVANTAGE = 0.9
private const val MIN_PREDICTOR_BASELINE_ERROR = 0.001
private const val MAX_PREDICTIVE_RESERVE_MB = 256L
private const val MAX_ENCODED_HOST_MEMORY_MB = 4096L

internal fun encodeSymbioticControlAction(before: OrganStrategy, after: OrganStrategy): DoubleArray =
    doubleArrayOf(
        ((after.contextBudget - before.contextBudget) / 4096.0).coerceIn(-1.0, 1.0),
        ((after.chunkSize - before.chunkSize) / 1024.0).coerceIn(-1.0, 1.0),
        (after.backgroundWeight - before.backgroundWeight).coerceIn(-1.0, 1.0),
        ((after.concurrency - before.concurrency) / 4.0).coerceIn(-1.0, 1.0)
    )

enum class SymbioticOrgan { REASONING, SPEECH_INPUT, SPEECH_OUTPUT, MEMORY, VISION, BACKGROUND }

data class OrganStrategy(
    val contextBudget: Int = 2048,
    val concurrency: Int = 1,
    val chunkSize: Int = 256,
    val backgroundWeight: Double = 0.25,
    val successfulRuns: Long = 0L,
    val failedRuns: Long = 0L,
    val latencyEmaMs: Double = 0.0,
    val memoryPeakMb: Long = 0L,
    val rewardEma: Double = 0.0
)

data class LiquidHostState(
    val availableMemoryMb: Long,
    val cpuLoad: Double,
    val thermalPressure: Double,
    val batteryPercent: Int,
    val charging: Boolean,
    /** False when CPU telemetry is unavailable; never infer low load from a missing sample. */
    val cpuLoadMeasured: Boolean = true,
    /** True only for Android LMK, fresh PSI pressure, or observed OOM evidence. */
    val memoryPressureObserved: Boolean = false
)

data class LiquidSymbiosisSnapshot(
    val generation: Long,
    val host: LiquidHostState?,
    val organs: Map<SymbioticOrgan, OrganStrategy>,
    val lastAdaptation: String,
    val lastPredictionError: Double,
    val baselinePredictionError: Double = 0.0,
    val predictorSamples: Long = 0L,
    val predictiveAdmissionReserveMb: Long = 0L,
    val memoryPredictionError: Double = 0.0,
    val memoryBaselinePredictionError: Double = 0.0
)

/**
 * Bounded action-conditioned residual forward model for phone-state dynamics.
 *
 * The fixed normalized state is predicted as a delta from the current state.
 * This makes persistence (zero state change) an explicit baseline. Online
 * calibration is measured against the actual next state, before training, so
 * the model cannot report confidence merely because a smoothed teacher target
 * follows it. The model is JEPA-inspired, not a neural or vision-scale JEPA.
 */
class JepaLatentPredictor(
    private val dimensions: Int = 6,
    private val actionDimensions: Int = 4,
    private val learningRate: Double = 0.015,
    private val replayCapacity: Int = 24,
    private val replayPasses: Int = 2
) {
    private data class Transition(val input: DoubleArray, val targetDelta: DoubleArray)

    private var weights = Array(dimensions) { DoubleArray(dimensions + actionDimensions + 1) }
    private val replay = ArrayDeque<Transition>()
    private var samples = 0L
    private var errorEma = 0.0
    private var baselineErrorEma = 0.0
    private var errorEmaByDimension = DoubleArray(dimensions)
    private var baselineErrorEmaByDimension = DoubleArray(dimensions)

    init {
        require(dimensions > 0 && actionDimensions > 0)
        require(learningRate > 0.0 && learningRate <= 0.1)
        require(replayCapacity > 0 && replayPasses > 0)
    }

    @Synchronized
    fun observe(current: DoubleArray, action: Double, next: DoubleArray): Double =
        observe(current, DoubleArray(actionDimensions) { if (it == 0) action else 0.0 }, next)

    @Synchronized
    fun observe(current: DoubleArray, action: DoubleArray, next: DoubleArray): Double {
        require(current.size == dimensions && next.size == dimensions)
        require(action.size == actionDimensions)
        require(current.all { it.isFinite() } && next.all { it.isFinite() } && action.all { it.isFinite() })

        val currentState = current.map { it.coerceIn(0.0, 1.0) }.toDoubleArray()
        val nextState = next.map { it.coerceIn(0.0, 1.0) }.toDoubleArray()
        val targetDelta = DoubleArray(dimensions) { nextState[it] - currentState[it] }
        val input = features(currentState, action)

        // Prequential calibration: score the forecast before this transition
        // is admitted to replay or used for gradient updates.
        val beforeUpdate = forward(input)
        val error = rootMeanSquare(beforeUpdate, targetDelta)
        val baselineError = rootMeanSquare(DoubleArray(dimensions), targetDelta)

        replay.addLast(Transition(input, targetDelta))
        while (replay.size > replayCapacity) replay.removeFirst()
        repeat(replayPasses) { replay.forEach(::trainOne) }

        errorEma = if (samples == 0L) error else errorEma * 0.9 + error * 0.1
        baselineErrorEma = if (samples == 0L) baselineError else baselineErrorEma * 0.9 + baselineError * 0.1
        for (index in 0 until dimensions) {
            val dimensionError = abs(beforeUpdate[index] - targetDelta[index])
            val dimensionBaselineError = abs(targetDelta[index])
            errorEmaByDimension[index] = if (samples == 0L) dimensionError
                else errorEmaByDimension[index] * 0.9 + dimensionError * 0.1
            baselineErrorEmaByDimension[index] = if (samples == 0L) dimensionBaselineError
                else baselineErrorEmaByDimension[index] * 0.9 + dimensionBaselineError * 0.1
        }
        samples++
        return error
    }

    @Synchronized
    fun predict(current: DoubleArray, action: Double): DoubleArray =
        predict(current, DoubleArray(actionDimensions) { if (it == 0) action else 0.0 })

    @Synchronized
    fun predict(current: DoubleArray, action: DoubleArray): DoubleArray {
        require(current.size == dimensions && action.size == actionDimensions)
        require(current.all { it.isFinite() } && action.all { it.isFinite() })
        val state = current.map { it.coerceIn(0.0, 1.0) }.toDoubleArray()
        val delta = forward(features(state, action))
        return DoubleArray(dimensions) { (state[it] + delta[it]).coerceIn(0.0, 1.0) }
    }

    /** Bounded latent rollout for comparing candidate operating-action sequences. */
    @Synchronized
    fun rollout(current: DoubleArray, actions: List<DoubleArray>): List<DoubleArray> {
        require(current.size == dimensions)
        require(actions.size <= 8) { "A phone-side rollout is capped at eight steps" }
        var state = current.copyOf()
        return actions.map { action ->
            state = predict(state, action)
            state.copyOf()
        }
    }

    @Synchronized fun predictionErrorEma(): Double = errorEma
    @Synchronized fun baselineErrorEma(): Double = baselineErrorEma
    @Synchronized fun predictionErrorEma(dimension: Int): Double =
        errorEmaByDimension.getOrElse(dimension) { Double.POSITIVE_INFINITY }
    @Synchronized fun baselineErrorEma(dimension: Int): Double =
        baselineErrorEmaByDimension.getOrElse(dimension) { 0.0 }
    @Synchronized fun sampleCount(): Long = samples
    @Synchronized fun replaySize(): Int = replay.size

    @Synchronized
    fun beatsPersistence(
        minimumSamples: Long = 24L,
        requiredAdvantage: Double = 0.9,
        minimumBaselineError: Double = 0.001
    ): Boolean = samples >= minimumSamples &&
        baselineErrorEma.isFinite() && baselineErrorEma > minimumBaselineError &&
        errorEma.isFinite() && errorEma < baselineErrorEma * requiredAdvantage

    @Synchronized
    fun beatsPersistenceForDimension(
        dimension: Int,
        minimumSamples: Long = 24L,
        requiredAdvantage: Double = 0.9,
        minimumBaselineError: Double = 0.001
    ): Boolean {
        if (dimension !in 0 until dimensions || samples < minimumSamples) return false
        val baseline = baselineErrorEmaByDimension[dimension]
        val model = errorEmaByDimension[dimension]
        return baseline.isFinite() && baseline > minimumBaselineError &&
            model.isFinite() && model < baseline * requiredAdvantage
    }

    @Synchronized
    fun exportState(): Map<String, String> = buildMap {
        put("modelVersion", "3")
        put("samples", samples.toString())
        put("errorEma", errorEma.toString())
        put("baselineErrorEma", baselineErrorEma.toString())
        errorEmaByDimension.forEachIndexed { index, value -> put("errorEma.dimension.$index", value.toString()) }
        baselineErrorEmaByDimension.forEachIndexed { index, value ->
            put("baselineErrorEma.dimension.$index", value.toString())
        }
        put("replaySize", replay.size.toString())
        weights.forEachIndexed { row, values -> put("weights.$row", values.joinToString(",")) }
        replay.forEachIndexed { index, transition ->
            put("replay.$index.input", transition.input.joinToString(","))
            put("replay.$index.targetDelta", transition.targetDelta.joinToString(","))
        }
    }

    @Synchronized
    fun restoreState(state: Map<String, String>) {
        if (state["modelVersion"] != "3") return
        samples = state["samples"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        errorEma = state["errorEma"]?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        baselineErrorEma = state["baselineErrorEma"]?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        errorEmaByDimension = DoubleArray(dimensions) { index ->
            state["errorEma.dimension.$index"]?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        }
        baselineErrorEmaByDimension = DoubleArray(dimensions) { index ->
            state["baselineErrorEma.dimension.$index"]?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        }
        weights.indices.forEach { row ->
            parseVector(state["weights.$row"], dimensions + actionDimensions + 1)
                ?.copyInto(weights[row])
        }
        replay.clear()
        val count = (state["replaySize"]?.toIntOrNull() ?: 0).coerceIn(0, replayCapacity)
        repeat(count) { index ->
            val input = parseVector(state["replay.$index.input"], dimensions + actionDimensions + 1)
            val targetDelta = parseVector(state["replay.$index.targetDelta"], dimensions)
            if (input != null && targetDelta != null) replay.addLast(Transition(input, targetDelta))
        }
    }

    private fun features(current: DoubleArray, action: DoubleArray): DoubleArray =
        current.copyOf() + action.map { it.coerceIn(-1.0, 1.0) }.toDoubleArray() + doubleArrayOf(1.0)

    private fun forward(input: DoubleArray): DoubleArray =
        DoubleArray(dimensions) { row ->
            weights[row].indices.sumOf { col -> weights[row][col] * input[col] }.coerceIn(-1.0, 1.0)
        }

    private fun trainOne(sample: Transition) {
        val prediction = forward(sample.input)
        for (row in 0 until dimensions) {
            val error = (prediction[row] - sample.targetDelta[row]).coerceIn(-0.25, 0.25)
            for (col in sample.input.indices) {
                val decay = if (col == sample.input.lastIndex) 0.0 else weights[row][col] * 0.0001
                weights[row][col] = (weights[row][col] - learningRate *
                    (error * sample.input[col] + decay)).coerceIn(-4.0, 4.0)
            }
        }
    }

    private fun rootMeanSquare(a: DoubleArray, b: DoubleArray): Double {
        val sum = a.indices.sumOf { index ->
            val delta = a[index] - b[index]
            delta * delta
        }
        return kotlin.math.sqrt(sum / dimensions)
    }

    private fun parseVector(raw: String?, expectedSize: Int): DoubleArray? {
        val values = raw?.split(",")?.mapNotNull { it.toDoubleOrNull() } ?: return null
        if (values.size != expectedSize || values.any { !it.isFinite() }) return null
        return values.toDoubleArray()
    }
}

/** Persistent online adaptation driven by real host observations and organ outcomes. */
class LiquidSymbiosisEngine(private val persistenceFile: File? = null) {
    private val strategies = SymbioticOrgan.entries.associateWith { OrganStrategy() }.toMutableMap()
    private var host: LiquidHostState? = null
    private var generation = 0L
    private var lastAdaptation = "Awaiting live phone observations"
    private val predictor = JepaLatentPredictor()
    private var previousLatent: DoubleArray? = null
    private var previousAction = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
    private var lastPersistAtMs = 0L

    init { restore() }

    @Synchronized
    fun observeHost(state: LiquidHostState): LiquidSymbiosisSnapshot {
        host = state.copy(
            availableMemoryMb = state.availableMemoryMb.coerceAtLeast(0L),
            cpuLoad = state.cpuLoad.coerceIn(0.0, 100.0),
            thermalPressure = state.thermalPressure.coerceIn(0.0, 1.0),
            batteryPercent = state.batteryPercent.coerceIn(0, 100)
        )
        val latent = encode(host!!)
        if (host!!.cpuLoadMeasured) {
            previousLatent?.let { previous -> predictor.observe(previous, previousAction, latent) }
            previousLatent = latent
        } else {
            // Do not train the host predictor on an invented CPU value.
            previousLatent = null
        }
        previousAction = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        val beforeReasoning = strategies.getValue(SymbioticOrgan.REASONING)
        val beforeBackground = strategies.getValue(SymbioticOrgan.BACKGROUND)
        adaptToHost(host!!)
        val afterReasoning = strategies.getValue(SymbioticOrgan.REASONING)
        val afterBackground = strategies.getValue(SymbioticOrgan.BACKGROUND)
        accumulatePreviousAction(
            doubleArrayOf(
                ((afterReasoning.contextBudget - beforeReasoning.contextBudget) / 4096.0).coerceIn(-1.0, 1.0),
                ((afterReasoning.chunkSize - beforeReasoning.chunkSize) / 1024.0).coerceIn(-1.0, 1.0),
                (afterBackground.backgroundWeight - beforeBackground.backgroundWeight).coerceIn(-1.0, 1.0),
                ((afterReasoning.concurrency - beforeReasoning.concurrency) / 4.0).coerceIn(-1.0, 1.0)
            )
        )
        persist()
        return snapshot()
    }

    @Synchronized
    fun recordOutcome(
        organ: SymbioticOrgan,
        succeeded: Boolean,
        latencyMs: Long,
        peakMemoryMb: Long = 0L,
        qualityReward: Double? = null
    ): LiquidSymbiosisSnapshot {
        val old = strategies.getValue(organ)
        val runs = old.successfulRuns + old.failedRuns
        val reward = qualityReward?.coerceIn(-1.0, 1.0) ?: if (succeeded) 0.25 else -0.75
        val nextReward = if (runs == 0L) reward else old.rewardEma * 0.85 + reward * 0.15
        val latency = latencyMs.coerceAtLeast(0L).toDouble()
        strategies[organ] = old.copy(
            successfulRuns = old.successfulRuns + if (succeeded) 1L else 0L,
            failedRuns = old.failedRuns + if (succeeded) 0L else 1L,
            latencyEmaMs = if (runs == 0L) latency else old.latencyEmaMs * 0.8 + latency * 0.2,
            memoryPeakMb = max(old.memoryPeakMb, peakMemoryMb.coerceAtLeast(0L)),
            rewardEma = nextReward
        )
        adaptOrgan(organ)
        val updated = strategies.getValue(organ)
        // The forward model receives only controllable strategy changes. Reward
        // is an observed outcome and must never leak into the action input.
        accumulatePreviousAction(encodeSymbioticControlAction(old, updated))
        generation++
        lastAdaptation = "$organ learned from ${if (succeeded) "success" else "failure"}"
        persist(force = true)
        return snapshot()
    }

    @Synchronized fun strategy(organ: SymbioticOrgan): OrganStrategy = strategies.getValue(organ)

    /**
     * Converts learned reasoning failures/context contraction into a bounded
     * extra admission reserve. This makes the learned organ strategy affect
     * the real ModelManager wake gate instead of remaining display-only data.
     */
    @Synchronized
    fun additionalAdmissionReserveMb(organ: SymbioticOrgan): Long {
        val learned = strategies.getValue(organ)
        val contextPenalty = (2048 - learned.contextBudget).coerceAtLeast(0) / 4
        val failurePressure = (learned.failedRuns - learned.successfulRuns)
            .coerceAtLeast(0L) * 64L
        return (
            contextPenalty.toLong() + failurePressure + predictiveAdmissionReserveMb()
        ).coerceIn(0L, 512L)
    }

    /** True only while the learned background strategy grants non-zero budget. */
    @Synchronized
    fun backgroundWorkAllowed(): Boolean =
        strategies.getValue(SymbioticOrgan.BACKGROUND).backgroundWeight > 0.0

    @Synchronized
    fun snapshot() = LiquidSymbiosisSnapshot(
        generation = generation,
        host = host,
        organs = strategies.toMap(),
        lastAdaptation = lastAdaptation,
        lastPredictionError = predictor.predictionErrorEma(),
        baselinePredictionError = predictor.baselineErrorEma(),
        predictorSamples = predictor.sampleCount(),
        predictiveAdmissionReserveMb = predictiveAdmissionReserveMb(),
        memoryPredictionError = predictor.predictionErrorEma(0),
        memoryBaselinePredictionError = predictor.baselineErrorEma(0)
    )

    private fun accumulatePreviousAction(delta: DoubleArray) {
        previousAction = DoubleArray(4) { index ->
            (previousAction[index] + delta[index]).coerceIn(-1.0, 1.0)
        }
    }

    /**
     * A forecast may only tighten admission after a full replay window and
     * after beating the zero-change persistence baseline on prequential error.
     * It can never increase the available memory budget or bypass existing gates.
     */
    private fun predictiveAdmissionReserveMb(): Long {
        val currentHost = host ?: return 0L
        if (currentHost.availableMemoryMb > MAX_ENCODED_HOST_MEMORY_MB) return 0L
        if (!currentHost.cpuLoadMeasured || !predictor.beatsPersistenceForDimension(
                dimension = 0,
                minimumSamples = MIN_PREDICTOR_SAMPLES,
                requiredAdvantage = PREDICTOR_REQUIRED_ADVANTAGE,
                minimumBaselineError = MIN_PREDICTOR_BASELINE_ERROR
            )
        ) return 0L

        val forecast = predictor.predict(encode(currentHost), doubleArrayOf(0.0, 0.0, 0.0, 0.0))
        val forecastMemoryMb = (forecast[0] * MAX_ENCODED_HOST_MEMORY_MB.toDouble())
            .toLong().coerceIn(0L, MAX_ENCODED_HOST_MEMORY_MB)
        val predictedDeclineMb = (currentHost.availableMemoryMb - forecastMemoryMb).coerceAtLeast(0L)
        return (predictedDeclineMb / 2L).coerceAtMost(MAX_PREDICTIVE_RESERVE_MB)
    }

    private fun adaptToHost(state: LiquidHostState) {
        val constrained = state.memoryPressureObserved || state.availableMemoryMb < 650L ||
            state.thermalPressure >= 0.65 ||
            (state.cpuLoadMeasured && state.cpuLoad >= 88.0)
        val healthy = !state.memoryPressureObserved && state.availableMemoryMb >= 2600L &&
            state.thermalPressure < 0.25 && state.cpuLoadMeasured && state.cpuLoad < 65.0
        if (constrained) {
            val reasoning = strategies.getValue(SymbioticOrgan.REASONING)
            strategies[SymbioticOrgan.REASONING] = reasoning.copy(
                contextBudget = max(512, reasoning.contextBudget - 256), concurrency = 1
            )
            strategies[SymbioticOrgan.VISION] = strategies.getValue(SymbioticOrgan.VISION).copy(backgroundWeight = 0.0)
            strategies[SymbioticOrgan.BACKGROUND] = strategies.getValue(SymbioticOrgan.BACKGROUND).copy(backgroundWeight = 0.0)
            val speech = strategies.getValue(SymbioticOrgan.SPEECH_OUTPUT)
            strategies[SymbioticOrgan.SPEECH_OUTPUT] = speech.copy(chunkSize = max(96, speech.chunkSize - 32))
            lastAdaptation = "Host pressure: reduced reasoning and background footprint"
            generation++
        } else if (healthy) {
            val reasoning = strategies.getValue(SymbioticOrgan.REASONING)
            val canGrowReasoning = reasoning.successfulRuns >= 3 && reasoning.rewardEma > 0.15
            strategies[SymbioticOrgan.REASONING] = reasoning.copy(
                contextBudget = if (canGrowReasoning) min(4096, reasoning.contextBudget + 64)
                    else reasoning.contextBudget,
                concurrency = if (state.charging && state.batteryPercent >= 60) 2 else 1
            )
            val speech = strategies.getValue(SymbioticOrgan.SPEECH_OUTPUT)
            strategies[SymbioticOrgan.SPEECH_OUTPUT] = speech.copy(chunkSize = min(512, speech.chunkSize + 16))
            strategies[SymbioticOrgan.BACKGROUND] = strategies.getValue(SymbioticOrgan.BACKGROUND).copy(
                backgroundWeight = if (state.charging) 0.5 else 0.15
            )
            lastAdaptation = "Host recovered: gradually restored capability budgets"
            generation++
        } else {
            lastAdaptation = "Host stable: retained learned operating strategy"
        }
    }

    private fun adaptOrgan(organ: SymbioticOrgan) {
        val old = strategies.getValue(organ)
        val failing = old.failedRuns > old.successfulRuns && old.failedRuns >= 2
        val consistentlyGood = old.successfulRuns >= 3 && old.rewardEma > 0.15
        strategies[organ] = when {
            failing -> old.copy(
                contextBudget = max(512, old.contextBudget - 256), concurrency = 1,
                chunkSize = max(96, old.chunkSize - 32), backgroundWeight = 0.0
            )
            consistentlyGood && (host?.availableMemoryMb ?: 0L) >= 2400L &&
                (host?.thermalPressure ?: 1.0) < 0.5 -> old.copy(
                contextBudget = min(4096, old.contextBudget + 128),
                chunkSize = min(512, old.chunkSize + 16)
            )
            else -> old
        }
    }

    private fun encode(s: LiquidHostState): DoubleArray = doubleArrayOf(
        (s.availableMemoryMb / MAX_ENCODED_HOST_MEMORY_MB.toDouble()).coerceIn(0.0, 1.0),
        s.cpuLoad / 100.0, s.thermalPressure, s.batteryPercent / 100.0,
        if (s.charging) 1.0 else 0.0,
        (strategies.getValue(SymbioticOrgan.REASONING).contextBudget / 4096.0).coerceIn(0.0, 1.0)
    )

    private fun restore() {
        val file = persistenceFile?.takeIf { it.isFile } ?: return
        runCatching {
            val p = Properties()
            file.inputStream().use(p::load)
            generation = p.getProperty("generation")?.toLongOrNull() ?: 0L
            lastAdaptation = p.getProperty("lastAdaptation") ?: lastAdaptation
            // Prior host strategies were learned with CPU's fabricated 100%
            // fallback and an absolute 1,400 MB pressure cutoff. Preserve
            // outcome evidence, but reset resource-dependent choices once.
            val hasProvenancedResourceState = p.getProperty("resourceMeasurementVersion") == "2"
            if (hasProvenancedResourceState &&
                p.getProperty("predictorActionVersion") == PREDICTOR_ACTION_VERSION
            ) {
                predictor.restoreState(p.stringPropertyNames()
                    .filter { it.startsWith("jepa.") }
                    .associate { it.removePrefix("jepa.") to p.getProperty(it) })
            }
            SymbioticOrgan.entries.forEach { organ ->
                val prefix = "organ.${organ.name}."
                val base = strategies.getValue(organ)
                strategies[organ] = base.copy(
                    contextBudget = if (hasProvenancedResourceState)
                        p.getProperty(prefix + "context")?.toIntOrNull() ?: base.contextBudget else base.contextBudget,
                    concurrency = if (hasProvenancedResourceState)
                        p.getProperty(prefix + "concurrency")?.toIntOrNull() ?: base.concurrency else base.concurrency,
                    chunkSize = if (hasProvenancedResourceState)
                        p.getProperty(prefix + "chunk")?.toIntOrNull() ?: base.chunkSize else base.chunkSize,
                    backgroundWeight = if (hasProvenancedResourceState)
                        p.getProperty(prefix + "background")?.toDoubleOrNull() ?: base.backgroundWeight else base.backgroundWeight,
                    successfulRuns = p.getProperty(prefix + "success")?.toLongOrNull() ?: 0L,
                    failedRuns = p.getProperty(prefix + "failure")?.toLongOrNull() ?: 0L,
                    latencyEmaMs = p.getProperty(prefix + "latency")?.toDoubleOrNull() ?: 0.0,
                    memoryPeakMb = p.getProperty(prefix + "memory")?.toLongOrNull() ?: 0L,
                    rewardEma = p.getProperty(prefix + "reward")?.toDoubleOrNull() ?: 0.0
                )
            }
        }
    }

    private fun persist(force: Boolean = false) {
        val file = persistenceFile ?: return
        val now = System.currentTimeMillis()
        if (!force && lastPersistAtMs != 0L && now - lastPersistAtMs < 60_000L) return
        runCatching {
            file.parentFile?.mkdirs()
            val p = Properties()
            p.setProperty("resourceMeasurementVersion", "2")
            p.setProperty("predictorActionVersion", PREDICTOR_ACTION_VERSION)
            p.setProperty("generation", generation.toString())
            p.setProperty("lastAdaptation", lastAdaptation)
            predictor.exportState().forEach { (key, value) -> p.setProperty("jepa.$key", value) }
            strategies.forEach { (organ, value) ->
                val prefix = "organ.${organ.name}."
                p.setProperty(prefix + "context", value.contextBudget.toString())
                p.setProperty(prefix + "concurrency", value.concurrency.toString())
                p.setProperty(prefix + "chunk", value.chunkSize.toString())
                p.setProperty(prefix + "background", value.backgroundWeight.toString())
                p.setProperty(prefix + "success", value.successfulRuns.toString())
                p.setProperty(prefix + "failure", value.failedRuns.toString())
                p.setProperty(prefix + "latency", value.latencyEmaMs.toString())
                p.setProperty(prefix + "memory", value.memoryPeakMb.toString())
                p.setProperty(prefix + "reward", value.rewardEma.toString())
            }
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.outputStream().use { p.store(it, "Friday Nano Liquid Symbiosis state") }
            if (file.exists()) file.delete()
            temp.renameTo(file)
            lastPersistAtMs = now
        }
    }
}
