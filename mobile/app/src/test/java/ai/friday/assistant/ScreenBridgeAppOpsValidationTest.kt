package ai.friday.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBridgeAppOpsValidationTest {
    private fun isValid(packageName: String): Boolean =
        ScreenBridge.isValidAppOpsPackageName(packageName)

    @Test
    fun acceptsOrdinaryAndroidPackageNames() {
        assertTrue(isValid("com.example.app"))
        assertTrue(isValid("com.vendor.product_2"))
    }

    @Test
    fun rejectsMalformedOrUnqualifiedPackageNames() {
        assertFalse(isValid("com"))
        assertFalse(isValid("com..example"))
        assertFalse(isValid("../private"))
        assertFalse(isValid("com.example;pm disable"))
    }
}
