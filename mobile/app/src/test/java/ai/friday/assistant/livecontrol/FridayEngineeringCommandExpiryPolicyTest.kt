package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandExpiryPolicyTest {
    @Test
    fun onlyPositiveExpiryAtOrBeforeNowIsExpired() {
        val now = 1_800_000_000_000L
        assertTrue(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", now - 1L), now
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", now), now
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", now + 1L), now
            )
        )
    }

    @Test
    fun missingMalformedAndNonPositiveExpiryFailClosed() {
        val now = 1_800_000_000_000L
        assertFalse(FridayEngineeringCommandBridge.isExpiredEnvelope(null, now))
        assertFalse(FridayEngineeringCommandBridge.isExpiredEnvelope(JSONObject(), now))
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", 0L), now
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", -1L), now
            )
        )
    }

    @Test
    fun onlyPrivateRegularCommandFilesAreEligibleForPendingProcessing() {
        assertTrue(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "cmd-0123456789abcdef0123456789abcdef.json",
                true
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "legacy-command.json",
                true
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "cmd-0123456789abcdef0123456789abcdef.json",
                false
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "cmd-0123456789abcdef0123456789abcdef.tmp",
                true
            )
        )
    }

    @Test
    fun invalidClockDoesNotExpireCommands() {
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", 1L), 0L
            )
        )
    }
}
