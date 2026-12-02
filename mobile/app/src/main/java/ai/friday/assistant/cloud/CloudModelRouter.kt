package ai.friday.assistant.cloud

/**
 * Cloud model router for Friday's external intelligence providers.
 *
 * A configured preferred provider stays primary; other members are failover
 * candidates only when the failing provider explicitly permits fallback.
 * Without a preferred provider, the router uses round-robin rotation. Each
 * provider can forbid failover to protect subscription quotas, privacy choices
 * and the owner's decision not to incur another provider's charges.
 */

class CloudModelRouter(
    providers: List<CloudProvider>,
    /** Optional deterministic primary provider; remaining members are failover only. */
    private val preferredProviderId: String? = null,
    /** Receives unverified telemetry; only separately verified policy-gated recommendations can affect routing. */
    private val onOperationObserved: ((ModelOperationObservation) -> Unit)? = null,
    /** Host clock seam keeps telemetry timestamps consistent with the turn runtime. */
    private val nowMs: () -> Long = { 0L },
    /** Persistent deterministic learner; recommendations are shadow-only by default. */
    private val operationalMemory: ModelOperationalMemory? = null,
    /** Explicit policy gate; only verified model-to-model choices may affect routing. */
    private val automaticModelSelectionEnabled: Boolean = false
) {

    private val pool: List<CloudProvider> = providers.toList()
    private var rotationCursor: Int = 0

    companion object {
        val RATE_LIMIT_MARKERS = listOf(
            "quota",
            "rate.limit",
            "capacity is busy",
            "cannot connect",
            "exhausted",
            "429"
        )
    }

    class PoolResult(
        val text: String?,
        val succeededProviderId: String?,
        val failures: List<CloudResult.Failure>,
        val usage: CloudTokenUsage? = null,
        val requestId: String? = null,
        val model: String? = null,
        val recommendation: ModelOperationRecommendation? = null
    ) {
        val succeeded: Boolean get() = text != null
    }

    @Synchronized
    fun submit(request: CloudReasoningRequest): PoolResult =
        submitInternal(request, onDelta = null)

    /**
     * Stream the selected provider's text as it arrives. If a provider fails
     * after emitting any text, fail closed rather than splice a second
     * provider's answer into an already-visible response.
     */
    @Synchronized
    fun submitStreaming(
        request: CloudReasoningRequest,
        onDelta: (String) -> Unit
    ): PoolResult = submitInternal(request, onDelta)

    val supportsStreaming: Boolean
        get() = pool.any { it.supportsStreaming }

    private fun submitInternal(
        request: CloudReasoningRequest,
        onDelta: ((String) -> Unit)?
    ): PoolResult {
        val failures = mutableListOf<CloudResult.Failure>()
        val taskCategory = request.taskDescription.trim().take(120).ifBlank { "cloud_reasoning" }
        val recommendation = operationalMemory?.recommend(
            OperationalTask(
                category = taskCategory,
                requiredSkills = request.requiredSkills,
                estimatedInputTokens = (request.prompt.length / 4).coerceAtLeast(1)
            ),
            allowAutomaticControl = automaticModelSelectionEnabled
        )
        if (pool.isEmpty()) {
            return PoolResult(
                text = null,
                succeededProviderId = null,
                failures = listOf(CloudResult.Failure("cloud-pool", "No cloud providers are configured.", false)),
                recommendation = recommendation
            )
        }

        val learnedPreferred = recommendation
            ?.takeIf {
                automaticModelSelectionEnabled &&
                    it.eligibleForAutomaticUse &&
                    it.strategy == ExecutionStrategy.MODEL &&
                    !it.modelId.isNullOrBlank()
            }
            ?.let { learned ->
                pool.firstOrNull { provider ->
                    provider.operationalProfile?.let { profile ->
                        profile.modelId == learned.modelId && profile.providerId == provider.id
                    } == true
                }
            }
        val preferred = learnedPreferred ?: preferredProviderId?.let { id -> pool.firstOrNull { it.id == id } }
        val order = if (preferred != null) {
            listOf(preferred) + pool.filterNot { it.id == preferred.id }
        } else {
            val startCursor = rotationCursor
            rotationCursor = (rotationCursor + 1) % pool.size
            (0 until pool.size).map { rotationIndex ->
                pool[(startCursor + rotationIndex) % pool.size]
            }
        }

        for (provider in order) {
            var emittedAny = false
            val attemptStartedNs = System.nanoTime()
            val result = try {
                if (onDelta == null) {
                    provider.generate(request.prompt)
                } else {
                    val streamed = provider.generateStreaming(request.prompt) { delta ->
                        if (delta.isNotEmpty()) {
                            emittedAny = true
                            onDelta(delta)
                        }
                    }
                    if (streamed is CloudResult.Success && !emittedAny) {
                        onDelta(streamed.text)
                        emittedAny = true
                    }
                    streamed
                }
            } catch (e: Exception) {
                CloudResult.Failure(
                    provider.id,
                    e.message ?: "provider threw",
                    rateLimited = false,
                    fallbackAllowed = !emittedAny
                )
            }

            when (result) {
                is CloudResult.Success -> {
                    if (result.providerId != provider.id || result.text.isBlank()) {
                        recordOperation(
                            request, provider.id, result.model, success = false,
                            usage = result.usage, startedNs = attemptStartedNs
                        )
                        failures.add(
                            CloudResult.Failure(
                                provider.id,
                                if (result.providerId != provider.id) "provider identity mismatch" else "provider returned blank reasoning",
                                rateLimited = false,
                                fallbackAllowed = !emittedAny
                            )
                        )
                        if (emittedAny) return PoolResult(null, null, failures, recommendation = recommendation)
                        continue
                    }
                    recordOperation(
                        request, provider.id, result.model, success = true,
                        usage = result.usage, startedNs = attemptStartedNs
                    )
                    return PoolResult(
                        result.text, result.providerId, failures, result.usage, result.requestId,
                        result.model, recommendation
                    )
                }
                is CloudResult.Failure -> {
                    val effective = if (emittedAny && result.fallbackAllowed) {
                        result.copy(fallbackAllowed = false)
                    } else result
                    recordOperation(
                        request, provider.id, modelId = null, success = false,
                        usage = null, startedNs = attemptStartedNs
                    )
                    failures.add(effective)
                    if (!effective.fallbackAllowed) return PoolResult(null, null, failures, recommendation = recommendation)
                }
            }
        }

        return PoolResult(null, null, failures, recommendation = recommendation)
    }


    private fun recordOperation(
        request: CloudReasoningRequest,
        providerId: String,
        modelId: String?,
        success: Boolean,
        usage: CloudTokenUsage?,
        startedNs: Long
    ) {
        val observer = onOperationObserved ?: return
        val elapsedMs = ((System.nanoTime() - startedNs).coerceAtLeast(0L)) / 1_000_000L
        val effectiveModelId = modelId ?: pool.firstOrNull { it.id == providerId }?.operationalProfile?.modelId
        val category = request.taskDescription.trim().take(120).ifBlank { "cloud_reasoning" }
        runCatching {
            observer(
                ModelOperationObservation(
                    taskCategory = category,
                    strategy = ExecutionStrategy.MODEL,
                    modelId = effectiveModelId,
                    providerId = providerId,
                    exercisedSkills = request.requiredSkills,
                    success = success,
                    // Provider completion is not proof of answer correctness.
                    quality = if (success) 0.5 else 0.0,
                    latencyMs = elapsedMs,
                    inputTokens = usage?.inputTokens ?: 0,
                    outputTokens = usage?.outputTokens ?: 0,
                    evidenceQuality = EvidenceQuality.UNVERIFIED,
                    timestampMs = nowMs()
                )
            )
        }
    }

    fun poolMembers(): List<String> = pool.map { it.id }

    /**
     * Whether [text] carries one of the exhaustion/rate-limit markers that
     * ralph.sh greps for. Mirrors ralph.sh's `grep -qi "quota\|rate.limit\|..."
     * exactly: the markers are joined into one case-insensitive regex, so
     * `rate.limit` matches "rate limit", "rate.limit", etc.
     */
    fun isRateLimited(text: String): Boolean =
        Regex(RATE_LIMIT_MARKERS.joinToString("|"), RegexOption.IGNORE_CASE).containsMatchIn(text)
}