package ai.friday.assistant.builder

import java.security.MessageDigest
import kotlinx.coroutines.CancellationException

enum class FabricationTarget { WASM_COMPONENT, NATIVE_KERNEL, MODEL_ADAPTER, ALGORITHM, UI_MODULE, DATA_TOOL }
enum class FabricationPhase { DISCOVER, DESIGN, SYNTHESIZE, COMPILE, VERIFY, BENCHMARK, STAGE, PROMOTE }
enum class FabricationStatus { PROMOTED, REJECTED_INVALID, REJECTED_TESTS, REJECTED_NO_IMPROVEMENT, CONCURRENT_UPDATE, NO_BACKEND, FAILED }

data class FabricationRequest(
    val requestId: String,
    val capability: String,
    val goal: String,
    val target: FabricationTarget,
    val constraints: List<String> = emptyList(),
    val maxArtifactBytes: Long = 64L * 1024L * 1024L,
    val minimumImprovement: Double = 0.01
) {
    init {
        require(requestId.isNotBlank() && capability.isNotBlank() && goal.isNotBlank())
        require(maxArtifactBytes > 0)
        require(minimumImprovement >= 0.0 && minimumImprovement.isFinite())
    }
}

/** Candidate bytes are staged, never loaded into the live process by the backend. */
data class FabricatedArtifact(
    val artifactId: String,
    val capability: String,
    val target: FabricationTarget,
    val version: String,
    val bytes: ByteArray,
    val sha256: String
)

data class FabricationVerification(
    val passed: Boolean,
    val checksPassed: Int,
    val checksFailed: Int,
    /** Higher is better; must be measured on the declared benchmark workload. */
    val qualityScore: Double,
    val evidence: Map<String, String> = emptyMap(),
    val failures: List<String> = emptyList()
) {
    init {
        require(checksPassed >= 0 && checksFailed >= 0)
        require(qualityScore.isFinite())
        require(failures.none { it.isBlank() })
    }
}

data class FabricationCurrent(
    val artifactId: String,
    val version: String,
    val qualityScore: Double
)

data class FabricationStage(
    val stageId: String,
    val artifact: FabricatedArtifact,
    val qualityScore: Double = 0.0
)

interface FabricationBackend {
    val id: String
    fun supports(target: FabricationTarget): Boolean
    /** Must synthesize/compile in an isolated workspace and return immutable bytes. */
    suspend fun fabricate(request: FabricationRequest): FabricatedArtifact
}

fun interface FabricationVerifier {
    /** Includes format validation, tests, resource limits and representative benchmark. */
    suspend fun verify(request: FabricationRequest, artifact: FabricatedArtifact): FabricationVerification
}

interface FabricationArtifactStore {
    suspend fun current(capability: String): FabricationCurrent?
    suspend fun stage(request: FabricationRequest, artifact: FabricatedArtifact): FabricationStage
    /** Compare-and-swap against expectedCurrentVersion; null means no current artifact. */
    suspend fun promote(stage: FabricationStage, expectedCurrentVersion: String?): Boolean
    suspend fun discard(stage: FabricationStage)
    suspend fun rollback(capability: String, failedArtifactId: String): Boolean
}

data class FabricationResult(
    val status: FabricationStatus,
    val phase: FabricationPhase,
    val artifactId: String? = null,
    val backendId: String? = null,
    val verification: FabricationVerification? = null,
    val message: String
)

/**
 * Friday's Fabricator orchestration core.
 *
 * It can create software artifacts through replaceable compiler/synthesis
 * backends. It never mutates the live environment while generating a candidate:
 * immutable output -> verification -> staging -> compare-and-swap promotion.
 */
class FabricatorEngine(
    private val backends: List<FabricationBackend>,
    private val verifier: FabricationVerifier,
    private val store: FabricationArtifactStore
) {
    suspend fun fabricate(request: FabricationRequest): FabricationResult {
        val backend = backends.firstOrNull { it.supports(request.target) }
            ?: return FabricationResult(
                FabricationStatus.NO_BACKEND, FabricationPhase.DISCOVER,
                message = "No fabrication backend supports ${request.target}"
            )

        var stage: FabricationStage? = null
        try {
            val candidate = backend.fabricate(request)
            if (candidate.artifactId.isBlank() || candidate.capability != request.capability ||
                candidate.target != request.target || candidate.version.isBlank() ||
                candidate.bytes.isEmpty() || candidate.bytes.size.toLong() > request.maxArtifactBytes
            ) {
                return FabricationResult(
                    FabricationStatus.REJECTED_INVALID, FabricationPhase.SYNTHESIZE,
                    backendId = backend.id, message = "Fabricated artifact violates its declared contract or size budget"
                )
            }
            val actualDigest = sha256(candidate.bytes)
            if (!actualDigest.equals(candidate.sha256, ignoreCase = true)) {
                return FabricationResult(
                    FabricationStatus.REJECTED_INVALID, FabricationPhase.VERIFY,
                    artifactId = candidate.artifactId, backendId = backend.id,
                    message = "Artifact digest does not match its bytes"
                )
            }

            val verification = verifier.verify(request, candidate)
            if (!verification.passed || verification.checksFailed > 0 || verification.checksPassed == 0) {
                return FabricationResult(
                    FabricationStatus.REJECTED_TESTS, FabricationPhase.VERIFY,
                    artifactId = candidate.artifactId, backendId = backend.id,
                    verification = verification,
                    message = "Candidate failed verification; live capability remains unchanged"
                )
            }

            val incumbent = store.current(request.capability)
            if (incumbent != null &&
                verification.qualityScore < incumbent.qualityScore + request.minimumImprovement
            ) {
                return FabricationResult(
                    FabricationStatus.REJECTED_NO_IMPROVEMENT, FabricationPhase.BENCHMARK,
                    artifactId = candidate.artifactId, backendId = backend.id,
                    verification = verification,
                    message = "Candidate did not exceed the incumbent by the required measured improvement"
                )
            }

            stage = store.stage(request, candidate).copy(qualityScore = verification.qualityScore)
            val promoted = store.promote(stage, incumbent?.version)
            if (!promoted) {
                store.discard(stage)
                stage = null
                return FabricationResult(
                    FabricationStatus.CONCURRENT_UPDATE, FabricationPhase.PROMOTE,
                    artifactId = candidate.artifactId, backendId = backend.id,
                    verification = verification,
                    message = "Live artifact changed during fabrication; staged candidate discarded"
                )
            }
            stage = null
            return FabricationResult(
                FabricationStatus.PROMOTED, FabricationPhase.PROMOTE,
                artifactId = candidate.artifactId, backendId = backend.id,
                verification = verification,
                message = "Verified candidate atomically promoted"
            )
        } catch (cancelled: CancellationException) {
            stage?.let { store.discard(it) }
            throw cancelled
        } catch (failure: Exception) {
            stage?.let { store.discard(it) }
            return FabricationResult(
                FabricationStatus.FAILED, FabricationPhase.COMPILE,
                backendId = backend.id,
                message = "Fabrication failed safely: ${failure::class.simpleName}"
            )
        }
    }

    suspend fun rollback(capability: String, failedArtifactId: String): Boolean =
        store.rollback(capability, failedArtifactId)

    companion object {
        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
