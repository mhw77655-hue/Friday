package ai.friday.assistant.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneMemoryPressureAnalyzerTest {
    @Test fun `reads memory totals PSI stalls and OOM counters`() {
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = "MemTotal: 8192000 kB\nMemAvailable: 2048000 kB\nSwapTotal: 4096000 kB\nSwapFree: 1024000 kB",
            psi = "some avg10=12.00 avg60=8.00 avg300=2.00 total=1234\nfull avg10=1.50 avg60=0.50 avg300=0.10 total=456",
            vmstat = "oom_kill 3\npgscan_direct 77",
            memoryProcesses = "version,1\nproc,foreground,com.example.heavy,99,123456,a\nproc,cached,com.example.light,88,65536,",
            deviceManufacturer = "Example",
            deviceModel = "Phone 8",
            socManufacturer = "ExampleSilicon",
            socModel = "X8"
        )
        assertEquals("Phone 8", report.deviceModel)
        assertEquals("X8", report.socModel)
        assertEquals(8000L, report.totalMb)
        assertEquals(2000L, report.availableMb)
        assertEquals(4000L, report.swapTotalMb)
        assertEquals(1000L, report.swapFreeMb)
        assertEquals(12.0, report.someAvg10!!, 0.001)
        assertEquals(1.5, report.fullAvg10!!, 0.001)
        assertEquals(3L, report.oomKills)
        assertEquals(77L, report.directPageScans)
        assertEquals("com.example.heavy", report.topProcesses.first().first)
        assertEquals(120L, report.topProcesses.first().second)
        assertTrue(report.assessment.contains("SEVERE"))
    }

    @Test fun `low available RAM without PSI stalls is not mislabeled as severe pressure`() {
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = "MemTotal: 8192000 kB\nMemAvailable: 128000 kB",
            psi = "some avg10=0.00 avg60=0.00 avg300=0.00 total=0\nfull avg10=0.00 avg60=0.00 avg300=0.00 total=0",
            vmstat = ""
        )
        assertEquals("NO SIGNIFICANT PSI STALL SIGNAL", report.assessment)
        assertEquals(125L, report.availableMb)
    }


    @Test fun `aggregates multiple process PSS rows by package without inventing per-app CPU or battery attribution`() {
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = "MemTotal: 8192000 kB\nMemAvailable: 2048000 kB",
            psi = "some avg10=0.10 avg60=0.10 avg300=0.10 total=10",
            vmstat = "",
            memoryProcesses = "version,1\nproc,foreground,com.example.heavy,101,102400,a\nproc,service,com.example.heavy:worker,102,51200,\nproc,cached,com.example.light,103,25600,"
        )
        assertEquals("com.example.heavy", report.topPackagesByPss.first().packageName)
        assertEquals(150L, report.topPackagesByPss.first().pssMb)
        assertEquals(2, report.topPackagesByPss.first().processCount)
        assertTrue(report.summary().contains("com.example.heavy 150MB"))
        assertTrue(report.summary().contains("Per-app CPU or battery attribution are not available"))
    }

    @Test fun `attributes current CPU consumers from bounded Android top output`() {
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = "MemTotal: 8192000 kB\nMemAvailable: 2048000 kB",
            psi = "some avg10=0.10 avg60=0.10 avg300=0.10 total=10",
            vmstat = "",
            cpuProcesses = "PID USER PR NI VIRT RES SHR S[%CPU] %MEM TIME+ ARGS\n" +
                "123 shell 20 0 100M 20M 10M S 24.5 0.1 0:01.00 com.example.heavy\n" +
                "456 u0_a12 20 0 100M 20M 10M S 3.0 0.1 0:00.10 com.example.light"
        )
        assertEquals("123", report.topCpuProcesses.first().pid)
        assertEquals("com.example.heavy", report.topCpuProcesses.first().processName)
        assertEquals(24.5, report.topCpuProcesses.first().cpuPercent, 0.001)
        assertTrue(report.summary().contains("com.example.heavy 24.5%"))
    }

    @Test fun `averages repeated CPU samples instead of treating one spike as persistent load`() {
        val sample = "PID USER PR NI VIRT RES SHR S[%CPU] %MEM TIME+ ARGS\\n" +
            "123 shell 20 0 100M 20M 10M S 90.0 0.1 0:01.00 com.example.spiky\\n"
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = "MemTotal: 8192000 kB\\nMemAvailable: 2048000 kB",
            psi = "some avg10=0.10 avg60=0.10 avg300=0.10 total=10",
            vmstat = "",
            cpuProcesses = sample + sample.replace("90.0", "2.0") + sample.replace("90.0", "4.0")
        )
        val process = report.topCpuProcesses.single()
        assertEquals(3, process.sampleCount)
        assertEquals(32.0, process.cpuPercent, 0.001)
        assertEquals(90.0, process.peakCpuPercent, 0.001)
        assertTrue(report.summary().contains("across 3 samples"))
    }
    @Test fun `missing PSI remains explicitly unknown`() {
        val report = PhoneMemoryPressureAnalyzer.analyze(
            meminfo = "MemTotal: 8192000 kB",
            psi = "",
            vmstat = ""
        )
        assertEquals("PSI UNAVAILABLE", report.assessment)
        assertEquals(null, report.someAvg10)
    }
}
