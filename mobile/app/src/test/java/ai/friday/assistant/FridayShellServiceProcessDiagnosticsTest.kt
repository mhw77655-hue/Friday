package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FridayShellServiceProcessDiagnosticsTest {
    @Test
    fun `inventory includes only Friday helper processes owned by Shizuku identity`() {
        val output = """
            USER PID PPID RSS NAME
            shell 101 1 46000 ai.friday.assistant:device-capability
            shell 202 1 67000 ai.friday.assistant:device-capability
            shell 303 2 30000 ai.friday.assistant:device-capability
            u0_a11 404 1 50000 com.example.application
            shell 505 1 10000 com.example.application
        """.trimIndent()

        val processes = parseFridayUserServiceProcesses(
            output,
            expectedUser = "shell",
            expectedProcessName = "ai.friday.assistant:device-capability"
        )

        assertEquals(listOf(101, 202, 303), processes?.map { it.pid })
        val stale = staleFridayUserServiceCandidates(processes.orEmpty(), currentPid = 303)
        assertEquals(listOf(101, 202), stale.map { it.pid })
        assertEquals(113_000L, stale.sumOf { it.rssKb })
    }

    @Test
    fun `reaper requests termination only for orphaned Friday helpers other than itself`() {
        val processes = listOf(
            FridayUserServiceProcess(user = "shell", pid = 101, parentPid = 1, rssKb = 46_000, processName = "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess(user = "shell", pid = 202, parentPid = 1, rssKb = 67_000, processName = "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess(user = "shell", pid = 303, parentPid = 1, rssKb = 30_000, processName = "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess(user = "shell", pid = 606, parentPid = 2, rssKb = 10_000, processName = "ai.friday.assistant:device-capability")
        )
        val requested = mutableListOf<Int>()

        val result = reapStaleFridayUserServiceCandidates(processes, currentPid = 303) {
            requested += it
        }

        assertEquals(listOf(101, 202), result)
        assertEquals(listOf(101, 202), requested)
    }

    @Test
    fun `unrecognized ps output is not misreported as an empty inventory`() {
        assertNull(
            parseFridayUserServiceProcesses(
                "ps: bad -o",
                expectedUser = "shell",
                expectedProcessName = "ai.friday.assistant:device-capability"
            )
        )
    }
}
