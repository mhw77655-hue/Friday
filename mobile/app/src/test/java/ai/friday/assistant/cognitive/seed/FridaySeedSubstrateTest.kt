package ai.friday.assistant.cognitive.seed

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridaySeedSubstrateTest {

    @Test
    fun `experience associations influence a changed later context`() {
        val file = tempJournal()
        val seed = FridaySeedSubstrate(file)

        seed.observeOutcome(
            context = mapOf("texture:metal" to 1.0, "sound:click" to 1.0),
            outcome = mapOf("action:turn" to 1.0)
        )

        val inferred = seed.infer(
            mapOf("sound:click" to 1.0, "location:unseen-room" to 1.0)
        )

        assertTrue("learned action should transfer to the changed context", inferred["action:turn"] != null)
        assertTrue(seed.associationCount() > 0)
        file.delete()
    }

    @Test
    fun `learned relations survive a new runtime instance`() {
        val file = tempJournal()
        val first = FridaySeedSubstrate(file)
        first.observeOutcome(
            context = mapOf("surface:rough" to 1.0, "object:wheel" to 1.0),
            outcome = mapOf("action:push" to 1.0)
        )

        val restarted = FridaySeedSubstrate(file)
        val inferred = restarted.infer(mapOf("surface:rough" to 1.0))

        assertEquals(1, restarted.experienceCount())
        assertTrue(inferred.containsKey("action:push"))
        file.delete()
    }

    @Test
    fun `delivered response is stored as interaction not verified outcome`() {
        val file = tempJournal()
        val seed = FridaySeedSubstrate(file)
        seed.observeResponse(
            context = mapOf("signal:lever" to 1.0),
            response = mapOf("word:panel" to 1.0, "word:opens" to 1.0)
        )

        val experience = seed.recentExperiences().single()
        assertTrue(experience.features.containsKey("event:response_delivered"))
        assertTrue(experience.outcomes.containsKey("response:word:panel"))
        assertFalse(experience.outcomes.containsKey("action:success"))
        val inferred = seed.infer(mapOf("signal:lever" to 1.0))
        assertTrue(inferred.containsKey("response:word:panel"))
        file.delete()
    }

    @Test
    fun `independently observed outcomes remain distinct from delivered responses`() {
        val file = tempJournal()
        val seed = FridaySeedSubstrate(file)
        seed.observeOutcome(
            context = mapOf("signal:lever" to 1.0),
            outcome = mapOf("action:panel_opened" to 1.0)
        )

        val experience = seed.recentExperiences().single()
        assertFalse(experience.features.containsKey("event:response_delivered"))
        assertTrue(experience.outcomes.containsKey("action:panel_opened"))
        file.delete()
    }

    @Test
    fun `failed durable append does not mutate experience or association state`() {
        val blocker = File.createTempFile("friday-seed-blocker-", ".tmp")
        val journal = File(blocker, "experiences.bin")
        val seed = FridaySeedSubstrate(journal)

        try {
            seed.observeOutcome(
                context = mapOf("context:before" to 1.0),
                outcome = mapOf("outcome:uncommitted" to 1.0)
            )
            org.junit.Assert.fail("A journal whose parent is a regular file must reject writes")
        } catch (_: Exception) {
            assertEquals(0, seed.experienceCount())
            assertEquals(0, seed.associationCount())
            assertTrue(seed.infer(mapOf("context:before" to 1.0)).isEmpty())
        } finally {
            blocker.delete()
        }
    }

    @Test
    fun `no experience means no fabricated inference`() {
        val file = tempJournal()
        val seed = FridaySeedSubstrate(file)
        assertTrue(seed.infer(mapOf("unknown:signal" to 1.0)).isEmpty())
        assertEquals(0, seed.experienceCount())
        file.delete()
    }

    @Test
    fun `invalid and excessive feature values are safely bounded`() {
        val file = tempJournal()
        val seed = FridaySeedSubstrate(file)
        val receipt = seed.observe(
            mapOf(
                "valid" to 5.0,
                "nan" to Double.NaN,
                "" to 1.0,
                "also-valid" to -0.5
            )
        )
        assertEquals(2, receipt.storedFeatures)
        assertFalse(seed.associationSnapshot().any { it.strength.isNaN() })
        file.delete()
    }

    private fun tempJournal(): File =
        File.createTempFile("friday-seed-", ".bin").apply { delete() }
}
