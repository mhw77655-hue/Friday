package ai.friday.assistant.model.asm

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import java.nio.file.Files
import org.junit.Test

class Aarch64AsmWorkerSelectorTest {
    @Test
    fun `selects optimized worker only when dotprod and lse are both available`() {
        val cpuInfo = """
            processor : 0
            Features : fp asimd atomics asimddp aes
        """.trimIndent()

        assertTrue(Aarch64AsmWorkerSelector.supportsOptimizedWorker("arm64-v8a", cpuInfo))
    }

    @Test
    fun `falls back when dotprod is absent`() {
        val cpuInfo = "Features : fp asimd atomics aes"

        assertFalse(Aarch64AsmWorkerSelector.supportsOptimizedWorker("arm64-v8a", cpuInfo))
    }

    @Test
    fun `falls back when lse atomics are absent`() {
        val cpuInfo = "Features : fp asimd asimddp aes"

        assertFalse(Aarch64AsmWorkerSelector.supportsOptimizedWorker("arm64-v8a", cpuInfo))
    }

    @Test
    fun `uses intersection of feature sets on heterogeneous devices`() {
        val cpuInfo = """
            processor : 0
            Features : fp asimd atomics asimddp
            processor : 1
            Features : fp asimd atomics
        """.trimIndent()

        assertFalse(Aarch64AsmWorkerSelector.supportsOptimizedWorker("arm64-v8a", cpuInfo))
    }

    @Test
    fun `does not select arm worker for non arm64 primary abi`() {
        assertFalse(
            Aarch64AsmWorkerSelector.supportsOptimizedWorker(
                "armeabi-v7a",
                "Features : fp asimd atomics asimddp"
            )
        )
    }

    @Test
    fun `fails closed when cpu feature data is unavailable`() {
        assertFalse(Aarch64AsmWorkerSelector.supportsOptimizedWorker("arm64-v8a", ""))
    }
    @Test
    fun `refuses to select an ARM64 worker for an x86 process`() {
        val directory = Files.createTempDirectory("friday-non-arm-abi-").toFile()
        try {
            try {
                Aarch64AsmWorkerSelector.select(
                    nativeLibraryDir = directory,
                    supportedAbis = listOf("x86_64", "x86"),
                    cpuInfo = "Features : fp asimd atomics asimddp"
                )
                fail("An ARM64 worker must never be selected for an x86 process.")
            } catch (expected: IllegalStateException) {
                assertTrue(expected.message.orEmpty().contains("arm64-v8a"))
            }
        } finally {
            directory.deleteRecursively()
        }
    }

}
