package ai.friday.assistant.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory

class Pcm16WavWriterTest {
    @Test fun createsAUniquePrivateFileForEachUtterance() {
        val cache = createTempDirectory(prefix = "friday-asr-").toFile()
        try {
            val first = Pcm16WavWriter.write(cache, shortArrayOf(1, 2, 3))
            val second = Pcm16WavWriter.write(cache, shortArrayOf(4, 5, 6))
            assertNotEquals(first.name, second.name)
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test fun writesMonoPcm16WavReadableByTheExistingReader() {
        val cache = createTempDirectory(prefix = "friday-asr-").toFile()
        try {
            val samples = shortArrayOf(0, 1, -1, 32767, -32768, 1200)
            val wav = Pcm16WavWriter.write(cache, samples)
            assertTrue(wav.isFile)
            assertTrue(wav.length() == 44L + samples.size * 2L)
            val bytes = Pcm16WavReader.read(wav, expectedChannels = 1)!!
            val decoded = ShortArray(bytes.size / 2) { i ->
                ((bytes[i * 2].toInt() and 0xff) or (bytes[i * 2 + 1].toInt() shl 8)).toShort()
            }
            assertArrayEquals(samples, decoded)
        } finally {
            cache.deleteRecursively()
        }
    }
}
