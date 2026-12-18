package ai.friday.assistant.model.asm

import ai.friday.assistant.model.ModelBackend
import ai.friday.assistant.model.ModelBackendConfig
import ai.friday.assistant.model.ModelHandle
import ai.friday.assistant.model.ModelBackendCapability
import ai.friday.assistant.model.ModelBackendCapabilities
import ai.friday.assistant.model.GenerationEvent
import ai.friday.assistant.model.StreamingModelBackend
import ai.friday.assistant.model.PointEmbeddingModelBackend
import ai.friday.assistant.model.ModelGenerationOptions
import ai.friday.assistant.model.ModelGenerationFinishReason
import ai.friday.assistant.model.ModelGenerationFailure
import ai.friday.assistant.model.ModelBackendWorkerTelemetry
import ai.friday.assistant.model.WorkerProcessTelemetryReader
import ai.friday.assistant.model.WorkerProcessTelemetrySnapshot
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

/**
 * Offline Android process adapter for the AArch64 worker built from the
 * owner-selected llm.asm lineage. The static Linux/AArch64 ELF is selected by
 * the isolated production inference service. An ARM64 Android instrumentation
 * probe checks launch from nativeLibraryDir; final acceptance still requires
 * the enrolled physical phone and a real model load/chat/offline/restart test.
 *
 * No socket, HTTP endpoint, cloud provider or internet access is used.
 */
class Aarch64AsmModelBackend(
    private val workerExecutable: File,
    private val startupTimeoutMs: Long = 90_000L,
    private val gracefulStopTimeoutMs: Long = 2_000L
) : StreamingModelBackend, PointEmbeddingModelBackend, ModelBackendWorkerTelemetry {

    private data class GenerationSettings(
        val maxTokens: Int,
        val temperature: Float,
        val topP: Float,
        val seed: Long,
        val think: Boolean,
        val useChatTemplate: Boolean
    )

    private data class Session(
        val process: Process,
        val input: InputStream,
        val output: java.io.OutputStream,
        val ready: AsmWorkerProtocol.Ready,
        val settings: GenerationSettings,
        val modelId: String,
        val workerPid: Long?,
        val loadDurationMs: Long,
        val baselineMinorFaults: Long?,
        val baselineMajorFaults: Long?,
        var previousMinorFaults: Long? = baselineMinorFaults,
        var previousMajorFaults: Long? = baselineMajorFaults,
        var generationCount: Long = 0L,
        var firstTokenLatencyMs: Long? = null,
        var lastGenerationDurationMs: Long? = null,
        var lastGeneratedTokens: Long? = null,
        var minorFaultDeltaLastGeneration: Long? = null,
        var majorFaultDeltaLastGeneration: Long? = null,
        var telemetrySnapshot: WorkerProcessTelemetrySnapshot? = null,
        val ioLock: java.util.concurrent.locks.ReentrantLock =
            java.util.concurrent.locks.ReentrantLock()
    )

    private val nextHandle = AtomicLong(0)
    private companion object { const val POINT_STOP_REASON = 7L }
    private val sessions = ConcurrentHashMap<ModelHandle, Session>()

    @Volatile private var lastWorkerTelemetry: WorkerProcessTelemetrySnapshot? = null

    override fun workerTelemetrySnapshot(): WorkerProcessTelemetrySnapshot? {
        val activeSnapshot = sessions.values
            .filter { it.process.isAlive }
            .mapNotNull { it.telemetrySnapshot }
            .maxByOrNull { it.sampledAtEpochMs }
        return activeSnapshot ?: lastWorkerTelemetry?.copy(
            workerActive = false,
            sampledAtEpochMs = System.currentTimeMillis()
        )
    }

    override suspend fun loadModel(config: ModelBackendConfig): ModelHandle =
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
            "inference.load_model", "aarch64_asm_backend", captureMemory = true
        ) { loadModelInternal(config) }

    private suspend fun loadModelInternal(config: ModelBackendConfig): ModelHandle =
        withContext(Dispatchers.IO) {
            val modelPath = config.modelPath?.let(::File)
                ?: throw IllegalArgumentException("A local modelPath is required for the AArch64 worker.")
            require(modelPath.isFile && modelPath.canRead()) {
                "The selected offline model file is missing or unreadable: ${modelPath.absolutePath}"
            }
            verifyAarch64Elf(workerExecutable)

            val contextLength = config.params["context_window"]?.toIntOrNull() ?: 2048
            val threads = config.params["threads"]?.toIntOrNull() ?: 0
            require(contextLength in 128..65_536) { "context_window must be in 128..65536." }
            require(threads in 0..64) { "threads must be in 0..64 (0 selects the engine default)." }

            val settings = GenerationSettings(
                maxTokens = config.params["max_tokens"]?.toIntOrNull() ?: 128,
                temperature = config.params["temperature"]?.toFloatOrNull() ?: 0.0f,
                topP = config.params["top_p"]?.toFloatOrNull() ?: 0.95f,
                seed = config.params["seed"]?.toLongOrNull() ?: 42L,
                think = config.params["think"].equals("true", ignoreCase = true),
                // CognitiveEngine supplies a plain contextual message; the worker
                // must wrap it in the model's Qwen chat template, as the previous
                // Android runtime did through its messages API.
                useChatTemplate = !config.params["use_chat_template"].equals("false", ignoreCase = true)
            )
            require(settings.maxTokens in 1..8192) { "max_tokens must be in 1..8192." }
            require(settings.temperature.isFinite() && settings.temperature in 0.0f..100.0f) {
                "temperature must be finite and in 0..100."
            }
            require(settings.topP.isFinite() && settings.topP > 0.0f && settings.topP <= 1.0f) {
                "top_p must be finite and in (0, 1]."
            }

            require(workerExecutable.isFile && workerExecutable.canExecute()) {
                "The packaged AArch64 worker is missing or not executable: ${workerExecutable.absolutePath}"
            }
            val loadStartedAtNs = System.nanoTime()
            val process = ProcessBuilder(
                workerExecutable.absolutePath,
                "-m", modelPath.absolutePath,
                "-c", contextLength.toString(),
                "-t", threads.toString(),
                "--worker"
            ).directory(modelPath.parentFile)
                .redirectErrorStream(false)
                .start()
            val workerPid = runCatching { process.pid() }.getOrNull()
            val initialProcSample = workerPid?.let(WorkerProcessTelemetryReader::read)

            val stderrTail = StringBuilder()
            Thread({
                runCatching {
                    process.errorStream.use { stream ->
                        val buffer = ByteArray(512)
                        while (true) {
                            val n = stream.read(buffer)
                            if (n < 0) break
                            synchronized(stderrTail) {
                                val text = String(buffer, 0, n, Charsets.UTF_8)
                                stderrTail.append(text)
                                if (stderrTail.length > 2048) {
                                    stderrTail.delete(0, stderrTail.length - 2048)
                                }
                            }
                        }
                    }
                }
            }, "friday-asm-stderr").apply {
                isDaemon = true
                start()
            }

            try {
                val readyFuture = CompletableFuture.supplyAsync {
                    AsmWorkerProtocol.readFrame(process.inputStream)
                }
                val readyFrame = readyFuture.get(startupTimeoutMs, TimeUnit.MILLISECONDS)
                    ?: throw EOFException("AArch64 worker exited before READY.")
                if (readyFrame.type == AsmWorkerProtocol.Type.ERROR) {
                    val error = AsmWorkerProtocol.parseError(readyFrame.payload)
                    throw IllegalStateException("AArch64 worker rejected model load (${error.code}): ${error.message}")
                }
                require(readyFrame.type == AsmWorkerProtocol.Type.READY) {
                    "Expected AArch64 worker READY, received frame type ${readyFrame.type}."
                }
                val ready = AsmWorkerProtocol.parseReady(readyFrame.payload)
                require(ready.protocolVersion == AsmWorkerProtocol.VERSION.toLong()) {
                    "Unsupported AArch64 worker protocol version ${ready.protocolVersion}."
                }
                require(ready.contextLength >= contextLength.toLong()) {
                    "Worker context ${ready.contextLength} is smaller than requested $contextLength."
                }
                val handle = ModelHandle(nextHandle.incrementAndGet(), config.modelId)
                val session = Session(
                    process = process,
                    input = process.inputStream,
                    output = process.outputStream,
                    ready = ready,
                    settings = settings,
                    modelId = config.modelId,
                    workerPid = workerPid,
                    loadDurationMs = elapsedMs(loadStartedAtNs),
                    baselineMinorFaults = initialProcSample?.minorFaults,
                    baselineMajorFaults = initialProcSample?.majorFaults
                )
                sessions[handle] = session
                refreshWorkerTelemetry(session, workerActive = true)
                handle
            } catch (timeout: TimeoutException) {
                process.destroyForcibly()
                throw IllegalStateException("AArch64 worker did not load the model within ${startupTimeoutMs}ms.", timeout)
            } catch (failure: Throwable) {
                process.destroyForcibly()
                val stderr = synchronized(stderrTail) { stderrTail.toString() }
                if (stderr.isNotBlank()) {
                    throw IllegalStateException("${failure.message ?: "AArch64 worker startup failed."} Worker stderr: $stderr", failure)
                }
                throw failure
            }
        }

    override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
        supported = setOf(
            ModelBackendCapability.STREAMING,
            ModelBackendCapability.NATIVE_CANCELLATION,
            ModelBackendCapability.PER_REQUEST_GENERATION_OPTIONS,
            ModelBackendCapability.POINT_EMBEDDINGS
        )
    )

    override suspend fun generate(handle: ModelHandle, prompt: String): String =
        generate(handle, prompt, ModelGenerationOptions.DEFAULT)

    override suspend fun generate(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): String {
        val generated = StringBuilder()
        var completed = false
        generateStream(handle, prompt, options).collect { event ->
            when (event) {
                is GenerationEvent.TextDelta -> generated.append(event.text)
                is GenerationEvent.Completed -> {
                    if (event.finishReason == ModelGenerationFinishReason.CANCELLED) {
                        throw CancellationException("AArch64 inference was cancelled.")
                    }
                    if (!ModelGenerationFinishReason.isSuccessful(event.finishReason)) {
                        throw ModelGenerationFailure(
                            code = "UNSUCCESSFUL_WORKER_FINISH_REASON",
                            message = "AArch64 worker ended without successful inference: ${event.finishReason}"
                        )
                    }
                    completed = true
                }
                is GenerationEvent.Failed -> throw ModelGenerationFailure(
                    code = event.code,
                    message = event.message,
                    retryable = event.retryable
                )
                else -> Unit
            }
        }
        check(completed) { "AArch64 worker stream ended without a successful completion event." }
        return generated.toString().also {
            check(it.isNotBlank()) { "AArch64 worker completed without generated text." }
        }
    }

    /**
     * Stream complete UTF-8 text fragments from the pinned llm.asm worker.
     * Cancellation uses the worker's documented CANCEL frame. The worker
     * returns DONE(cancelled), preserving its KV state. If it fails to
     * acknowledge cancellation, its process is killed and its handle invalidated.
     */
    override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> =
        generateStream(handle, prompt, ModelGenerationOptions.DEFAULT)

    override fun generateStream(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): Flow<GenerationEvent> =
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceFlow(
            "inference.generate_stream",
            "aarch64_asm_backend",
            captureMemory = true,
            upstream = generateStreamInternal(handle, prompt, options)
        )

    @OptIn(InternalCoroutinesApi::class)
    private fun generateStreamInternal(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): Flow<GenerationEvent> = flow {
        val session = sessions[handle]
            ?: throw IllegalStateException("Model handle ${handle.id} is not loaded.")
        session.ioLock.lock()
        try {
            currentCoroutineContext().ensureActive()
            check(session.process.isAlive) { "AArch64 inference worker exited unexpectedly." }
            val settings = session.settings.copy(
                maxTokens = options.maxTokens ?: session.settings.maxTokens
            )
            val request = AsmWorkerProtocol.encodeGenerate(
                prompt = prompt,
                maxTokens = settings.maxTokens,
                temperature = settings.temperature,
                topP = settings.topP,
                seed = settings.seed,
                resetContext = true,
                think = settings.think,
                useChatTemplate = settings.useChatTemplate
            )
            val generationStartedAtNs = System.nanoTime()
            synchronized(session.output) {
                session.output.write(request)
                session.output.flush()
            }

            var firstTokenLatencyMs: Long? = null
            var doneGeneratedTokens: Long? = null
            var finished = false
            var sequence = 0L
            var emittedChars = 0
            var tokenFrames = 0
            val generated = ByteArrayOutputStream()
            val cancellationRegistration = currentCoroutineContext().job.invokeOnCompletion(
                onCancelling = true,
                invokeImmediately = true
            ) { cause ->
                if (cause is CancellationException) {
                    runCatching {
                        synchronized(session.output) {
                            session.output.write(AsmWorkerProtocol.encodeCancel())
                            session.output.flush()
                        }
                    }
                }
            }

            try {
                while (!finished) {
                    val frame = AsmWorkerProtocol.readFrame(session.input)
                        ?: throw EOFException("AArch64 worker closed stdout before DONE.")
                    when (frame.type) {
                        AsmWorkerProtocol.Type.TOKEN -> {
                            val (_, bytes) = AsmWorkerProtocol.parseToken(frame.payload)
                            generated.write(bytes)
                            tokenFrames++
                            if (firstTokenLatencyMs == null) {
                                firstTokenLatencyMs = elapsedMs(generationStartedAtNs)
                            }
                            val completeText = decodeUtf8(generated.toByteArray(), endOfInput = false)
                            if (completeText.length > emittedChars) {
                                val delta = completeText.substring(emittedChars)
                                emittedChars = completeText.length
                                emit(GenerationEvent.TextDelta(sequence++, delta))
                            }
                        }
                        AsmWorkerProtocol.Type.DONE -> {
                            val done = AsmWorkerProtocol.parseDone(frame.payload)
                            doneGeneratedTokens = done.generatedTokens
                            require(done.generatedTokens == tokenFrames.toLong()) {
                                "Worker DONE token count ${done.generatedTokens} did not match $tokenFrames TOKEN frames."
                            }
                            finished = true
                            if (done.stopReason == 5L) {
                                emit(GenerationEvent.Failed(
                                    sequence++,
                                    "WORKER_GENERATION_FAILED",
                                    "The AArch64 worker reported a generation failure."
                                ))
                            } else {
                                val finalText = decodeUtf8(generated.toByteArray(), endOfInput = true)
                                if (finalText.length > emittedChars) {
                                    emit(GenerationEvent.TextDelta(sequence++, finalText.substring(emittedChars)))
                                }
                                val reason = when (done.stopReason) {
                                    1L -> ModelGenerationFinishReason.EOS
                                    2L -> ModelGenerationFinishReason.MAX_TOKENS
                                    3L -> ModelGenerationFinishReason.CONTEXT_FULL
                                    4L -> ModelGenerationFinishReason.CANCELLED
                                    else -> "worker_stop_${done.stopReason}"
                                }
                                emit(GenerationEvent.Completed(sequence, reason))
                            }
                        }
                        AsmWorkerProtocol.Type.ERROR -> {
                            val error = AsmWorkerProtocol.parseError(frame.payload)
                            throw IllegalStateException("AArch64 worker error (${error.code}): ${error.message}")
                        }
                        else -> throw IllegalStateException(
                            "Unexpected AArch64 worker frame type ${frame.type} during generation."
                        )
                    }
                }
            } finally {
                cancellationRegistration.dispose()
                if (!finished && session.process.isAlive) {
                    // Drain terminal DONE before another request can use the
                    // single-slot session after cancellation during prefill/decode.
                    val drain = CompletableFuture.supplyAsync {
                        var terminal = false
                        while (!terminal) {
                            val frame = AsmWorkerProtocol.readFrame(session.input)
                                ?: throw EOFException("Worker exited before cancellation acknowledgement.")
                            terminal = frame.type == AsmWorkerProtocol.Type.DONE ||
                                frame.type == AsmWorkerProtocol.Type.ERROR
                        }
                        true
                    }
                    try {
                        withContext(NonCancellable) {
                            drain.get(5, TimeUnit.SECONDS)
                        }
                    } catch (_: Exception) {
                        session.process.destroyForcibly()
                        sessions.remove(handle, session)
                    }
                }
                session.firstTokenLatencyMs = firstTokenLatencyMs
                session.lastGenerationDurationMs = elapsedMs(generationStartedAtNs)
                session.lastGeneratedTokens = doneGeneratedTokens ?: tokenFrames.toLong()
                session.generationCount += 1L
                refreshWorkerTelemetry(session, workerActive = session.process.isAlive, generationSample = true)
            }
        } finally {
            session.ioLock.unlock()
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun embedPoints(handle: ModelHandle, texts: List<String>): List<FloatArray> =
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
            "worker.point_embeddings",
            "aarch64_asm_backend",
            captureMemory = true
        ) {
            embedPointsInternal(handle, texts)
        }

    @OptIn(InternalCoroutinesApi::class)
    private suspend fun embedPointsInternal(handle: ModelHandle, texts: List<String>): List<FloatArray> =
        withContext(Dispatchers.IO) {
            val request = AsmWorkerProtocol.encodePoint(texts)
            val session = sessions[handle]
                ?: throw IllegalStateException("Model handle ${handle.id} is not loaded.")
            session.ioLock.lock()
            try {
                currentCoroutineContext().ensureActive()
                check(session.process.isAlive) { "AArch64 inference worker exited unexpectedly." }
                val cancellationRegistration = currentCoroutineContext().job.invokeOnCompletion(
                    onCancelling = true,
                    invokeImmediately = true
                ) { cause ->
                    if (cause is CancellationException) {
                        runCatching {
                            synchronized(session.output) {
                                session.output.write(AsmWorkerProtocol.encodeCancel())
                                session.output.flush()
                            }
                        }
                    }
                }
                var finished = false
                try {
                    synchronized(session.output) {
                        session.output.write(request)
                        session.output.flush()
                    }
                    val hiddenByGroup = HashMap<Long, AsmWorkerProtocol.HiddenVector>(texts.size)
                    while (!finished) {
                        currentCoroutineContext().ensureActive()
                        val frame = AsmWorkerProtocol.readFrame(session.input)
                            ?: throw EOFException("AArch64 worker closed stdout before POINT DONE.")
                        when (frame.type) {
                            AsmWorkerProtocol.Type.HIDDEN -> {
                                val hidden = AsmWorkerProtocol.parseHidden(frame.payload)
                                require(hidden.groupIndex in 0L until texts.size.toLong()) {
                                    "POINT returned an out-of-range group index."
                                }
                                require(hidden.markIndex == 0L) {
                                    "POINT returned an unexpected mark index."
                                }
                                require(hiddenByGroup.put(hidden.groupIndex, hidden) == null) {
                                    "POINT returned a duplicate hidden vector for a group."
                                }
                            }
                            AsmWorkerProtocol.Type.DONE -> {
                                val done = AsmWorkerProtocol.parseDone(frame.payload)
                                finished = true
                                require(done.stopReason == POINT_STOP_REASON) {
                                    "POINT ended with unexpected stop reason ${done.stopReason}."
                                }
                                require(done.generatedTokens == hiddenByGroup.size.toLong()) {
                                    "POINT DONE hidden count did not match HIDDEN frames."
                                }
                                require(hiddenByGroup.size == texts.size) {
                                    "POINT returned ${hiddenByGroup.size} vectors for ${texts.size} groups."
                                }
                                val dimensions = hiddenByGroup.values.map { it.dimension }.toSet()
                                require(dimensions.size == 1) { "POINT returned inconsistent hidden dimensions." }
                                return@withContext texts.indices.map { index ->
                                    hiddenByGroup[index.toLong()]?.values
                                        ?: throw IllegalStateException("POINT omitted group $index.")
                                }
                            }
                            AsmWorkerProtocol.Type.ERROR -> {
                                val error = AsmWorkerProtocol.parseError(frame.payload)
                                throw IllegalStateException(
                                    "AArch64 worker POINT error (${error.code}): ${error.message}"
                                )
                            }
                            else -> throw IllegalStateException(
                                "Unexpected AArch64 worker frame type ${frame.type} during POINT."
                            )
                        }
                    }
                    error("POINT worker loop ended without DONE.")
                } finally {
                    cancellationRegistration.dispose()
                    if (!finished && session.process.isAlive) {
                        val drain = CompletableFuture.supplyAsync {
                            var terminal = false
                            while (!terminal) {
                                val frame = AsmWorkerProtocol.readFrame(session.input)
                                    ?: throw EOFException("Worker exited before POINT cancellation acknowledgement.")
                                terminal = frame.type == AsmWorkerProtocol.Type.DONE ||
                                    frame.type == AsmWorkerProtocol.Type.ERROR
                            }
                            true
                        }
                        try {
                            withContext(NonCancellable) {
                                drain.get(5, TimeUnit.SECONDS)
                            }
                        } catch (_: Exception) {
                            session.process.destroyForcibly()
                            sessions.remove(handle, session)
                        }
                    }
                }
            } finally {
                session.ioLock.unlock()
            }
        }

    private fun refreshWorkerTelemetry(
        session: Session,
        workerActive: Boolean,
        generationSample: Boolean = false
    ) {
        val sample = session.workerPid?.let(WorkerProcessTelemetryReader::read)
        val minorFaults = sample?.minorFaults
        val majorFaults = sample?.majorFaults
        val minorDelta = if (minorFaults != null && session.previousMinorFaults != null) {
            (minorFaults - session.previousMinorFaults!!).coerceAtLeast(0L)
        } else null
        val majorDelta = if (majorFaults != null && session.previousMajorFaults != null) {
            (majorFaults - session.previousMajorFaults!!).coerceAtLeast(0L)
        } else null
        if (generationSample) {
            session.minorFaultDeltaLastGeneration = minorDelta
            session.majorFaultDeltaLastGeneration = majorDelta
        }
        if (minorFaults != null) session.previousMinorFaults = minorFaults
        if (majorFaults != null) session.previousMajorFaults = majorFaults

        val snapshot = WorkerProcessTelemetrySnapshot(
            modelId = session.modelId,
            workerActive = workerActive && session.process.isAlive,
            sampledAtEpochMs = System.currentTimeMillis(),
            loadDurationMs = session.loadDurationMs,
            vmRssKb = sample?.vmRssKb,
            vmHwmKb = sample?.vmHwmKb,
            rssAnonKb = sample?.rssAnonKb,
            rssFileKb = sample?.rssFileKb,
            pssKb = sample?.pssKb,
            minorFaults = minorFaults,
            majorFaults = majorFaults,
            minorFaultsSinceLoad = if (minorFaults != null && session.baselineMinorFaults != null) {
                (minorFaults - session.baselineMinorFaults!!).coerceAtLeast(0L)
            } else null,
            majorFaultsSinceLoad = if (majorFaults != null && session.baselineMajorFaults != null) {
                (majorFaults - session.baselineMajorFaults!!).coerceAtLeast(0L)
            } else null,
            minorFaultDeltaLastGeneration = session.minorFaultDeltaLastGeneration,
            majorFaultDeltaLastGeneration = session.majorFaultDeltaLastGeneration,
            firstTokenLatencyMs = session.firstTokenLatencyMs,
            lastGenerationDurationMs = session.lastGenerationDurationMs,
            lastGeneratedTokens = session.lastGeneratedTokens,
            generationCount = session.generationCount,
            procfsStatus = sample?.status ?: "unavailable"
        )
        session.telemetrySnapshot = snapshot
        lastWorkerTelemetry = snapshot
    }

    private fun decodeUtf8(bytes: ByteArray, endOfInput: Boolean): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val input = ByteBuffer.wrap(bytes)
        val output = CharBuffer.allocate(bytes.size + 2)
        val result = decoder.decode(input, output, endOfInput)
        if (result.isError) result.throwException()
        if (endOfInput) {
            val flushed = decoder.flush(output)
            if (flushed.isError) flushed.throwException()
        }
        output.flip()
        return output.toString()
    }

    override suspend fun unloadModel(handle: ModelHandle) {
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
            "inference.unload_model", "aarch64_asm_backend", captureMemory = true
        ) { unloadModelInternal(handle) }
    }

    private suspend fun unloadModelInternal(handle: ModelHandle) {
        val session = sessions.remove(handle) ?: return
        withContext(Dispatchers.IO) {
            refreshWorkerTelemetry(session, workerActive = session.process.isAlive)
            runCatching { session.output.close() } // EOF asks the worker to close cleanly.
            if (!session.process.waitFor(gracefulStopTimeoutMs, TimeUnit.MILLISECONDS)) {
                session.process.destroy()
                if (!session.process.waitFor(gracefulStopTimeoutMs, TimeUnit.MILLISECONDS)) {
                    session.process.destroyForcibly()
                }
            }
            lastWorkerTelemetry = lastWorkerTelemetry?.copy(
                workerActive = false,
                sampledAtEpochMs = System.currentTimeMillis()
            )
        }
    }

    /** Kill every child worker when the isolated inference service is torn down. */
    fun closeAll() {
        sessions.values.forEach { session ->
            runCatching { refreshWorkerTelemetry(session, workerActive = session.process.isAlive) }
            runCatching { session.output.close() }
            runCatching { session.process.destroyForcibly() }
        }
        sessions.clear()
        lastWorkerTelemetry = lastWorkerTelemetry?.copy(
            workerActive = false,
            sampledAtEpochMs = System.currentTimeMillis()
        )
    }

    override fun isLoaded(handle: ModelHandle): Boolean =
        sessions[handle]?.process?.isAlive == true

    override fun isAvailable(handle: ModelHandle): Boolean {
        val session = sessions[handle] ?: return false
        return session.process.isAlive && session.ready.contextLength > 0
    }

    private fun verifyAarch64Elf(file: File) {
        require(file.isFile && file.canRead()) {
            "AArch64 worker executable is missing or unreadable: ${file.absolutePath}"
        }
        val header = ByteArray(20)
        FileInputStream(file).use { stream ->
            var offset = 0
            while (offset < header.size) {
                val n = stream.read(header, offset, header.size - offset)
                if (n < 0) throw EOFException("Truncated worker ELF header.")
                if (n > 0) offset += n
            }
        }
        require(
            header[0] == 0x7f.toByte() && header[1] == 'E'.code.toByte() &&
                header[2] == 'L'.code.toByte() && header[3] == 'F'.code.toByte()
        ) { "Worker file is not an ELF executable." }
        require(header[4].toInt() == 2 && header[5].toInt() == 1) {
            "Worker must be a 64-bit little-endian ELF."
        }
        val elfType = (header[16].toInt() and 0xff) or ((header[17].toInt() and 0xff) shl 8)
        val machine = (header[18].toInt() and 0xff) or ((header[19].toInt() and 0xff) shl 8)
        require(elfType == 2 || elfType == 3) { "Worker ELF type must be executable or PIE." }
        require(machine == 183) { "Worker ELF machine must be AArch64 (EM_AARCH64)." }
    }
}
