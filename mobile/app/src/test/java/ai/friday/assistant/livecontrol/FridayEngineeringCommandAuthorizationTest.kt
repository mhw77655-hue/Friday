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
    fun runtimeTraceExportRemainsReadOnly() {
        assertFalse(
            FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(
                "diagnostics.trace"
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
    fun acceptsV3OnlyForItsDeclaredLocalInferenceVariants() {
        val v3 = "391a33664e45e65ba6112412c8df60a2ccd513ce72c51b03ab0d87b2aee9322d"
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v3,
                "models.load_model",
                org.json.JSONObject().put("provider_type", "LOCAL_GGUF")
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v3,
                "models.refresh_health",
                org.json.JSONObject().put("self_test", true)
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v3,
                "runtime.refresh_inventory",
                org.json.JSONObject()
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v3,
                "models.load_model",
                org.json.JSONObject().put("provider_type", "HEURISTIC")
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v3,
                "models.refresh_health",
                org.json.JSONObject()
            )
        )
    }

    @Test
    fun manifestV7AllowsOnlyTheNewClientProjectOperationFamily() {
        val v7 = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V7_HASH
        val v6 = FridayEngineeringCommandBridge.CLAUDE_COMPANION_MANIFEST_V6_HASH
        val args = org.json.JSONObject()
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v7, "claude.business.projects.list", args
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v7, "claude.business.projects.assets.read", args
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v6, "claude.business.projects.list", args
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v7, "claude.business.projects.unknown", args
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
