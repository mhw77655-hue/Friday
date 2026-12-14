package ai.friday.assistant.memory

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Explicit provider used when Friday has no local embedding runtime packaged.
 *
 * This fails immediately rather than calling the obsolete 127.0.0.1:8080
 * llama-server endpoint. BlendedMemoryRetriever and MemoryImportanceScorer
 * catch this typed unavailability and use their deterministic lexical fallback.
 * A learned embedding implementation can replace this class once Friday ships
 * and verifies an actual on-device embedding backend.
 */
class UnavailableEmbeddingProvider(
    override val dimension: Int = 256,
    private val onUnavailable: (EmbeddingUnavailableException) -> Unit = {}
) : EmbeddingProvider {
    override val modelId: String = "friday-embedding-unavailable-v1:d=$dimension"
    private val unavailableReported = AtomicBoolean(false)

    override fun embed(text: String): FloatArray {
        val failure = EmbeddingUnavailableException(
            "No on-device embedding backend is installed; lexical memory retrieval is active."
        )
        // Report the capability gap once per provider instance. The retriever
        // may call embed repeatedly, but diagnostics must not flood the owner.
        if (unavailableReported.compareAndSet(false, true)) {
            runCatching { onUnavailable(failure) }
        }
        throw failure
    }
}

/** A typed, immediate signal that semantic vectors are not available on-device. */
class EmbeddingUnavailableException(message: String) : IllegalStateException(message)

/**
 * @deprecated The old llama-server endpoint is not packaged in Friday. Kept as
 * a source-compatible name, but now fails immediately and never probes localhost.
 */
@Deprecated("No local llama-server is packaged; use UnavailableEmbeddingProvider.")
class NeuralEmbeddingProvider(
    override val dimension: Int = 256,
    @Suppress("UNUSED_PARAMETER") baseUrl: String = "http://127.0.0.1:8080",
    @Suppress("UNUSED_PARAMETER") readTimeoutMs: Long = 30_000L
) : EmbeddingProvider {
    private val delegate = UnavailableEmbeddingProvider(dimension)
    override val modelId: String get() = delegate.modelId
    override fun embed(text: String): FloatArray = delegate.embed(text)
    fun quantizedEmbed(text: String): ByteArray = EmbeddingMath.binaryQuantize(embed(text))
}
