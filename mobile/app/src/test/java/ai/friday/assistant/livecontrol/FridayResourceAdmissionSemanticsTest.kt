package ai.friday.assistant.livecontrol

import ai.friday.assistant.model.ResourceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayResourceAdmissionSemanticsTest {
    private fun snapshot(
        availableMemoryMb: Long = 57L,
        cpuLoadPercent: Double = 100.0,
        cpuLoadStatus: String = "proc_stat_unreadable_or_malformed",
        thermalLevel: Int = 0,
        thermalStatus: String = "available"
    ) = object : ResourceSnapshot {
        override val availableMemoryMb = availableMemoryMb
        override val cpuLoadPercent = cpuLoadPercent
        override val cpuLoadStatus = cpuLoadStatus
        override val thermalLevel = thermalLevel
        override val thermalStatus = thermalStatus
        override val batteryPercent = 46
        override val isCharging = false
    }

    @Test
    fun `cpu fallback is not described as measured whole-device load`() {
        val result = FridayEngineeringCommandBridge.resourceAdmissionJson(snapshot(), 1900L)
        assertEquals(100.0, result.getDouble("cpu_load_percent"), 0.0)
        assertEquals("proc_stat_unreadable_or_malformed", result.getString("cpu_load_status"))
        assertFalse(result.getBoolean("cpu_load_is_measured"))
        assertEquals("whole_device_aggregate_not_friday_process_cpu", result.getString("cpu_load_scope"))
        assertEquals("aggregate_proc_stat_busy_delta_over_total_delta", result.getString("cpu_load_semantics"))
    }

    @Test
    fun `valid cpu measurement is explicitly identified as system wide`() {
        val result = FridayEngineeringCommandBridge.resourceAdmissionJson(
            snapshot(cpuLoadPercent = 37.5, cpuLoadStatus = "available"),
            1900L
        )
        assertTrue(result.getBoolean("cpu_load_is_measured"))
        assertEquals(37.5, result.getDouble("cpu_load_percent"), 0.0)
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
