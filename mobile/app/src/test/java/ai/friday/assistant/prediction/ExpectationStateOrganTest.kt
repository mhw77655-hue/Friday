package ai.friday.assistant.prediction

import ai.friday.assistant.process.UnifiedProcessAlgorithm
import ai.friday.assistant.turn.TurnContext
import ai.friday.assistant.turn.TurnProsody
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpectationStateOrganTest {

    @Test
    fun `production process event persists only pseudonymous categorical features`() = runBlocking {
        val directory = Files.createTempDirectory("friday-expectation-organ").toFile()
        val file = File(directory, "expectation_state.json")
        val engine = ExpectationStateEngine(
            store = JsonFileExpectationStore(file),
            minimumEvidence = 1,
            reflexEvidence = 2
        )
        val organ = ExpectationStateOrgan(
            engine = engine,
            isKnownPerson = { it == "Venon" },
            relationshipFeatures = {
                mapOf(
                    "relationship_trust" to "TRUSTED",
                    "relationship_stage" to "DEVELOPING",
                    "untrusted_extra" to "must-not-be-stored"
                )
            }
        )
        val process = UnifiedProcessAlgorithm(
            cognitiveReply = { "reply" },
            experienceObserver = {},
            outcomeObserver = { _, _ -> }
        )
        process.register(organ)

        val first = process.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "PRIVATE_TRANSCRIPT_ALPHA",
                sessionContext = TurnContext(
                    channel = TurnContext.Channel.ANDROID_APP,
                    localHour = 23,
                    wasAway = true,
                    prosody = TurnProsody(paceFast = true, loud = false, marker = "PRIVATE_PROSODY_MARKER")
                ),
                interlocutor = null,
                allowLocalModelWake = true,
                sendBlock = {}
            )
        )
        val second = process.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "PRIVATE_TRANSCRIPT_BETA",
                sessionContext = TurnContext(
                    channel = TurnContext.Channel.ANDROID_APP,
                    localHour = 0,
                    wasAway = true,
                    prosody = TurnProsody(paceFast = true, loud = false, marker = "PRIVATE_PROSODY_MARKER")
                ),
                interlocutor = null,
                allowLocalModelWake = true,
                sendBlock = {}
            )
        )

        assertTrue(first.success)
        assertTrue(second.success)
        assertTrue(second.transitions.any { it.organId == "prediction.expectation_state" })
        assertTrue(second.transitions.any {
            it.organId == "prediction.expectation_state" &&
                it.evidence["expectation.status"] == "predicted"
        })

        val persisted = file.readText(Charsets.UTF_8)
        assertFalse(persisted.contains("Venon"))
        assertFalse(persisted.contains("PRIVATE_TRANSCRIPT_ALPHA"))
        assertFalse(persisted.contains("PRIVATE_TRANSCRIPT_BETA"))
        assertFalse(persisted.contains("PRIVATE_PROSODY_MARKER"))
        assertFalse(persisted.contains("must-not-be-stored"))
        assertTrue(persisted.contains("relationship_trust"))
        assertTrue(persisted.contains("relationship_stage"))
        assertTrue(persisted.contains("night"))
        assertTrue(persisted.contains("morning"))

        organ.clearPerson("Venon")
        val afterForget = JsonFileExpectationStore(file).loadTransitions()
        assertTrue(afterForget.isEmpty())
    }

    @Test
    fun `unverified interlocutor is skipped without creating person history`() = runBlocking {
        val directory = Files.createTempDirectory("friday-expectation-unverified").toFile()
        val file = File(directory, "expectation_state.json")
        val organ = ExpectationStateOrgan(
            engine = ExpectationStateEngine(JsonFileExpectationStore(file)),
            isKnownPerson = { false },
            relationshipFeatures = { emptyMap() }
        )
        val process = UnifiedProcessAlgorithm(cognitiveReply = { "reply" })
        process.register(organ)

        val result = process.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "do not associate this with an unknown person",
                sessionContext = TurnContext(),
                interlocutor = "unverified-person",
                allowLocalModelWake = true,
                sendBlock = {}
            )
        )

        assertTrue(result.success)
        val evidence = result.transitions.first { it.organId == "prediction.expectation_state" }.evidence
        assertTrue(evidence["expectation.status"] == "skipped_unverified_person")
        assertFalse(file.exists())
    }

    @Test
    fun `stable expectation person key is deterministic and does not reveal identifier`() {
        val first = ExpectationStateOrgan.stableExpectationPersonKey("Venon")
        val second = ExpectationStateOrgan.stableExpectationPersonKey("Venon")

        assertTrue(first == second)
        assertTrue(first.length == 32)
        assertFalse(first.contains("Venon"))
    }
}
