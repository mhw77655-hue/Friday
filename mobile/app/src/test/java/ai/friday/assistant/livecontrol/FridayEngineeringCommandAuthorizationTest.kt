package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandAuthorizationTest {
    @Test
    fun importedModelInventoryIsReadOnly() {
        assertFalse(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "models.imported_inventory"
            )
        )
    }

    @Test
    fun importedModelActivationAndSelfTestRequireEngineeringGrant() {
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "models.load_imported"
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "models.self_test"
            )
        )
    }

    @Test
    fun acceptsLegacyAndCurrentManifestDuringSafeRollout() {
        assertTrue(
            FridayEngineeringCommandBridge.isCurrentManifestHash(
                "642636223b8970d54dbdb76be4990fbe6a35864f9079948ed93f6c06d69a2490"
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isCurrentManifestHash(
                "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5"
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isCurrentManifestHash("0".repeat(64))
        )
    }
}
