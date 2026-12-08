package ai.friday.assistant.voice.provider

import java.io.File
import java.io.RandomAccessFile

/**
 * Reads the actual PCM metadata from a RIFF/WAVE file produced by a TTS engine.
 * We do not infer sample rate, channels or duration from text length or model
 * defaults: if the output format cannot be verified, the caller must report it.
 */
internal data class PcmWavMetadata(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val dataBytes: Long,
    val durationMs: Long
)

internal object PcmWavInspector {
    fun inspect(file: File): PcmWavMetadata? = runCatching {
        if (!file.isFile || file.length() < 44L) return null
        RandomAccessFile(file, "r").use { input ->
            val length = input.length()
            if (readFourCc(input) != "RIFF") return null
            readU32(input) // RIFF container size
            if (readFourCc(input) != "WAVE") return null

            var formatTag = -1
            var channels = 0
            var sampleRate = 0L
            var byteRate = 0L
            var blockAlign = 0
            var bitsPerSample = 0
            var dataBytes = -1L

            while (input.filePointer + 8L <= length) {
                val chunkId = readFourCc(input)
                val chunkSize = readU32(input)
                val chunkStart = input.filePointer
                if (chunkSize > length - chunkStart) return null

                when (chunkId) {
                    "fmt " -> {
                        if (chunkSize < 16L) return null
                        formatTag = readU16(input)
                        channels = readU16(input)
                        sampleRate = readU32(input)
                        byteRate = readU32(input)
                        blockAlign = readU16(input)
                        bitsPerSample = readU16(input)
                    }
                    "data" -> dataBytes = chunkSize
                }

                input.seek(chunkStart + chunkSize + (chunkSize and 1L))
                if (formatTag >= 0 && dataBytes >= 0L) break
            }

            if (formatTag != 1 || channels <= 0 || sampleRate <= 0L ||
                byteRate <= 0L || blockAlign <= 0 || bitsPerSample !in setOf(8, 16, 24, 32) ||
                dataBytes <= 0L
            ) return null

            val expectedAlign = channels.toLong() * bitsPerSample / 8L
            if (expectedAlign != blockAlign.toLong()) return null
            val expectedByteRate = sampleRate * blockAlign
            if (expectedByteRate != byteRate) return null

            PcmWavMetadata(
                sampleRate = sampleRate.toInt(),
                channels = channels,
                bitsPerSample = bitsPerSample,
                dataBytes = dataBytes,
                durationMs = (dataBytes * 1_000L / byteRate).coerceAtLeast(1L)
            )
        }
    }.getOrNull()

    private fun readFourCc(input: RandomAccessFile): String {
        val bytes = ByteArray(4)
        input.readFully(bytes)
        return String(bytes, Charsets.US_ASCII)
    }

    private fun readU16(input: RandomAccessFile): Int {
        val a = input.readUnsignedByte()
        val b = input.readUnsignedByte()
        return a or (b shl 8)
    }

    private fun readU32(input: RandomAccessFile): Long {
        val a = input.readUnsignedByte().toLong()
        val b = input.readUnsignedByte().toLong()
        val c = input.readUnsignedByte().toLong()
        val d = input.readUnsignedByte().toLong()
        return a or (b shl 8) or (c shl 16) or (d shl 24)
    }
}
