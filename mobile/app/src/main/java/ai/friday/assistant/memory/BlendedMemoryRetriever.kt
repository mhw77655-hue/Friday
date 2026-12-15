package ai.friday.assistant.memory

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A ranked memory result produced by the staged [BlendedMemoryRetriever].
 *
 * [source] tells the caller how this memory entered the activated set — either
 * as a top-K Hamming seed directly matched to the query, or as a node reached
 * only via weighted multi-hop graph traversal from such a seed (a fact that is
 * NOT itself textually/semantically similar to the query but is connected to
 * something that is).
 */
data class RankedMemory(
    val node: MemoryNode,
    /** Composite rank score from [MemoryImportanceScorer] (higher = more relevant). */
    val score: Float,
    val source: MatchSource
) {
    enum class MatchSource {
        /** Found as a top-K binary-quantized Hamming seed for the query. */
        HAMMING_SEED,
        /** Found via weighted multi-hop graph traversal from a seed. */
        GRAPH_TRAVERSAL
    }
}

/**
 * Staged (hippocampal-indexing) cross-session memory retriever. Replaces the
 * old flat three-signal blend (which summed vector + graph + salience as three
 * co-equal weighted signals). Instead this is a strict pipeline:
 *
 *  1. **Seed (Hamming)**: binary-quantize the query and [EmbeddingProvider]
 *     output, then Hamming-distance (XOR + popcount) search maps every
 *     currently-valid node to a distance; the [seedCount] closest nodes become
 *     the entry-point seeds.
 *  2. **Traverse (weighted spreading activation)**: starting from those seeds,
 *     run [maxHops] rounds of activation propagation over the graph. The
 *     strength passed from node u to neighbor v is u's current activation
 *     multiplied by [edgeWeight](u,v) (a real, meaningfully-varying weight
 *     derived from relationship strength — same-subject edges are stronger
 *     than same-predicate-only edges) and a per-hop [activationDecay]. This is
 *     a Personalized-PageRank-style multi-hop spread, NOT a single-hop lookup
 *     and NOT unweighted BFS. It surfaces facts whose own text is unrelated to
 *     the query but which are connected — enabling "find it by how it was
 *     described, not by its literal name."
 *  3. **Rank (salience)**: the activated set (seeds + traversed) is finally
 *     ranked by [MemoryImportanceScorer]'s composite score for output, so a
 *     highly salient older memory can outrank a trivial, more textually
 *     similar recent one.
 *
 * Only step 3 decides the final order — steps 1 and 2 decide which nodes are
 * even candidates. There is no weighted sum of three parallel signals.
 *
 * Wire this into Stage 01C's [ai.friday.assistant.cognitive.ContextWindowAssembler]
 * to add cross-session recall alongside the session-scoped topic/salience
 * signals.
 */
class BlendedMemoryRetriever(
    private val graphStore: MemoryGraphStore,
    private val embeddingProvider: EmbeddingProvider,
    private val scorer: MemoryImportanceScorer,
    /** Number of binary-quantized Hamming top matches to use as seeds. */
    private val seedCount: Int = 4,
    /** Number of weighted spreading-activation hops from the seeds. */
    private val maxHops: Int = 3,
    /** Per-hop decay of activation passed along an edge (0 = none spreads). */
    private val activationDecay: Float = 0.5f,
    /** Final result count cap (from the activated, salience-ranked set). */
    private val maxResults: Int = 10,
    /**
     * Real edge weight between two related nodes. Overridable for fixtures
     * that assert traversal ranks by weight. Default derives a varying weight
     * from relationship strength: same subject+predicate (0.9) > same subject
     * (0.6) > same predicate only (0.4); unrelated nodes have 0 weight.
     */
    private val edgeWeight: (MemoryNode, MemoryNode) -> Float = ::defaultBlendedEdgeWeight,
    /** Shared host clock used when a caller does not supply an explicit as-of time. */
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    /** Monotonic clock for retry throttling; independent of wall-clock changes. */
    private val monotonicNowMs: () -> Long = { System.nanoTime() / 1_000_000L },
    /** A failed optional embedding service is probed at most once per cooldown window. */
    private val embeddingFailureCooldownMs: Long = 60_000L
) {

    companion object {
        private const val MAX_ASYNC_EMBEDDING_CANDIDATES = 32

        /**
         * The production edge-weight function reused across the memory layer so
         * traversal weight semantics stay consistent (the store itself has no
         * dedicated edges table / neighbors() API - see MEMORY-GRAPH-STORE
         * note). Selectable by, e.g., [ai.friday.assistant.identity.WorldModelService]
         * to run multi-hop traversal with the SAME weighted relationship
         * semantics as this retriever rather than an unrelated reimplementation.
         */
        @JvmStatic
        fun blendedEdgeWeight(u: MemoryNode, v: MemoryNode): Float {
            val sameSubject = u.subject == v.subject
            val samePredicate = u.predicate == v.predicate
            return when {
                sameSubject && samePredicate -> 0.9f
                sameSubject -> 0.6f
                samePredicate -> 0.4f
                else -> 0f
            }
        }
    }

    @Volatile
    private var embeddingUnavailableUntilMs: Long = 0L
    private val embeddingLock = Any()
    private val asyncEmbeddingLock = Mutex()

    private fun safeEmbed(text: String): FloatArray? = synchronized(embeddingLock) {
        val now = monotonicNowMs()
        if (now < embeddingUnavailableUntilMs) return@synchronized null

        try {
            val vector = embeddingProvider.embed(text)
            if (vector.size != embeddingProvider.dimension) {
                embeddingUnavailableUntilMs = monotonicNowMs() + embeddingFailureCooldownMs
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "memory.embedding.dimension_mismatch",
                    "galaxy_memory",
                    IllegalStateException("embedding_dimension_mismatch")
                )
                null
            } else {
                embeddingUnavailableUntilMs = 0L
                vector
            }
        } catch (failure: Exception) {
            // The service is optional. Do not make every subsequent user turn
            // pay its connection timeout while the loopback worker is absent.
            embeddingUnavailableUntilMs = monotonicNowMs() + embeddingFailureCooldownMs
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                "memory.embedding.unavailable",
                "galaxy_memory",
                failure
            )
            null
        }
    }

    private fun persistEmbeddingSafely(nodeId: String, modelId: String, vector: FloatArray) {
        try {
            if (!graphStore.updateEmbedding(nodeId, modelId, vector)) {
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "memory.embedding.persist_not_applied",
                    "memory_graph_store",
                    IllegalStateException("embedding_persistence_not_applied")
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // Persistence is an optimization, not a prerequisite for this
            // turn's retrieval. The vector remains in nodeEmbeddings for the
            // current query; a later turn can safely recompute it.
            ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                "memory.embedding.persist_failed",
                "memory_graph_store",
                failure
            )
        }
    }

    private suspend fun safeEmbedBatch(texts: List<String>): List<FloatArray>? =
        asyncEmbeddingLock.withLock {
            if (texts.isEmpty()) return@withLock emptyList()
            if (texts.size > 128) return@withLock null
            if (monotonicNowMs() < embeddingUnavailableUntilMs) return@withLock null
            try {
                val vectors = embeddingProvider.embedBatchAsync(texts)
                val dimension = embeddingProvider.dimension
                if (vectors.size != texts.size ||
                    dimension <= 0 ||
                    vectors.any { vector ->
                        vector.size != dimension || vector.any { !it.isFinite() }
                    }
                ) {
                    embeddingUnavailableUntilMs = monotonicNowMs() +
                        minOf(embeddingFailureCooldownMs, embeddingProvider.retryAfterFailureMs)
                    ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                        "memory.embedding.batch_invalid",
                        "galaxy_memory",
                        IllegalStateException("embedding_batch_invalid")
                    )
                    null
                } else {
                    embeddingUnavailableUntilMs = 0L
                    vectors
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                embeddingUnavailableUntilMs = monotonicNowMs() +
                    minOf(embeddingFailureCooldownMs, embeddingProvider.retryAfterFailureMs)
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.instant(
                    "memory.embedding.unavailable",
                    "galaxy_memory",
                    failure
                )
                null
            }
        }

    private fun lexicalSimilarity(query: String, candidate: String): Float {
        val queryTokens = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 1 }.toSet()
        val candidateTokens = candidate.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 1 }.toSet()
        if (queryTokens.isEmpty() || candidateTokens.isEmpty()) return 0f
        val overlap = queryTokens.intersect(candidateTokens).size.toFloat()
        return (2f * overlap / (queryTokens.size + candidateTokens.size)).coerceIn(0f, 1f)
    }

    /**
     * Retrieve ranked cross-session memories for [query].
     *
     * @param query the search query text
     * @param context the current conversation context (for salience scoring)
     * @param now current timestamp (injectable for testing)
     * @return ranked list of [RankedMemory], best match first
     */
    fun retrieve(
        query: String,
        context: String = "",
        now: Long = nowMs()
    ): List<RankedMemory> = ai.friday.assistant.diagnostics.FridayRuntimeTrace.trace(
        "memory.retrieve",
        "galaxy_memory"
    ) {
        retrieveInternal(query, context, now)
    }

    /**
     * Coroutine-aware production path. All text vectors for a turn are requested
     * as one bounded batch through the already-loaded native model; if the model
     * is not warm or POINT is denied by Nano, the complete lexical path remains
     * available without loading another model.
     */
    suspend fun retrieveAsync(
        query: String,
        context: String = "",
        now: Long = nowMs()
    ): List<RankedMemory> = ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
        "memory.retrieve",
        "galaxy_memory"
    ) {
        val allNodes = ai.friday.assistant.diagnostics.FridayRuntimeTrace.trace(
            "memory.load_nodes",
            "memory_graph_store"
        ) { graphStore.query(asOfTime = now) }
        if (allNodes.isEmpty()) return@traceSuspend emptyList()

        val contextCount = if (context.isNotBlank()) 1 else 0
        // Keep the per-turn native work bounded on a phone. The lexical shortlist
        // is only used to decide which missing vectors to create; subsequent
        // turns reuse model-identified vectors persisted in SQLite.
        val maxNodeEmbeddings = minOf(
            (128 - 1 - contextCount).coerceAtLeast(0),
            MAX_ASYNC_EMBEDDING_CANDIDATES
        )
        val candidateNodes = if (allNodes.size <= maxNodeEmbeddings) {
            allNodes
        } else {
            allNodes.sortedByDescending { lexicalSimilarity(query, it.`object`) }
                .take(maxNodeEmbeddings)
        }

        // Resolve the currently active model identity with the query/context
        // batch first. Stored vectors from a previous model are never compared
        // with a query vector from a newly selected model.
        val queryContextTexts = buildList {
            add(query)
            if (context.isNotBlank()) add(context)
        }
        val queryContextVectors = safeEmbedBatch(queryContextTexts)
        var queryEmbedding = queryContextVectors?.getOrNull(0)
        var contextEmbedding = if (contextCount == 1) queryContextVectors?.getOrNull(1) else null
        val modelIdForTurn = embeddingProvider.modelId
        val dimensionForTurn = embeddingProvider.dimension
        val nodeEmbeddings = mutableMapOf<String, FloatArray?>()

        if (queryEmbedding != null && modelIdForTurn.isNotBlank() && dimensionForTurn > 0) {
            // Reuse every compatible persisted vector, not just the current
            // lexical shortlist. Only newly created/missing vectors are subject
            // to the per-turn candidate cap below.
            allNodes.forEach { node ->
                val stored = node.embedding
                if (node.embeddingModelId == modelIdForTurn &&
                    stored != null && stored.size == dimensionForTurn
                ) {
                    nodeEmbeddings[node.id] = stored
                }
            }
            val missingNodes = candidateNodes.filterNot { it.id in nodeEmbeddings }
            val newVectors = safeEmbedBatch(missingNodes.map { it.`object` })
            // The resident/reasoning tier can change between the two bounded
            // batches. Never mix vectors if the backend identity changed.
            if (embeddingProvider.modelId == modelIdForTurn &&
                embeddingProvider.dimension == dimensionForTurn
            ) {
                missingNodes.forEachIndexed { index, node ->
                    val vector = newVectors?.getOrNull(index)
                    nodeEmbeddings[node.id] = vector
                }
                ai.friday.assistant.diagnostics.FridayRuntimeTrace.trace(
                    "memory.persist_embeddings",
                    "memory_graph_store"
                ) {
                    missingNodes.forEachIndexed { index, node ->
                        val vector = newVectors?.getOrNull(index)
                        if (vector != null) {
                            persistEmbeddingSafely(node.id, modelIdForTurn, vector)
                        }
                    }
                }
            } else {
                // The model changed during retrieval; the query vector and every
                // candidate vector from this turn belong to different spaces.
                queryEmbedding = null
                contextEmbedding = null
                nodeEmbeddings.clear()
            }
        }

        val seeds = if (queryEmbedding != null) {
            val queryQuant = EmbeddingMath.binaryQuantize(queryEmbedding)
            val semantic = allNodes.mapNotNull { node ->
                nodeEmbeddings[node.id]?.let { vector ->
                    node to EmbeddingMath.hammingDistance(
                        queryQuant, EmbeddingMath.binaryQuantize(vector)
                    )
                }
            }.sortedBy { it.second }.take(seedCount).map { it.first }
            val selected = semantic.mapTo(mutableSetOf()) { it.id }
            val lexicalFill = allNodes.asSequence()
                .filterNot { it.id in selected }
                .sortedByDescending { lexicalSimilarity(query, it.`object`) }
                .take((seedCount - semantic.size).coerceAtLeast(0))
                .toList()
            (semantic + lexicalFill).take(seedCount)
        } else {
            allNodes.sortedByDescending { lexicalSimilarity(query, it.`object`) }
                .take(seedCount)
        }

        val activation = mutableMapOf<String, Float>()
        seeds.forEach { activation[it.id] = 1f }
        repeat(maxHops) {
            val snapshot = activation.toMap()
            for (u in allNodes) {
                val baseAct = snapshot[u.id] ?: 0f
                if (baseAct <= 0f) continue
                for (v in allNodes) {
                    if (v.id == u.id) continue
                    val weight = edgeWeight(u, v)
                    if (weight <= 0f) continue
                    activation[v.id] = (activation[v.id] ?: 0f) +
                        baseAct * weight * activationDecay
                }
            }
        }

        val contextQuantized = contextEmbedding?.let { EmbeddingMath.binaryQuantize(it) }
        val seedIds = seeds.mapTo(mutableSetOf()) { it.id }
        activation.keys.mapNotNull { id -> allNodes.find { it.id == id } }
            .map { node ->
                val storedVector = node.embedding?.takeIf {
                    node.embeddingModelId == embeddingProvider.modelId &&
                        it.size == embeddingProvider.dimension
                }
                val nodeVector = nodeEmbeddings[node.id] ?: storedVector
                val semanticRelevance = if (
                    contextQuantized != null && nodeVector != null &&
                    nodeVector.size == contextEmbedding?.size
                ) {
                    EmbeddingMath.hammingSimilarity(
                        EmbeddingMath.binaryQuantize(nodeVector), contextQuantized
                    )
                } else null
                RankedMemory(
                    node = node,
                    score = scorer.score(
                        node,
                        context,
                        now = now,
                        useSemanticRelevance = false,
                        semanticRelevanceOverride = semanticRelevance
                    ),
                    source = if (node.id in seedIds) {
                        RankedMemory.MatchSource.HAMMING_SEED
                    } else {
                        RankedMemory.MatchSource.GRAPH_TRAVERSAL
                    }
                )
            }
            .sortedByDescending { it.score }
            .take(maxResults)
    }

    private fun retrieveInternal(
        query: String,
        context: String = "",
        now: Long = nowMs()
    ): List<RankedMemory> {
        val allNodes = graphStore.query(asOfTime = now)
        if (allNodes.isEmpty()) return emptyList()

        // ── STEP 1: binary-quantized Hamming seeds with a local fallback ──
        // Embeddings improve recall, but they are an optional memory capability:
        // an unavailable loopback embedding service must never abort cognition.
        val queryEmbedding = safeEmbed(query)
        // Keep the exact vectors used for seed selection so ranking never
        // makes a second, uncoordinated request to the embedding service.
        val nodeEmbeddings = mutableMapOf<String, FloatArray?>()
        val seeds = if (queryEmbedding != null) {
            val queryQuant = EmbeddingMath.binaryQuantize(queryEmbedding)
            val semantic = allNodes.mapNotNull { node ->
                val vector = node.embedding?.takeIf {
                    node.embeddingModelId == embeddingProvider.modelId &&
                        it.size == embeddingProvider.dimension
                } ?: safeEmbed(node.`object`)
                nodeEmbeddings[node.id] = vector
                vector?.let {
                    node to EmbeddingMath.hammingDistance(
                        queryQuant,
                        EmbeddingMath.binaryQuantize(it)
                    )
                }
            }.sortedBy { it.second }.take(seedCount).map { it.first }
            val selected = semantic.mapTo(mutableSetOf()) { it.id }
            val lexicalFill = allNodes.asSequence()
                .filterNot { it.id in selected }
                .sortedByDescending { lexicalSimilarity(query, it.`object`) }
                .take((seedCount - semantic.size).coerceAtLeast(0))
                .toList()
            (semantic + lexicalFill).take(seedCount)
        } else {
            // Deterministic token-overlap retrieval works without a model/server.
            allNodes.sortedByDescending { lexicalSimilarity(query, it.`object`) }
                .take(seedCount)
        }

        // ── STEP 2: weighted multi-hop spreading activation from seeds ─────
        val activation = mutableMapOf<String, Float>()
        seeds.forEach { activation[it.id] = 1f }

        repeat(maxHops) {
            val snapshot = activation.toMap()
            for (u in allNodes) {
                val baseAct = snapshot[u.id] ?: 0f
                if (baseAct <= 0f) continue
                for (v in allNodes) {
                    if (v.id == u.id) continue
                    val w = edgeWeight(u, v)
                    if (w <= 0f) continue
                    activation[v.id] = (activation[v.id] ?: 0f) + baseAct * w * activationDecay
                }
            }
        }

        // ── STEP 3: rank the activated set by composite score ─────────────
        // Compute context embedding once. The retriever owns the bounded
        // provider and cooldown; the scorer must not independently re-probe
        // a failed service once per activated memory.
        val contextEmbedding = if (queryEmbedding != null && context.isNotBlank()) {
            safeEmbed(context)
        } else {
            null
        }
        val contextQuantized = contextEmbedding?.let { EmbeddingMath.binaryQuantize(it) }
        val seedIds = seeds.mapTo(mutableSetOf()) { it.id }
        return activation.keys
            .mapNotNull { id -> allNodes.find { it.id == id } }
            .map { node ->
                val nodeVector = nodeEmbeddings[node.id] ?: node.embedding?.takeIf {
                    node.embeddingModelId == embeddingProvider.modelId &&
                        it.size == embeddingProvider.dimension
                }
                val semanticRelevance = if (contextQuantized != null && nodeVector != null &&
                    nodeVector.size == contextEmbedding?.size
                ) {
                    EmbeddingMath.hammingSimilarity(
                        EmbeddingMath.binaryQuantize(nodeVector),
                        contextQuantized
                    )
                } else {
                    null
                }
                RankedMemory(
                    node = node,
                    score = scorer.score(
                        node,
                        context,
                        now = now,
                        useSemanticRelevance = false,
                        semanticRelevanceOverride = semanticRelevance
                    ),
                    source = if (node.id in seedIds) {
                        RankedMemory.MatchSource.HAMMING_SEED
                    } else {
                        RankedMemory.MatchSource.GRAPH_TRAVERSAL
                    }
                )
            }
            .sortedByDescending { it.score }
            .take(maxResults)
    }
}

/**
 * Default edge weight between two nodes - delegates to
 * [BlendedMemoryRetriever.blendedEdgeWeight] so WorldModelService and the
 * retriever share one weighted-traversal definition.
 */
private fun defaultBlendedEdgeWeight(u: MemoryNode, v: MemoryNode): Float =
    BlendedMemoryRetriever.blendedEdgeWeight(u, v)
