package ai.friday.assistant.livecontrol

import ai.friday.assistant.voice.FridayEngineeringUiPolicy
import ai.friday.assistant.voice.PhoneCommandInterpreter
import ai.friday.assistant.voice.PhoneControlCommand
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringUiOperatorTest {
    @Test
    fun semanticSnapshotExportsOnlyShortNonPrivateControlLabels() {
        assertTrue(FridayEngineeringUiPolicy.isSafeControlLabel("Settings", "ai.friday:id/settings_button"))
        assertTrue(FridayEngineeringUiPolicy.isSafeControlLabel("New chat", "ai.friday:id/new_chat_button"))
        assertFalse(FridayEngineeringUiPolicy.isSafeControlLabel("A private message", "ai.friday:id/chat_message"))
        assertFalse(FridayEngineeringUiPolicy.isSafeControlLabel("hello@example.com", "ai.friday:id/action_button"))
        assertFalse(FridayEngineeringUiPolicy.isSafeControlLabel("123456789012", "ai.friday:id/action_button"))
        assertFalse(FridayEngineeringUiPolicy.isSafeControlLabel("A long sentence containing lots of private information", "ai.friday:id/action_button"))
    }

    @Test
    fun semanticOperatorBlocksConsequentialTapsAndSensitiveText() {
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneControlCommand.TapText("Delete conversation")
        ))
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneControlCommand.TapText("Send")
        ))
        assertTrue(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneControlCommand.TypeText("my one time OTP is 123456")
        ))
        assertFalse(PhoneCommandInterpreter.requiresExplicitConfirmation(
            PhoneControlCommand.TapText("Settings")
        ))
    }
}
