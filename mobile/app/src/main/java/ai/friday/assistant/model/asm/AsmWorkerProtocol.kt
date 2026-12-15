package ai.friday.assistant.model.asm

import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Wire codec for the owner-selected llm.asm AArch64 worker protocol.
 *
 * This class is deliberately process- and Android-independent so framing can
 * be verified on the JVM before a native worker is ever launched on a phone.
 * It implements protocol v1, single-slot mode only.
 */
object AsmWorkerProtocol {
    const val VERSION = 1
    const val MAX_PAYLOAD_BYTES = 65_536

    object Type {
        const val GENERATE = 0x01
        const val CANCEL = 0x02
        const val SCORE = 0x03
        const val POINT = 0x04
        const val READY = 0x81
        const val TOKEN = 0x82
        const val DONE = 0x83
        const val ERROR = 0x84
        const val SCORED = 0x85
        const val LOGPROBS = 0x86
        const val HIDDEN = 0x87
    }

    object GenerateFlag {
        const val RESET = 1 shl 0
        const val THINK = 1 shl 1
        const val SEED = 1 shl 2
        const val LOGPROBS = 1 shl 3
        const val BIAS = 1 shl 4
    }

    object SegmentKind {
        const val TOKENS = 1
        const val TEXT = 2
        const val CHAT = 3
        const val GROUP = 4
        const val MARK = 6
    }

    data class Frame(val type: Int, val payload: ByteArray)

    data class Ready(
        val protocolVersion: Long,
        val vocabularySize: Long,
        val contextLength: Long,
        val maxPromptTokens: Long,
        val maxGeneratedTokens: Long,
        val eosId1: Long,
        val eosId2: Long,
        val threads: Long,
        val poolThreads: Long,
        /** Qwen3.5's 40-byte chat-template extension; absent for Qwen3. */
        val modelExtension: ByteArray? = null
    )

    data class Done(
        val stopReason: Long,
        val flags: Long,
        val promptTokens: Long,
        val generatedTokens: Long,
        val prefillNs: Long,
        val decodeNs: Long,
        val kvPosition: Long,
        val contextLength: Long
    )

    data class WorkerError(val code: Long, val message: String)

    data class HiddenVector(
        val groupIndex: Long,
        val markIndex: Long,
        val dimension: Int,
        val position: Long,
        val values: FloatArray
    )

    /**
     * Ask the worker for the final-normalised hidden state at the end of each
     * independent text group. POINT is raw-text only: it does not invoke the
     * chat template or generate tokens. The native worker emits one HIDDEN
     * frame per group followed by DONE(stopReason=POINTED).
     */
    fun encodePoint(texts: List<String>): ByteArray {
        require(texts.isNotEmpty() && texts.size <= MAX_POINT_TEXTS) {
            "POINT accepts 1..$MAX_POINT_TEXTS text groups."
        }
        val encoded = texts.map { text ->
            require(text.isNotBlank()) { "POINT text must not be blank." }
            require('\u0000' !in text) { "POINT text must not contain NUL." }
            text.toByteArray(Charsets.UTF_8).also {
                require(it.size <= MAX_POINT_TEXT_BYTES) { "POINT text exceeds $MAX_POINT_TEXT_BYTES UTF-8 bytes." }
            }
        }
        val segmentBytes = encoded.sumOf { it.size + 24 }
        val payloadSize = 16 + segmentBytes
        require(payloadSize <= MAX_PAYLOAD_BYTES) { "POINT batch exceeds the worker frame limit." }
        val payload = ByteBuffer.allocate(payloadSize).order(ByteOrder.LITTLE_ENDIAN)
        payload.putInt(0) // flags: no thinking mode
        payload.putInt(texts.size * 3) // GROUP + TEXT + MARK for each group
        payload.putLong(0L) // reserved
        encoded.forEach { text ->
            payload.putInt(SegmentKind.GROUP)
            payload.putInt(0)
            payload.putInt(SegmentKind.TEXT)
            payload.putInt(text.size)
            payload.put(text)
            payload.putInt(SegmentKind.MARK)
            payload.putInt(0)
        }
        return encodeFrame(Type.POINT, payload.array())
    }

    fun parseHidden(payload: ByteArray): HiddenVector {
        require(payload.size >= 20) { "HIDDEN payload is shorter than its fixed header and one value." }
        val b = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val groupIndex = u32(b.int)
        val markIndex = u32(b.int)
        val dimensionLong = u32(b.int)
        val position = u32(b.int)
        require(dimensionLong in 1L..MAX_HIDDEN_DIMENSION.toLong()) {
            "HIDDEN dimension is outside the supported bound."
        }
        val dimension = dimensionLong.toInt()
        require(payload.size == 16 + dimension * Float.SIZE_BYTES) {
            "HIDDEN payload length does not match its dimension."
        }
        val values = FloatArray(dimension) {
            b.float.also { value ->
                require(value.isFinite()) { "HIDDEN vector contains a non-finite value." }
            }
        }
        return HiddenVector(groupIndex, markIndex, dimension, position, values)
    }

    /** Encode the worker's documented empty CANCEL frame. */
    fun encodeCancel(): ByteArray = encodeFrame(Type.CANCEL)

    /** Encode the 8-byte little-endian protocol header and its payload. */
    fun encodeFrame(type: Int, payload: ByteArray = byteArrayOf()): ByteArray {
        require(type in 0..255) { "Frame type must fit in one byte." }
        require(payload.size <= MAX_PAYLOAD_BYTES) { "Worker frame exceeds 64 KiB." }
        val out = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(payload.size)
        out.put(VERSION.toByte())
        out.put(type.toByte())
        out.putShort(0)
        out.put(payload)
        return out.array()
    }

    /**
     * Read one complete frame. A clean EOF at a frame boundary returns null;
     * a truncated header or payload is a protocol error.
     */
    fun readFrame(input: InputStream): Frame? {
        val header = ByteArray(8)
        val first = input.read()
        if (first < 0) return null
        header[0] = first.toByte()
        readFully(input, header, 1, 7)
        val h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val length = h.int
        val version = h.get().toInt() and 0xff
        val type = h.get().toInt() and 0xff
        val reserved = h.short.toInt() and 0xffff
        require(length in 0..MAX_PAYLOAD_BYTES) { "Invalid worker frame length: $length." }
        require(version == VERSION) { "Unsupported worker protocol version: $version." }
        require(reserved == 0) { "Worker frame reserved bits must be zero." }
        val payload = ByteArray(length)
        if (length > 0) readFully(input, payload, 0, length)
        return Frame(type, payload)
    }

    /**
     * Build one GENERATE request. TEXT sends the supplied prompt as raw UTF-8;
     * CHAT asks the worker to apply the model's own chat template.
     */
    fun encodeGenerate(
        prompt: String,
        maxTokens: Int = 128,
        temperature: Float = 0.0f,
        topP: Float = 0.95f,
        seed: Long = 42L,
        resetContext: Boolean = true,
        think: Boolean = false,
        useChatTemplate: Boolean = false
    ): ByteArray {
        require(prompt.isNotEmpty()) { "Worker prompt must not be empty." }
        require(maxTokens in 0..8192) { "maxTokens must be in 0..8192." }
        require(temperature.isFinite() && temperature in 0.0f..100.0f) {
            "temperature must be finite and in 0..100."
        }
        require(topP.isFinite() && topP > 0.0f && topP <= 1.0f) {
            "topP must be finite and in (0, 1]."
        }
        val text = prompt.toByteArray(Charsets.UTF_8)
        val kind = if (useChatTemplate) SegmentKind.CHAT else SegmentKind.TEXT
        val flags = (if (resetContext) GenerateFlag.RESET else 0) or
            (if (think) GenerateFlag.THINK else 0) or GenerateFlag.SEED
        val payloadSize = 32 + 8 + text.size
        require(payloadSize <= MAX_PAYLOAD_BYTES) { "Prompt is too large for one worker frame." }
        val payload = ByteBuffer.allocate(payloadSize).order(ByteOrder.LITTLE_ENDIAN)
        payload.putInt(flags)
        payload.putInt(maxTokens)
        payload.putFloat(temperature)
        payload.putFloat(topP)
        payload.putLong(seed)
        payload.putInt(1) // one prompt segment
        payload.putInt(0) // top_n, no LOGPROBS
        payload.putInt(kind)
        payload.putInt(text.size)
        payload.put(text)
        return encodeFrame(Type.GENERATE, payload.array())
    }

    fun parseReady(payload: ByteArray): Ready {
        require(payload.size == 36 || payload.size == 76) {
            "Expected a 36-byte Qwen3 or 76-byte Qwen3.5 READY payload."
        }
        val b = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        return Ready(
            protocolVersion = u32(b.int),
            vocabularySize = u32(b.int),
            contextLength = u32(b.int),
            maxPromptTokens = u32(b.int),
            maxGeneratedTokens = u32(b.int),
            eosId1 = u32(b.int),
            eosId2 = u32(b.int),
            threads = u32(b.int),
            poolThreads = u32(b.int),
            modelExtension = if (payload.size > 36) payload.copyOfRange(36, payload.size) else null
        )
    }

    fun parseToken(payload: ByteArray): Pair<Long, ByteArray> {
        require(payload.size >= 8) { "TOKEN payload is shorter than its fixed header." }
        val b = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val tokenId = u32(b.int)
        val byteCount = u32(b.int)
        require(byteCount == (payload.size - 8).toLong()) { "TOKEN byte count does not match payload." }
        return tokenId to payload.copyOfRange(8, payload.size)
    }

    fun parseDone(payload: ByteArray): Done {
        require(payload.size == 40) { "Expected a 40-byte DONE payload." }
        val b = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        return Done(
            stopReason = u32(b.int),
            flags = u32(b.int),
            promptTokens = u32(b.int),
            generatedTokens = u32(b.int),
            prefillNs = b.long,
            decodeNs = b.long,
            kvPosition = u32(b.int),
            contextLength = u32(b.int)
        )
    }

    fun parseError(payload: ByteArray): WorkerError {
        require(payload.size >= 8) { "ERROR payload is shorter than its fixed header." }
        val b = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val code = u32(b.int)
        val count = u32(b.int)
        require(count == (payload.size - 8).toLong()) { "ERROR message length does not match payload." }
        return WorkerError(code, String(payload, 8, payload.size - 8, Charsets.US_ASCII))
    }

    const val MAX_POINT_TEXTS = 16
    const val MAX_POINT_TEXT_BYTES = 2_048
    const val MAX_HIDDEN_DIMENSION = 16_384

    private fun u32(value: Int): Long = value.toLong() and 0xffff_ffffL

    private fun readFully(input: InputStream, target: ByteArray, offset: Int, length: Int) {
        var read = 0
        while (read < length) {
            val n = input.read(target, offset + read, length - read)
            if (n < 0) throw EOFException("Truncated llm.asm worker frame.")
            if (n == 0) continue
            read += n
        }
    }
}
