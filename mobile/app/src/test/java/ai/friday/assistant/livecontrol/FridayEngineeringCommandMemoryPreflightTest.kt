package ai.friday.assistant.livecontrol

import ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
import ai.friday.assistant.symbiosis.ModelAdmission
import ai.friday.assistant.symbiosis.SymbioticMode
import ai.friday.assistant.symbiosis.SymbioticPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandMemoryPreflightTest {
    @Test
    fun blockedPreflightExposesTheRealResidentMemoryBreakdown() {
        val profile = GgufRuntimeMemoryProfile(
            directWeightBytes = 600L * 1024L * 1024L,
            convertedWeightBytes = 500L * 1024L * 1024L,
            auxiliaryBytes = 64L * 1024L * 1024L,
            unknownTensorCount = 0,
            fileBackedWeightBytes = 200L * 1024L * 1024L,
            fileBackedLayoutVerified = true,
            contextBytesPerToken = 229_376L
        )
        val admission = ModelAdmission(
            allowed = false,
            contextTokens = 0,
            requiredMemoryMb = 1800L,
            reason = "The model working set plus Android reserve exceeds available RAM.",
            plan = SymbioticPlan(
                mode = SymbioticMode.CRITICAL,
                contextTokenBudget = 768,
                maxConcurrentExpensiveTasks = 1,
                allowBackgroundConsolidation = false,
                memoryReserveMb = 512L,
                reason = "Protecting phone responsiveness."
            ),
            estimatedResidentWeightMb = 964L,
            estimatedWeightWorkingSetMb = 1164L,
            directWeightMb = 600L,
            convertedWeightMb = 500L,
            auxiliaryMemoryMb = 64L,
            estimatedContextMemoryMb = 112L,
            contextBytesPerToken = 229_376L
        )

        val result = FridayEngineeringCommandBridge.modelMemoryPreflightJson(profile, admission)

        assertEquals("blocked", result.getString("status"))
        assertTrue(result.getBoolean("complete"))
        assertEquals(600L, result.getLong("direct_weight_mb"))
        assertEquals(500L, result.getLong("converted_q8_weight_mb"))
        assertEquals(64L, result.getLong("auxiliary_mb"))
        assertEquals(964L, result.getLong("estimated_resident_mb"))
        assertEquals(200L, result.getLong("file_backed_weight_mb"))
        assertTrue(result.getBoolean("file_backed_layout_verified"))
        assertEquals("integrity_verified_native_layout_reclaimable_mapping", result.getString("file_backed_accounting_semantics"))
        assertEquals(964L, result.getLong("anonymous_resident_mb"))
        assertEquals(1164L, result.getLong("total_weight_working_set_mb"))
        assertEquals(1164L, result.getLong("estimated_weight_working_set_mb"))
        assertEquals("anonymous_weights_plus_verified_reclaimable_file_backed_mapping_context_worker_and_android_reserve", result.getString("required_memory_semantics"))
        assertEquals(229_376L, result.getLong("context_bytes_per_token"))
        assertEquals(112L, result.getLong("estimated_context_memory_mb"))
        assertEquals(1800L, result.getLong("required_memory_mb"))
        assertEquals("CRITICAL", result.getString("mode"))
        assertFalse(result.getBoolean("allowed"))
    }

    @Test
    fun incompleteTensorProfileCannotBeReportedAsAdmitted() {
        val result = FridayEngineeringCommandBridge.modelMemoryPreflightJson(
            profile = GgufRuntimeMemoryProfile(
                directWeightBytes = 128L * 1024L * 1024L,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 16L * 1024L * 1024L,
                unknownTensorCount = 2
            ),
            admission = null
        )

        assertEquals("incomplete_profile", result.getString("status"))
        assertFalse(result.getBoolean("complete"))
        assertEquals(2, result.getInt("unknown_tensor_count"))
        assertFalse(result.getBoolean("allowed"))
    }

    @Test
    fun absentAdmissionControllerIsExplicitRatherThanAnImplicitApproval() {
        val result = FridayEngineeringCommandBridge.modelMemoryPreflightJson(
            profile = GgufRuntimeMemoryProfile(
                directWeightBytes = 128L * 1024L * 1024L,
                convertedWeightBytes = 64L * 1024L * 1024L,
                auxiliaryBytes = 8L * 1024L * 1024L,
                unknownTensorCount = 0,
                contextBytesPerToken = 229_376L
            ),
            admission = null
        )

        assertEquals("controller_unavailable", result.getString("status"))
        assertFalse(result.getBoolean("allowed"))
    }
}
