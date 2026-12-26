package ai.friday.assistant.model.storage

/** Pinned GGUF assets supported by Friday's selected llm.asm Qwen3/Qwen3.5 runtime. */
data class OfflineModelAsset(
    val id: String,
    val displayName: String,
    val repository: String,
    val revision: String,
    val filename: String,
    val license: String,
    val description: String,
    val expectedMinimumBytes: Long,
    val resident: Boolean,
    val sha256: String? = null,
    /** Exact upstream byte length when the pinned artifact metadata is available. */
    val expectedBytes: Long? = null,
    /** Pinned native ASMBIN digest; absent means no native conversion path is accepted. */
    val nativeArtifactSha256: String? = null,
    /** Exact native artifact length from the independently verified converter oracle. */
    val nativeArtifactBytes: Long? = null
)

internal fun matchesPinnedModelSize(actualBytes: Long, asset: OfflineModelAsset): Boolean =
    asset.expectedBytes?.let { actualBytes == it } ?: (actualBytes >= asset.expectedMinimumBytes)

object OfflineModelCatalog {
    // The selected AArch64 assembly engine supports Qwen3/Qwen3.5. Keep the
    // resident tier on the verified Qwen3-0.6B Phase 01 model so a constrained
    // phone has a genuine offline conversation path.
    val resident = OfflineModelAsset(
        id = "qwen3-0.6b",
        displayName = "Qwen3 0.6B Resident · Q8_0",
        repository = "Qwen/Qwen3-0.6B-GGUF",
        revision = "23749fefcc72300e3a2ad315e1317431b06b590a",
        filename = "Qwen3-0.6B-Q8_0.gguf",
        license = "Apache-2.0",
        description = "Qwen3 0.6B Q8_0 is the Phase 01 resident model. Raw GGUF Q8_0 blocks are never mapped directly; Friday converts them to the pinned native ASMBIN v2 row layout, verifies its independent SHA-256 and selects the immutable private artifact for read-only mmap. Approximately 639 MB on disk; reasoning capability is limited.",
        expectedMinimumBytes = 600L * 1024L * 1024L,
        resident = true,
        sha256 = "9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031",
        expectedBytes = 639_446_688L,
        nativeArtifactSha256 = "6b81346b82853014e449d5947fab92eec3d526b3176708b4ed4954aab3f7bf41",
        nativeArtifactBytes = 643_469_504L
    )

    // Compatibility names retained for existing callers; they all resolve to
    // the same supported resident asset rather than unsupported architectures.
    val fallback: OfflineModelAsset = resident
    val tinyFallback: OfflineModelAsset = resident

    // Retained as metadata for existing private imports, but intentionally not
    // advertised in the active catalog: the packaged worker rejects this
    // artifact's chat-template fingerprint (0x407bbcdeb62737b7). Do not offer
    // it until the worker and its template table are updated together.
    val reasoning = OfflineModelAsset(
        id = "qwen3.5-2b-uncensored",
        displayName = "Qwen3.5 2B Reasoning · Q4_K_M",
        repository = "HauhauCS/Qwen3.5-2B-Uncensored-HauhauCS-Aggressive",
        revision = "cafbddc",
        filename = "Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf",
        license = "Apache-2.0",
        description = "Higher-capability Qwen3.5 reasoning model. About 1.27 GB; Nano admits it only when the measured phone budget allows.",
        expectedMinimumBytes = 1_100L * 1024L * 1024L,
        resident = false,
        sha256 = "be3ccca13a9d1bc8b67165ea80bd103cd6151a37ad131183cc7ca388f78d9517"
    )

    val advanced: OfflineModelAsset = reasoning

    /** Only verified artifacts whose full GGUF/template contract matches this worker. */
    val all: List<OfflineModelAsset> = listOf(resident)
}
