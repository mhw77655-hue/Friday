package ai.friday.assistant.model.storage

import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * CI-only end-to-end parity check for Android's streaming Kotlin converter.
 *
 * The pinned real Qwen3 GGUF and the Python reference .asmbin are supplied by
 * scripts/build_friday_asm_worker.sh in the expensive real-model golden job.
 * Ordinary JVM shards skip this test when those two paths are not configured;
 * that job sets FRIDAY_REQUIRE_QWEN3_KOTLIN_GOLDEN=true so a missing input fails.
 */
class GgufToAsmbinConverterGoldenTest {
    @Test
    fun kotlinConverterMatchesPythonReferenceForPinnedQwen3() {
        val required = System.getenv("FRIDAY_REQUIRE_QWEN3_KOTLIN_GOLDEN") == "true"
        val ggufPath = System.getenv("FRIDAY_QWEN3_GGUF")
        val referencePath = System.getenv("FRIDAY_QWEN3_ASMBIN_REFERENCE")
        if (!required) {
            assumeTrue(
                "Pinned Qwen3 model and Python .asmbin reference are only supplied by the real-model CI job.",
                !ggufPath.isNullOrBlank() && !referencePath.isNullOrBlank()
            )
        }
        assertTrue("FRIDAY_QWEN3_GGUF is required for the real-model converter golden.", !ggufPath.isNullOrBlank())
        assertTrue("FRIDAY_QWEN3_ASMBIN_REFERENCE is required for the real-model converter golden.", !referencePath.isNullOrBlank())

        val sourceFile = File(requireNotNull(ggufPath))
        val referenceFile = File(requireNotNull(referencePath))
        assertTrue("Pinned Qwen3 GGUF is missing.", sourceFile.isFile && sourceFile.canRead())
        assertTrue("Python reference .asmbin is missing.", referenceFile.isFile && referenceFile.canRead())
        assertEquals(639_446_688L, sourceFile.length())

        val source = GgufInspector.inspectForNativeConversion(sourceFile)
        assertEquals("qwen3", source.architecture)
        assertEquals(3, source.version)
        assertEquals(151_643L, source.metadataLongs["tokenizer.ggml.bos_token_id"])
        assertEquals(151_645L, source.metadataLongs["tokenizer.ggml.eos_token_id"])
        val directory = Files.createTempDirectory("friday-kotlin-asmbin-golden").toFile()
        try {
            val output = File(directory, "qwen3-0.6b-kotlin.asmbin")
            val converted = try {
                GgufToAsmbinConverter.convertQwen3Q8_0(
                    sourceFile = sourceFile,
                    source = source,
                    destination = output
                )
            } catch (failure: IllegalArgumentException) {
                throw AssertionError("Kotlin converter rejected the pinned Qwen3 artifact: ${failure.message}", failure)
            }
            assertEquals(referenceFile.length(), converted.bytes)
            assertEquals(643_469_504L, converted.bytes)
            val referenceDigest = sha256(referenceFile)
            assertEquals(referenceDigest, converted.sha256)
            assertEquals(referenceDigest, sha256(output))
            assertEquals(64, converted.sha256.length)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }
}
