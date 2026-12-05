package ai.friday.assistant.cognitive.seed

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression evidence for one narrow developmental property:
 * an observed experience/outcome association changes later inference after
 * restart, while a mechanism-off control with no learned state does not.
 *
 * This does not establish general intelligence or causal understanding.
 */
class FridayDevelopmentLearningAblationTest {
    @Test
    fun `observed outcome changes a held out later context after restart without replay`() {
        val learnedJournal = tempJournal("friday-learned-")
        val controlJournal = tempJournal("friday-control-")
        try {
            val learner = FridaySeedSubstrate(learnedJournal)
            learner.observeOutcome(
                context = mapOf("signal:thermal-pressure" to 1.0),
                outcome = mapOf("strategy:reduce-load" to 1.0)
            )

            // New instance; the original episode is not replayed. The probe
            // includes a novel context feature to ensure it is not an exact
            // duplicate of the stored observation.
            val restarted = FridaySeedSubstrate(learnedJournal)
            val heldOut = mapOf(
                "signal:thermal-pressure" to 1.0,
                "context:unseen-workload" to 1.0
            )
            val learned = restarted.infer(heldOut)

            // Mechanism-off control starts with no experience journal and sees
            // the exact same held-out probe.
            val mechanismOff = FridaySeedSubstrate(controlJournal)
            val baseline = mechanismOff.infer(heldOut)

            assertTrue("persisted experience should alter later inference",
                learned["strategy:reduce-load"] != null)
            assertFalse("mechanism-off control must not fabricate the learned strategy",
                baseline.containsKey("strategy:reduce-load"))
            assertTrue("the control must remain empty", baseline.isEmpty())
            assertTrue("the learner must have restored its prior experience",
                restarted.experienceCount() == 1)
        } finally {
            learnedJournal.delete()
            controlJournal.delete()
        }
    }

    @Test
    fun `failure to durably append does not create a learning change`() {
        val blocker = File.createTempFile("friday-development-blocker-", ".tmp")
        val impossibleJournal = File(blocker, "experiences.bin")
        try {
            val learner = FridaySeedSubstrate(impossibleJournal)
            try {
                learner.observeOutcome(
                    context = mapOf("signal:before" to 1.0),
                    outcome = mapOf("strategy:must-not-appear" to 1.0)
                )
                throw AssertionError("Expected durable append to fail")
            } catch (_: Exception) {
                assertTrue(learner.infer(mapOf("signal:before" to 1.0)).isEmpty())
                assertTrue(learner.experienceCount() == 0)
                assertTrue(learner.associationCount() == 0)
            }
        } finally {
            blocker.delete()
        }
    }

    private fun tempJournal(prefix: String): File =
        File.createTempFile(prefix, ".bin").apply { delete() }
}
