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
    /** Exact byte length reported by the pinned GitHub release asset. */
    val expectedBytes: Long? = null,
    /** Immutable GitHub release tag that publishes this exact model asset. */
    val githubReleaseTag: String? = null,
    /** GitHub's immutable release-asset ID; used with the release metadata digest. */
    val githubReleaseAssetId: Long? = null
)

internal fun matchesPinnedModelSize(actualBytes: Long, asset: OfflineModelAsset): Boolean =
    asset.expectedBytes?.let { actualBytes == it } ?: (actualBytes >= asset.expectedMinimumBytes)

object OfflineModelCatalog {
    // The selected AArch64 assembly engine supports Qwen3/Qwen3.5. The Q4_K_M
    // artifact is a GitHub-hosted mirror of Unsloth's Qwen3-0.6B-GGUF release,
    // not a Qwen-maintained release. Pin the mirror's tag commit, release asset
    // ID, exact byte count and GitHub-published SHA-256; Friday independently
    // verifies the downloaded bytes and runtime GGUF/template contract before
    // promotion. The owner-approved network boundary remains GitHub only.
    val resident = OfflineModelAsset(
        id = "qwen3-0.6b",
        displayName = "Qwen3 0.6B Resident · Q4_K_M",
        repository = "wuliao00/PriceLens",
        revision = "4404b5006ee8120e5fefb53d8a6895d04d014692",
        filename = "Qwen3-0.6B-Q4_K_M.gguf",
        license = "Apache-2.0 (upstream Qwen3 weights)",
        description = "Unsloth Qwen3-0.6B-GGUF Q4_K_M, mirrored in the wuliao00/PriceLens GitHub release. This is not a Qwen-maintained release. Provenance is pinned to GitHub tag model-qwen3-0.6b-q4km-v1, commit 4404b5006ee8120e5fefb53d8a6895d04d014692, release asset 609661144, 396,705,472 bytes and SHA-256 ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a. Friday verifies release metadata, exact bytes, GGUF structure, chat template and AArch64 compatibility before atomic installation. Runtime memory is higher than file size; Nano admission remains required.",
        expectedMinimumBytes = 360L * 1024L * 1024L,
        resident = true,
        sha256 = "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a",
        expectedBytes = 396_705_472L,
        githubReleaseTag = "model-qwen3-0.6b-q4km-v1",
        githubReleaseAssetId = 609661144L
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
