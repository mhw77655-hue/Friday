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
    fun `unrecognized ps output is not misreported as an empty inventory`() {
        assertNull(
            parseFridayUserServiceProcesses(
                "ps: bad -o",
                expectedUser = "shell",
                expectedProcessName = "ai.friday.assistant:device-capability"
            )
        )
    }
    @Test
    fun `reaper targets only detached Friday helper processes for the verified UID`() {
        val processes = listOf(
            FridayUserServiceProcess("shell", 101, 1, 46_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 202, 1, 67_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 303, 2, 30_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 404, 1, 50_000, "com.example.application"),
            FridayUserServiceProcess("u0_a11", 505, 1, 50_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 606, 1, 10_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 1, 1, 10_000, "ai.friday.assistant:device-capability")
        )
        val terminated = mutableListOf<Int>()

        val reaped = reapStaleFridayUserServiceCandidates(
            processes = processes,
            currentPid = 606,
            expectedUser = "shell",
            expectedProcessName = "ai.friday.assistant:device-capability",
            terminate = terminated::add
        )

        assertEquals(listOf(101, 202), reaped)
        assertEquals(listOf(101, 202), terminated)
    }

    @Test
    fun `reaper never targets the current service or non-init children`() {
        val processes = listOf(
            FridayUserServiceProcess("shell", 101, 2, 46_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 202, 1, 67_000, "ai.friday.assistant:device-capability")
        )
        val terminated = mutableListOf<Int>()

        val reaped = reapStaleFridayUserServiceCandidates(
            processes = processes,
            currentPid = 202,
            expectedUser = "shell",
            expectedProcessName = "ai.friday.assistant:device-capability",
            terminate = terminated::add
        )

        assertEquals(emptyList<Int>(), reaped)
        assertEquals(emptyList<Int>(), terminated)
    }

}
