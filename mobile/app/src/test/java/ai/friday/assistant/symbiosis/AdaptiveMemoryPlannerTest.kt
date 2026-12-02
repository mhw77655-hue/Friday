package ai.friday.assistant.symbiosis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveMemoryPlannerTest {
    private val planner = AdaptiveMemoryPlanner()
    private val vram = StorageTierResource("gpu", StorageTier.GPU_VRAM, 2_000, 0.2, 0.1, 12_000.0)
    private val ram = StorageTierResource("ram", StorageTier.SYSTEM_RAM, 8_000, 0.5, 0.2, 6_000.0)
    private val nvme = StorageTierResource("nvme", StorageTier.LOCAL_NVME, 500_000, 0.2, 0.5, 3_000.0)
    private val remote = StorageTierResource("object-store", StorageTier.REMOTE_OBJECT, 5_000_000, 35.0, 8.0, 1_000.0, networkAvailable = true)

    @Test
    fun `hot reusable object stays close to compute`() {
        val result = planner.plan(
            MemoryObjectProfile("active-expert", 256, 20.0, 100, 0.95, 0.9, 2_000, 100),
            listOf(vram, ram, nvme)
        )
        assertTrue(result.feasible)
        assertEquals(StorageTier.GPU_VRAM, result.tier)
    }

    @Test
    fun `large cold durable object uses persistent storage not ram`() {
        val result = planner.plan(
            MemoryObjectProfile("cold-checkpoint", 100_000, 0.001, 86_400_000, 0.01, 0.0, 20_000, 120_000, requiresDurability = true),
            listOf(ram.copy(availableCapacityMb = 8_000), nvme, remote)
        )
        assertTrue(result.feasible)
        assertEquals(StorageTier.LOCAL_NVME, result.tier)
    }

    @Test
    fun `critical object never relies on remote object storage`() {
        val result = planner.plan(
            MemoryObjectProfile("critical-state", 128, 1.0, 0, 0.8, 0.9, 1_000, 100, critical = true),
            listOf(remote)
        )
        assertFalse(result.feasible)
    }

    @Test
    fun `remote tier is rejected while offline`() {
        val result = planner.plan(
            MemoryObjectProfile("archive", 1_024, requiresDurability = true),
            listOf(remote.copy(networkAvailable = false))
        )
        assertFalse(result.feasible)
    }

    @Test
    fun `hot working set is not placed on a tier that misses its latency budget`() {
        val result = planner.plan(
            MemoryObjectProfile("hot-expert", 512, 10.0, 0, 0.9, 0.9, 5_000, 20),
            listOf(nvme)
        )
        assertFalse(result.feasible)
    }
}
