package ai.friday.assistant.symbiosis

import ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
import ai.friday.assistant.model.storage.OfflineModelCatalog
import ai.friday.assistant.model.storage.VerifiedNativeModelArtifact
import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanoSymbioticPolicyTest {
    private val policy = NanoSymbioticPolicy()

    @Test
    fun `model admission combines overlapping reserves without double counting`() {
        val raw = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4096
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 700L * 1024L * 1024L,
            directWeightBytes = 700L * 1024L * 1024L,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 0L,
            complete = true,
            contextBytesPerToken = 229_376L
        )
        val reserve = effectiveModelAdmissionReserveMb(
            adaptiveReserveMb = 192,
            hostStudyReserveMb = 300,
            learnedReasoningReserveMb = 200
        )
        assertEquals(1536L, reserve)

        val headroom = effectiveModelAdmissionHeadroomMb(
            rawAvailableMemoryMb = raw.availableMemoryMb,
            adaptiveReserveMb = 192,
            hostStudyReserveMb = 300,
            learnedReasoningReserveMb = 200
        )
        assertEquals(2048L, headroom)

        val admission = policy.admitModel(
            host = raw,
            workingSet = workingSet,
            requestedContextTokens = 2048,
            additionalReserveMb = maxOf(300L, 200L)
        )
        assertTrue(admission.allowed)
        assertTrue(headroom >= admission.requiredMemoryMb - reserve - MODEL_LOAD_RUNTIME_OVERHEAD_MB)
    }

    @Test
    fun `effective headroom uses the largest reserve and never goes negative`() {
        assertEquals(0L, effectiveModelAdmissionHeadroomMb(1400L, 512L, 300L, 200L))
        assertEquals(0L, effectiveModelAdmissionHeadroomMb(1400L, 768L, 512L, 400L))
        assertEquals(0L, effectiveModelAdmissionHeadroomMb(400L, 192L, 0L, 0L))
        assertEquals(
            2048L,
            effectiveModelAdmissionReserveMb(192L, 300L, 200L, totalMemoryMb = 10_240L, memoryThresholdMb = 452L)
        )
        assertEquals(
            1536L,
            effectiveModelAdmissionHeadroomMb(4096L, 192L, 300L, 200L, totalMemoryMb = 10_240L, memoryThresholdMb = 452L)
        )
    }

    @Test
    fun `nano admission adjustment preserves measured CPU and thermal provenance`() {
        val measured = ai.friday.assistant.model.FakeResourceSnapshot(
            availableMemoryMb = 2_000,
            cpuLoadPercent = 24.0,
            thermalLevel = 1,
            batteryPercent = 70,
            isCharging = false,
            cpuLoadStatus = "available",
            thermalStatus = "available"
        )
        val adjusted = ai.friday.assistant.model.FakeResourceSnapshot(
            availableMemoryMb = 900,
            cpuLoadPercent = 24.0,
            thermalLevel = 1,
            batteryPercent = 70,
            isCharging = false
        ).withMeasurementProvenanceFrom(measured)

        assertEquals(900, adjusted.availableMemoryMb)
        assertEquals("available", adjusted.cpuLoadStatus)
        assertEquals("available", adjusted.thermalStatus)
        assertEquals(24.0, adjusted.cpuLoadPercent, 0.0)
        assertEquals(1, adjusted.thermalLevel)
    }

    @Test
    fun `voice model admission uses a separate runtime allowance and preserves the full Android reserve`() {
        val host = HostResourceState(
            availableMemoryMb = 2_498,
            cpuLoadPercent = 52.0,
            thermalLevel = 0,
            batteryPercent = 69,
            isCharging = true,
            availableStorageMb = 10_240,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val admission = policy.admitModel(
            host = host,
            modelBytes = 512L * 1024L * 1024L,
            requestedContextTokens = 512,
            runtimeOverheadMb = VOICE_MODEL_RUNTIME_OVERHEAD_MB
        )

        assertTrue(admission.allowed)
        assertEquals(512, admission.contextTokens)
        assertEquals(2_312L, admission.requiredMemoryMb)
        assertEquals(1_536L, effectiveModelAdmissionReserveMb(0L, 0L, 0L, 7_397L, 432L))
    }

    @Test
    fun `voice model admission still fails closed below the calculated working set`() {
        val host = HostResourceState(
            availableMemoryMb = 2_311,
            cpuLoadPercent = 52.0,
            thermalLevel = 0,
            batteryPercent = 69,
            isCharging = true,
            availableStorageMb = 10_240,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val admission = policy.admitModel(
            host = host,
            modelBytes = 512L * 1024L * 1024L,
            requestedContextTokens = 512,
            runtimeOverheadMb = VOICE_MODEL_RUNTIME_OVERHEAD_MB
        )

        assertFalse(admission.allowed)
        assertEquals(2_312L, admission.requiredMemoryMb)
        assertTrue(admission.reason.contains("Android reserve"))
    }

    @Test
    fun `voice admission still honors larger adaptive reserves`() {
        val host = HostResourceState(
            availableMemoryMb = 2_500,
            cpuLoadPercent = 52.0,
            thermalLevel = 0,
            batteryPercent = 69,
            isCharging = true,
            availableStorageMb = 10_240,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val admission = policy.admitModel(
            host = host,
            modelBytes = 512L * 1024L * 1024L,
            requestedContextTokens = 512,
            additionalReserveMb = 1_800L,
            runtimeOverheadMb = VOICE_MODEL_RUNTIME_OVERHEAD_MB
        )

        assertFalse(admission.allowed)
        assertEquals(2_576L, admission.requiredMemoryMb)
        assertTrue(admission.reason.contains("Android reserve"))
    }

    @Test
    fun `critical thermal or low memory switches to critical mode`() {
        val plan = policy.plan(
            HostResourceState(
                availableMemoryMb = 500,
                cpuLoadPercent = 20.0,
                thermalLevel = 2,
                batteryPercent = 80,
                isCharging = true,
                availableStorageMb = 4096
            )
        )
        assertEquals(SymbioticMode.CRITICAL, plan.mode)
        assertEquals(768, plan.contextTokenBudget)
        assertFalse(plan.allowBackgroundConsolidation)
    }

    @Test
    fun `Android low-memory flag forces critical mode even with apparent free RAM`() {
        val host = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 10.0,
            thermalLevel = 0,
            batteryPercent = 90,
            isCharging = true,
            availableStorageMb = 8192,
            lowMemory = true
        )
        val plan = policy.plan(host)
        assertEquals(SymbioticMode.CRITICAL, plan.mode)
        assertEquals(768, plan.contextTokenBudget)
        assertFalse(plan.allowBackgroundConsolidation)
        val admission = policy.admitModel(host, 700L * 1024L * 1024L, 2048)
        assertFalse(admission.allowed)
        assertTrue(admission.reason.contains("severe system-wide memory pressure"))
    }

    @Test
    fun `low battery selects eco mode and keeps expensive work serial`() {
        val plan = policy.plan(
            HostResourceState(
                availableMemoryMb = 2048,
                cpuLoadPercent = 20.0,
                thermalLevel = 0,
                batteryPercent = 12,
                isCharging = false,
                availableStorageMb = 4096
            )
        )
        assertEquals(SymbioticMode.ECO, plan.mode)
        assertEquals(1, plan.maxConcurrentExpensiveTasks)
        assertFalse(plan.allowBackgroundConsolidation)
    }

    @Test
    fun `charging with ample headroom permits performance and consolidation`() {
        val plan = policy.plan(
            HostResourceState(
                availableMemoryMb = 4096,
                cpuLoadPercent = 10.0,
                thermalLevel = 0,
                batteryPercent = 90,
                isCharging = true,
                availableStorageMb = 8192
            )
        )
        assertEquals(SymbioticMode.PERFORMANCE, plan.mode)
        assertEquals(2, plan.maxConcurrentExpensiveTasks)
        assertTrue(plan.allowBackgroundConsolidation)
    }

    @Test
    fun `repeated failures teach the policy to reduce context`() {
        val host = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 10.0,
            thermalLevel = 0,
            batteryPercent = 90,
            isCharging = true,
            availableStorageMb = 8192
        )
        val before = policy.plan(host)
        policy.recordOutcome("reasoning", false, 9000, 1024)
        policy.recordOutcome("reasoning", false, 12000, 1536)
        val after = policy.plan(host)
        assertTrue(after.contextTokenBudget < before.contextTokenBudget)
        assertTrue(after.memoryReserveMb > before.memoryReserveMb)
        assertEquals(2, policy.evidenceFor("reasoning").failureStreak)
    }

    @Test
    fun `success clears failure streak and persists aggregate evidence shape`() {
        policy.recordOutcome("voice", false, 2000, 64)
        policy.recordOutcome("voice", true, 500, 80)
        val evidence = policy.evidenceFor("voice")
        assertEquals(2, evidence.samples)
        assertEquals(1, evidence.successes)
        assertEquals(0, evidence.failureStreak)
        assertTrue(evidence.peakMemoryMb >= 80)
    }

    @Test
    fun `Qwen3 06B context cache matches the native separate K and V allocations`() {
        val qwen3BytesPerToken = 28L * 8L * 128L * 8L
        assertEquals(229_376L, qwen3BytesPerToken)
        assertEquals(112L, contextMemoryMb(512, qwen3BytesPerToken))
        assertEquals(896L, contextMemoryMb(4_096, qwen3BytesPerToken))
    }

    @Test
    fun `model admission includes weights kv cache and Android reserve`() {
        val host = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 10.0,
            thermalLevel = 0,
            batteryPercent = 90,
            isCharging = true,
            availableStorageMb = 8192
        )
        val admission = policy.admitModel(host, 1_500L * 1024L * 1024L, 4096)
        assertTrue(admission.allowed)
        assertEquals(4096, admission.contextTokens)
        assertTrue(admission.requiredMemoryMb > 2400L)
    }

    @Test
    fun `smaller model retains full context when measured headroom permits`() {
        val host = HostResourceState(
            availableMemoryMb = 3000,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 90,
            isCharging = false,
            availableStorageMb = 4096
        )
        val admission = policy.admitModel(host, 731L * 1024L * 1024L, 2048)
        assertTrue(admission.allowed)
        assertEquals(2048, admission.contextTokens)
    }

    @Test
    fun `Qwen three point five 2B is admitted in ECO mode when reduced context fits`() {
        val host = HostResourceState(
            availableMemoryMb = 3500,
            cpuLoadPercent = 80.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192
        )
        val admission = policy.admitModel(host, 1_270_000_000L, 4096, additionalReserveMb = 256L)
        assertTrue(admission.allowed)
        assertEquals(SymbioticMode.ECO, admission.plan.mode)
        assertEquals(1024, admission.contextTokens)
    }

    @Test
    fun `resident GGUF admission accounts for direct matrices and Q8 conversion expansion`() {
        val host = HostResourceState(
            availableMemoryMb = 2342,
            cpuLoadPercent = 100.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_270_000_000L,
            directWeightBytes = 900L * 1024L * 1024L,
            convertedWeightBytes = 450L * 1024L * 1024L,
            auxiliaryBytes = 100L * 1024L * 1024L,
            complete = true,
            contextBytesPerToken = 229_376L
        )
        val admission = policy.admitModel(host, workingSet, 4096, additionalReserveMb = 768L)
        assertFalse(admission.allowed)
        assertEquals(SymbioticMode.ECO, admission.plan.mode)
        assertEquals(1450L, admission.estimatedResidentWeightMb)
        assertEquals(900L, admission.directWeightMb)
        assertEquals(450L, admission.convertedWeightMb)
        assertEquals(100L, admission.auxiliaryMemoryMb)
        assertTrue(admission.reason.contains("Q8_0"))
        assertTrue(admission.requiredMemoryMb > host.availableMemoryMb)
    }

    @Test
    fun `resident GGUF admission succeeds when expanded weights and safety reserve fit`() {
        val host = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 100.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_270_000_000L,
            directWeightBytes = 900L * 1024L * 1024L,
            convertedWeightBytes = 450L * 1024L * 1024L,
            auxiliaryBytes = 100L * 1024L * 1024L,
            complete = true,
            contextBytesPerToken = 229_376L
        )
        val admission = policy.admitModel(host, workingSet, 4096, additionalReserveMb = 768L)
        assertTrue(admission.allowed)
        assertEquals(1024, admission.contextTokens)
        assertTrue(admission.reason.contains("GGUF anonymous weight budget"))
    }

    @Test
    fun `Qwen 06B load is denied at both observed memory snapshots to protect Android`() {
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 396_704_416L,
            directWeightBytes = 396_704_416L,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 0L,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        // DEVICE_EVIDENCE_LOG.md records ~1.86 GiB during model load and
        // 2,322 MiB at turn time on the same 7.23 GiB handset.
        for (availableMemoryMb in listOf(1_860L, 2_322L)) {
            val host = HostResourceState(
                availableMemoryMb = availableMemoryMb,
                cpuLoadPercent = 20.0,
                thermalLevel = 0,
                batteryPercent = 80,
                isCharging = false,
                availableStorageMb = 8192,
                totalMemoryMb = 7_397,
                memoryThresholdMb = 452
            )

            val admission = policy.admitModel(host, workingSet, requestedContextTokens = 2048)

            assertFalse("must refuse at $availableMemoryMb MiB", admission.allowed)
            assertTrue(admission.requiredMemoryMb > host.availableMemoryMb)
            assertTrue(admission.reason.contains("Android reserve"))
        }
        assertEquals(1536L, effectiveModelAdmissionReserveMb(0L, 0L, 0L, 7_397L, 452L))
        assertEquals(512L, MODEL_LOAD_RUNTIME_OVERHEAD_MB)
    }

    @Test
    fun `incomplete GGUF memory profile fails closed instead of guessing`() {
        val host = HostResourceState(
            availableMemoryMb = 1800,
            cpuLoadPercent = 30.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_270_000_000L,
            directWeightBytes = 100L * 1024L * 1024L,
            convertedWeightBytes = 100L * 1024L * 1024L,
            auxiliaryBytes = 64L * 1024L * 1024L,
            complete = false
        )
        val admission = policy.admitModel(host, workingSet, 1024)
        assertFalse(admission.allowed)
        assertEquals(Long.MAX_VALUE, admission.requiredMemoryMb)
        assertTrue(admission.reason.contains("K/V cache geometry is incomplete"))
    }

    @Test
    fun `model admission refuses heavy foreground cpu and thermal pressure`() {
        val cpuHot = policy.admitModel(
            HostResourceState(availableMemoryMb = 6000, cpuLoadPercent = 100.0, thermalLevel = 0,
                batteryPercent = 80, isCharging = true, availableStorageMb = 4096),
            1_000L * 1024L * 1024L, 2048
        )
        val thermalHot = policy.admitModel(
            HostResourceState(availableMemoryMb = 6000, cpuLoadPercent = 10.0, thermalLevel = 2,
                batteryPercent = 80, isCharging = true, availableStorageMb = 4096),
            1_000L * 1024L * 1024L, 2048
        )
        assertTrue(cpuHot.allowed)
        assertEquals(SymbioticMode.ECO, cpuHot.plan.mode)
        assertEquals(1024, cpuHot.contextTokens)
        assertTrue(cpuHot.reason.contains("high device CPU load"))
        assertFalse(thermalHot.allowed)
        assertTrue(thermalHot.reason.contains("Thermal"))
    }


    @Test
    fun `elevated Shizuku PSI selects ECO instead of blocking work`() {
        val host = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 25.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192,
            systemMemoryPressureLevel = 1
        )
        val admission = policy.admitModel(host, 700L * 1024L * 1024L, 2048)
        assertTrue(admission.allowed)
        assertEquals(SymbioticMode.ECO, admission.plan.mode)
        assertEquals(1024, admission.contextTokens)
        assertEquals(1, admission.plan.maxConcurrentExpensiveTasks)
    }

    @Test
    fun `repeated Android resource exits select ECO without blocking useful work`() {
        val host = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 25.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192,
            recentResourceExitCount = 4L
        )
        val plan = policy.plan(host)
        assertEquals(SymbioticMode.ECO, plan.mode)
        assertEquals(1024, plan.contextTokenBudget)
        assertEquals(1, plan.maxConcurrentExpensiveTasks)
        assertTrue(plan.reason.contains("repeated Android"))
        val admission = policy.admitModel(host, 700L * 1024L * 1024L, 2048)
        assertTrue(admission.allowed)
        assertEquals(1024, admission.contextTokens)
    }

    @Test
    fun `severe Shizuku PSI or recent OOM kills blocks model admission`() {
        val pressureHost = HostResourceState(
            availableMemoryMb = 4096,
            cpuLoadPercent = 35.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true,
            availableStorageMb = 8192,
            systemMemoryPressureLevel = 2
        )
        val admission = policy.admitModel(pressureHost, 700L * 1024L * 1024L, 2048)
        assertFalse(admission.allowed)
        assertEquals(SymbioticMode.CRITICAL, admission.plan.mode)
        assertTrue(admission.reason.contains("system-wide memory pressure"))

        val oomHost = pressureHost.copy(systemMemoryPressureLevel = 0, recentOomKills = 1L)
        val oomAdmission = policy.admitModel(oomHost, 700L * 1024L * 1024L, 2048)
        assertFalse(oomAdmission.allowed)
        assertTrue(oomAdmission.reason.contains("OOM kills"))
    }

    @Test
    fun `spark working set is rejected when no safe context fits`() {
        val host = HostResourceState(
            availableMemoryMb = 3500,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4096
        )
        val admission = policy.admitModel(host, 3_000L * 1024L * 1024L, 4096)
        assertFalse(admission.allowed)
        assertEquals(0, admission.contextTokens)
    }

    @Test
    fun `Nano observation cadence adapts to the measured operating mode`() {
        assertEquals(30_000L, nanoObservationIntervalMs(SymbioticMode.CRITICAL))
        assertEquals(10_000L, nanoObservationIntervalMs(SymbioticMode.PERFORMANCE))
        assertEquals(20_000L, nanoObservationIntervalMs(SymbioticMode.BALANCED))
        assertEquals(60_000L, nanoObservationIntervalMs(SymbioticMode.ECO))
    }

    @Test
    fun `Nano observation retry backs off and remains bounded`() {
        assertEquals(4_000L, nextNanoObservationRetryDelayMs(2_000L))
        assertEquals(8_000L, nextNanoObservationRetryDelayMs(4_000L))
        assertEquals(120_000L, nextNanoObservationRetryDelayMs(120_000L))
        assertEquals(120_000L, nextNanoObservationRetryDelayMs(240_000L))
        assertEquals(120_000L, nextNanoObservationRetryDelayMs(Long.MAX_VALUE))
    }

    @Test
    fun `loaded model turn admission does not charge resident weights twice`() {
        val host = HostResourceState(
            availableMemoryMb = 900,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4096
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_500L * 1024L * 1024L,
            directWeightBytes = 900L * 1024L * 1024L,
            convertedWeightBytes = 450L * 1024L * 1024L,
            auxiliaryBytes = 100L * 1024L * 1024L,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val fullLoadAdmission = policy.admitModel(host, workingSet, 2048)
        assertFalse(fullLoadAdmission.allowed)

        val admission = policy.admitLoadedModelTurn(host, workingSet, 2048)

        assertTrue(admission.allowed)
        assertEquals(768, admission.contextTokens)
        assertEquals(168L, admission.estimatedContextMemoryMb)
        assertEquals(872L, admission.requiredMemoryMb)
        assertTrue(admission.residentWeightsAlreadyLoaded)
        assertFalse(admission.shouldUnloadResidentModel)
        assertEquals(1450L, admission.estimatedResidentWeightMb)
        assertTrue(admission.requiredMemoryMb < host.availableMemoryMb)
        assertTrue(admission.reason.contains("reduced incremental inference context"))
    }

    @Test
    fun `loaded model turn defers for scratch headroom without evicting healthy weights`() {
        val host = HostResourceState(
            availableMemoryMb = 700,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4096
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_500L * 1024L * 1024L,
            directWeightBytes = 900L * 1024L * 1024L,
            convertedWeightBytes = 450L * 1024L * 1024L,
            auxiliaryBytes = 100L * 1024L * 1024L,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val admission = policy.admitLoadedModelTurn(host, workingSet, 2048)

        assertFalse(admission.allowed)
        assertTrue(admission.residentWeightsAlreadyLoaded)
        assertFalse(admission.shouldUnloadResidentModel)
        assertTrue(admission.requiredMemoryMb > host.availableMemoryMb)
    }

    @Test
    fun `loaded model turn reclaims only under genuine low memory pressure`() {
        val host = HostResourceState(
            availableMemoryMb = 640,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4096,
            lowMemory = true
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_500L * 1024L * 1024L,
            directWeightBytes = 900L * 1024L * 1024L,
            convertedWeightBytes = 450L * 1024L * 1024L,
            auxiliaryBytes = 100L * 1024L * 1024L,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val admission = policy.admitLoadedModelTurn(host, workingSet, 2048)

        assertFalse(admission.allowed)
        assertTrue(admission.shouldUnloadResidentModel)
        assertTrue(admission.reason.contains("severe system-wide memory pressure"))
    }


    @Test
    fun `low free RAM without OS pressure defers a turn but keeps resident weights`() {
        val host = HostResourceState(
            availableMemoryMb = 640,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4096,
            lowMemory = false,
            systemMemoryPressureLevel = 0,
            recentOomKills = 0L
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 1_500L * 1024L * 1024L,
            directWeightBytes = 900L * 1024L * 1024L,
            convertedWeightBytes = 450L * 1024L * 1024L,
            auxiliaryBytes = 100L * 1024L * 1024L,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val admission = policy.admitLoadedModelTurn(host, workingSet, 2048)

        assertFalse(admission.allowed)
        assertFalse(admission.shouldUnloadResidentModel)
        assertTrue(admission.requiredMemoryMb > host.availableMemoryMb)
    }


    @Test
    fun `file-backed classification is rejected until native artifact verification exists`() {
        var rejected = false
        try {
            ModelWorkingSetEstimate(
                modelFileBytes = 34L,
                directWeightBytes = 34L,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 0L,
                complete = true,
                fileBackedWeightBytes = 34L,
                contextBytesPerToken = 8L
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun `Q4 conversion path stays blocked when exact Qwen3 KV cache would consume protected headroom`() {
        val host = HostResourceState(
            availableMemoryMb = 2_371,
            cpuLoadPercent = 64.0,
            thermalLevel = 0,
            batteryPercent = 22,
            isCharging = false,
            availableStorageMb = 10_240,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val mib = 1024L * 1024L
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 396_704_416L,
            directWeightBytes = 205L * mib,
            convertedWeightBytes = 218L * mib,
            auxiliaryBytes = 6L * mib,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val admission = policy.admitModel(host, workingSet, requestedContextTokens = 4_096)

        assertFalse(admission.allowed)
        assertEquals(0L, admission.fileBackedWeightMb)
        assertEquals(429L, admission.estimatedResidentWeightMb)
        assertEquals(429L, admission.estimatedWeightWorkingSetMb)
        assertEquals(112L, admission.estimatedContextMemoryMb)
        assertEquals(2_589L, admission.requiredMemoryMb)
        assertEquals(1_536L, effectiveModelAdmissionReserveMb(0L, 0L, 0L, 7_397L, 432L))
        assertTrue(admission.reason.contains("GGUF anonymous weight budget"))
    }

    @Test
    fun `raw Q8 GGUF remains anonymous until a native artifact verifier exists`() {
        val host = HostResourceState(
            availableMemoryMb = 2_371,
            cpuLoadPercent = 64.0,
            thermalLevel = 0,
            batteryPercent = 22,
            isCharging = false,
            availableStorageMb = 10_240,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val mib = 1024L * 1024L
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 639_446_688L,
            directWeightBytes = 600L * mib,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 12L * mib,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val admission = policy.admitModel(host, workingSet, requestedContextTokens = 512)

        assertFalse(admission.allowed)
        assertEquals(0, admission.contextTokens) // denied admission must not advertise a usable context
        assertEquals(0L, admission.fileBackedWeightMb)
        assertEquals(612L, admission.estimatedResidentWeightMb)
        assertEquals(612L, admission.estimatedWeightWorkingSetMb)
        assertEquals(112L, admission.estimatedContextMemoryMb)
        assertEquals(2_772L, admission.requiredMemoryMb)
        assertEquals(1_536L, effectiveModelAdmissionReserveMb(0L, 0L, 0L, 7_397L, 432L))
    }

    @Test
    fun `file backed admission remains fail closed when protected headroom is insufficient`() {
        val host = HostResourceState(
            availableMemoryMb = 2_302,
            cpuLoadPercent = 64.0,
            thermalLevel = 0,
            batteryPercent = 22,
            isCharging = false,
            availableStorageMb = 10_240,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val mib = 1024L * 1024L
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 396_704_416L,
            directWeightBytes = 205L * mib,
            convertedWeightBytes = 218L * mib,
            auxiliaryBytes = 6L * mib,
            complete = true,
            contextBytesPerToken = 229_376L
        )

        val admission = policy.admitModel(host, workingSet, requestedContextTokens = 4_096)

        assertFalse(admission.allowed)
        assertEquals(0L, admission.fileBackedWeightMb)
        assertEquals(112L, admission.estimatedContextMemoryMb)
        assertEquals(2_589L, admission.requiredMemoryMb)
        assertEquals(1_536L, effectiveModelAdmissionReserveMb(0L, 0L, 0L, 7_397L, 432L))
    }
    @Test
    fun `verified native mapped weights are credited only with pinned proof and still retain OS reserve`() {
        val asset = OfflineModelCatalog.resident
        val artifactBytes = requireNotNull(asset.nativeArtifactBytes)
        val artifactDigest = requireNotNull(asset.nativeArtifactSha256)
        val sourceDigest = requireNotNull(asset.sha256)
        val mappedBytes = 600L * 1024L * 1024L
        val auxiliaryBytes = 12L * 1024L * 1024L
        val file = File.createTempFile("friday-qwen3-native-", ".asmbin")
        try {
            RandomAccessFile(file, "rw").use { it.setLength(artifactBytes) }
            val proof = VerifiedNativeModelArtifact(
                assetId = asset.id,
                file = file,
                sha256 = artifactDigest,
                bytes = artifactBytes,
                sourceSha256 = sourceDigest,
                mappedWeightBytes = mappedBytes
            )
            val profile = GgufRuntimeMemoryProfile(
                directWeightBytes = mappedBytes,
                convertedWeightBytes = 0L,
                auxiliaryBytes = auxiliaryBytes,
                unknownTensorCount = 0,
                contextBytesPerToken = 229_376L
            ).withVerifiedNativeAsmbin(proof)
            val workingSet = ModelWorkingSetEstimate(
                modelFileBytes = requireNotNull(asset.expectedBytes),
                directWeightBytes = profile.directWeightBytes,
                convertedWeightBytes = profile.convertedWeightBytes,
                auxiliaryBytes = profile.auxiliaryBytes,
                complete = profile.hasCompleteEstimate,
                fileBackedWeightBytes = profile.fileBackedWeightBytes,
                nativeArtifactProof = profile.nativeArtifactProof,
                contextBytesPerToken = profile.contextBytesPerToken
            )
            val host = HostResourceState(
                availableMemoryMb = 2_326L,
                cpuLoadPercent = 64.0,
                thermalLevel = 0,
                batteryPercent = 22,
                isCharging = false,
                availableStorageMb = 10_240L,
                totalMemoryMb = 7_397L,
                memoryThresholdMb = 432L
            )

            val admitted = policy.admitModel(host, workingSet, requestedContextTokens = 512)
            val unverified = policy.admitModel(
                host,
                workingSet.copy(fileBackedWeightBytes = 0L, nativeArtifactProof = null),
                requestedContextTokens = 512
            )

            assertTrue(admitted.allowed)
            assertEquals(600L, admitted.fileBackedWeightMb)
            assertEquals(12L, admitted.estimatedResidentWeightMb)
            assertEquals(612L, admitted.estimatedWeightWorkingSetMb)
            assertEquals(2_172L, admitted.requiredMemoryMb)
            assertFalse(unverified.allowed)
            assertEquals(0L, unverified.fileBackedWeightMb)
            assertEquals(612L, unverified.estimatedResidentWeightMb)
            assertEquals(2_772L, unverified.requiredMemoryMb)
            assertEquals(1_536L, effectiveModelAdmissionReserveMb(0L, 0L, 0L, 7_397L, 432L))
        } finally {
            file.delete()
        }
    }

}
