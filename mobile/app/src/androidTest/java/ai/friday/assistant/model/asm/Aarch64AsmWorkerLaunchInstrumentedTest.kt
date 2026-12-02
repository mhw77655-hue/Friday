package ai.friday.assistant.model.asm

import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.FridayApplication
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Aarch64AsmWorkerLaunchInstrumentedTest {

    @Test
    fun `packaged AArch64 worker executes inside the Friday app sandbox`() {
        assumeTrue(
            "The worker is packaged for arm64-v8a; x86 emulator coverage is not an ARM execution test.",
            Build.SUPPORTED_ABIS.contains("arm64-v8a")
        )
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val worker = File(context.applicationInfo.nativeLibraryDir, "libfriday_asm_worker.so")
        assertTrue("The packaged worker must exist in nativeLibraryDir.", worker.isFile)
        assertTrue("The packaged worker must be executable.", worker.canExecute())

        val process = ProcessBuilder(worker.absolutePath, "--help").start()
        val completed = process.waitFor(15, TimeUnit.SECONDS)
        if (!completed) process.destroyForcibly()
        assertTrue("The worker process must exit promptly.", completed)
        val diagnostic = process.errorStream.bufferedReader().use { it.readText() }
        assertEquals("The engine's documented usage path exits with status 1.", 1, process.exitValue())
        assertFalse("The worker usage output must not be empty.", diagnostic.isBlank())
        assertTrue("The worker usage output must identify asm-llm.", diagnostic.contains("asm-llm"))
    }
}
