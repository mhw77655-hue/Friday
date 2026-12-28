package ai.friday.assistant.claude

import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeMcpPayloadBudgetTest {
    @Test
    fun acceptsAtMostOneHundredTwentyLinesPerGithubRead() {
        ClaudeMcpPayloadBudget.requireLineRange(1, 120)
        ClaudeMcpPayloadBudget.requireLineRange(880, 999)
    }

    @Test
    fun rejectsGithubReadRangesLargerThanOneHundredTwentyLines() {
        assertThrows(IllegalArgumentException::class.java) {
            ClaudeMcpPayloadBudget.requireLineRange(1, 121)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ClaudeMcpPayloadBudget.requireLineRange(100, 221)
        }
    }

    @Test
    fun capsEachGithubReadResponseAtTwelveKiCharacters() {
        ClaudeMcpPayloadBudget.requireResponse("x".repeat(12 * 1024))
        assertThrows(IllegalArgumentException::class.java) {
            ClaudeMcpPayloadBudget.requireResponse("x".repeat(12 * 1024 + 1))
        }
    }
}
