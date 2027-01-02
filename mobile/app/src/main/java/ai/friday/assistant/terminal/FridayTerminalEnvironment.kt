package ai.friday.assistant.terminal

import android.content.Context
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Friday-owned, app-private Android command environment.
 *
 * It uses Android's native shell and Toybox rather than a second Linux
 * distribution. Each invocation gets a private process group so timeouts,
 * output-limit termination and normal completion also reap background children.
 * This is not root, a container, or an ADB escape hatch.
 */
internal class FridayTerminalEnvironment(
    rootDirectory: File,
    private val shellExecutable: File = File("/system/bin/sh"),
    private val setsidExecutable: File = File("/system/bin/setsid"),
    private val sleepExecutable: File = File("/system/bin/sleep"),
    private val systemBinDirectories: List<File> = listOf(File("/system/bin"), File("/system/xbin")),
    private val processGroupSignaler: TerminalProcessGroupSignaler = AndroidTerminalProcessGroupSignaler,
    private val nativeLibraryDirectories: List<File> = emptyList()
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
        require(setsidExecutable.isAbsolute && setsidExecutable.isFile && setsidExecutable.canExecute()) {
            "Android process-session isolation (setsid) is unavailable; terminal execution is disabled."
        }
        require(sleepExecutable.isAbsolute && sleepExecutable.isFile && sleepExecutable.canExecute()) {
            "Android sleep utility is unavailable; terminal process supervision is disabled."
        }
    }

    fun execute(
        script: String,
        workingDirectory: String = ".",
        environment: Map<String, String> = emptyMap(),
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        maxOutputBytes: Int = DEFAULT_OUTPUT_BYTES
    ): TerminalExecutionResult {
        require(script.isNotBlank()) { "Terminal command is empty." }
        require(script.length <= MAX_SCRIPT_CHARS) { "Terminal command exceeds the configured size limit." }
        require(timeoutMs in 1L..MAX_TIMEOUT_MS) { "Terminal timeout is outside the allowed range." }
        require(maxOutputBytes in 1..MAX_OUTPUT_BYTES) { "Terminal output limit is outside the allowed range." }

        val directory = resolveWorkingDirectory(workingDirectory)
        val processEnvironment = buildEnvironment(environment)
        val processGroupFile = temporaryFile("terminal-pgid")
        val exitCodeFile = temporaryFile("terminal-exit")
        val dollar = 36.toChar()
        val wrapper = """
            printf '%s' "$dollar$dollar" > "${dollar}FRIDAY_TERMINAL_PGID_FILE" || exit 125
            "${dollar}FRIDAY_TERMINAL_SHELL" -c "${dollar}1"
            status="${dollar}?"
            printf '%s' "${dollar}status" > "${dollar}FRIDAY_TERMINAL_EXIT_FILE" || exit 125
            while :; do "${dollar}FRIDAY_TERMINAL_SLEEP" 60; done
        """.trimIndent()

        val process = try {
            ProcessBuilder(
                setsidExecutable.absolutePath,
                shellExecutable.absolutePath,
                "-c",
                wrapper,
                "friday-terminal",
                script
            ).directory(directory).redirectErrorStream(true).apply {
                environment().clear()
                environment().putAll(processEnvironment)
                environment()["FRIDAY_TERMINAL_PGID_FILE"] = processGroupFile.absolutePath
                environment()["FRIDAY_TERMINAL_EXIT_FILE"] = exitCodeFile.absolutePath
                environment()["FRIDAY_TERMINAL_SHELL"] = shellExecutable.absolutePath
                environment()["FRIDAY_TERMINAL_SLEEP"] = sleepExecutable.absolutePath
            }.start()
        } catch (failure: Exception) {
            processGroupFile.delete()
            exitCodeFile.delete()
            throw IllegalStateException("Friday could not start the isolated terminal process.", failure)
        }

        var activeProcessGroupId: Int? = null
        try {
            val processGroupId = awaitProcessGroupId(process, processGroupFile)
            activeProcessGroupId = processGroupId
            val captured = ByteArrayOutputStream(minOf(maxOutputBytes, 8 * 1024))
            val outputLimitExceeded = AtomicBoolean(false)
            val reader = Thread({
                drainOutput(process.inputStream, captured, maxOutputBytes, outputLimitExceeded) {
                    terminateGroup(processGroupId, process)
                }
            }, "FridayTerminalOutput").apply {
                isDaemon = true
                start()
            }

            var timedOut = false
            var exitCode: Int? = null
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
            try {
                while (process.isAlive) {
                    if (outputLimitExceeded.get()) {
                        terminateGroup(processGroupId, process)
                        break
                    }
                    exitCode = readExitCode(exitCodeFile)
                    if (exitCode != null) {
                        // The wrapper deliberately remains alive until Friday
                        // reaps the whole process group, including background jobs.
                        terminateGroup(processGroupId, process)
                        break
                    }
                    if (System.nanoTime() >= deadline) {
                        timedOut = true
                        terminateGroup(processGroupId, process)
                        break
                    }
                    Thread.sleep(POLL_INTERVAL_MS)
                }
            } catch (interrupted: InterruptedException) {
                terminateGroup(processGroupId, process)
                reader.interrupt()
                Thread.currentThread().interrupt()
                throw interrupted
            }

            runCatching { process.waitFor(2, TimeUnit.SECONDS) }
            if (process.isAlive) process.destroyForcibly()
            reader.join(READER_JOIN_TIMEOUT_MS)
            if (reader.isAlive) {
                runCatching { process.inputStream.close() }
                reader.interrupt()
            }

            return TerminalExecutionResult(
                output = captured.toString(Charsets.UTF_8.name()),
                exitCode = if (timedOut || outputLimitExceeded.get()) null else exitCode,
                timedOut = timedOut,
                outputLimitExceeded = outputLimitExceeded.get()
            )
        } finally {
            activeProcessGroupId?.let { terminateGroup(it, process) }
            if (process.isAlive) process.destroyForcibly()
            processGroupFile.delete()
            exitCodeFile.delete()
        }
    }

    /**
     * Starts a long-running process inside Friday's private terminal process
     * group. Unlike execute(), output is bounded but continuously drained and
     * truncation never kills a healthy server process.
     *
     * Trusted app services may use an app-private working directory (for
     * example, the separately installed OmniRoute runtime); user commands
     * continue to be restricted to workspaceDirectory through execute().
     */
    internal fun startManaged(
        command: List<String>,
        workingDirectory: File,
        environment: Map<String, String> = emptyMap(),
        maxOutputBytes: Int = DEFAULT_OUTPUT_BYTES
    ): ManagedTerminalProcess {
        require(command.isNotEmpty() && command.size <= 64) { "Managed process command is invalid." }
        require(command.all { it.isNotBlank() && it.length <= MAX_SCRIPT_CHARS && !it.contains('\u0000') }) {
            "Managed process argument is invalid."
        }
        require(maxOutputBytes in 1..MAX_OUTPUT_BYTES) { "Managed process output limit is invalid." }

        val directory = resolveAppPrivateWorkingDirectory(workingDirectory)
        val processEnvironment = buildTrustedEnvironment(environment)
        val processGroupFile = temporaryFile("managed-pgid")
        val exitCodeFile = temporaryFile("managed-exit")
        val script = command.joinToString(" ") { shellQuote(it) }
        require(script.length <= MAX_SCRIPT_CHARS) { "Managed process command is too long." }
        val dollar = 36.toChar()
        val wrapper = """
            printf '%s' "$dollar$dollar" > "${dollar}FRIDAY_TERMINAL_PGID_FILE" || exit 125
            "${dollar}FRIDAY_TERMINAL_SHELL" -c "${dollar}1"
            status="${dollar}?"
            printf '%s' "${dollar}status" > "${dollar}FRIDAY_TERMINAL_EXIT_FILE" || exit 125
            while :; do "${dollar}FRIDAY_TERMINAL_SLEEP" 60; done
        """.trimIndent()

        val process = try {
            ProcessBuilder(
                setsidExecutable.absolutePath,
                shellExecutable.absolutePath,
                "-c",
                wrapper,
                "friday-managed-process",
                script
            ).directory(directory).redirectErrorStream(true).apply {
                environment().clear()
                environment().putAll(processEnvironment)
                environment()["FRIDAY_TERMINAL_PGID_FILE"] = processGroupFile.absolutePath
                environment()["FRIDAY_TERMINAL_EXIT_FILE"] = exitCodeFile.absolutePath
                environment()["FRIDAY_TERMINAL_SHELL"] = shellExecutable.absolutePath
                environment()["FRIDAY_TERMINAL_SLEEP"] = sleepExecutable.absolutePath
            }.start()
        } catch (failure: Exception) {
            processGroupFile.delete()
            exitCodeFile.delete()
            throw IllegalStateException("Friday could not start the managed process.", failure)
        }

        var activeProcessGroupId: Int? = null
        try {
            val processGroupId = awaitProcessGroupId(process, processGroupFile)
            activeProcessGroupId = processGroupId
            val captured = ByteArrayOutputStream(minOf(maxOutputBytes, 8 * 1024))
            val outputTruncated = AtomicBoolean(false)
            val reader = Thread({
                drainOutputBounded(process.inputStream, captured, maxOutputBytes, outputTruncated)
            }, "FridayManagedProcessOutput").apply {
                isDaemon = true
                start()
            }
            return ManagedTerminalProcess(
                process = process,
                processGroupId = processGroupId,
                processGroupFile = processGroupFile,
                exitCodeFile = exitCodeFile,
                capturedOutput = captured,
                outputTruncated = outputTruncated,
                reader = reader,
                terminateGroup = ::terminateGroup,
                readExitCode = ::readExitCode
            )
        } catch (failure: Exception) {
            activeProcessGroupId?.let { terminateGroup(it, process) }
            if (process.isAlive) process.destroyForcibly()
            processGroupFile.delete()
            exitCodeFile.delete()
            throw failure
        }
    }

    private fun resolveAppPrivateWorkingDirectory(directory: File): File {
        val appDataRoot = rootDirectory.parentFile?.canonicalFile
            ?: throw IllegalStateException("Friday app-private data root is unavailable.")
        val resolved = directory.canonicalFile
        require(resolved.toPath().startsWith(appDataRoot.toPath())) {
            "Managed process working directory must remain inside Friday's app-private data."
        }
        require(resolved.isDirectory) { "Managed process working directory does not exist." }
        return resolved
    }

    private fun buildTrustedEnvironment(overrides: Map<String, String>): Map<String, String> {
        require(overrides.size <= MAX_ENVIRONMENT_ENTRIES) { "Too many managed process environment variables." }
        val forbidden = setOf("ANDROID_ROOT", "ANDROID_DATA", "CLASSPATH", "BOOTCLASSPATH", "LD_PRELOAD")
        val result = buildEnvironment(emptyMap()).toMutableMap()
        overrides.forEach { (key, value) ->
            require(ENVIRONMENT_KEY.matches(key) && key !in forbidden) {
                "Managed process environment variable name is not permitted."
            }
            require(value.length <= MAX_ENVIRONMENT_VALUE_CHARS && !value.contains('\u0000')) {
                "Managed process environment variable value is invalid."
            }
            result[key] = value
        }
        return result
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    private fun drainOutputBounded(
        input: InputStream,
        destination: ByteArrayOutputStream,
        limit: Int,
        truncated: AtomicBoolean
    ) {
        val buffer = ByteArray(8 * 1024)
        var stored = 0
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                val remaining = limit - stored
                if (remaining > 0) {
                    val accepted = minOf(count, remaining)
                    destination.write(buffer, 0, accepted)
                    stored += accepted
                }
                if (count > remaining) truncated.set(true)
                // Continue draining after the capture limit. A noisy server
                // must not block on a full pipe or be killed for log volume.
            }
        } catch (_: java.io.IOException) {
            // The process may close its pipe while being cancelled or terminated.
        }
    }

    private fun awaitProcessGroupId(process: Process, file: File): Int {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(PROCESS_START_TIMEOUT_SECONDS)
        while (System.nanoTime() < deadline) {
            val id = runCatching { file.readText().trim().toIntOrNull() }.getOrNull()
            if (id != null && id > 1) return id
            if (!process.isAlive) break
            Thread.sleep(POLL_INTERVAL_MS)
        }
        process.destroyForcibly()
        throw IllegalStateException("Friday's terminal process group could not be established.")
    }

    private fun terminateGroup(processGroupId: Int, process: Process) {
        runCatching { processGroupSignaler.kill(processGroupId) }
        if (process.isAlive) process.destroyForcibly()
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
            "ANDROID_ROOT", "ANDROID_DATA", "CLASSPATH", "BOOTCLASSPATH",
            "FRIDAY_TERMINAL_PGID_FILE", "FRIDAY_TERMINAL_EXIT_FILE", "FRIDAY_TERMINAL_SHELL", "FRIDAY_TERMINAL_SLEEP"
        )
        val result = linkedMapOf(
            "HOME" to homeDirectory.absolutePath,
            "TMPDIR" to temporaryDirectory.absolutePath,
            "PREFIX" to prefixDirectory.absolutePath,
            "PATH" to (listOf(binDirectory) + systemBinDirectories).joinToString(":") { it.absolutePath },
            "LD_LIBRARY_PATH" to (
                listOf(libraryDirectory) + nativeLibraryDirectories +
                    listOf(File("/system/lib64"), File("/system/lib"))
                ).joinToString(":") { it.absolutePath },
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

    private fun temporaryFile(prefix: String): File =
        File.createTempFile(prefix, ".tmp", temporaryDirectory).apply { delete() }

    private fun readExitCode(file: File): Int? =
        runCatching { file.readText().trim().toIntOrNull()?.takeIf { it in 0..255 } }.getOrNull()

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

    private fun installNativeNodeLauncher(context: Context) {
        val source = File(context.applicationInfo.nativeLibraryDir, "libfridaynode.so")
        val destination = File(binDirectory, "node")
        if (!source.isFile || !source.canExecute()) {
            runCatching { Os.remove(destination.absolutePath) }
            return
        }
        val currentTarget = runCatching { Os.readlink(destination.absolutePath) }.getOrNull()
        if (currentTarget != source.absolutePath) {
            runCatching { Os.remove(destination.absolutePath) }
            val linked = runCatching {
                Os.symlink(source.absolutePath, destination.absolutePath)
            }.isSuccess
            if (!linked) {
                Log.w("FridayTerminal", "Native Node launcher could not be linked into the private terminal.")
                return
            }
        }
        if (!destination.isFile || !destination.canExecute() ||
            destination.canonicalFile != source.canonicalFile
        ) {
            runCatching { Os.remove(destination.absolutePath) }
            Log.w("FridayTerminal", "Native Node launcher link did not resolve to the packaged executable.")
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
        private val ENVIRONMENT_KEY = Regex("[A-Za-z_][A-Za-z0-9_]*")
        private const val PROCESS_START_TIMEOUT_SECONDS = 5L
        private const val POLL_INTERVAL_MS = 10L
        private const val READER_JOIN_TIMEOUT_MS = 2_000L

        fun forContext(context: Context): FridayTerminalEnvironment {
            val environment = FridayTerminalEnvironment(
                rootDirectory = File(context.noBackupFilesDir, "friday-terminal"),
                nativeLibraryDirectories = listOf(File(context.applicationInfo.nativeLibraryDir))
            )
            environment.installNativeNodeLauncher(context)
            return environment
        }
    }
}

internal fun interface TerminalProcessGroupSignaler {
    fun kill(processGroupId: Int)
}

private object AndroidTerminalProcessGroupSignaler : TerminalProcessGroupSignaler {
    override fun kill(processGroupId: Int) {
        Os.kill(-processGroupId, OsConstants.SIGKILL)
    }
}

internal data class TerminalExecutionResult(
    val output: String,
    val exitCode: Int?,
    val timedOut: Boolean,
    val outputLimitExceeded: Boolean
) {
    val succeeded: Boolean
        get() = exitCode == 0 && !timedOut && !outputLimitExceeded
}

/**
 * Supervised long-running child process. close() terminates the entire process
 * group, including subprocesses spawned by Node, then reaps the wrapper.
 */
internal class ManagedTerminalProcess(
    private val process: Process,
    private val processGroupId: Int,
    private val processGroupFile: File,
    private val exitCodeFile: File,
    private val capturedOutput: ByteArrayOutputStream,
    private val outputTruncated: AtomicBoolean,
    private val reader: Thread,
    private val terminateGroup: (Int, Process) -> Unit,
    private val readExitCode: (File) -> Int?
) : AutoCloseable {
    private val finished = AtomicBoolean(false)

    val isAlive: Boolean
        get() = process.isAlive

    fun awaitExit(): TerminalExecutionResult {
        var exitCode: Int? = null
        while (process.isAlive) {
            exitCode = readExitCode(exitCodeFile)
            if (exitCode != null) break
            try {
                Thread.sleep(10L)
            } catch (interrupted: InterruptedException) {
                close()
                Thread.currentThread().interrupt()
                throw interrupted
            }
        }
        if (exitCode == null) exitCode = readExitCode(exitCodeFile)
        finish()
        return TerminalExecutionResult(
            output = capturedOutput.toString(Charsets.UTF_8.name()),
            exitCode = exitCode,
            timedOut = false,
            outputLimitExceeded = outputTruncated.get()
        )
    }

    override fun close() = finish()

    private fun finish() {
        if (!finished.compareAndSet(false, true)) return
        runCatching { terminateGroup(processGroupId, process) }
        runCatching { process.waitFor(2_000L, TimeUnit.MILLISECONDS) }
        if (process.isAlive) runCatching { process.destroyForcibly() }
        runCatching { reader.join(2_000L) }
        if (reader.isAlive) {
            runCatching { process.inputStream.close() }
            reader.interrupt()
        }
        processGroupFile.delete()
        exitCodeFile.delete()
    }
}
