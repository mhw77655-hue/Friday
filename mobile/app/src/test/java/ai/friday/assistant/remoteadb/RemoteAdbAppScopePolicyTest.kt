package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbAppScopePolicyTest {
    @Test
    fun acceptsWellFormedOwnerAppPackageNames() {
        assertEquals("com.example.notes", RemoteAdbAppScopePolicy.validate(" com.example.notes "))
        assertTrue(RemoteAdbAppScopePolicy.isAllowed("com.example.notes", setOf("com.example.notes")))
    }

    @Test
    fun rejectsMalformedPackageNames() {
        listOf("", "example", "com..bad", "com.example;input tap 1 2", "com.example/Activity")
            .forEach { value ->
                assertThrows(IllegalArgumentException::class.java) {
                    RemoteAdbAppScopePolicy.validate(value)
                }
            }
    }

    @Test
    fun rejectsPackageIdentifiersLongerThanTheAndroidPackageBound() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbAppScopePolicy.validate("a." + "b".repeat(256))
        }
    }

    @Test
    fun blocksAndroidSecurityAndSystemUiPackagesEvenIfListed() {
        listOf(
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller"
        ).forEach { packageName ->
            assertThrows(IllegalArgumentException::class.java) {
                RemoteAdbAppScopePolicy.validate(packageName)
            }
            assertFalse(RemoteAdbAppScopePolicy.isAllowed(packageName, setOf(packageName)))
        }
    }

    @Test
    fun chromeIsTheOnlyDefaultApprovedApplication() {
        assertEquals("com.android.chrome", RemoteAdbAppScopePolicy.DEFAULT_PACKAGE)
        assertTrue(RemoteAdbAppScopePolicy.isAllowed(
            RemoteAdbAppScopePolicy.DEFAULT_PACKAGE,
            setOf(RemoteAdbAppScopePolicy.DEFAULT_PACKAGE)
        ))
        assertFalse(RemoteAdbAppScopePolicy.isAllowed("com.example.notes", setOf()))
    }
}
