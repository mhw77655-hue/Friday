package ai.friday.assistant.model

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Main-process proxy for the isolated :inference service. Model weights and
 * JNI handles never enter the UI process. Process death invalidates all handles
 * and the next request can bind a fresh service instance.
 */
class ProcessIsolatedModelBackend(context: Context) : StreamingModelBackend, ModelBackendRuntimeDiagnostics, PointEmbeddingModelBackend {
    private val appContext = context.applicationContext
    private val bindMutex = Mutex()
    private val requestIds = AtomicInteger(1)
    private val pending = ConcurrentHashMap<Int, Continuation<Bundle>>()
    private val streamChannels = ConcurrentHashMap<Int, Channel<GenerationEvent>>()
    private val knownHandles = ConcurrentHashMap<ModelHandle, Boolean>()
    private val unavailableReasons = ConcurrentHashMap<ModelHandle, String>()
    private val resolvedModelIds = ResolvedModelIdentityStore()

    @Volatile private var remote: Messenger? = null
    @Volatile private var connection: ServiceConnection? = null

    private val clientMessenger = Messenger(Handler(Looper.getMainLooper()) { message ->
        when (message.what) {
            InferenceService.MSG_RESPONSE -> {
                pending.remove(message.arg1)?.let { continuation ->
                    val data = message.data ?: Bundle()
                    if (data.getBoolean(InferenceService.KEY_OK, false)) {
                        continuation.resume(data)
                    } else {
                        continuation.resumeWithException(
                            IllegalStateException(data.getString(InferenceService.KEY_ERROR) ?: "Inference service failed.")
                        )
                    }
                }
            }
            InferenceService.MSG_STREAM_EVENT -> {
                val channel = streamChannels[message.arg1]
                if (channel != null) {
                    val event = decodeGenerationEvent(message.data ?: Bundle())
                    if (event != null) {
                        val delivery = channel.trySend(event)
                        if (delivery.isFailure) {
                            channel.close(
                                delivery.exceptionOrNull()
                                    ?: IllegalStateException("Inference stream exceeded its bounded IPC buffer.")
                            )
                        } else if (event is GenerationEvent.Completed || event is GenerationEvent.Failed) {
                            channel.close()
                        }
                    }
                }
            }
        }
        true
    })

    private suspend fun connect(): Messenger {
        remote?.let { return it }
        return bindMutex.withLock {
            remote?.let { return@withLock it }
            suspendCancellableCoroutine { continuation ->
                val serviceConnection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: android.os.IBinder?) {
                        val messenger = runCatching { Messenger(binder) }.getOrElse {
                            if (continuation.isActive) continuation.resumeWithException(it)
                            return
                        }
                        remote = messenger
                        connection = this
                        if (continuation.isActive) continuation.resume(messenger)
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        remote = null
                        connection = null
                        knownHandles.clear()
                        unavailableReasons.clear()
                        resolvedModelIds.clear()
                        val failure = IllegalStateException("Friday's isolated inference process stopped.")
                        pending.values.toList().forEach { it.resumeWithException(failure) }
                        pending.clear()
                        streamChannels.values.forEach { it.close(failure) }
                        streamChannels.clear()
                    }

                    override fun onBindingDied(name: ComponentName?) {
                        onServiceDisconnected(name)
                    }

                    override fun onNullBinding(name: ComponentName?) {
                        onServiceDisconnected(name)
                    }
                }
                val bound = appContext.bindService(
                    Intent(appContext, InferenceService::class.java),
                    serviceConnection,
                    Context.BIND_AUTO_CREATE
                )
                if (!bound) {
                    continuation.resumeWithException(
                        IllegalStateException("Android refused to start Friday's inference process.")
                    )
                } else {
                    continuation.invokeOnCancellation {
                        // Keep a successful binding alive for subsequent turns.
                        // If connection never completes, the service is still unbound.
                        if (remote == null) runCatching { appContext.unbindService(serviceConnection) }
                    }
                }
            }
        }
    }

    private suspend fun request(operation: Int, data: Bundle, cancelOnCancellation: Boolean = false): Bundle {
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.currentTraceId()?.let {
            data.putString(InferenceService.KEY_TRACE_PARENT_ID, it)
        }
        val messenger = connect()
        val requestId = requestIds.getAndIncrement()
        return suspendCancellableCoroutine { continuation ->
            pending[requestId] = continuation
            continuation.invokeOnCancellation {
                pending.remove(requestId)
                if (cancelOnCancellation) {
                    runCatching {
                        messenger.send(Message.obtain(null, InferenceService.MSG_CANCEL_REQUEST).apply {
                            arg1 = requestId
                        })
                    }
                }
            }
            try {
                messenger.send(Message.obtain(null, operation).apply {
                    arg1 = requestId
                    replyTo = clientMessenger
                    this.data = data
                })
            } catch (error: RemoteException) {
                pending.remove(requestId)
                continuation.resumeWithException(error)
            }
        }
    }

    override suspend fun loadModel(config: ModelBackendConfig): ModelHandle {
        val data = Bundle().apply {
            putString(InferenceService.KEY_MODEL_ID, config.modelId)
            putString(InferenceService.KEY_MODEL_PATH, config.modelPath)
            putStringArray(InferenceService.KEY_PARAM_KEYS, config.params.keys.toTypedArray())
            putStringArray(InferenceService.KEY_PARAM_VALUES, config.params.values.toTypedArray())
        }
        val response = request(InferenceService.MSG_LOAD, data)
        val handle = ModelHandle(response.getLong(InferenceService.KEY_HANDLE_ID), config.modelId)
        val serviceAvailable = response.getBoolean(InferenceService.KEY_AVAILABLE, false)
        val resolvedModelId = response.getString(InferenceService.KEY_RESOLVED_MODEL_ID)
        val identityRecorded = serviceAvailable && resolvedModelIds.record(handle, resolvedModelId)
        knownHandles[handle] = identityRecorded
        if (identityRecorded) {
            unavailableReasons.remove(handle)
        } else {
            resolvedModelIds.remove(handle)
            if (serviceAvailable) {
                // Fail closed and release a service handle that cannot be tied to
                // the concrete model selected by the production backend.
                try {
                    request(InferenceService.MSG_UNLOAD, Bundle().apply {
                        putLong(InferenceService.KEY_HANDLE_ID, handle.id)
                    })
                } catch (_: Exception) {
                    // The service may already have disconnected; its teardown owns cleanup.
                }
            }
            unavailableReasons[handle] = response.getString(InferenceService.KEY_UNAVAILABLE_REASON)
                ?: if (serviceAvailable) {
                    "The isolated inference service did not report the resolved model identity."
                } else {
                    "The isolated inference service did not make the selected model available."
                }
        }
        return handle
    }

    override suspend fun generate(handle: ModelHandle, prompt: String): String =
        generate(handle, prompt, ModelGenerationOptions.DEFAULT)

    override suspend fun generate(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): String {
        if (!knownHandles.containsKey(handle)) throw IllegalStateException("Inference handle is not loaded.")
        return request(InferenceService.MSG_GENERATE, Bundle().apply {
            putLong(InferenceService.KEY_HANDLE_ID, handle.id)
            putString(InferenceService.KEY_PROMPT, prompt)
            putInt(InferenceService.KEY_MAX_TOKENS, options.maxTokens ?: -1)
        }).getString(InferenceService.KEY_TEXT).orEmpty()
    }

    override suspend fun embedPoints(handle: ModelHandle, texts: List<String>): List<FloatArray> {
        if (knownHandles[handle] != true) {
            throw IllegalStateException("Inference handle is not available for point embeddings.")
        }
        require(texts.isNotEmpty() && texts.size <= ai.friday.assistant.model.asm.AsmWorkerProtocol.MAX_POINT_TEXTS)
        val response = request(
            InferenceService.MSG_EMBED_POINT,
            Bundle().apply {
                putLong(InferenceService.KEY_HANDLE_ID, handle.id)
                putStringArray(InferenceService.KEY_EMBED_TEXTS, texts.toTypedArray())
            },
            cancelOnCancellation = true
        )
        val bytes = response.getByteArray(InferenceService.KEY_EMBEDDING_BYTES)
            ?: throw IllegalStateException("Inference service omitted point embedding bytes.")
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(buffer.remaining() >= 8) { "Point embedding response is truncated." }
        val count = buffer.int
        val dimension = buffer.int
        require(count == texts.size) { "Point embedding count does not match the request." }
        require(dimension in 1..ai.friday.assistant.model.asm.AsmWorkerProtocol.MAX_HIDDEN_DIMENSION) {
            "Point embedding dimension is outside the supported bound."
        }
        require(buffer.remaining() == count * dimension * Float.SIZE_BYTES) {
            "Point embedding payload length does not match its dimensions."
        }
        return List(count) {
            FloatArray(dimension) {
                buffer.float.also { value ->
                    require(value.isFinite()) { "Point embedding contains a non-finite value." }
                }
            }
        }
    }

    override fun capabilities(): ModelBackendCapabilities = ModelBackendCapabilities(
        supported = setOf(
            ModelBackendCapability.STREAMING,
            ModelBackendCapability.NATIVE_CANCELLATION,
            ModelBackendCapability.RUNTIME_DIAGNOSTICS,
            ModelBackendCapability.PER_REQUEST_GENERATION_OPTIONS,
            ModelBackendCapability.POINT_EMBEDDINGS
        )
    )

    override suspend fun runtimeSnapshot(): ModelBackendRuntimeSnapshot {
        val response = request(InferenceService.MSG_INSPECT_RUNTIME, Bundle())
        val advertised = response.getStringArray(InferenceService.KEY_RUNTIME_CAPABILITIES)
            .orEmpty()
            .mapNotNull { runCatching { ModelBackendCapability.valueOf(it) }.getOrNull() }
            .toSet()
        val descriptor = ModelBackendCapabilities(
            contractVersion = response.getInt(
                InferenceService.KEY_RUNTIME_CAPABILITY_VERSION,
                ModelBackendCapabilities.CURRENT_CONTRACT_VERSION
            ),
            supported = advertised
        )
        return ModelBackendRuntimeSnapshot(
            backendId = response.getString(InferenceService.KEY_RUNTIME_BACKEND_ID) ?: "unknown",
            processEpoch = response.getString(InferenceService.KEY_RUNTIME_PROCESS_EPOCH) ?: "unknown",
            activeModelCount = response.getInt(InferenceService.KEY_RUNTIME_ACTIVE_MODELS, 0),
            activeGenerationCount = response.getInt(InferenceService.KEY_RUNTIME_ACTIVE_GENERATIONS, 0),
            capabilities = descriptor,
            state = runCatching {
                ModelBackendRuntimeState.valueOf(response.getString(InferenceService.KEY_RUNTIME_STATE) ?: "UNKNOWN")
            }.getOrDefault(ModelBackendRuntimeState.UNKNOWN),
            capturedAtEpochMs = response.getLong(InferenceService.KEY_RUNTIME_CAPTURED_AT, 0L),
            unavailableReason = response.getString(InferenceService.KEY_ERROR)?.take(512),
            activePointEmbeddingCount = response.getInt(
                InferenceService.KEY_RUNTIME_ACTIVE_POINT_EMBEDDINGS, 0
            ),
            workerTelemetry = response.getBundle(InferenceService.KEY_RUNTIME_WORKER_TELEMETRY)
                ?.let { WorkerProcessTelemetrySnapshot.fromBundle(it) }
        )
    }

    override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> =
        generateStream(handle, prompt, ModelGenerationOptions.DEFAULT)

    override fun generateStream(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): Flow<GenerationEvent> = channelFlow {
        if (knownHandles[handle] != true) {
            throw IllegalStateException("Inference handle is not available for streaming.")
        }
        val messenger = connect()
        val requestId = requestIds.getAndIncrement()
        val events = Channel<GenerationEvent>(Channel.BUFFERED)
        streamChannels[requestId] = events
        var terminalReceived = false
        try {
            messenger.send(Message.obtain(null, InferenceService.MSG_GENERATE_STREAM).apply {
                arg1 = requestId
                replyTo = clientMessenger
                data = Bundle().apply {
                    putLong(InferenceService.KEY_HANDLE_ID, handle.id)
                    putString(InferenceService.KEY_PROMPT, prompt)
                    putInt(InferenceService.KEY_MAX_TOKENS, options.maxTokens ?: -1)
                    ai.friday.assistant.diagnostics.FridayRuntimeTrace.currentTraceId()?.let {
                        putString(InferenceService.KEY_TRACE_PARENT_ID, it)
                    }
                }
            })
            for (event in events) {
                send(event)
                if (event is GenerationEvent.Completed || event is GenerationEvent.Failed) {
                    terminalReceived = true
                    break
                }
            }
        } finally {
            streamChannels.remove(requestId)
            events.close()
            if (!terminalReceived) {
                runCatching {
                    messenger.send(Message.obtain(null, InferenceService.MSG_CANCEL_REQUEST).apply {
                        arg1 = requestId
                    })
                }
            }
        }
    }

    private fun decodeGenerationEvent(data: Bundle): GenerationEvent? {
        val sequence = data.getLong(InferenceService.KEY_EVENT_SEQUENCE, -1L)
        if (sequence < 0L) return null
        return when (data.getInt(InferenceService.KEY_EVENT_KIND, -1)) {
            InferenceService.EVENT_TEXT -> GenerationEvent.TextDelta(
                sequence,
                data.getString(InferenceService.KEY_EVENT_TEXT).orEmpty()
            )
            InferenceService.EVENT_REASONING -> GenerationEvent.ReasoningDelta(
                sequence,
                data.getString(InferenceService.KEY_EVENT_TEXT).orEmpty()
            )
            InferenceService.EVENT_TOOL_CALL -> GenerationEvent.ToolCall(
                sequence,
                data.getString(InferenceService.KEY_EVENT_CALL_ID).orEmpty(),
                data.getString(InferenceService.KEY_EVENT_NAME).orEmpty(),
                data.getString(InferenceService.KEY_EVENT_ARGUMENTS).orEmpty()
            )
            InferenceService.EVENT_COMPLETED -> GenerationEvent.Completed(
                sequence,
                data.getString(InferenceService.KEY_EVENT_FINISH_REASON).orEmpty()
            )
            InferenceService.EVENT_FAILED -> GenerationEvent.Failed(
                sequence,
                data.getString(InferenceService.KEY_EVENT_CODE).orEmpty(),
                data.getString(InferenceService.KEY_EVENT_MESSAGE).orEmpty(),
                data.getBoolean(InferenceService.KEY_EVENT_RETRYABLE, false)
            )
            else -> null
        }
    }

    override suspend fun unloadModel(handle: ModelHandle) {
        if (!knownHandles.containsKey(handle)) return
        request(InferenceService.MSG_UNLOAD, Bundle().apply {
            putLong(InferenceService.KEY_HANDLE_ID, handle.id)
        })
        knownHandles.remove(handle)
        unavailableReasons.remove(handle)
        resolvedModelIds.remove(handle)
    }

    override fun isLoaded(handle: ModelHandle): Boolean = knownHandles.containsKey(handle)

    override fun isAvailable(handle: ModelHandle): Boolean = knownHandles[handle] == true

    override fun resolvedModelId(handle: ModelHandle): String? =
        if (isLoaded(handle) && isAvailable(handle)) resolvedModelIds.resolve(handle) else null

    override fun unavailableReason(handle: ModelHandle): String? = unavailableReasons[handle]
}
