package ai.friday.assistant.identity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import ai.friday.assistant.cognition.workspace.ClaimKind
import ai.friday.assistant.cognition.workspace.ContinuityLaw
import ai.friday.assistant.cognition.workspace.FileChangeLog
import ai.friday.assistant.cognition.workspace.InMemoryWorkspace

class PersonaTunerTest {

    private fun graph(): FakeGraph = FakeGraph()
    private fun world(g: FakeGraph): WorldModelService = WorldModelService(g)
    private fun tuner(w: WorldModelService) = PersonaTuner(w)

    @get:Rule
    val temp = TemporaryFolder()

    // ── AC1: explicit feedback -> durable adjustment persists across sessions ──

    @Test
    fun `explicit be more direct persists as a durable trait adjustment across a new session`() {
        val g = graph()
        val w = world(g)
        val adjustment = tuner(w).ingest("Please be more direct in your replies")
        assertNotNull(adjustment)
        assertEquals("directness", adjustment!!.trait)
        assertEquals("high", adjustment.value)

        // Simulate a NEW session: build a fresh tuner/service over the SAME store.
        val newSessionTuner = tuner(WorldModelService(g))
        assertEquals(
            "the adjustment must be durable and visible in a new session",
            listOf("directness"),
            newSessionTuner.adjustments().map { it.trait }
        )
        assertEquals("high", newSessionTuner.currentValue("directness"))
    }

    // ── AC2: adjustment is traceable (what changed AND what triggered it) ──

    @Test
    fun `adjustment is traceable with what changed and the triggering feedback`() {
        val g = graph()
        val w = world(g)
        tuner(w).ingest("be more formal when writing to clients")

        val adj = tuner(w).adjustments().first { it.trait == "formality" }
        assertEquals("high", adj.value)
        assertEquals("be more formal when writing to clients", adj.triggeredBy)
        // The trigger is persisted in the store, not just held in memory.
        assertTrue(
            "the triggering feedback must be recorded for audit",
            g.getHistory(WorldModelService.USER_NODE_NAME, "persona:formality")
                .single().source.contains("be more formal")
        )
    }

    // ── AC3: ambient conversational tone alone does NOT trigger ───────────

    @Test
    fun `ambient conversational tone alone does not trigger a persona adjustment`() {
        val g = graph()
        val w = world(g)
        val t = tuner(w)

        assertNull("positive ambient tone must not mutate persona", t.ingest("You're so great, thanks!"))
        assertNull("small talk must not mutate persona", t.ingest("Looking forward to the weekend."))
        assertNull("neutral observation must not mutate persona", t.ingest("The weather is nice today."))

        assertTrue("no durable persona fact may be written", t.adjustments().isEmpty())
        assertNull(t.currentValue("directness"))
    }

    // ── AC4: fully offline (no network/cloud in the path) ──────────────────

    @Test
    fun `persona adjustment works with no network - pure local graph`() {
        // FakeGraph is a pure in-memory store with no network path; the tuning
        // flow never touches a network/cloud call.
        val g = graph()
        val w = world(g)
        val adj = tuner(w).ingest("be more like that")
        assertNotNull(adj)
        assertEquals("stylePreference", adj!!.trait)
        assertEquals("moreLikeThat", adj.value)
        assertEquals("moreLikeThat", tuner(w).currentValue("stylePreference"))
    }

    // ── AC5: later contradicting feedback supersedes, not stacks ──────────

    @Test
    fun `contradicting feedback supersedes the earlier adjustment rather than stacking`() {
        val g = graph()
        val w = world(g)
        val t = tuner(w)
        t.ingest("be more direct")
        t.ingest("be less direct")

        assertEquals("the latest feedback wins", "low", t.currentValue("directness"))
        // Current single value - not stacked duplicates.
        assertEquals(1, t.adjustments().count { it.trait == "directness" })

        // The supersession is a real graph supersede, not an overwrite: the old
        // adjustment still exists with a validUntil.
        val history = g.getHistory(WorldModelService.USER_NODE_NAME, "persona:directness")
        assertEquals(2, history.size)
        assertEquals("high", history[0].`object`)
        assertEquals("low", history[1].`object`)
        assertNotNull("the earlier adjustment must be superseded (validUntil set)", history[0].validUntil)
        assertNull(history[1].validUntil)
    }
    @Test
    fun `production continuity gate retains first proposal and only persists after independent evidence`() {
        val g = graph()
        val w = world(g)
        val workspace = InMemoryWorkspace()
        val log = FileChangeLog(temp.newFolder("continuity").resolve("change_log.jsonl"))
        var now = 1_000L
        val law = ContinuityLaw(workspace, log, now = { now })
        val gated = PersonaTuner(w, continuityLaw = law, nowMs = { now })

        assertNull("one explicit turn is evidence, not an accepted durable mutation",
            gated.ingest("please be more direct"))
        assertNull("rejected evidence must not leak into the durable persona graph",
            gated.currentValue("directness"))
        assertEquals(1, workspace.claims(ClaimKind.PERSONA_TRAIT).size)
        assertEquals(0L, log.count())

        now += 1_000L
        val accepted = gated.ingest("please be more direct")
        assertNotNull("a second independent turn supports the same trait value", accepted)
        assertEquals("high", gated.currentValue("directness"))
        assertEquals(1L, log.count())
        assertEquals("high", law.valueOf("persona:directness"))
    }

    @Test
    fun `Egyptian Arabic dialect preference persists across sessions`() {
        val g = graph()
        val adjustment = tuner(world(g)).ingest("اتكلم بالمصري")
        assertNotNull(adjustment)
        assertEquals("dialect", adjustment!!.trait)
        assertEquals("egyptian_arabic", adjustment.value)

        val nextSession = tuner(WorldModelService(g))
        assertEquals("egyptian_arabic", nextSession.currentValue("dialect"))
        assertEquals("egyptian_arabic", nextSession.adjustments().single { it.trait == "dialect" }.value)
    }

    @Test
    fun `Egyptian Arabic directness and brevity feedback changes durable persona traits`() {
        val g = graph()
        val t = tuner(world(g))

        val direct = t.ingest("خليك مباشر")
        val brief = t.ingest("اختصر الكلام")

        assertNotNull(direct)
        assertEquals("directness", direct!!.trait)
        assertEquals("high", direct.value)
        assertNotNull(brief)
        assertEquals("verbosity", brief!!.trait)
        assertEquals("low", brief.value)
        assertEquals("high", t.currentValue("directness"))
        assertEquals("low", t.currentValue("verbosity"))
    }

    @Test
    fun `Egyptian Arabic dialect preference passes the production continuity gate with repeated evidence`() {
        val g = graph()
        val w = world(g)
        val workspace = InMemoryWorkspace()
        val log = FileChangeLog(temp.newFolder("arabic-continuity").resolve("change_log.jsonl"))
        var now = 5_000L
        val law = ContinuityLaw(workspace, log, now = { now })
        val gated = PersonaTuner(w, continuityLaw = law, nowMs = { now })

        assertNull(gated.ingest("اتكلم بالمصري"))
        assertNull(gated.currentValue("dialect"))
        now += 1_000L
        val accepted = gated.ingest("اتكلم بالمصري")

        assertNotNull(accepted)
        assertEquals("egyptian_arabic", gated.currentValue("dialect"))
        assertEquals("egyptian_arabic", law.valueOf("persona:dialect"))
        assertEquals(1L, log.count())
    }

    @Test
    fun `ambient Egyptian Arabic warmth does not silently mutate persona`() {
        val g = graph()
        val t = tuner(world(g))

        assertNull(t.ingest("شكراً يا فريدة، إنتي رائعة"))
        assertTrue(t.adjustments().isEmpty())
    }

}
