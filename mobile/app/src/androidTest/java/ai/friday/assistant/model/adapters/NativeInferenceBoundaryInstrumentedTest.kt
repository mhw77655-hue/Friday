package ai.friday.assistant.model.adapters

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.FridayApplication
import java.util.zip.ZipFile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The active human-runtime inference engine is the isolated AArch64 llm.asm
 * worker. The old llama.cpp JNI engine is intentionally not shipped. Verify
 * the APK reflects that architecture instead of attempting to load a library
 * that the production build deliberately no longer contains.
 */
@RunWith(AndroidJUnit4::class)
class NativeInferenceBoundaryInstrumentedTest {

    @Test
    fun offlineInferencePackageContainsPinnedArm64WorkerAndNoLegacyLlamaJni() {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        ZipFile(context.applicationInfo.sourceDir).use { apk ->
            val entries = apk.entries().asSequence().map { it.name }.toSet()
            assertTrue(
                "The APK must package the offline AArch64 worker for the physical ARM64 phone.",
                "lib/arm64-v8a/libfriday_asm_worker.so" in entries
            )
            assertFalse(
                "The removed llama.cpp JNI library must not be a hidden runtime dependency.",
                entries.any { it.endsWith("/libfriday_llama_jni.so") }
            )
        }
    }
}
