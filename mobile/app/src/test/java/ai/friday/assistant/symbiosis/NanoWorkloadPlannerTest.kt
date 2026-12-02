package ai.friday.assistant.symbiosis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NanoWorkloadPlannerTest {
    private val planner = NanoWorkloadPlanner()

    private val phone = ExecutionResource(
        id = "phone",
        isLocal = true,
        networkAvailable = false,
        availableMemoryMb = 2_000,
        availableStorageMb = 20_000,
        computeCapacity = 2.0,
        estimatedLatencyMs = 800,
        energyCost = 0.2,
        reliability = 0.95
    )

    private val cloud = ExecutionResource(
        id = "cloud-vm",
        isLocal = false,
        networkAvailable = true,
        availableMemoryMb = 32_000,
        availableStorageMb = 500_000,
        computeCapacity = 64.0,
        estimatedLatencyMs = 250,
        energyCost = 0.8,
        reliability = 0.98
    )

    @Test
    fun `local only work never escapes to cloud even when cloud is faster`() {
        val result = planner.plan(
            WorkloadDemand(
                workloadId = "human-continuity",
                requiredMemoryMb = 256,
                maximumLatencyMs = 2_000,
                localOnly = true
            ),
            listOf(phone, cloud)
        )

        assertTrue(result.feasible)
        assertEquals("phone", result.resourceId)
        assertTrue(result.reason.contains("network independence"))
    }

    @Test
    fun `network dependent engineering can select an available cloud resource`() {
        val result = planner.plan(
            WorkloadDemand(
                workloadId = "remote-build",
                requiredMemoryMb = 8_000,
                requiredStorageMb = 50_000,
                computeUnits = 16.0,
                maximumLatencyMs = 2_000,
                networkRequired = true
            ),
            listOf(phone, cloud)
        )

        assertTrue(result.feasible)
        assertEquals("cloud-vm", result.resourceId)
    }

    @Test
    fun `offline network dependent work is not falsely scheduled`() {
        val offlineCloud = cloud.copy(networkAvailable = false)
        val result = planner.plan(
            WorkloadDemand(workloadId = "remote-research", networkRequired = true),
            listOf(phone, offlineCloud)
        )

        assertFalse(result.feasible)
        assertEquals(null, result.resourceId)
    }

    @Test
    fun `insufficient memory and storage are hard constraints`() {
        val result = planner.plan(
            WorkloadDemand(
                workloadId = "large-index",
                requiredMemoryMb = 3_000,
                requiredStorageMb = 30_000,
                maximumLatencyMs = 5_000
            ),
            listOf(phone)
        )

        assertFalse(result.feasible)
    }

    @Test
    fun `measured latency changes later resource selection`() {
        val localFast = phone.copy(estimatedLatencyMs = 300, computeCapacity = 10.0)
        val remoteFast = cloud.copy(estimatedLatencyMs = 350, computeCapacity = 10.0)
        val demand = WorkloadDemand(
            workloadId = "adaptive-task",
            maximumLatencyMs = 2_000,
            urgency = 0.9
        )
        val before = planner.plan(demand, listOf(localFast, remoteFast))
        assertTrue(before.feasible)

        repeat(4) {
            planner.recordOutcome("adaptive-task", before.resourceId!!, false, 4_000)
        }
        val after = planner.plan(demand, listOf(localFast, remoteFast))
        assertTrue(after.feasible)
        assertNotEquals(before.resourceId, after.resourceId)
    }

    @Test
    fun `placement evidence survives snapshot and restore`() {
        planner.recordOutcome("voice-turn", "phone", true, 700)
        planner.recordOutcome("voice-turn", "phone", false, 900)
        val snapshot = planner.allEvidence()

        val restored = NanoWorkloadPlanner()
        restored.restoreEvidence(snapshot)

        val evidence = restored.allEvidence().values.single()
        assertEquals(2L, evidence.samples)
        assertEquals(1L, evidence.successes)
        assertEquals(1, evidence.failureStreak)
        assertEquals(740.0, evidence.latencyEmaMs, 0.001)
    }

    @Test
    fun `resource ids and workload names are open ended and case normalized`() {
        val demand = WorkloadDemand(workloadId = "Novel-Workload")
        val result = planner.plan(demand, listOf(phone))
        assertTrue(result.feasible)
        planner.recordOutcome("NOVEL-WORKLOAD", "PHONE", true, 700)
        val next = planner.plan(demand, listOf(phone))
        assertTrue(next.feasible)
    }
}
