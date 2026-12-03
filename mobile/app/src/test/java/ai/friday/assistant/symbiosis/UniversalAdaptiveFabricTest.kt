package ai.friday.assistant.symbiosis

import org.junit.Assert.*
import org.junit.Test

class UniversalAdaptiveFabricTest {
    private val fabric = UniversalAdaptiveFabric()

    @Test fun critical_assets_and_dependencies_survive_semantic_culling() {
        val plan = fabric.planWorkingSet(
            AdaptiveWorkingSetRequest("turn", 100, requiredAssetIds = setOf("router")),
            listOf(
                AdaptiveAsset("router", "model-router", 20, critical = true, dependencies = setOf("embeddings")),
                AdaptiveAsset("embeddings", "model-weights", 30),
                AdaptiveAsset("irrelevant", "archive", 80, relevance = 0.01)
            )
        )
        assertTrue(plan.feasible)
        assertEquals(setOf("router", "embeddings"), plan.selected.map { it.id }.toSet())
        assertFalse(plan.selected.any { it.id == "irrelevant" })
    }

    @Test fun required_working_set_fails_closed_when_budget_is_too_small() {
        val plan = fabric.planWorkingSet(
            AdaptiveWorkingSetRequest("turn", 10, requiredAssetIds = setOf("identity")),
            listOf(AdaptiveAsset("identity", "continuity", 20, critical = true))
        )
        assertFalse(plan.feasible)
        assertTrue(plan.reason.contains("not discarded"))
    }

    @Test fun prefetch_is_bounded_and_demand_driven() {
        val plan = fabric.planWorkingSet(
            AdaptiveWorkingSetRequest("turn", 10, prefetchBudgetBytes = 5, maxPrefetchItems = 2),
            listOf(
                AdaptiveAsset("active", "context", 10, critical = true),
                AdaptiveAsset("likely", "expert", 5, neededSoonProbability = 0.95),
                AdaptiveAsset("too-large", "expert", 8, neededSoonProbability = 0.99),
                AdaptiveAsset("unlikely", "expert", 1, neededSoonProbability = 0.1)
            )
        )
        assertTrue(plan.feasible)
        assertEquals(listOf("likely"), plan.prefetched.map { it.id })
        assertEquals(5L, plan.prefetchBytes)
    }

    @Test fun prefetch_includes_dependencies_or_skips_the_incomplete_candidate() {
        val assets = listOf(
            AdaptiveAsset("active", "context", 10, critical = true),
            AdaptiveAsset("expert", "expert", 4, neededSoonProbability = 0.99, dependencies = setOf("router-meta")),
            AdaptiveAsset("router-meta", "metadata", 2, neededSoonProbability = 0.1, dependencies = setOf("layer-meta")),
            AdaptiveAsset("layer-meta", "metadata", 1, neededSoonProbability = 0.1)
        )
        val complete = fabric.planWorkingSet(
            AdaptiveWorkingSetRequest("turn", 10, prefetchBudgetBytes = 7, maxPrefetchItems = 3),
            assets
        )
        assertEquals(setOf("expert", "router-meta", "layer-meta"), complete.prefetched.map { it.id }.toSet())
        assertEquals(7L, complete.prefetchBytes)

        val insufficient = fabric.planWorkingSet(
            AdaptiveWorkingSetRequest("turn", 10, prefetchBudgetBytes = 6, maxPrefetchItems = 3),
            assets
        )
        assertTrue(insufficient.prefetched.isEmpty())
        assertEquals(0L, insufficient.prefetchBytes)
    }

    @Test fun transfer_granularity_adapts_to_access_locality() {
        assertEquals(
            TransferGranularity.SEQUENTIAL_STREAM,
            fabric.chooseTransferGranularity(AccessLocality(0.9, 0.05, 4096, 4096, 4.0, 1.0, 1.0))
        )
        assertEquals(
            TransferGranularity.OBJECT,
            fabric.chooseTransferGranularity(AccessLocality(0.1, 0.8, 1024, 4096, 4.0, 0.5, 4.0))
        )
    }

    @Test fun precision_selection_never_violates_quality_floor() {
        val options = listOf(
            PrecisionOption("int4", 4, 40, 0.91, 0.1),
            PrecisionOption("int8", 8, 80, 0.98, 0.2),
            PrecisionOption("fp16", 16, 160, 1.0, 0.4)
        )
        assertEquals("int8", fabric.choosePrecision(options, 100, 0.97)?.id)
        assertNull(fabric.choosePrecision(options, 100, 0.99))
    }

    @Test fun mechanism_selection_is_architecture_aware_and_offline_safe() {
        val options = listOf(
            AdaptiveMechanism("remote-moe", setOf("sparse-inference"), setOf("moe"), 10.0, 100, 0.4, 0.99, 0.99, true),
            AdaptiveMechanism("local-dense", setOf("sparse-inference"), setOf("moe"), 20.0, 80, 0.2, 0.98, 0.95, false)
        )
        val choice = fabric.chooseMechanism(
            MechanismRequest(setOf("sparse-inference"), setOf("moe"), localOnly = true,
                maxLatencyMs = 100.0, maxMemoryBytes = 200, minQualityRetention = 0.95),
            options
        )
        assertTrue(choice.feasible)
        assertEquals("local-dense", choice.mechanismId)
    }

    @Test fun measured_failure_changes_future_mechanism_choice() {
        val options = listOf(
            AdaptiveMechanism("a", setOf("reasoning"), estimatedLatencyMs = 10.0, peakMemoryBytes = 10,
                energyCost = 0.1, qualityRetention = 0.99, reliability = 0.99),
            AdaptiveMechanism("b", setOf("reasoning"), estimatedLatencyMs = 15.0, peakMemoryBytes = 10,
                energyCost = 0.1, qualityRetention = 0.99, reliability = 0.99)
        )
        val request = MechanismRequest(setOf("reasoning"), maxLatencyMs = 100.0, maxMemoryBytes = 100)
        val before = fabric.chooseMechanism(request, options)
        repeat(5) { fabric.recordMechanismOutcome("a", false, 200) }
        val after = fabric.chooseMechanism(request, options)
        assertEquals("a", before.mechanismId)
        assertEquals("b", after.mechanismId)
    }
}
