package ai.friday.assistant.resource

import ai.friday.assistant.genome.GenomeBuilder
import ai.friday.assistant.genome.MutationOperator
import ai.friday.assistant.genome.ResourceBudget
import ai.friday.assistant.genome.SafetyConstraint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Resource-aware governor: admission control, budgets, concurrency caps,
 * thermal/battery gating. Plain JVM (JUnit 4).
 */
class ResourceGovernorTest {

    private fun smallGenome(): ai.friday.assistant.genome.Genome = GenomeBuilder("small")
        .resourceBudget(maxMemoryMb = 100, maxCpuPercent = 10.0)
        .mutationOperator(MutationOperator.PARAMETER_MUTATION)
        .build()

    private fun largeGenome(): ai.friday.assistant.genome.Genome = GenomeBuilder("large")
        .resourceBudget(maxMemoryMb = 5000, maxCpuPercent = 90.0)
        .mutationOperator(MutationOperator.PARAMETER_MUTATION)
        .build()

    @Test
    fun `measured available memory overrides a larger static policy budget`() {
        val governor = ResourceGovernor()
        governor.updatePolicy(AdmissionPolicy(totalMemoryMb = 6000, maxPerSystemMemoryMb = 1024))
        governor.updateDeviceState(DeviceResourceState(availableMemoryMb = 150))
        val medium = GenomeBuilder("medium")
            .resourceBudget(maxMemoryMb = 200, maxCpuPercent = 10.0)
            .mutationOperator(MutationOperator.PARAMETER_MUTATION)
            .build()

        val result = governor.requestAdmission(medium, "medium")
        assertFalse(result.admitted)
        assertEquals(150L, result.remainingMemoryMb)
        assertFalse(governor.canAdmit(200, 10.0))
        assertTrue(governor.canAdmit(100, 10.0))
    }

    @Test
    fun `latency sensitive work is rejected by lightweight admission during critical thermal state`() {
        val governor = ResourceGovernor()
        governor.updateDeviceState(DeviceResourceState(thermalLevel = 2))
        assertTrue(governor.canAdmit(100, 10.0))
        assertFalse(governor.canAdmit(100, 10.0, latencySensitive = true))
    }

    @Test
    fun `small genome is admitted`() {
        val governor = ResourceGovernor()
        val result = governor.requestAdmission(smallGenome(), "small")
        assertTrue(result.admitted)
        assertEquals(1, governor.activeCount())
    }

    @Test
    fun `large genome exceeding limits is rejected`() {
        val governor = ResourceGovernor()
        val result = governor.requestAdmission(largeGenome(), "large")
        assertFalse(result.admitted)
        assertTrue(result.reasons.isNotEmpty())
        assertEquals(0, governor.activeCount())
    }

    @Test
    fun `memory budget accumulates across systems`() {
        val governor = ResourceGovernor()
        assertTrue(governor.requestAdmission(smallGenome(), "a").admitted)
        assertTrue(governor.requestAdmission(smallGenome(), "b").admitted)
        assertEquals(200, governor.totalMemoryMb())
    }

    @Test
    fun `concurrent limit is enforced`() {
        val governor = ResourceGovernor()
        governor.updatePolicy(AdmissionPolicy(maxConcurrentSystems = 2))
        assertTrue(governor.requestAdmission(smallGenome(), "a").admitted)
        assertTrue(governor.requestAdmission(smallGenome(), "b").admitted)
        val third = governor.requestAdmission(smallGenome(), "c")
        assertFalse(third.admitted)
        assertTrue(third.reasons.any { it.contains("limit") })
    }

    @Test
    fun `release frees capacity`() {
        val governor = ResourceGovernor()
        assertTrue(governor.requestAdmission(smallGenome(), "a").admitted)
        governor.release("a")
        assertEquals(0, governor.activeCount())
        assertTrue(governor.requestAdmission(smallGenome(), "b").admitted)
    }

    @Test
    fun `thermal throttle rejects latency-sensitive system`() {
        val governor = ResourceGovernor()
        governor.updateDeviceState(DeviceResourceState(thermalLevel = 2))
        val sensitive = GenomeBuilder("sensitive")
            .resourceBudget(maxMemoryMb = 100, priority = 5)
            .latencyBudget(maxFirstTokenMs = 100)
            .build()
            .copy(resourceBudget = ResourceBudget(maxMemoryMb = 100, maxCpuPercent = 10.0, isLatencySensitive = true))
        val result = governor.requestAdmission(sensitive, "sensitive")
        assertFalse(result.admitted)
        assertTrue(result.reasons.any { it.contains("thermal") })
    }

    @Test
    fun `low battery rejects when policy requires`() {
        val governor = ResourceGovernor()
        governor.updateDeviceState(DeviceResourceState(batteryPercent = 3, isCharging = false))
        val result = governor.requestAdmission(smallGenome(), "lowbatt")
        assertFalse(result.admitted)
        assertTrue(result.reasons.any { it.contains("Battery") })
    }

    @Test
    fun `no network safety constraint rejects admission when network is available`() {
        val governor = ResourceGovernor()
        governor.updateDeviceState(DeviceResourceState(networkAvailable = true))
        val isolated = GenomeBuilder("isolated")
            .resourceBudget(maxMemoryMb = 100, maxCpuPercent = 10.0)
            .safety(SafetyConstraint.NO_NETWORK)
            .mutationOperator(MutationOperator.PARAMETER_MUTATION)
            .build()

        val result = governor.requestAdmission(isolated, "isolated")

        assertFalse(result.admitted)
        assertTrue(result.reasons.any { it.contains("network must be unavailable") })
        assertEquals(0, governor.activeCount())
    }

    @Test
    fun `no network safety constraint allows admission when network is unavailable`() {
        val governor = ResourceGovernor()
        governor.updateDeviceState(DeviceResourceState(networkAvailable = false))
        val isolated = GenomeBuilder("isolated-offline")
            .resourceBudget(maxMemoryMb = 100, maxCpuPercent = 10.0)
            .safety(SafetyConstraint.NO_NETWORK)
            .mutationOperator(MutationOperator.PARAMETER_MUTATION)
            .build()

        val result = governor.requestAdmission(isolated, "isolated-offline")

        assertTrue(result.admitted)
        assertEquals(1, governor.activeCount())
    }
}
