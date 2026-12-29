package ai.friday.assistant.symbiosis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LiquidSymbiosisEngineTest {
    @Test
    fun `real host pressure changes future organ strategy`() {
        val engine = LiquidSymbiosisEngine()
        val before = engine.strategy(SymbioticOrgan.REASONING).contextBudget
        val after = engine.observeHost(
            LiquidHostState(
                availableMemoryMb = 900,
                cpuLoad = 91.0,
                thermalPressure = 0.8,
                batteryPercent = 40,
                charging = false
            )
        )
        assertTrue(after.generation > 0)
        assertTrue(engine.strategy(SymbioticOrgan.REASONING).contextBudget < before)
        assertEquals(0.0, engine.strategy(SymbioticOrgan.BACKGROUND).backgroundWeight, 0.0)
    }

    @Test
    fun `repeated failures teach an organ to reduce its operating envelope`() {
        val engine = LiquidSymbiosisEngine()
        repeat(2) {
            engine.recordOutcome(
                organ = SymbioticOrgan.SPEECH_OUTPUT,
                succeeded = false,
                latencyMs = 1800,
                peakMemoryMb = 320
            )
        }
        val strategy = engine.strategy(SymbioticOrgan.SPEECH_OUTPUT)
        assertTrue(strategy.contextBudget < 2048)
        assertEquals(1, strategy.concurrency)
        assertEquals(0.0, strategy.backgroundWeight, 0.0)
        assertEquals(320L, strategy.memoryPeakMb)
    }

    @Test
    fun `learned reasoning failures tighten real admission and host pressure pauses background work`() {
        val engine = LiquidSymbiosisEngine()
        val initialReserve = engine.additionalAdmissionReserveMb(SymbioticOrgan.REASONING)
        assertTrue(engine.backgroundWorkAllowed())

        repeat(2) {
            engine.recordOutcome(
                organ = SymbioticOrgan.REASONING,
                succeeded = false,
                latencyMs = 2400,
                peakMemoryMb = 900
            )
        }
        assertTrue(engine.additionalAdmissionReserveMb(SymbioticOrgan.REASONING) > initialReserve)

        engine.observeHost(
            LiquidHostState(
                availableMemoryMb = 900,
                cpuLoad = 92.0,
                thermalPressure = 0.8,
                batteryPercent = 30,
                charging = false
            )
        )
        assertFalse(engine.backgroundWorkAllowed())

        engine.observeHost(
            LiquidHostState(
                availableMemoryMb = 3200,
                cpuLoad = 20.0,
                thermalPressure = 0.1,
                batteryPercent = 80,
                charging = true
            )
        )
        assertTrue(engine.backgroundWorkAllowed())
    }

    @Test
    fun `persistent strategy survives runtime reconstruction`() {
        val file = File(Files.createTempDirectory("friday-liquid").toFile(), "liquid.properties")
        val first = LiquidSymbiosisEngine(file)
        first.observeHost(LiquidHostState(availableMemoryMb = 900, cpuLoad = 90.0,
            thermalPressure = 0.9, batteryPercent = 20, charging = false))
        first.recordOutcome(SymbioticOrgan.REASONING, false, 2200, 700)

        val restored = LiquidSymbiosisEngine(file)
        assertEquals(first.strategy(SymbioticOrgan.REASONING), restored.strategy(SymbioticOrgan.REASONING))
        assertEquals(first.snapshot().generation, restored.snapshot().generation)
    }

    @Test
    fun `JEPA predictor parameters can be restored after process death`() {
        val first = JepaLatentPredictor()
        val current = doubleArrayOf(0.8, 0.2, 0.1, 0.8, 1.0, 0.5)
        val next = doubleArrayOf(0.6, 0.5, 0.4, 0.7, 1.0, 0.4)
        first.observe(current, -0.5, next)
        val restored = JepaLatentPredictor()
        restored.restoreState(first.exportState())
        assertEquals(first.sampleCount(), restored.sampleCount())
        assertEquals(first.predictionErrorEma(), restored.predictionErrorEma(), 0.0)
        val a = first.predict(current, -0.5)
        val b = restored.predict(current, -0.5)
        assertTrue(a.indices.all { kotlin.math.abs(a[it] - b[it]) < 1e-9 })
    }

    @Test
    fun `action conditioned JEPA distinguishes operating actions`() {
        val predictor = JepaLatentPredictor(replayCapacity = 24)
        val state = doubleArrayOf(0.5, 0.4, 0.2, 0.8, 1.0, 0.5)
        val reduceLoad = doubleArrayOf(-0.8, 0.0, -0.2, -0.5)
        val increaseCapacity = doubleArrayOf(0.8, 0.0, 0.2, 0.5)
        val lowTarget = doubleArrayOf(0.3, 0.2, 0.1, 0.8, 1.0, 0.4)
        val highTarget = doubleArrayOf(0.8, 0.6, 0.1, 0.8, 1.0, 0.8)
        repeat(30) {
            predictor.observe(state, reduceLoad, lowTarget)
            predictor.observe(state, increaseCapacity, highTarget)
        }
        val low = predictor.predict(state, reduceLoad)
        val high = predictor.predict(state, increaseCapacity)
        assertTrue("different actions should produce different latent futures",
            low.indices.any { kotlin.math.abs(low[it] - high[it]) > 0.001 })
        assertEquals(24, predictor.replaySize())
    }

    @Test
    fun `JEPA latent rollout is bounded and predicts a sequence`() {
        val predictor = JepaLatentPredictor()
        val state = doubleArrayOf(0.5, 0.4, 0.2, 0.8, 1.0, 0.5)
        predictor.observe(state, doubleArrayOf(0.1, 0.0, 0.0, 0.1),
            doubleArrayOf(0.6, 0.4, 0.2, 0.8, 1.0, 0.6))
        val rollout = predictor.rollout(state, listOf(
            doubleArrayOf(0.1, 0.0, 0.0, 0.1),
            doubleArrayOf(0.1, 0.0, 0.0, 0.1)
        ))
        assertEquals(2, rollout.size)
        assertEquals(6, rollout.last().size)
        val rejected = runCatching {
            predictor.rollout(state, List(9) { doubleArrayOf(0.0, 0.0, 0.0, 0.0) })
        }
        assertTrue(rejected.isFailure)
    }

    @Test
    fun `JEPA replay window persists with predictor parameters`() {
        val first = JepaLatentPredictor()
        val state = doubleArrayOf(0.8, 0.2, 0.1, 0.8, 1.0, 0.5)
        first.observe(state, doubleArrayOf(0.2, 0.0, -0.1, 0.0),
            doubleArrayOf(0.6, 0.5, 0.4, 0.7, 1.0, 0.4))
        val restored = JepaLatentPredictor()
        restored.restoreState(first.exportState())
        assertEquals(first.replaySize(), restored.replaySize())
        assertEquals(first.sampleCount(), restored.sampleCount())
        val action = doubleArrayOf(0.2, 0.0, -0.1, 0.0)
        val a = first.predict(state, action)
        val b = restored.predict(state, action)
        assertTrue(a.indices.all { kotlin.math.abs(a[it] - b[it]) < 1e-9 })
    }

    @Test
    fun `predictive latent model learns from consecutive host states`() {
        val predictor = JepaLatentPredictor()
        val start = doubleArrayOf(0.8, 0.2, 0.1, 0.8, 1.0, 0.5)
        val next = doubleArrayOf(0.6, 0.5, 0.4, 0.7, 1.0, 0.4)
        val error = predictor.observe(start, -0.5, next)
        assertTrue(error >= 0.0)
        assertEquals(1L, predictor.sampleCount())
        assertEquals(6, predictor.predict(start, -0.5).size)
    }

    @Test
    fun `cerebellar forward model must beat persistence baseline on a predictable host trend`() {
        val predictor = JepaLatentPredictor()
        val noControlChange = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        val modelErrors = mutableListOf<Double>()
        val persistenceErrors = mutableListOf<Double>()

        fun state(memoryMb: Long) = doubleArrayOf(
            memoryMb / 4096.0, 0.2, 0.1, 0.8, 1.0, 0.5
        )
        fun rmse(a: DoubleArray, b: DoubleArray): Double =
            kotlin.math.sqrt(a.indices.sumOf { index ->
                val delta = a[index] - b[index]
                delta * delta
            } / a.size)

        repeat(40) { step ->
            val current = state(4_000L - step * 60L)
            val next = state(4_000L - (step + 1) * 60L)
            modelErrors += rmse(predictor.predict(current, noControlChange), next)
            persistenceErrors += rmse(current, next)
            predictor.observe(current, noControlChange, next)
        }

        val modelError = modelErrors.takeLast(12).average()
        val persistenceError = persistenceErrors.takeLast(12).average()
        assertTrue(
            "predictive model must outperform the zero-change persistence baseline; model=$modelError baseline=$persistenceError",
            modelError < persistenceError * 0.9
        )
    }


    @Test
    fun `predictive admission reserve activates only after beating persistence baseline`() {
        val engine = LiquidSymbiosisEngine()
        var snapshot = engine.snapshot()
        repeat(25) { step ->
            snapshot = engine.observeHost(
                LiquidHostState(
                    availableMemoryMb = 4_000L - step * 80L,
                    cpuLoad = 20.0,
                    thermalPressure = 0.3,
                    batteryPercent = 50,
                    charging = false
                )
            )
        }

        assertEquals(24L, snapshot.predictorSamples)
        assertTrue(snapshot.memoryPredictionError < snapshot.memoryBaselinePredictionError * 0.9)
        assertTrue(snapshot.predictiveAdmissionReserveMb > 0L)
        assertTrue(
            engine.additionalAdmissionReserveMb(SymbioticOrgan.REASONING) >=
                snapshot.predictiveAdmissionReserveMb
        )
    }

    @Test
    fun `predictive admission remains disabled before minimum evidence`() {
        val engine = LiquidSymbiosisEngine()
        repeat(10) { step ->
            engine.observeHost(
                LiquidHostState(
                    availableMemoryMb = 4_000L - step * 80L,
                    cpuLoad = 20.0,
                    thermalPressure = 0.3,
                    batteryPercent = 50,
                    charging = false
                )
            )
        }

        val snapshot = engine.snapshot()
        assertEquals(9L, snapshot.predictorSamples)
        assertEquals(0L, snapshot.predictiveAdmissionReserveMb)
    }

    @Test
    fun `forward model action vector contains control deltas not reward`() {
        val before = OrganStrategy(
            contextBudget = 2048,
            concurrency = 1,
            backgroundWeight = 0.25,
            rewardEma = 0.8
        )
        val after = before.copy(
            contextBudget = 1024,
            concurrency = 2,
            chunkSize = 512,
            backgroundWeight = 0.0,
            rewardEma = -0.75
        )

        val action = encodeSymbioticControlAction(before, after)
        assertEquals(-0.25, action[0], 1e-9)
        assertEquals(0.25, action[1], 1e-9)
        assertEquals(-0.25, action[2], 1e-9)
        assertEquals(0.25, action[3], 1e-9)
    }

    @Test
    fun `legacy predictor state is reset without discarding learned organ strategy`() {
        val file = File(Files.createTempDirectory("friday-liquid-migration").toFile(), "liquid.properties")
        val properties = java.util.Properties().apply {
            setProperty("resourceMeasurementVersion", "2")
            setProperty("organ.REASONING.context", "1536")
            setProperty("organ.REASONING.concurrency", "1")
            setProperty("organ.REASONING.chunk", "256")
            setProperty("organ.REASONING.background", "0.25")
            setProperty("organ.REASONING.success", "4")
            setProperty("organ.REASONING.failure", "2")
            setProperty("organ.REASONING.latency", "100.0")
            setProperty("organ.REASONING.memory", "512")
            setProperty("organ.REASONING.reward", "0.3")
            // Legacy absolute-state/EMA predictor keys must not be restored.
            setProperty("jepa.samples", "100")
            setProperty("jepa.errorEma", "0.001")
            setProperty("jepa.targetInitialized", "true")
            setProperty("jepa.target", "0.8,0.2,0.1,0.8,1.0,0.5")
        }
        file.outputStream().use { properties.store(it, "legacy predictor fixture") }

        val restored = LiquidSymbiosisEngine(file).snapshot()
        assertEquals(1536, restored.organs.getValue(SymbioticOrgan.REASONING).contextBudget)
        assertEquals(4L, restored.organs.getValue(SymbioticOrgan.REASONING).successfulRuns)
        assertEquals(0L, restored.predictorSamples)
    }


    @Test
    fun `memory admission does not trust accuracy on unrelated host dimensions`() {
        val predictor = JepaLatentPredictor()
        val noControlChange = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        repeat(40) { step ->
            val current = doubleArrayOf(0.6, 0.2 + step * 0.01, 0.1, 0.8, 1.0, 0.5)
            val next = doubleArrayOf(0.6, 0.21 + step * 0.01, 0.1, 0.8, 1.0, 0.5)
            predictor.observe(current, noControlChange, next)
        }

        assertEquals(0.0, predictor.baselineErrorEma(0), 1e-9)
        assertFalse(predictor.beatsPersistenceForDimension(0))
    }

}
