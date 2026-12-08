package ai.friday.assistant.livecontrol

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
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

    @Test
    fun acceptsCanonicalizedAndroidFilesDirectoryAlias() {
        val temporary = Files.createTempDirectory("friday-inventory-root").toFile()
        try {
            val actualPrivateRoot = File(temporary, "user-0/files").apply { mkdirs() }
            val platformAlias = File(temporary, "data-data-files")
            Files.createSymbolicLink(platformAlias.toPath(), actualPrivateRoot.toPath())

            val resolved = FridayDevicePackageInventory.resolveInventoryFile(platformAlias)

            assertEquals(actualPrivateRoot.canonicalFile, resolved.parentFile.parentFile)
            assertTrue(resolved.parentFile.isDirectory)
        } finally {
            temporary.deleteRecursively()
        }
    }

    @Test
    fun rejectsInventoryDirectorySymlinkEscape() {
        val temporary = Files.createTempDirectory("friday-inventory-dir").toFile()
        try {
            val privateRoot = File(temporary, "private").apply { mkdirs() }
            val outside = File(temporary, "outside").apply { mkdirs() }
            Files.createSymbolicLink(
                File(privateRoot, "friday-live-control").toPath(),
                outside.toPath()
            )

            assertThrows(IllegalArgumentException::class.java) {
                FridayDevicePackageInventory.resolveInventoryFile(privateRoot)
            }
        } finally {
            temporary.deleteRecursively()
        }
    }

    @Test
    fun rejectsInventoryFileSymlinkEscape() {
        val temporary = Files.createTempDirectory("friday-inventory-file").toFile()
        try {
            val privateRoot = File(temporary, "private").apply { mkdirs() }
            val inventoryDirectory = File(privateRoot, "friday-live-control").apply { mkdirs() }
            val outsideFile = File(temporary, "outside.json").apply { writeText("{}") }
            Files.createSymbolicLink(
                File(inventoryDirectory, "device-package-inventory.json").toPath(),
                outsideFile.toPath()
            )

            assertThrows(IllegalArgumentException::class.java) {
                FridayDevicePackageInventory.resolveInventoryFile(privateRoot)
            }
        } finally {
            temporary.deleteRecursively()
        }
    }
}
