package ai.friday.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkerProcessTelemetryTest {
    @Test
    fun parsesWorkerRssAndHighWaterValuesFromStatus() {
        val parsed = WorkerProcessTelemetryReader.parseStatus(
            """
            Name:   friday-native
            VmRSS:  123456 kB
            VmHWM:  234567 kB
            RssAnon: 45678 kB
            RssFile: 77778 kB
            Threads: 2
            """.trimIndent()
        )

        assertEquals(123456L, parsed["VmRSS"])
        assertEquals(234567L, parsed["VmHWM"])
        assertEquals(45678L, parsed["RssAnon"])
        assertEquals(77778L, parsed["RssFile"])
        assertEquals(4, parsed.size)
    }

    @Test
    fun parsesFaultCountersAfterCommandNameWithSpacesAndParentheses() {
        // Fields after ')' begin with state (field 3); minflt is index 7,
        // majflt is index 9 in that tail.
        val parsed = WorkerProcessTelemetryReader.parseFaults(
            "1234 (friday native worker (arm64)) S 1 2 3 4 5 6 7 8 9 10 11"
        )

        assertEquals(7L, parsed?.first)
        assertEquals(9L, parsed?.second)
    }

    @Test
    fun parsesPssFromSmapsRollup() {
        val parsed = WorkerProcessTelemetryReader.parsePss(
            """
            Rss: 2048 kB
            Pss: 1536 kB
            Pss_Dirty: 512 kB
            """.trimIndent()
        )

        assertEquals(1536L, parsed)
    }

    @Test
    fun malformedProcDataIsNotInvented() {
        assertTrue(WorkerProcessTelemetryReader.parseStatus("VmRSS: unknown kB").isEmpty())
        assertNull(WorkerProcessTelemetryReader.parseFaults("not a proc stat line"))
        assertNull(WorkerProcessTelemetryReader.parsePss("Rss: 100 kB"))
        assertEquals("unavailable", WorkerProcessTelemetryReader.read(-1L).status)
    }
}
