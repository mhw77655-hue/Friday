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
    /** Receives unverified telemetry; never allowed to affect the current route. */
    private val onOperationObserved: ((ModelOperationObservation) -> Unit)? = null,
    /** Host clock seam keeps telemetry timestamps consistent with the turn runtime. */
    private val nowMs: () -> Long = { 0L }
) : CloudResourceRouter {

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
        val model: String? = null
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
        get() = pool.any { it.isAvailable && it.supportsStreaming }

    private fun submitInternal(
        request: CloudReasoningRequest,
        onDelta: ((String) -> Unit)?
    ): PoolResult {
        val failures = mutableListOf<CloudResult.Failure>()
        val availablePool = pool.filter { it.isAvailable }
        if (availablePool.isEmpty()) {
            return PoolResult(
                text = null,
                succeededProviderId = null,
                failures = listOf(CloudResult.Failure("cloud-pool", "No configured cloud provider is currently available.", false, false))
            )
        }

        val preferred = preferredProviderId?.let { id -> availablePool.firstOrNull { it.id == id } }
        val order = if (preferred != null) {
            listOf(preferred) + availablePool.filterNot { it.id == preferred.id }
        } else {
            val startCursor = rotationCursor % availablePool.size
            rotationCursor = (startCursor + 1) % availablePool.size
            (0 until availablePool.size).map { rotationIndex ->
                availablePool[(startCursor + rotationIndex) % availablePool.size]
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
                        if (emittedAny) return PoolResult(null, null, failures)
                        continue
                    }
                    recordOperation(
                        request, provider.id, result.model, success = true,
                        usage = result.usage, startedNs = attemptStartedNs
                    )
                    return PoolResult(result.text, result.providerId, failures, result.usage, result.requestId, result.model)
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
                    if (!effective.fallbackAllowed) return PoolResult(null, null, failures)
                }
            }
        }

        return PoolResult(null, null, failures)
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

    override fun resourceIds(): List<String> = poolMembers()

    override fun generate(prompt: String, taskDescription: String): CloudResult {
        val result = submit(CloudReasoningRequest(prompt = prompt, taskDescription = taskDescription))
        if (result.succeeded) {
            return CloudResult.Success(
                text = result.text.orEmpty(),
                providerId = result.succeededProviderId ?: "unknown-cloud-resource",
                usage = result.usage,
                requestId = result.requestId,
                model = result.model
            )
        }
        val failures = result.failures
        return CloudResult.Failure(
            providerId = failures.map { it.providerId }.distinct().joinToString(",").take(120)
                .ifBlank { "cloud-resource-pool" },
            reason = "No configured cloud resource completed the request.",
            rateLimited = failures.isNotEmpty() && failures.all { it.rateLimited },
            fallbackAllowed = failures.isNotEmpty() && failures.all { it.fallbackAllowed }
        )
    }

    fun poolMembers(): List<String> = pool.filter { it.isAvailable }.map { it.id }

    /**
     * Whether [text] carries one of the exhaustion/rate-limit markers that
     * ralph.sh greps for. Mirrors ralph.sh's `grep -qi "quota\|rate.limit\|..."
     * exactly: the markers are joined into one case-insensitive regex, so
     * `rate.limit` matches "rate limit", "rate.limit", etc.
     */
    fun isRateLimited(text: String): Boolean =
        Regex(RATE_LIMIT_MARKERS.joinToString("|"), RegexOption.IGNORE_CASE).containsMatchIn(text)
}