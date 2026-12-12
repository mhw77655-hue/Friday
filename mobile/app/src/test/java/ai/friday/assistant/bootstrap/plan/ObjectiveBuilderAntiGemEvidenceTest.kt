package ai.friday.assistant.bootstrap.plan

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ObjectiveBuilderAntiGemEvidenceTest {
    @Test
    fun \`sanitized AntiGem evidence is attached only to an AntiGem task\`() {
        val task = JSONObject()
            .put("goal", "Investigate the AntiGem bridge diagnostic")
            .put("instructions", "Use the local AntiGem report.")
        val result = attachAntiGemDiagnosticEvidence(task, """{"failure_evidence":{"reason":"timeout"}}""", "safe report")
        val parsed = JSONObject(result)
        assertEquals("safe report", parsed.getString("antigem_diagnostic_evidence"))
        assertEquals("timeout", parsed.getJSONObject("failure_evidence").getString("reason"))
    }

    @Test
    fun \`unrelated Builder tasks never receive AntiGem evidence\`() {
        val task = JSONObject().put("goal", "Improve the Friday settings screen")
        val original = """{"repair":"existing"}"""
        assertEquals(original, attachAntiGemDiagnosticEvidence(task, original, "safe report"))
    }

    @Test
    fun \`missing evidence leaves repair context unchanged\`() {
        val task = JSONObject().put("goal", "Fix AntiGem bridge")
        val original = """{"repair":"existing"}"""
        assertEquals(original, attachAntiGemDiagnosticEvidence(task, original, null))
    }
}
