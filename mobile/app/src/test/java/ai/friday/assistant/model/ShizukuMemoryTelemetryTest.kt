package ai.friday.assistant.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuMemoryTelemetryTest {
    private fun raw(
        capturedAt: Long,
        uid: Int = 2000,
        sdk: Int = 35,
        someAvg10: Double = 0.10,
        fullAvg10: Double = 0.05,
        oomKills: Long = 0L,
        procStat: String? = null
    ): String = JSONObject()
        .put("schema", 1)
        .put("status", "observed")
        .put("uid", uid)
        .put("sdk", sdk)
        .put(
            "meminfo",
            "MemTotal: 8192000 kB\nMemAvailable: 2048000 kB\nSwapTotal: 8192000 kB\nSwapFree: 4096000 kB"
        )
        .put(
            "memoryPressure",
            "some avg10=$someAvg10 avg60=0.10 avg300=0.10 total=10\nfull avg10=$fullAvg10 avg60=0.01 avg300=0.01 total=1"
        )
        .put("vmstat", "oom_kill $oomKills\npgscan_direct 12\npgscan_kswapd 34")
        .apply { if (procStat != null) put("procStat", procStat) }
        .put("capturedAt", capturedAt)
        .toString()

    @Test
    fun derivesWholeDeviceCpuLoadFromTwoVerifiedAggregateProcStatSamples() {
        ShizukuMemoryTelemetry.clearForTest()
        assertTrue(
            ShizukuMemoryTelemetry.accept(
                raw(capturedAt = 10_000, procStat = "cpu 100 0 100 100 0 0 0 0"),
                nowMs = 10_000
            )
        )
        val first = ShizukuMemoryTelemetry.current(nowMs = 10_000)
        assertNull(first?.cpuLoadPercent)
        assertEquals("awaiting_second_sample", first?.cpuLoadStatus)

        assertTrue(
            ShizukuMemoryTelemetry.accept(
                raw(capturedAt = 70_000, procStat = "cpu 200 0 150 150 0 0 0 0"),
                nowMs = 70_000
            )
        )
        val second = ShizukuMemoryTelemetry.current(nowMs = 70_000)
        assertEquals("available", second?.cpuLoadStatus)
        assertEquals(75.0, second?.cpuLoadPercent ?: -1.0, 0.001)
    }

    @Test
    fun invalidOrMissingProcStatNeverBecomesMeasuredCpuLoad() {
        ShizukuMemoryTelemetry.clearForTest()
        assertTrue(ShizukuMemoryTelemetry.accept(raw(capturedAt = 10_000), nowMs = 10_000))
        val snapshot = ShizukuMemoryTelemetry.current(nowMs = 10_000)
        assertNull(snapshot?.cpuLoadPercent)
        assertEquals("proc_stat_unreadable_or_malformed", snapshot?.cpuLoadStatus)
    }

    @Test
    fun `isolated inference process can read fresh persisted Shizuku telemetry`() {
        val directory = java.nio.file.Files.createTempDirectory("friday-shizuku-cross-process").toFile()
        ShizukuMemoryTelemetry.clearForTest()
        ShizukuMemoryTelemetry.initialize(directory)
        try {
            assertTrue(
                ShizukuMemoryTelemetry.accept(
                    raw(capturedAt = 10_000, someAvg10 = 0.70, fullAvg10 = 1.2, oomKills = 3),
                    nowMs = 10_000
                )
            )
            // Simulate a separate process: its AtomicReference starts empty,
            // while the app-private snapshot file is shared by both processes.
            ShizukuMemoryTelemetry.clearMemoryCacheForTest()
            val restored = ShizukuMemoryTelemetry.current(nowMs = 10_000)
            assertEquals(2_000L, restored?.availableMemoryMb)
            assertEquals(0.70, restored?.psiSomeAvg10 ?: -1.0, 0.001)
            assertEquals(3L, restored?.oomKills)
            assertEquals(2, restored?.pressureLevel)
        } finally {
            ShizukuMemoryTelemetry.clearForTest()
            directory.deleteRecursively()
        }
    }

    @Test
    fun acceptsFreshVerifiedKernelTelemetryAndDerivesElevatedPressure() {
        ShizukuMemoryTelemetry.clearForTest()
        assertTrue(ShizukuMemoryTelemetry.accept(raw(capturedAt = 10_000, someAvg10 = 0.60), nowMs = 10_000))
        val current = ShizukuMemoryTelemetry.current(nowMs = 10_000)
        assertEquals(1, current?.pressureLevel)
        assertEquals(8_000L, current?.totalMemoryMb)
        assertEquals(2_000L, current?.availableMemoryMb)
        assertEquals(8_000L, current?.swapTotalMb)
        assertEquals(4_000L, current?.swapFreeMb)
        assertEquals(0.60, current?.psiSomeAvg10 ?: -1.0, 0.001)
    }

    @Test
    fun severePsiAndNewOomKillsBecomeSeverePressure() {
        ShizukuMemoryTelemetry.clearForTest()
        assertTrue(ShizukuMemoryTelemetry.accept(raw(capturedAt = 20_000, oomKills = 4), nowMs = 20_000))
        assertTrue(
            ShizukuMemoryTelemetry.accept(
                raw(capturedAt = 80_000, someAvg10 = 0.10, fullAvg10 = 1.2, oomKills = 4),
                nowMs = 80_000
            )
        )
        assertEquals(2, ShizukuMemoryTelemetry.current(nowMs = 80_000)?.pressureLevel)

        assertTrue(
            ShizukuMemoryTelemetry.accept(
                raw(capturedAt = 140_000, someAvg10 = 0.10, fullAvg10 = 0.05, oomKills = 5),
                nowMs = 140_000
            )
        )
        val afterOom = ShizukuMemoryTelemetry.current(nowMs = 140_000)
        assertEquals(2, afterOom?.pressureLevel)
        assertEquals(1L, afterOom?.recentOomKills)
    }

    @Test
    fun rejectsUntrustedIdentityUnsupportedSdkAndStaleSnapshots() {
        ShizukuMemoryTelemetry.clearForTest()
        assertFalse(ShizukuMemoryTelemetry.accept(raw(capturedAt = 1_000, uid = 10_000), nowMs = 1_000))
        assertFalse(ShizukuMemoryTelemetry.accept(raw(capturedAt = 1_000, sdk = 22), nowMs = 1_000))
        assertFalse(ShizukuMemoryTelemetry.accept(raw(capturedAt = 1_000), nowMs = 200_000))
        assertNull(ShizukuMemoryTelemetry.current(nowMs = 200_000))
    }

    @Test
    fun `augmented resource snapshot preserves Android readings and adds Shizuku signals`() {
        val base = FakeResourceSnapshot(
            availableMemoryMb = 1_900,
            cpuLoadPercent = 12.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = true
        )
        val telemetry = ShizukuMemoryTelemetry.Snapshot(
            uid = 2000,
            capturedAtMs = 5_000,
            totalMemoryMb = 8_000,
            availableMemoryMb = 1_800,
            swapTotalMb = 8_000,
            swapFreeMb = 4_000,
            psiSomeAvg10 = 0.8,
            psiFullAvg10 = 0.1,
            oomKills = 3,
            recentOomKills = 0,
            directPageScans = 12,
            pressureLevel = 1,
            ageMs = 500,
            cpuLoadPercent = 42.5,
            cpuLoadStatus = "available"
        )
        val augmented = ShizukuAugmentedResourceSnapshot(base, telemetry)

        assertEquals(1_900L, augmented.availableMemoryMb)
        assertEquals(42.5, augmented.cpuLoadPercent, 0.001)
        assertEquals("available", augmented.cpuLoadStatus)
        assertEquals(1, augmented.shizukuMemoryPressureLevel)
        assertEquals(500L, augmented.shizukuMemoryTelemetryAgeMs)
        assertEquals(8_000L, augmented.swapTotalMb)
        assertEquals(4_000L, augmented.swapFreeMb)
        assertEquals(3L, augmented.oomKillCount)
    }

    @Test
    fun ignoresOomDeltaAfterLongSamplingGap() {
        ShizukuMemoryTelemetry.clearForTest()
        assertTrue(ShizukuMemoryTelemetry.accept(raw(capturedAt = 1_000, oomKills = 2), nowMs = 1_000))
        assertTrue(ShizukuMemoryTelemetry.accept(raw(capturedAt = 600_000, oomKills = 3), nowMs = 600_000))
        val current = ShizukuMemoryTelemetry.current(nowMs = 600_000)
        assertEquals(0L, current?.recentOomKills)
        assertEquals(0, current?.pressureLevel)
    }
}
