package ai.friday.assistant.voice

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

internal object Pcm16WavWriter {
    const val SAMPLE_RATE = 16_000
    private const val MAX_SECONDS = 10

    fun write(cacheDir: File, samples: ShortArray): File {
        require(samples.isNotEmpty()) { "Cannot write an empty utterance." }
        require(samples.size <= SAMPLE_RATE * MAX_SECONDS) { "Utterance exceeds the local ASR limit." }
        val dataBytes = samples.size * 2
        val target = File(cacheDir, "friday-asr-\${UUID.randomUUID()}.wav")
        BufferedOutputStream(FileOutputStream(target)).use { out ->
            out.writeAscii("RIFF")
            out.writeIntLe(36 + dataBytes)
            out.writeAscii("WAVE")
            out.writeAscii("fmt ")
            out.writeIntLe(16)
            out.writeShortLe(1)
            out.writeShortLe(1)
            out.writeIntLe(SAMPLE_RATE)
            out.writeIntLe(SAMPLE_RATE * 2)
            out.writeShortLe(2)
            out.writeShortLe(16)
            out.writeAscii("data")
            out.writeIntLe(dataBytes)
            samples.forEach { out.writeShortLe(it.toInt()) }
        }
        return target
    }

    private fun java.io.OutputStream.writeAscii(value: String) = write(value.toByteArray(Charsets.US_ASCII))
    private fun java.io.OutputStream.writeShortLe(value: Int) {
        write(value and 0xff)
        write((value ushr 8) and 0xff)
    }
    private fun java.io.OutputStream.writeIntLe(value: Int) {
        write(value and 0xff)
        write((value ushr 8) and 0xff)
        write((value ushr 16) and 0xff)
        write((value ushr 24) and 0xff)
    }
}
