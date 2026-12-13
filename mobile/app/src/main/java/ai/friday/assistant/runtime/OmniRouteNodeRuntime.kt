package ai.friday.assistant.runtime

/**
 * Starts the single embedded Node instance in Friday's isolated :omniroute process.
 * The Node event loop owns this thread until the server exits. Never call from
 * the Android main thread and never start a second instance in the same process.
 */
internal object OmniRouteNodeRuntime {
    init {
        System.loadLibrary("friday_omniroute_runtime")
    }

    @JvmStatic
    external fun startNode(
        arguments: Array<String>,
        environmentKeys: Array<String>,
        environmentValues: Array<String>,
        workingDirectory: String
    ): Int
}
