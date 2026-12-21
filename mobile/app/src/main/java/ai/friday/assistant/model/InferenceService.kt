package ai.friday.assistant.model

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import ai.friday.assistant.symbiosis.NanoSymbioticController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/**
 * Isolated offline inference habitat. The static AArch64 assembly worker is
 * launched as a child process inside :inference, so a worker crash or model OOM
 * does not directly terminate Friday's UI/identity process. The app process
 * talks to this service only through Messenger/Bundle messages.
 */
class InferenceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var backend: ai.friday.assistant.model.asm.NanoAwareAarch64AsmBackend? = null
    @Volatile private var runtimeUnavailableReason: String? = null
    private lateinit var symbiosis: NanoSymbioticController
    private val handles = ConcurrentHashMap<Long, ModelHandle>()
    private val activeGenerations = ConcurrentHashMap<Int, Job>()
    private val activePointEmbeddings = ConcurrentHashMap<Int, Job>()
    private val processEpoch = java.util.UUID.randomUUID().toString()

    private val messenger by lazy {
        Messenger(Handler(Looper.getMainLooper()) { message ->
            val request = snapshotMessage(message)
            if (request.operation == MSG_CANCEL_REQUEST) {
                activeGenerations.remove(request.requestId)?.cancel()
                activePointEmbeddings.remove(request.requestId)?.cancel()
                return@Handler true
            }

            val task = scope.launch(start = CoroutineStart.LAZY) {
                if (request.operation == MSG_GENERATE_STREAM) {
                    var sequence = 0L
                    try {
                        ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
                            "inference.generate_stream",
                            "inference_service",
                            captureMemory = true,
                            parentTraceId = request.data.getString(KEY_TRACE_PARENT_ID)
                        ) {
                            val handleId = request.data.getLong(KEY_HANDLE_ID, -1L)
                            val handle = handles[handleId]
                                ?: error("Inference handle is no longer available.")
                            val prompt = request.data.getString(KEY_PROMPT).orEmpty()
                            require(prompt.length <= MAX_PROMPT_CHARS) {
                                "Prompt exceeds the isolated inference IPC limit."
                            }
                            val streaming = requireBackend() as? StreamingModelBackend
                                ?: error("The active offline backend does not expose native streaming.")
                            val options = ModelGenerationOptions(
                                maxTokens = request.data.getInt(KEY_MAX_TOKENS, -1).takeIf { it > 0 }
                            )
                            streaming.generateStream(handle, prompt, options).collect { event ->
                                sequence = maxOf(sequence, event.sequence + 1)
                                if (!sendGenerationEvent(request.replyTo, request.requestId, event)) {
                                    throw CancellationException("The inference stream receiver disconnected.")
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        sendGenerationEvent(
                            request.replyTo,
                            request.requestId,
                            GenerationEvent.Failed(
                                sequence,
                                "INFERENCE_STREAM_FAILED",
                                error.message ?: error.javaClass.simpleName,
                                retryable = true
                            )
                        )
                    }
                    return@launch
                }

                val response = Bundle()
                try {
                    when (request.operation) {
                        MSG_LOAD -> {
                            val keys = request.data.getStringArray(KEY_PARAM_KEYS) ?: emptyArray()
                            val values = request.data.getStringArray(KEY_PARAM_VALUES) ?: emptyArray()
                            val params = keys.indices
                                .filter { it < values.size }
                                .associate { keys[it] to values[it] }
                            val config = ModelBackendConfig(
                                modelId = request.data.getString(KEY_MODEL_ID).orEmpty(),
                                modelPath = request.data.getString(KEY_MODEL_PATH),
                                params = params
                            )
                            val activeBackend = requireBackend()
                            val handle = ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
                                "inference.load_model",
                                "inference_service",
                                parentTraceId = request.data.getString(KEY_TRACE_PARENT_ID)
                            ) { activeBackend.loadModel(config) }
                            response.putLong(KEY_HANDLE_ID, handle.id)
                            val backendAvailable = activeBackend.isAvailable(handle)
                            val resolvedModelId = if (backendAvailable) {
                                activeBackend.resolvedModelId(handle)?.takeIf { it.isNotBlank() }
                            } else {
                                null
                            }
                            val available = backendAvailable && resolvedModelId != null
                            response.putBoolean(KEY_AVAILABLE, available)
                            if (available) {
                                response.putString(KEY_RESOLVED_MODEL_ID, resolvedModelId)
                                handles[handle.id] = handle
                            } else {
                                response.putString(
                                    KEY_UNAVAILABLE_REASON,
                                    if (backendAvailable) {
                                        "The offline inference backend did not report the resolved model identity."
                                    } else {
                                        activeBackend.unavailableReason(handle)
                                            ?: "The offline inference backend did not make the selected model available."
                                    }
                                )
                                activeBackend.unloadModel(handle)
                            }
                        }
                        MSG_GENERATE -> {
                            val handleId = request.data.getLong(KEY_HANDLE_ID, -1L)
                            val handle = handles[handleId]
                                ?: error("Inference handle is no longer available.")
                            val prompt = request.data.getString(KEY_PROMPT).orEmpty()
                            require(prompt.length <= MAX_PROMPT_CHARS) {
                                "Prompt exceeds the isolated inference IPC limit."
                            }
                            val options = ModelGenerationOptions(
                                maxTokens = request.data.getInt(KEY_MAX_TOKENS, -1).takeIf { it > 0 }
                            )
                            response.putString(
                                KEY_TEXT,
                                ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
                                    "inference.generate",
                                    "inference_service",
                                    captureMemory = true,
                                    parentTraceId = request.data.getString(KEY_TRACE_PARENT_ID)
                                ) { requireBackend().generate(handle, prompt, options) }
                            )
                        }
                        MSG_EMBED_POINT -> {
                            val handleId = request.data.getLong(KEY_HANDLE_ID, -1L)
                            val handle = handles[handleId]
                                ?: error("Inference handle is no longer available.")
                            val texts = request.data.getStringArray(KEY_EMBED_TEXTS)?.toList().orEmpty()
                            require(texts.isNotEmpty() && texts.size <= ai.friday.assistant.model.asm.AsmWorkerProtocol.MAX_POINT_TEXTS) {
                                "Point embedding batch is outside the supported bound."
                            }
                            val pointBackend = requireBackend() as? PointEmbeddingModelBackend
                                ?: error("The active offline backend does not expose native POINT embeddings.")
                            val vectors = ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
                                "inference.point_embeddings",
                                "inference_service",
                                captureMemory = true,
                                parentTraceId = request.data.getString(KEY_TRACE_PARENT_ID)
                            ) { pointBackend.embedPoints(handle, texts) }
                            require(vectors.size == texts.size && vectors.isNotEmpty()) {
                                "Native POINT returned an incomplete embedding batch."
                            }
                            val dimension = vectors.first().size
                            require(vectors.all { it.size == dimension }) {
                                "Native POINT returned inconsistent embedding dimensions."
                            }
                            val encoded = ByteBuffer.allocate(8 + vectors.size * dimension * Float.SIZE_BYTES)
                                .order(ByteOrder.LITTLE_ENDIAN)
                                .putInt(vectors.size)
                                .putInt(dimension)
                            vectors.forEach { vector -> vector.forEach(encoded::putFloat) }
                            response.putByteArray(KEY_EMBEDDING_BYTES, encoded.array())
                        }
                        MSG_UNLOAD -> {
                            val handleId = request.data.getLong(KEY_HANDLE_ID, -1L)
                            val handle = handles.remove(handleId)
                            if (handle != null) {
                                ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
                                    "inference.unload_model",
                                    "inference_service",
                                    parentTraceId = request.data.getString(KEY_TRACE_PARENT_ID)
                                ) { requireBackend().unloadModel(handle) }
                            }
                        }
                        MSG_INSPECT_RUNTIME -> {
                            val activeBackend = backend
                            val capabilities = (activeBackend as? ai.friday.assistant.model.ModelBackendCapabilityProvider)
                                ?.capabilities() ?: ModelBackendCapabilities.LEGACY
                            response.putString(KEY_RUNTIME_BACKEND_ID, "aarch64.asm.nano")
                            response.putString(KEY_RUNTIME_PROCESS_EPOCH, processEpoch)
                            response.putInt(KEY_RUNTIME_ACTIVE_MODELS, handles.size)
                            response.putInt(KEY_RUNTIME_ACTIVE_GENERATIONS, activeGenerations.size)
                            response.putInt(KEY_RUNTIME_ACTIVE_POINT_EMBEDDINGS, activePointEmbeddings.size)
                            response.putInt(KEY_RUNTIME_CAPABILITY_VERSION, capabilities.contractVersion)
                            response.putStringArray(
                                KEY_RUNTIME_CAPABILITIES,
                                capabilities.supported.map { it.name }.sorted().toTypedArray()
                            )
                            response.putString(
                                KEY_RUNTIME_STATE,
                                if (activeBackend != null) ModelBackendRuntimeState.SERVICE_READY.name
                                else ModelBackendRuntimeState.SERVICE_DEGRADED.name
                            )
                            response.putLong(KEY_RUNTIME_CAPTURED_AT, System.currentTimeMillis())
                            (activeBackend as? ModelBackendWorkerTelemetry)
                                ?.workerTelemetrySnapshot()
                                ?.let { response.putBundle(KEY_RUNTIME_WORKER_TELEMETRY, it.toBundle()) }
                            runtimeUnavailableReason?.let { response.putString(KEY_ERROR, it) }
                        }
                        else -> error("Unknown inference service operation " + request.operation + " (request " + request.requestId + ").")
                    }
                    response.putBoolean(KEY_OK, true)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    response.putBoolean(KEY_OK, false)
                    response.putString(KEY_ERROR, error.message ?: error.javaClass.simpleName)
                } catch (error: LinkageError) {
                    response.putBoolean(KEY_OK, false)
                    response.putString(KEY_ERROR, error.message ?: "Native inference library failed to load.")
                }
                runCatching {
                    request.replyTo?.send(Message.obtain(null, MSG_RESPONSE).apply {
                        arg1 = request.requestId
                        this.data = response
                    })
                }
            }

            if (request.operation == MSG_GENERATE_STREAM) {
                activeGenerations[request.requestId] = task
                task.invokeOnCompletion { activeGenerations.remove(request.requestId, task) }
            }
            if (request.operation == MSG_EMBED_POINT) {
                activePointEmbeddings[request.requestId] = task
                task.invokeOnCompletion { activePointEmbeddings.remove(request.requestId, task) }
            }
            task.start()
            true
        })
    }

    private fun sendGenerationEvent(replyTo: Messenger?, requestId: Int, event: GenerationEvent): Boolean {
        if (replyTo == null) return false
        val bundle = Bundle()
        when (event) {
            is GenerationEvent.TextDelta -> {
                bundle.putInt(KEY_EVENT_KIND, EVENT_TEXT)
                bundle.putLong(KEY_EVENT_SEQUENCE, event.sequence)
                bundle.putString(KEY_EVENT_TEXT, event.text)
            }
            is GenerationEvent.ReasoningDelta -> {
                bundle.putInt(KEY_EVENT_KIND, EVENT_REASONING)
                bundle.putLong(KEY_EVENT_SEQUENCE, event.sequence)
                bundle.putString(KEY_EVENT_TEXT, event.text)
            }
            is GenerationEvent.ToolCall -> {
                bundle.putInt(KEY_EVENT_KIND, EVENT_TOOL_CALL)
                bundle.putLong(KEY_EVENT_SEQUENCE, event.sequence)
                bundle.putString(KEY_EVENT_CALL_ID, event.callId)
                bundle.putString(KEY_EVENT_NAME, event.name)
                bundle.putString(KEY_EVENT_ARGUMENTS, event.argumentsJson)
            }
            is GenerationEvent.Completed -> {
                bundle.putInt(KEY_EVENT_KIND, EVENT_COMPLETED)
                bundle.putLong(KEY_EVENT_SEQUENCE, event.sequence)
                bundle.putString(KEY_EVENT_FINISH_REASON, event.finishReason)
            }
            is GenerationEvent.Failed -> {
                bundle.putInt(KEY_EVENT_KIND, EVENT_FAILED)
                bundle.putLong(KEY_EVENT_SEQUENCE, event.sequence)
                bundle.putString(KEY_EVENT_CODE, event.code)
                bundle.putString(KEY_EVENT_MESSAGE, event.message)
                bundle.putBoolean(KEY_EVENT_RETRYABLE, event.retryable)
            }
        }
        return runCatching {
            replyTo.send(Message.obtain(null, MSG_STREAM_EVENT).apply {
                arg1 = requestId
                data = bundle
            })
        }.isSuccess
    }

    override fun onCreate() {
        super.onCreate()
        symbiosis = NanoSymbioticController(
            context = applicationContext,
            storageDir = File(applicationContext.filesDir, "inference")
        )
        symbiosis.start(scope)

        val supportedAbis = android.os.Build.SUPPORTED_ABIS.toList()
        val nativeLibraryDir = File(applicationInfo.nativeLibraryDir)
        val cpuInfo = runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("")
        val workerExecutable = runCatching {
            ai.friday.assistant.model.asm.Aarch64AsmWorkerSelector.select(
                nativeLibraryDir = nativeLibraryDir,
                supportedAbis = supportedAbis,
                cpuInfo = cpuInfo
            )
        }.getOrElse { error ->
            runtimeUnavailableReason = error.message
                ?: "The packaged AArch64 inference worker is unavailable for this Android ABI."
            null
        }
        if (workerExecutable != null) {
            backend = ai.friday.assistant.model.asm.NanoAwareAarch64AsmBackend(
                context = applicationContext,
                workerExecutable = workerExecutable,
                workerSupportsQ4K = workerExecutable.name ==
                    ai.friday.assistant.model.asm.Aarch64AsmWorkerSelector.OPTIMIZED_WORKER
            ).also { it.attachNanoSymbiosis(symbiosis) }
        }
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    private fun requireBackend(): ai.friday.assistant.model.asm.NanoAwareAarch64AsmBackend =
        backend ?: throw IllegalStateException(
            runtimeUnavailableReason
                ?: "Friday's offline inference runtime is unavailable on this device ABI."
        )

    override fun onDestroy() {
        activeGenerations.values.forEach { it.cancel() }
        activeGenerations.clear()
        activePointEmbeddings.values.forEach { it.cancel() }
        activePointEmbeddings.clear()
        backend?.closeAll()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        internal data class RequestEnvelope(
            val operation: Int,
            val requestId: Int,
            val replyTo: Messenger?,
            val data: Bundle
        )

        /** Copy Message-owned state before the framework recycles its instance. */
        internal fun snapshotMessage(message: Message): RequestEnvelope = RequestEnvelope(
            operation = message.what,
            requestId = message.arg1,
            replyTo = message.replyTo,
            data = Bundle(message.data ?: Bundle())
        )

        const val MSG_LOAD = 1
        const val MSG_GENERATE = 2
        const val MSG_UNLOAD = 3
        const val MSG_RESPONSE = 100
        const val MSG_STREAM_EVENT = 101
        const val MSG_GENERATE_STREAM = 4
        const val MSG_CANCEL_REQUEST = 5
        const val MSG_INSPECT_RUNTIME = 6
        const val MSG_EMBED_POINT = 7
        const val KEY_RUNTIME_BACKEND_ID = "runtime_backend_id"
        const val KEY_RUNTIME_PROCESS_EPOCH = "runtime_process_epoch"
        const val KEY_RUNTIME_ACTIVE_MODELS = "runtime_active_models"
        const val KEY_RUNTIME_ACTIVE_GENERATIONS = "runtime_active_generations"
        const val KEY_RUNTIME_ACTIVE_POINT_EMBEDDINGS = "runtime_active_point_embeddings"
        const val KEY_RUNTIME_CAPABILITY_VERSION = "runtime_capability_version"
        const val KEY_RUNTIME_CAPABILITIES = "runtime_capabilities"
        const val KEY_RUNTIME_STATE = "runtime_state"
        const val KEY_RUNTIME_CAPTURED_AT = "runtime_captured_at"
        const val KEY_RUNTIME_WORKER_TELEMETRY = "runtime_worker_telemetry"
        const val KEY_OK = "ok"
        const val KEY_ERROR = "error"
        const val KEY_MODEL_ID = "model_id"
        const val KEY_RESOLVED_MODEL_ID = "resolved_model_id"
        const val KEY_MODEL_PATH = "model_path"
        const val KEY_PARAM_KEYS = "param_keys"
        const val KEY_PARAM_VALUES = "param_values"
        const val KEY_HANDLE_ID = "handle_id"
        const val KEY_AVAILABLE = "available"
        const val KEY_UNAVAILABLE_REASON = "unavailable_reason"
        const val KEY_PROMPT = "prompt"
        const val KEY_TEXT = "text"
        const val KEY_MAX_TOKENS = "max_tokens"
        const val KEY_EMBED_TEXTS = "embed_texts"
        const val KEY_EMBEDDING_BYTES = "embedding_bytes"
        const val KEY_TRACE_PARENT_ID = "trace_parent_id"
        const val KEY_EVENT_KIND = "event_kind"
        const val KEY_EVENT_SEQUENCE = "event_sequence"
        const val KEY_EVENT_TEXT = "event_text"
        const val KEY_EVENT_CALL_ID = "event_call_id"
        const val KEY_EVENT_NAME = "event_name"
        const val KEY_EVENT_ARGUMENTS = "event_arguments"
        const val KEY_EVENT_FINISH_REASON = "event_finish_reason"
        const val KEY_EVENT_CODE = "event_code"
        const val KEY_EVENT_MESSAGE = "event_message"
        const val KEY_EVENT_RETRYABLE = "event_retryable"
        const val EVENT_TEXT = 1
        const val EVENT_REASONING = 2
        const val EVENT_TOOL_CALL = 3
        const val EVENT_COMPLETED = 4
        const val EVENT_FAILED = 5
        const val MAX_PROMPT_CHARS = 60_000
    }
}
