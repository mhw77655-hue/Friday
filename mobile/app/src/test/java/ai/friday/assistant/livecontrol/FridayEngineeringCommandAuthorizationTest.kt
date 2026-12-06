package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandAuthorizationTest {
    @Test
    fun modelStatusRemainsReadOnly() {
        assertFalse(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "models.status"
            )
        )
    }

    @Test
    fun localGgufLoadAndRefreshSelfTestRequireEngineeringGrant() {
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "models.load_model"
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "models.refresh_health"
            )
        )
    }

    @Test
    fun acceptsLegacyAndCurrentManifestDuringSafeRollout() {
        assertTrue(
            FridayEngineeringCommandBridge.isCurrentManifestHash(
                "fefeeb3c96530ba384762a72e8c8c1a9ee81ad8872df104231ee95b984324266"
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
