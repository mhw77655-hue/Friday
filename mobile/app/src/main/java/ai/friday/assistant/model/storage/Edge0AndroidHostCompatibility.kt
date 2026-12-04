package ai.friday.assistant.model.storage

/**
 * Normalized facts collected by a platform-specific probe before an optional
 * Edge0 native runtime is loaded. This type does not perform the probe.
 *
 * CPU feature names must be canonicalized by the native/platform probe:
 * "dotprod", "i8mm", and "fp16". Missing evidence is treated as unsupported.
 */
data class Edge0AndroidHostFacts(
    val supportedAbis: List<String>,
    val sdkInt: Int,
    val cpuFeatures: Set<String>,
    val availableBytes: Long
)

sealed interface Edge0AndroidHostAssessment {
    data object Compatible : Edge0AndroidHostAssessment
    data class Incompatible(val reasons: List<String>) : Edge0AndroidHostAssessment
}

/**
 * Conservative compatibility gate for the pinned Edge0 Android CPU preset.
 *
 * A positive result means only that the reported ABI/API/features/storage meet
 * the declared host prerequisites. It does not prove the native library is
 * packaged, the device's probe is truthful, the model assets are valid, or the
 * runtime can sustain acceptable performance.
 */
object Edge0AndroidHostCompatibility {
    const val MINIMUM_ANDROID_API = 33
    const val REQUIRED_ABI = "arm64-v8a"
    const val MINIMUM_FREE_BYTES = 42L * 1024L * 1024L * 1024L

    val requiredCpuFeatures: Set<String> = setOf("dotprod", "i8mm", "fp16")

    fun assess(
        facts: Edge0AndroidHostFacts,
        requiredAssetBytes: Long = MINIMUM_FREE_BYTES
    ): Edge0AndroidHostAssessment {
        require(requiredAssetBytes >= 0L) { "Required asset size cannot be negative." }
        val reasons = buildList {
            if (REQUIRED_ABI !in facts.supportedAbis) {
                add("Edge0 Android requires the $REQUIRED_ABI ABI.")
            }
            if (facts.sdkInt < MINIMUM_ANDROID_API) {
                add("Edge0 Android requires API $MINIMUM_ANDROID_API or newer.")
            }
            val missing = requiredCpuFeatures - facts.cpuFeatures
            if (missing.isNotEmpty()) {
                add("CPU feature evidence is missing: ${missing.sorted().joinToString(", ")}.")
            }
            if (facts.availableBytes < requiredAssetBytes) {
                add("Insufficient free storage: need $requiredAssetBytes bytes, have ${facts.availableBytes}.")
            }
        }
        return if (reasons.isEmpty()) {
            Edge0AndroidHostAssessment.Compatible
        } else {
            Edge0AndroidHostAssessment.Incompatible(reasons)
        }
    }
}
