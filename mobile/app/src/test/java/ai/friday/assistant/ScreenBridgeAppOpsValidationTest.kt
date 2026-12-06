package ai.friday.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBridgeAppOpsValidationTest {
    private fun validator(): java.lang.reflect.Method {
        val method = ScreenBridge::class.java.declaredMethods.firstOrNull {
            it.name == "isValidAppOpsPackageName" &&
                it.parameterTypes.contentEquals(arrayOf(String::class.java))
        }
        assertNotNull("ScreenBridge must expose the shared AppOps package validator", method)
        return method!!
    }

    private fun isValid(packageName: String): Boolean =
        validator().invoke(ScreenBridge, packageName) as Boolean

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
