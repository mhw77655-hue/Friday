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
    val sha256: String? = null
)

object OfflineModelCatalog {
    // The selected AArch64 assembly engine supports Qwen3/Qwen3.5. Keep the
    // resident tier on the smallest supported Qwen3.5 model so a constrained
    // phone has a genuine offline conversation path.
    val resident = OfflineModelAsset(
        id = "qwen3.5-0.8b-abliterated",
        displayName = "Qwen3.5 0.8B Resident · Q4_K_M",
        repository = "OpceanAI/Qwen3.5-0.8B-abliterated-GGUF",
        revision = "8146c57",
        filename = "Qwen3.5-0.8B-abliterated-Q4_K_M.gguf",
        license = "Apache-2.0",
        description = "Smallest supported Qwen3.5 resident model for constrained phones. Approximately 517 MB; runtime memory is higher and reasoning capability is limited.",
        expectedMinimumBytes = 517L * 1024L * 1024L,
        resident = true,
        sha256 = "35a35d9f6baf63ef70b272b30ea920010ac2d585c439d7176f0f830dea58c9b3"
    )

    // Compatibility names retained for existing callers; they all resolve to
    // the same supported resident asset rather than unsupported architectures.
    val fallback: OfflineModelAsset = resident
    val tinyFallback: OfflineModelAsset = resident

    // A separate Qwen3.5 2B reasoning tier. Nano admits it only when the live
    // RAM, thermal and battery budget can sustain its larger working set.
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

    /** Only models whose architecture is supported by the active offline engine. */
    val all: List<OfflineModelAsset> = listOf(resident, reasoning)
}
