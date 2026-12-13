package ai.friday.assistant.omniroute

/**
 * JNI boundary for the pinned Node.js Mobile full Android SDK.
 *
 * The caller must run this blocking method on a dedicated background thread
 * inside a dedicated Android process. Node Mobile supports one Node instance
 * per process; Friday's production host will therefore use :omniroute.
 */
internal object OmniRouteNodeRunner {
    init {
        System.loadLibrary("node")
        System.loadLibrary("friday_omniroute_node_jni")
    }

    /**
     * Starts one Node instance and blocks until its event loop exits.
     *
     * [arguments] must include argv[0] and the script path. The native boundary
     * sets all process environment and working-directory values before Node
     * initializes, rather than changing them after V8/libuv have started.
     */
    external fun startNodeNative(
        arguments: Array<String>,
        homeDirectory: String,
        temporaryDirectory: String,
        dataDirectory: String,
        compileCacheDirectory: String,
        workingDirectory: String
    ): Int
}
