package ai.friday.assistant.integration.antigem

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiGemDiagnosticReportTest {
    @Test
    fun parserKeepsOnlyAllowlistedBoundedFieldsAndDiscardsPrivateSections() {
        val report = AntiGemDiagnosticReport.fromJson(
            JSONObject(
                """
                {
                  "success": true,
                  "report_version": 1,
                  "bridge": {
                    "version": "2.0.9-beta.4",
                    "os": "android",
                    "arch": "aarch64",
                    "uptime_s": 1234,
                    "agents_off": false,
                    "hub_enabled": true,
                    "home": "/data/user/0/private",
                    "args": ["--token", "secret-token"],
                    "env": {"HOME": "/private/home"}
                  },
                  "system": {
                    "memtotal_mb": 8192,
                    "memavailable_mb": 2048,
                    "swapfree_mb": 512,
                    "home_disk_free_mb": 4096,
                    "kernel": "private-kernel"
                  },
                  "ports": {
                    "bridge": {"open": true, "ms": 4, "error": "private path"},
                    "hub": {"open": false, "ms": 7}
                  },
                  "hub": {
                    "running": true,
                    "status": "online",
                    "last_error": "private error",
                    "crash_lines": ["private crash"],
                    "recent_output": ["private log"],
                    "csrf_present": true,
                    "agy_bin": "/private/agy"
                  },
                  "processes": [{"pid": 123, "args": "secret --token x"}],
                  "log": ["private log"],
                  "net": {"proxy": "private"}
                }
                """.trimIndent()
            ),
            fetchedAtEpochMs = 99L
        )

        assertEquals("2.0.9-beta.4", report.bridgeVersion)
        assertEquals("android", report.operatingSystem)
        assertEquals("aarch64", report.architecture)
        assertEquals(1234L, report.uptimeSeconds)
        assertTrue(report.agentsEnabled)
        assertTrue(report.hubEnabled)
        assertTrue(report.hubRunning)
        assertEquals("online", report.hubStatus)
        assertEquals(8192L, report.totalMemoryMb)
        assertEquals(2048L, report.availableMemoryMb)
        assertEquals(true, report.bridgePortOpen)
        assertEquals(false, report.hubPortOpen)
        assertEquals(99L, report.fetchedAtEpochMs)

        val safe = report.toBuilderEvidence()
        listOf(
            "private path", "private error", "private crash", "private log",
            "secret-token", "/private", "csrf", "processes", "recent_output",
            "agy_bin", "private-kernel"
        ).forEach { forbidden -> assertFalse("Unexpected field leaked: " + forbidden, safe.contains(forbidden)) }
        assertTrue(safe.contains("available_memory_mb=2048"))
    }

    @Test
    fun parserRejectsUnsuccessfulOrUnknownReportVersions() {
        assertTrue(runCatching {
            AntiGemDiagnosticReport.fromJson(JSONObject("""{"success":false,"report_version":1}"""))
        }.isFailure)
        assertTrue(runCatching {
            AntiGemDiagnosticReport.fromJson(JSONObject("""{"success":true,"report_version":2}"""))
        }.isFailure)
    }

    @Test
    fun builderEvidenceExpiresAfterOneDayAndRejectsFutureTimestamps() {
        val now = 10_000_000L
        assertTrue(AntiGemDiagnosticReportStore.isFreshEvidence(now, now))
        assertTrue(AntiGemDiagnosticReportStore.isFreshEvidence(now, now + 1L))
        assertTrue(AntiGemDiagnosticReportStore.isFreshEvidence(
            now, now + AntiGemDiagnosticReportStore.MAX_EVIDENCE_AGE_MS
        ))
        assertFalse(AntiGemDiagnosticReportStore.isFreshEvidence(
            now, now + AntiGemDiagnosticReportStore.MAX_EVIDENCE_AGE_MS + 1L
        ))
        assertFalse(AntiGemDiagnosticReportStore.isFreshEvidence(now + 1L, now))
        assertFalse(AntiGemDiagnosticReportStore.isFreshEvidence(0L, now))
    }

    @Test
    fun unknownFreeFormHubStatusIsReducedToUnknown() {
        val report = AntiGemDiagnosticReport.fromJson(
            JSONObject(
                """{"success":true,"report_version":1,"bridge":{},"hub":{"status":"secret path and token"}}"""
            )
        )
        assertEquals("unknown", report.hubStatus)
        assertFalse(report.toBuilderEvidence().contains("secret"))
    }
}
