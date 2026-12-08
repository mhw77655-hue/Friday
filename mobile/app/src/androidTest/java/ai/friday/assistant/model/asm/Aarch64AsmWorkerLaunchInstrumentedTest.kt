package ai.friday.assistant.model.asm

import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.friday.assistant.FridayApplication
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Aarch64AsmWorkerLaunchInstrumentedTest {

    @Test
    fun packagedArm64WorkersArePresentInBaseApkOnEveryAbi() {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        val apk = File(context.applicationInfo.sourceDir)
        assertTrue("Friday's installed base APK must exist.", apk.isFile && apk.length() > 0L)

        ZipFile(apk).use { archive ->
            listOf(
                Aarch64AsmWorkerSelector.PORTABLE_WORKER,
                Aarch64AsmWorkerSelector.OPTIMIZED_WORKER
            ).forEach { workerName ->
                val entry = archive.getEntry("lib/arm64-v8a/$workerName")
                assertTrue("The base APK must package $workerName for arm64-v8a.", entry != null)
                val header = archive.getInputStream(entry).use { input ->
                    ByteArray(20).also { bytes ->
                        var offset = 0
                        while (offset < bytes.size) {
                            val count = input.read(bytes, offset, bytes.size - offset)
                            assertTrue("The packaged worker ELF header is truncated.", count > 0)
                            offset += count
                        }
                    }
                }
                assertEquals("The packaged worker must have ELF magic.", 0x7f, header[0].toInt() and 0xff)
                assertEquals('E'.code, header[1].toInt() and 0xff)
                assertEquals('L'.code, header[2].toInt() and 0xff)
                assertEquals('F'.code, header[3].toInt() and 0xff)
                // ELF e_machine is 183 (EM_AARCH64), little-endian at bytes 18–19.
                val machine = (header[18].toInt() and 0xff) or
                    ((header[19].toInt() and 0xff) shl 8)
                assertEquals("The packaged worker must be AArch64 ELF.", 183, machine)
                val type = (header[16].toInt() and 0xff) or
                    ((header[17].toInt() and 0xff) shl 8)
                assertEquals("The packaged worker must be an executable ELF.", 2, type)
            }
        }
    }

    @Test
    fun packagedWorkerSelectionExecutesInsideFridayAppSandbox() {
        val context = ApplicationProvider.getApplicationContext<FridayApplication>()
        // Android's x86_64 emulator may advertise ARM64 as a secondary
        // translated ABI. Only the primary ABI determines nativeLibraryDir.
        assumeTrue(
            "The packaged AArch64 worker can only execute on an ARM64 device.",
            Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"
        )

        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val portable = File(nativeDir, Aarch64AsmWorkerSelector.PORTABLE_WORKER)
        val optimized = File(nativeDir, Aarch64AsmWorkerSelector.OPTIMIZED_WORKER)
        assertTrue("The portable fallback must be packaged.", portable.isFile)
        assertTrue("The portable fallback must be executable.", portable.canExecute())
        assertTrue("The optimized worker must be packaged.", optimized.isFile)
        assertTrue("The optimized worker must be executable.", optimized.canExecute())

        val cpuInfo = runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("")
        val selected = Aarch64AsmWorkerSelector.select(
            nativeLibraryDir = nativeDir,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            cpuInfo = cpuInfo
        )
        val expected = if (Aarch64AsmWorkerSelector.supportsOptimizedWorker("arm64-v8a", cpuInfo)) {
            optimized
        } else {
            portable
        }
        assertEquals("Worker selection must match the common CPU feature set.", expected.canonicalFile, selected.canonicalFile)
        assertWorkerStarts(selected)
    }

    private fun assertWorkerStarts(worker: File) {
        val process = ProcessBuilder(worker.absolutePath, "--help").start()
        val completed = process.waitFor(15, TimeUnit.SECONDS)
        if (!completed) process.destroyForcibly()
        assertTrue("The selected worker must exit promptly.", completed)
        val diagnostic = process.errorStream.bufferedReader().use { it.readText() }
        assertEquals("The engine's documented usage path exits with status 1.", 1, process.exitValue())
        assertFalse("The worker usage output must not be empty.", diagnostic.isBlank())
        assertTrue("The worker usage output must identify asm-llm.", diagnostic.contains("asm-llm"))
    }
}
