package ai.friday.assistant.livecontrol

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.MessageDigest

class FridayDevicePackageInventoryIntegrityTest {
    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun snapshot(): JSONObject {
        val metadata = JSONArray()
            .put(
                JSONObject()
                    .put("package_name", "com.android.settings")
                    .put("system_app", true)
                    .put("enabled", true)
            )
            .put(
                JSONObject()
                    .put("package_name", "com.example.notes")
                    .put("system_app", false)
                    .put("enabled", true)
            )
        return JSONObject()
            .put("schema", "friday-device-package-inventory-v1")
            .put("captured_at_epoch_ms", 1_796_677_680_325L)
            .put("backend", "ipackage_manager_binder")
            .put("uid", 2000)
            .put("count", 2)
            .put("system_count", 1)
            .put("user_count", 1)
            .put("truncated", false)
            .put("inventory_sha256", digest(metadata.toString()))
            .put("metadata", metadata)
    }

    @Test
    fun acceptsCompleteVerifiedSnapshot() {
        // Simulate the exact JSON persistence/reload boundary used by AtomicFile.
        val restored = JSONObject(snapshot().toString())
        val metadata = FridayDevicePackageInventory.validateStoredInventory(restored)
        assertEquals(2, metadata.length())
    }

    @Test
    fun rejectsModifiedMetadataEvenWhenCountsStillMatch() {
        val root = snapshot()
        root.getJSONArray("metadata").getJSONObject(1).put("enabled", false)

        assertThrows(IllegalArgumentException::class.java) {
            FridayDevicePackageInventory.validateStoredInventory(root)
        }
    }

    @Test
    fun rejectsDuplicatePackageNames() {
        val root = snapshot()
        val metadata = root.getJSONArray("metadata")
        metadata.getJSONObject(1).put("package_name", "com.android.settings")
        root.put("inventory_sha256", digest(metadata.toString()))

        assertThrows(IllegalArgumentException::class.java) {
            FridayDevicePackageInventory.validateStoredInventory(root)
        }
    }

    @Test
    fun rejectsMismatchedSystemAndUserCounts() {
        val root = snapshot().put("system_count", 2)

        assertThrows(IllegalArgumentException::class.java) {
            FridayDevicePackageInventory.validateStoredInventory(root)
        }
    }

    @Test
    fun rejectsUntrustedBackendAndUid() {
        assertThrows(IllegalArgumentException::class.java) {
            FridayDevicePackageInventory.validateStoredInventory(
                snapshot().put("backend", "pm_shell")
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            FridayDevicePackageInventory.validateStoredInventory(
                snapshot().put("uid", 10_000)
            )
        }
    }
}
