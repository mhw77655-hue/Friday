package ai.friday.assistant.memory

import ai.friday.assistant.model.ModelGenerationFailure
import ai.friday.assistant.model.ModelManager
import kotlinx.coroutines.CancellationException

/**
 * Uses the already-loaded resident/reasoning model's native POINT operation.
 * It never downloads or loads a second model; if no compatible model is warm,
 * callers receive an immediate typed failure and retain lexical retrieval.
 */
class ActiveModelPointEmbeddingProvider(
    private val modelManagerProvider: () -> ModelManager?
) : EmbeddingProvider {
    @Volatile private var resolvedModelId: String? = null
    @Volatile private var resolvedDimension: Int = 1_024

    override val dimension: Int
        get() = resolvedDimension

    override val modelId: String
        get() = resolvedModelId ?: "friday.native.point.pending.v1"

    override val retryAfterFailureMs: Long
        get() = 1_000L

    override fun embed(text: String): FloatArray =
        throw EmbeddingUnavailableException("Native point embeddings require the coroutine-aware API.")

    override suspend fun embedAsync(text: String): FloatArray =
        embedBatchAsync(listOf(text)).single()

    override suspend fun embedBatchAsync(texts: List<String>): List<FloatArray> {
        require(texts.isNotEmpty())
        val manager = modelManagerProvider()
            ?: throw EmbeddingUnavailableException("Friday's model manager is not ready.")
        val batch = try {
            manager.embedWithActiveModel(texts)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: ModelGenerationFailure) {
            throw EmbeddingUnavailableException(failure.code)
        } catch (failure: IllegalStateException) {
            throw EmbeddingUnavailableException(failure.javaClass.simpleName)
        }
        if (batch.vectors.size != texts.size || batch.vectors.isEmpty()) {
            throw EmbeddingUnavailableException("Native point embedding returned an incomplete batch.")
        }
        val nextDimension = batch.vectors.first().size
        if (nextDimension <= 0 || nextDimension % 8 != 0 ||
            batch.vectors.any { vector ->
                vector.size != nextDimension || vector.any { !it.isFinite() }
            }
        ) {
            throw EmbeddingUnavailableException("Native point embedding dimensions or values are invalid.")
        }
        resolvedDimension = nextDimension
        resolvedModelId = "friday.point.v1:${batch.modelId}:d=$nextDimension"
        return batch.vectors
    }
}

/** Mutable indirection used while the composition root constructs ModelManager. */
class MutableEmbeddingProvider(initial: EmbeddingProvider) : EmbeddingProvider {
    @Volatile private var delegate: EmbeddingProvider = initial

    fun replace(next: EmbeddingProvider) {
        delegate = next
    }

    override val dimension: Int get() = delegate.dimension
    override val modelId: String get() = delegate.modelId
    override val retryAfterFailureMs: Long get() = delegate.retryAfterFailureMs
    override fun embed(text: String): FloatArray = delegate.embed(text)
    override suspend fun embedAsync(text: String): FloatArray = delegate.embedAsync(text)
    override suspend fun embedBatchAsync(texts: List<String>): List<FloatArray> =
        delegate.embedBatchAsync(texts)
}
