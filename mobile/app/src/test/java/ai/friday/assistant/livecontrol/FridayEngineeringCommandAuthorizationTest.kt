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
    fun acceptsUpdatedClaudeManifestForPaginatedWorkflowInventoryOnly() {
        val v5 = "5a907139171150197a481cf469ec431f38c22e2d1d46a1f0f3d02acf5687e7c8"
        val inventory = org.json.JSONObject().put("resource", "job_steps").put("job_id", 88L)
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v5, "claude.github.inventory", inventory
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v5, "claude.github.actions.logs",
                org.json.JSONObject().put("job_id", 88L).put("start_line", 1).put("end_line", 200)
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                v5, "claude.github.actions.artifact_read",
                org.json.JSONObject().put("artifact_id", 900L).put("path", "summary.txt")
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isManifestHashAllowedForCommand(
                "1236ce6699a3ced122ea1e3fcd400359a63602dde105abc3aa3b6956a4b8baca",
                "claude.github.inventory", inventory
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
