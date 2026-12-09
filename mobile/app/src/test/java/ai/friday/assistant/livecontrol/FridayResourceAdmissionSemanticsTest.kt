package ai.friday.assistant.livecontrol

import ai.friday.assistant.model.ResourceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayResourceAdmissionSemanticsTest {
    private fun snapshot(
        memoryMb: Long = 57L,
        cpuPercent: Double = 100.0,
        cpuStatus: String = "proc_stat_unreadable_or_malformed",
        heatLevel: Int = 0,
        heatStatus: String = "available"
    ) = object : ResourceSnapshot {
        override val availableMemoryMb = memoryMb
        override val cpuLoadPercent = cpuPercent
        override val cpuLoadStatus = cpuStatus
        override val thermalLevel = heatLevel
        override val thermalStatus = heatStatus
        override val batteryPercent = 46
        override val isCharging = false
    }

    @Test
    fun `cpu fallback is not described as measured whole-device load`() {
        val result = FridayEngineeringCommandBridge.resourceAdmissionJson(snapshot(), 1900L)
        assertTrue(result.isNull("cpu_load_percent"))
        assertEquals("conservative_high", result.getString("cpu_load_fallback_policy"))
        assertEquals(
            "admission_policy_only_not_measured_device_utilization",
            result.getString("cpu_load_fallback_semantics")
        )
        assertEquals("proc_stat_unreadable_or_malformed", result.getString("cpu_load_status"))
        assertFalse(result.getBoolean("cpu_load_is_measured"))
        assertEquals("whole_device_aggregate_not_friday_process_cpu", result.getString("cpu_load_scope"))
        assertEquals("aggregate_proc_stat_busy_delta_over_total_delta", result.getString("cpu_load_semantics"))
    }

    @Test
    fun `valid cpu measurement is explicitly identified as system wide`() {
        val result = FridayEngineeringCommandBridge.resourceAdmissionJson(
            snapshot(cpuPercent = 37.5, cpuStatus = "available"),
            1900L
        )
        assertTrue(result.getBoolean("cpu_load_is_measured"))
        assertEquals(37.5, result.getDouble("cpu_load_percent"), 0.0)
        assertEquals("none", result.getString("cpu_load_fallback_policy"))
        assertEquals("whole_device_aggregate_not_friday_process_cpu", result.getString("cpu_load_scope"))
    }

    @Test
    fun `adaptive memory headroom is distinguished from raw Android available memory`() {
        val result = FridayEngineeringCommandBridge.resourceAdmissionJson(snapshot(), 1900L)
        assertEquals(57L, result.getLong("available_memory_mb"))
        assertEquals(
            "effective_admission_headroom_after_nano_and_learned_reserves",
            result.getString("available_memory_mb_semantics")
        )
        assertEquals(1900L, result.getLong("system_available_memory_mb"))
        assertEquals(
            "android_activity_manager_avail_mem_before_friday_adaptive_reserves",
            result.getString("system_available_memory_mb_semantics")
        )
    }

    @Test
    fun `missing raw memory remains unknown not zero`() {
        val result = FridayEngineeringCommandBridge.resourceAdmissionJson(snapshot(), null)
        assertTrue(result.isNull("system_available_memory_mb"))
    }
}
