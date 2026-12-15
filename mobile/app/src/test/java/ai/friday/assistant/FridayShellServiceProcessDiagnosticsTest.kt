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
        val candidates = initParentedFridayUserServiceCandidates(processes.orEmpty(), currentPid = 303)
        assertEquals(listOf(101, 202), candidates.map { it.pid })
        assertEquals(113_000L, candidates.sumOf { it.rssKb })
    }

    @Test
    fun `reaper signals only revalidated init-parented Friday helpers`() {
        val processes = listOf(
            FridayUserServiceProcess("shell", 101, 1, 46_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 202, 1, 67_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 303, 1, 30_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 404, 2, 10_000, "ai.friday.assistant:device-capability"),
            FridayUserServiceProcess("shell", 1, 0, 1_000, "ai.friday.assistant:device-capability")
        )
        val revalidated = mutableListOf<Int>()
        val terminated = mutableListOf<Int>()

        val requested = reapInitParentedFridayUserServiceCandidates(
            processes = processes,
            currentPid = 303,
            revalidate = { candidate ->
                revalidated += candidate.pid
                candidate.pid == 101
            },
            terminate = { terminated += it }
        )

        assertEquals(listOf(101, 202), revalidated)
        assertEquals(listOf(101), requested)
        assertEquals(listOf(101), terminated)
    }

    @Test
    fun `reaper fails closed when exact pid revalidation throws`() {
        val processes = listOf(
            FridayUserServiceProcess("shell", 101, 1, 46_000, "ai.friday.assistant:device-capability")
        )
        val terminated = mutableListOf<Int>()

        val requested = reapInitParentedFridayUserServiceCandidates(
            processes = processes,
            currentPid = 303,
            revalidate = { throw IllegalStateException("ps unavailable") },
            terminate = { terminated += it }
        )

        assertEquals(emptyList<Int>(), requested)
        assertEquals(emptyList<Int>(), terminated)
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
