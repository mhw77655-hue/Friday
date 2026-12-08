package ai.friday.assistant.symbiosis

import org.junit.Assert.*
import org.junit.Test

class VenomSymbioticBondTest {
    private fun host(
        id: String,
        platform: VenomHostPlatform,
        ram: Long = 8192,
        accelerators: Set<VenomAccelerator> = setOf(VenomAccelerator.CPU),
        network: Boolean = true,
        cost: Double? = 0.2
    ) = VenomHostProfile(
        hostSessionId = id,
        platform = platform,
        architecture = "aarch64",
        logicalCpuCores = 8,
        availableRamMb = ram,
        availableStorageMb = 100_000,
        accelerators = accelerators,
        executionTargets = setOf("wasm", "native"),
        capabilities = setOf("inference", "storage"),
        networkAvailable = network,
        estimatedHourlyCost = cost,
        observedAtEpochMs = 1
    )

    @Test fun identityAndContinuitySurviveDifferentHosts() {
        val capsule = VenomContinuityCapsule(
            activeTaskIds = setOf("task-1"),
            checkpointReferences = mapOf("task-1" to "checkpoint://task-1"),
            memoryRevision = 7,
            identityRevision = 3
        )
        val bond = VenomSymbioticBond("friday-entity", capsule)
        val first = bond.bind(host("phone-session", VenomHostPlatform.ANDROID))
        val second = bond.bind(host(
            "cloud-session", VenomHostPlatform.LINUX, 65536,
            setOf(VenomAccelerator.CPU, VenomAccelerator.NVIDIA_GPU)
        ))
        assertTrue(first.accepted)
        assertTrue(second.accepted)
        assertEquals("friday-entity", bond.snapshot().entityId)
        assertEquals("cloud-session", bond.snapshot().host?.hostSessionId)
        assertEquals(capsule, bond.snapshot().continuity)
        assertTrue(second.mustRebuildRuntimeCaches)
        assertEquals(2L, bond.snapshot().generation)
    }

    @Test fun rejectsHostThatCannotSatisfyHardRequirements() {
        val bond = VenomSymbioticBond("friday")
        val result = bond.bind(
            host("weak-phone", VenomHostPlatform.ANDROID, ram = 512, network = false),
            VenomWorkloadRequirements(
                minimumRamMb = 4096,
                requiresNetwork = true,
                requiredCapabilities = setOf("inference")
            )
        )
        assertFalse(result.accepted)
        assertNull(bond.snapshot().host)
        assertEquals(0L, bond.snapshot().generation)
    }

    @Test fun detachPreservesEntityAndDurableState() {
        val capsule = VenomContinuityCapsule(
            activeTaskIds = setOf("research"),
            memoryRevision = 12,
            identityRevision = 5
        )
        val bond = VenomSymbioticBond("friday-core", capsule)
        bond.bind(host("host-a", VenomHostPlatform.LINUX))
        val detached = bond.detach()
        assertNull(detached.currentHostSessionId)
        assertEquals(capsule, detached.continuity)
        assertEquals("friday-core", bond.snapshot().entityId)
        assertFalse(bond.snapshot().attached)
    }

    @Test fun hostRankingExcludesIneligibleHosts() {
        val requirements = VenomWorkloadRequirements(
            minimumRamMb = 8192,
            preferredAccelerators = setOf(VenomAccelerator.NVIDIA_GPU),
            requiredCapabilities = setOf("inference")
        )
        val ranked = VenomSymbioticBond.rankHosts(
            listOf(
                host("phone", VenomHostPlatform.ANDROID, 4096),
                host("gpu", VenomHostPlatform.LINUX, 65536, setOf(VenomAccelerator.NVIDIA_GPU))
            ),
            requirements
        )
        assertEquals(listOf("gpu"), ranked.map { it.host.hostSessionId })
    }

    @Test fun sameHostRefreshDoesNotDiscardRuntimeCaches() {
        val bond = VenomSymbioticBond("friday")
        bond.bind(host("same", VenomHostPlatform.LINUX))
        val refresh = bond.bind(host("same", VenomHostPlatform.LINUX, ram = 16384))
        assertTrue(refresh.accepted)
        assertFalse(refresh.mustRebuildRuntimeCaches)
        assertEquals(1L, refresh.generation)
    }

    @Test fun unknownHostCostCannotSatisfyAnExplicitCostCeiling() {
        val assessment = VenomSymbioticBond.assess(
            host("unknown-cost", VenomHostPlatform.LINUX, cost = null),
            VenomWorkloadRequirements(maximumHourlyCost = 1.0)
        )
        assertFalse(assessment.eligible)
        assertTrue(assessment.reasons.any { it.contains("cost is unknown") })
    }
}
