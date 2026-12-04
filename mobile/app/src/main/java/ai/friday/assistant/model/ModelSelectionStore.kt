package ai.friday.assistant.model

import java.io.File

/**
 * Platform-owned persistence for a user's selected local GGUF model.
 *
 * The model lifecycle remains platform-independent: ModelManager receives
 * this port rather than an Android Context. The Android host owns the private
 * vault location and durable selection preferences; JVM hosts can inject a
 * deterministic fake.
 */
interface ModelSelectionStore {
    data class Selection(val modelId: String, val absolutePath: String)

    /** Canonical app-private root in which user-imported GGUF files are stored. */
    fun importedModelVaultRoot(): File

    /** Last successfully activated import for the requested tier, if any. */
    fun readSelection(tier: ModelTier): Selection?

    /** Persist only after the inference backend confirms the model is usable. */
    fun writeSelection(tier: ModelTier, selection: Selection)
}
