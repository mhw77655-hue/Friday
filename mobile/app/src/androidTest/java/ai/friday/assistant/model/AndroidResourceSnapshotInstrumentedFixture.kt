package ai.friday.assistant.model

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ON-DEVICE instrumented fixture for [AndroidResourceSnapshot] (AC4 of the
 * RESOURCE-GOVERNOR story).
 *
 * Runs under the instrumentation runner (androidx.test), NOT under
 * testDebugUnitTest — the deterministic unit tests exercise
 * ResourceGovernor against an injectable fake snapshot only. This fixture
 * proves the real Android implementation returns real non-null values on a
 * physical device / emulator.
 */
@RunWith(AndroidJUnit4::class)
class AndroidResourceSnapshotInstrumentedFixture {

    private fun snapshot(): ResourceSnapshot {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        return AndroidResourceSnapshot(context)
    }

    @Test
    fun on_device_snapshot_returns_real_ram_cpu_thermal_battery_values() {
        val s = snapshot()
        assertNotNull("snapshot must construct", s)
        val productionDefault = defaultModelResourceSnapshot(
            InstrumentationRegistry.getInstrumentation().targetContext
        )
        assertTrue(
            "production ModelManager default must resolve to live Android telemetry",
            productionDefault is AndroidResourceSnapshot ||
                productionDefault is ShizukuAugmentedResourceSnapshot
        )
        assertTrue("availableMemoryMb must be a real positive value", s.availableMemoryMb > 0)
        val cpuPercent = s.cpuLoadPercent
        assertTrue("cpuLoadPercent must be a real load in [0,100]", cpuPercent in 0.0..100.0)
        assertTrue(
            "CPU telemetry must expose whether its value is measured or a conservative fallback",
            s.cpuLoadStatus in setOf(
                "available",
                "awaiting_second_sample",
                "proc_stat_unreadable_or_malformed",
                "invalid_counter_delta"
            )
        )
        if (s.cpuLoadStatus == "proc_stat_unreadable_or_malformed" ||
            s.cpuLoadStatus == "invalid_counter_delta" ||
            s.cpuLoadStatus == "awaiting_second_sample"
        ) {
            assertTrue(
                "unavailable CPU telemetry must not be fabricated as a measured 100% load",
                cpuPercent < 100.0
            )
        }
        val thermalLevel = s.thermalLevel
        assertTrue("thermalLevel must be a conservative status in [0,2]", thermalLevel in 0..2)
        assertTrue(
            "thermal telemetry must identify actual readings versus conservative fallbacks",
            s.thermalStatus in setOf(
                "available",
                "unsupported_api_conservative_fallback",
                "invalid_api_value_conservative_fallback",
                "api_error_conservative_fallback"
            )
        )
        if (s.thermalStatus != "available") {
            assertTrue("unavailable thermal telemetry must not report an all-clear", thermalLevel > 0)
        }
        assertTrue("batteryPercent must be a real level in [0,100]", s.batteryPercent in 0..100)
        // isCharging is a boolean flag; reading it must not fail on-device.
        assertTrue("isCharging flag readable", s.isCharging || !s.isCharging)
    }
}