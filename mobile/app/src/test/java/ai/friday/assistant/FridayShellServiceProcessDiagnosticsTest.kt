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
