package ai.friday.assistant.model.nativeengine

/**
 * JNI surface for the pinned llama.cpp b12971 runtime.
 * Native load returns a new handle only after both model and context are ready.
 */
internal class LlamaCppNative {
    external fun load(path: String, contextTokens: Int, threads: Int): Long
    external fun generate(handle: Long, prompt: String, maxTokens: Int, seed: Int): String
    external fun unload(handle: Long)

    companion object {
        init { System.loadLibrary("friday_llama_b12971") }
    }
}
