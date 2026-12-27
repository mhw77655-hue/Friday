package ai.friday.assistant.council

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsumerCouncilRelayTest {

    @Test
    fun `handoff prompt includes only the explicit task and discloses manual relay boundary`() {
        val prompt = ConsumerCouncilRelay.buildCouncilPrompt(
            CouncilProvider.GEMINI,
            "Review the tablet action receipt design."
        )

        assertTrue(prompt.contains("You are Gemini"))
        assertTrue(prompt.contains("Review the tablet action receipt design."))
        assertTrue(prompt.contains("sends only the task text above"))
        assertTrue(prompt.contains("review every included item for sensitive content"))
        assertTrue(prompt.contains("manually return your response"))
        assertTrue(prompt.contains("Do not claim access to private Friday memory"))
    }

    @Test
    fun `prior provider response is excluded by default and included only when selected`() {
        val task = "Challenge the first provider's recommendation."
        val withoutContext = ConsumerCouncilRelay.buildCouncilPrompt(CouncilProvider.GEMINI, task)
        assertFalse(withoutContext.contains("OWNER-SELECTED PRIOR RESPONSE"))

        val withContext = ConsumerCouncilRelay.buildCouncilPrompt(
            provider = CouncilProvider.GEMINI,
            task = task,
            priorResponse = "Claude recommends a bounded read-only first pass.",
            priorProvider = CouncilProvider.CLAUDE
        )
        assertTrue(withContext.contains("OWNER-SELECTED PRIOR RESPONSE FROM Claude"))
        assertTrue(withContext.contains("Claude recommends a bounded read-only first pass."))
        assertTrue(withContext.contains("review every included item for sensitive content"))

        assertTrue(runCatching {
            ConsumerCouncilRelay.buildCouncilPrompt(
                CouncilProvider.GEMINI,
                task,
                priorResponse = "Unattributed text",
                priorProvider = null
            )
        }.isFailure)
    }

    @Test
    fun `handoff and manually returned answer persist with provider provenance`() {
        val directory = Files.createTempDirectory("friday-council").toFile()
        val relay = ConsumerCouncilRelay(directory)
        val handoff = relay.prepareHandoff(
            CouncilProvider.CLAUDE,
            "Independently review the candidate sandbox contract.",
            nowEpochMs = 100L
        )

        val response = relay.recordResponse(
            handoffId = handoff.id,
            provider = CouncilProvider.CLAUDE,
            response = "The exact SHA check is present; add a fresh-emulator repeat.",
            nowEpochMs = 200L
        )

        val restored = ConsumerCouncilRelay(directory).timeline()
        assertEquals(2, restored.size)
        assertEquals(CouncilEventKind.HANDOFF_PREPARED, restored[0].kind)
        assertEquals(CouncilProvider.CLAUDE, restored[0].provider)
        assertEquals("owner_prepared", restored[0].provenance)
        assertEquals(CouncilEventKind.EXTERNAL_RESPONSE, restored[1].kind)
        assertEquals("manual_copy_paste", response.provenance)
        assertEquals(response.content, restored[1].content)
        assertEquals(handoff.id, restored[1].handoffId)
    }

    @Test
    fun `response cannot be attached to another provider or invented handoff`() {
        val relay = ConsumerCouncilRelay(Files.createTempDirectory("friday-council").toFile())
        val handoff = relay.prepareHandoff(CouncilProvider.CHATGPT, "Review the memory ledger.")

        assertTrue(runCatching {
            relay.recordResponse(handoff.id, CouncilProvider.GEMINI, "A response")
        }.isFailure)
        assertTrue(runCatching {
            relay.recordResponse("unknown-handoff", CouncilProvider.CHATGPT, "A response")
        }.isFailure)
    }

    @Test
    fun `duplicate response for one handoff is rejected`() {
        val relay = ConsumerCouncilRelay(Files.createTempDirectory("friday-council").toFile())
        val handoff = relay.prepareHandoff(CouncilProvider.CHATGPT, "Check the new worker.")
        relay.recordResponse(handoff.id, CouncilProvider.CHATGPT, "First answer")

        assertTrue(runCatching {
            relay.recordResponse(handoff.id, CouncilProvider.CHATGPT, "Duplicate answer")
        }.isFailure)
        assertEquals(2, relay.timeline().size)
    }

    @Test
    fun `owner can abandon a pending handoff and it remains auditable`() {
        val relay = ConsumerCouncilRelay(Files.createTempDirectory("friday-council").toFile())
        val handoff = relay.prepareHandoff(CouncilProvider.CLAUDE, "Review the release gate.")
        val abandoned = relay.abandonHandoff(handoff.id, CouncilProvider.CLAUDE)

        assertEquals(CouncilEventKind.HANDOFF_ABANDONED, abandoned.kind)
        assertEquals("owner_abandoned", abandoned.provenance)
        assertTrue(runCatching {
            relay.recordResponse(handoff.id, CouncilProvider.CLAUDE, "Late answer")
        }.isFailure)
        assertEquals(2, relay.timeline().size)
    }

    @Test
    fun `blank and oversized tasks are rejected without creating timeline entries`() {
        val relay = ConsumerCouncilRelay(Files.createTempDirectory("friday-council").toFile())

        assertTrue(runCatching { relay.prepareHandoff(CouncilProvider.CLAUDE, "  ") }.isFailure)
        assertTrue(
            runCatching {
                relay.prepareHandoff(CouncilProvider.CLAUDE, "x".repeat(ConsumerCouncilRelay.MAX_TASK_CHARS + 1))
            }.isFailure
        )
        assertTrue(relay.timeline().isEmpty())
    }
}
