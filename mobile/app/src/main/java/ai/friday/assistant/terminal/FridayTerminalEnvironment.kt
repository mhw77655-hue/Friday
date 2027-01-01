package ai.friday.assistant.terminal

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Friday-owned, app-private command environment.
 *
 * This is the native Android execution substrate, not a Linux container and not
 * a root/ADB escape hatch. It starts Android's system shell with a controlled
 * environment and confines the working directory to Friday's private workspace.
 * Verified tool packages can later be installed under [prefixDirectory].
 */
class FridayTerminalEnvironment(
    rootDirectory: File,
    private val shellExecutable: File = File("/system/bin/sh")
) {
    val rootDirectory: File = rootDirectory.canonicalFile
    val workspaceDirectory: File = File(this.rootDirectory, "workspace")
    val homeDirectory: File = File(this.rootDirectory, "home")
    val temporaryDirectory: File = File(this.rootDirectory, "tmp")
    val prefixDirectory: File = File(this.rootDirectory, "usr")
    val binDirectory: File = File(prefixDirectory, "bin")
    val libraryDirectory: File = File(prefixDirectory, "lib")

    init {
        listOf(
            this.rootDirectory,
            workspaceDirectory,
            homeDirectory,
            temporaryDirectory,
            prefixDirectory,
            binDirectory,
            libraryDirectory,
            File(prefixDirectory, "share"),
            File(this.rootDirectory, "var/tmp")
        ).forEach { directory ->
            check(directory.isDirectory || directory.mkdirs()) {
                "Could not create Friday's private terminal directory."
            }
        }
        require(shellExecutable.isAbsolute && shellExecutable.isFile && shellExecutable.canExecute()) {
            "Android system shell is unavailable."
        }
    }

    /**
     * Execute a bounded shell script. Callers must pass only Builder-authorized
     * work; this class does not grant authority to access another app's data,
     * Android's privileged services, the tablet, or arbitrary network endpoints.
     */
    fun execute(
        script: String,
        workingDirectory: String = ".",
        environment: Map<String, String> = emptyMap(),
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        maxOutputBytes: Int = DEFAULT_OUTPUT_BYTES
    ): TerminalExecutionResult {
        require(script.isNotBlank()) { "Terminal command is empty." }
        require(script.length <= MAX_SCRIPT_CHARS) { "Terminal command exceeds the configured size limit." }
        require(timeoutMs in 1..MAX_TIMEOUT_MS) { "Terminal timeout is outside the allowed range." }
        require(maxOutputBytes in 1..MAX_OUTPUT_BYTES) { "Terminal output limit is outside the allowed range." }
        val directory = resolveWorkingDirectory(workingDirectory)
        val processEnvironment = buildEnvironment(environment)

        val process = ProcessBuilder(shellExecutable.absolutePath, "-c", script)
            .directory(directory)
            .redirectErrorStream(true)
            .apply {
                environment().clear()
                environment().putAll(processEnvironment)
            }
            .start()

        val captured = ByteArrayOutputStream(minOf(maxOutputBytes, 8 * 1024))
        val outputLimitExceeded = AtomicBoolean(false)
        val reader = Thread({
            drainOutput(process.inputStream, captured, maxOutputBytes, outputLimitExceeded) {
                process.destroyForcibly()
            }
        }, "FridayTerminalOutput").apply {
            isDaemon = true
            start()
        }

        val completed = try {
            process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (interrupted: InterruptedException) {
            process.destroyForcibly()
            runCatching { process.waitFor(2, TimeUnit.SECONDS) }
            reader.interrupt()
            Thread.currentThread().interrupt()
            throw interrupted
        }

        if (!completed) {
            process.destroyForcibly()
            runCatching { process.waitFor(2, TimeUnit.SECONDS) }
        }
        reader.join(READER_JOIN_TIMEOUT_MS)
        if (reader.isAlive) {
            runCatching { process.inputStream.close() }
            reader.interrupt()
        }

        return TerminalExecutionResult(
            output = captured.toString(StandardCharsets.UTF_8.name()),
            exitCode = if (completed && !outputLimitExceeded.get()) process.exitValue() else null,
            timedOut = !completed,
            outputLimitExceeded = outputLimitExceeded.get()
        )
    }

    private fun resolveWorkingDirectory(relativePath: String): File {
        require(relativePath.isNotBlank()) { "Working directory is empty." }
        val requested = File(relativePath)
        require(!requested.isAbsolute) { "Absolute working directories are not allowed." }
        require(requested.toPath().none { it.toString() == ".." }) {
            "Working directory traversal is not allowed."
        }
        val resolved = File(workspaceDirectory, relativePath).canonicalFile
        require(resolved.toPath().startsWith(workspaceDirectory.canonicalFile.toPath())) {
            "Working directory must remain inside Friday's private workspace."
        }
        require(resolved.isDirectory) { "Working directory does not exist." }
        return resolved
    }

    private fun buildEnvironment(overrides: Map<String, String>): Map<String, String> {
        require(overrides.size <= MAX_ENVIRONMENT_ENTRIES) { "Too many terminal environment variables." }
        val reserved = setOf(
            "PATH", "HOME", "TMPDIR", "PREFIX", "LD_LIBRARY_PATH", "LD_PRELOAD",
            "ANDROID_ROOT", "ANDROID_DATA", "CLASSPATH", "BOOTCLASSPATH"
        )
        val result = linkedMapOf(
            "HOME" to homeDirectory.absolutePath,
            "TMPDIR" to temporaryDirectory.absolutePath,
            "PREFIX" to prefixDirectory.absolutePath,
            "PATH" to "${binDirectory.absolutePath}:/system/bin:/system/xbin",
            "LD_LIBRARY_PATH" to "${libraryDirectory.absolutePath}:/system/lib64:/system/lib",
            "TERM" to "dumb",
            "LANG" to "C.UTF-8",
            "LC_ALL" to "C.UTF-8",
            "FRIDAY_TERMINAL" to "1"
        )
        overrides.forEach { (key, value) ->
            require(ENVIRONMENT_KEY.matches(key) && key !in reserved) {
                "Terminal environment variable name is not permitted."
            }
            require(value.length <= MAX_ENVIRONMENT_VALUE_CHARS && !value.contains('\u0000')) {
                "Terminal environment variable value is invalid."
            }
            result[key] = value
        }
        return result
    }

    private fun drainOutput(
        input: InputStream,
        destination: ByteArrayOutputStream,
        limit: Int,
        exceeded: AtomicBoolean,
        terminate: () -> Unit
    ) {
        val buffer = ByteArray(8 * 1024)
        var stored = 0
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                val remaining = limit - stored
                if (count <= remaining) {
                    destination.write(buffer, 0, count)
                    stored += count
                } else {
                    if (remaining > 0) destination.write(buffer, 0, remaining)
                    exceeded.set(true)
                    terminate()
                    break
                }
            }
        } catch (_: java.io.IOException) {
            // The process may close its pipe while being cancelled or terminated.
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 5 * 60 * 1_000L
        const val MAX_TIMEOUT_MS = 30 * 60 * 1_000L
        const val DEFAULT_OUTPUT_BYTES = 256 * 1024
        const val MAX_OUTPUT_BYTES = 2 * 1024 * 1024
        private const val MAX_SCRIPT_CHARS = 64 * 1024
        private const val MAX_ENVIRONMENT_ENTRIES = 32
        private const val MAX_ENVIRONMENT_VALUE_CHARS = 4 * 1024
        private const val READER_JOIN_TIMEOUT_MS = 2_000L
        private val ENVIRONMENT_KEY = Regex("[A-Z][A-Z0-9_]{0,63}")
    }
}

data class TerminalExecutionResult(
    val output: String,
    val exitCode: Int?,
    val timedOut: Boolean,
    val outputLimitExceeded: Boolean
) {
    val succeeded: Boolean
        get() = exitCode == 0 && !timedOut && !outputLimitExceeded
}
