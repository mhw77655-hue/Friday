package ai.friday.assistant.model

import ai.friday.assistant.model.nativeengine.LlamaCppNative
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves that the exact pinned llama.cpp native target is packaged, linked and
 * loadable on the Android test ABI. This does not claim a GGUF model has loaded
 * or generated a reply.
 */
@RunWith(AndroidJUnit4::class)
class LlamaCppNativeInstrumentedTest {
    @Test
    fun packagedNativeLibraryReportsTheExactPinnedUpstreamRevision() {
        val native = LlamaCppNative()
        assertEquals(
            "b9fcf77a499205b15bed35b7b2f3495571bca8cf",
            native.nativeBuildRevision()
        )
        assertFalse(native.nativeSystemInfo().isBlank())
    }
}
