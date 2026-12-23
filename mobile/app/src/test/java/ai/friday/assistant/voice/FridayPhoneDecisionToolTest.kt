package ai.friday.assistant.voice

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayPhoneDecisionToolTest {
    private val tool = FridayPhoneDecisionTool()

    @Test fun `recognized reversible navigation is allowed locally`() = runBlocking {
        val command = PhoneCommandInterpreter.parse("go home")!!
        val result = tool.judge(utterance = "go home", command = command)
        assertEquals(FridayPhoneDecisionTool.Verdict.EXECUTE, result.verdict)
        assertEquals(FridayPhoneDecisionTool.Source.FRIDAY_LOCAL_POLICY, result.source)
    }

    @Test fun `arbitrary screen tap always requires owner confirmation`() = runBlocking {
        val command = PhoneCommandInterpreter.parse("tap Continue")!!
        val result = tool.judge(utterance = "tap Continue", command = command)
        assertEquals(FridayPhoneDecisionTool.Verdict.CONFIRM, result.verdict)
        assertEquals(FridayPhoneDecisionTool.Source.FRIDAY_LOCAL_POLICY, result.source)
    }

    @Test fun `private text entry always requires owner confirmation`() = runBlocking {
        val command = PhoneCommandInterpreter.parse("type my private password 12345")!!
        val result = tool.judge(utterance = "type my private password 12345", command = command)
        assertEquals(FridayPhoneDecisionTool.Verdict.CONFIRM, result.verdict)
    }

    @Test fun `consequential delete action cannot be remotely approved`() = runBlocking {
        val command = PhoneCommandInterpreter.parse("tap Delete account")!!
        val result = tool.judge(utterance = "tap Delete account", command = command)
        assertEquals(FridayPhoneDecisionTool.Verdict.CONFIRM, result.verdict)
        assertTrue(result.explanation.contains("Explicit confirmation"))
    }
    @Test fun `model action unrelated to the owner's utterance requires confirmation`() = runBlocking {
        val command = PhoneControlCommand.OpenSettings
        val result = tool.judge(utterance = "go home", command = command)
        assertEquals(FridayPhoneDecisionTool.Verdict.CONFIRM, result.verdict)
        assertTrue(result.explanation.contains("does not match"))
    }

}
