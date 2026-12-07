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
    fun packageInventoryAndCompatibilityRefreshRequireEngineeringGrant() {
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "device.packages.scan"
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "device.packages.page"
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "runtime.refresh_inventory"
            )
        )
    }

    @Test
    fun acceptsLegacyAndCurrentManifestDuringSafeRollout() {
        assertTrue(
            FridayEngineeringCommandBridge.isCurrentManifestHash(
                "8bb997a28b818558eba5a9dda2c47c04452a731a29092443914b28048ad27725"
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
