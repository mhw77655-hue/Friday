package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbInstalledPackageInventoryTest {
    @Test
    fun parsesOnlyThirdPartyPackageIdentifiersAndReturnsStableOrder() {
        assertEquals(
            listOf("com.example.alpha", "org.example.beta"),
            RemoteAdbInstalledPackageInventory.parse(
                "package:org.example.beta\npackage:com.example.alpha\n"
            )
        )
    }

    @Test
    fun emptyThirdPartyInventoryIsValid() {
        assertEquals(emptyList<String>(), RemoteAdbInstalledPackageInventory.parse(""))
    }

    @Test
    fun rejectsUnexpectedShellOutputAndInvalidPackageNames() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInstalledPackageInventory.parse("warning: permission denied\n")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInstalledPackageInventory.parse("package:com.example.app;id\n")
        }
    }

    @Test
    fun rejectsBlockedSystemSecurityPackagesAndDuplicateEntries() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInstalledPackageInventory.parse("package:com.android.systemui\n")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInstalledPackageInventory.parse("package:com.example.app\npackage:com.example.app\n")
        }
    }

    @Test
    fun enforcesOutputAndPackageCountLimits() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInstalledPackageInventory.parse("x".repeat(RemoteAdbInstalledPackageInventory.MAX_OUTPUT_CHARS + 1))
        }
        val tooMany = (0..RemoteAdbInstalledPackageInventory.MAX_PACKAGES)
            .joinToString("\n") { "package:com.example.app$it" }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInstalledPackageInventory.parse(tooMany)
        }
    }
}
