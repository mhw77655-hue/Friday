package ai.friday.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBridgeAppOpsValidationTest {
    @Test
    fun acceptsOrdinaryAndroidPackageNames() {
        assertTrue(isValidAppOpsPackageName("com.example.app"))
        assertTrue(isValidAppOpsPackageName("com.vendor.product_2"))
    }

    @Test
    fun rejectsMalformedOrUnqualifiedPackageNames() {
        assertFalse(isValidAppOpsPackageName("com"))
        assertFalse(isValidAppOpsPackageName("com..example"))
        assertFalse(isValidAppOpsPackageName("../private"))
        assertFalse(isValidAppOpsPackageName("com.example;pm disable"))
    }
}
