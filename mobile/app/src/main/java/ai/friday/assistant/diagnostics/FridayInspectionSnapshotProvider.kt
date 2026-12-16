package ai.friday.assistant.diagnostics

import android.content.Context
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.env.AndroidHostSnapshot

/**
 * Captures only the strict live-inspection projection. It never exports the
 * richer support report or raw diagnostic/failure content; event evidence is
 * reduced to fixed enums and numeric timing/correlation fields.
 */
object FridayInspectionSnapshotProvider {
    fun capture(
        context: Context,
        inferenceRuntime: ai.friday.assistant.model.ModelBackendRuntimeSnapshot? = null
    ): FridayInspectionSnapshot {
        val host = AndroidHostSnapshot.capture(context.applicationContext, BuildConfig.SOURCE_REVISION)
        val developmentDirectory = java.io.File(context.applicationContext.filesDir, "friday-development")
        val hostBootstrap = runCatching {
            org.json.JSONObject(java.io.File(developmentDirectory, "host-bootstrap.json").readText(Charsets.UTF_8))
        }.getOrNull()?.takeIf {
            it.optString("source_revision") == BuildConfig.SOURCE_REVISION
        }
        val modelBootstrap = runCatching {
            org.json.JSONObject(java.io.File(developmentDirectory, "model-bootstrap.json").readText(Charsets.UTF_8))
        }.getOrNull()?.takeIf {
            it.optString("source_revision") == BuildConfig.SOURCE_REVISION
        }
        val capacity = hostBootstrap?.optJSONObject("capacity")
        val nativeInferenceLibraryPresent = capacity?.takeIf {
            it.has("native_inference_library_present")
        }?.optBoolean("native_inference_library_present")
        // Model import can finish after the boot-time host-capacity report was
        // written. Count the current private-vault markers directly so remote
        // inspection never reports a stale boot-time GGUF count as live truth.
        val modelLibrary = ai.friday.assistant.model.storage.OfflineModelLibrary.shared(context.applicationContext)
        val installedCatalogGgufCount = ai.friday.assistant.model.storage.OfflineModelCatalog.all
            .count { asset -> modelLibrary.isInstalled(asset) }
        val importedRecords = ai.friday.assistant.model.storage.UniversalGgufImporter(context.applicationContext).installed()
        val importedRoot = java.io.File(context.applicationContext.filesDir, "models/imported")
        val importedGgufFileCount = importedRecords.count { record ->
            runCatching {
                val file = ai.friday.assistant.model.storage.ImportedModelVaultPathPolicy.resolve(
                    vaultRoot = importedRoot,
                    candidate = java.io.File(importedRoot, record.fileName),
                    expectedFileName = record.fileName
                )
                file != null && file.isFile && file.canRead() && file.length() == record.bytes
            }.getOrDefault(false)
        }
        val installedGgufCount = installedCatalogGgufCount + importedGgufFileCount
        // Read the same process-wide StateFlow observed by ModelScreen. This is
        // live importer state, not a separately reconstructed or simulated status.
        val modelImport = modelLibrary.state.value
        val modelBootstrapState = FridayInspectionSnapshot.closedModelBootstrapState(
            modelBootstrap?.optString("state")
        )
        // Resident inference runs in the isolated :inference process. The
        // active HTTP provider's health flow does not describe that backend.
        val modelManager = FridayEngine.modelManager
        val modelStatus = modelRuntimeStatus(
            modelManagerAvailable = modelManager != null,
            localModelAvailable = modelManager?.let { manager ->
                manager.isTierAvailable(ai.friday.assistant.model.ModelTier.RESIDENT) ||
                    manager.isTierAvailable(ai.friday.assistant.model.ModelTier.ON_DEMAND_REASONING)
            } == true,
            bootstrapState = modelBootstrapState
        )
        val batteryStatus = when {
            host.batteryPercent == null -> "unknown"
            host.batteryPercent >= 15 -> "ready"
            else -> "unavailable"
        }
        val voiceHost = runCatching { FridayEngine.getVoiceOrganismHost() }.getOrNull()
        val voiceSubstrate = voiceHost?.state?.value
        val voiceState = voiceHost?.voiceState?.value
        val voiceRuntimeStatus = voiceRuntimeStatus(
            voiceSubstrate?.state?.name,
            voiceState?.name
        )
        // Match production exactly: Friday creates only Android's on-device recognizer.
        val onDeviceSpeechAvailable = runCatching {
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(context.applicationContext)
        }.getOrNull()
        val speechStatus = speechRecognitionStatus(onDeviceSpeechAvailable)
        val systemTtsEnginePresent = runCatching {
            val intent = android.content.Intent(android.speech.tts.TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            context.packageManager.queryIntentServices(intent, 0).isNotEmpty()
        }.getOrNull()
        val voiceLifecycleEvents = ai.friday.assistant.voice.VoiceTurnLifecycleDiagnostics.recorder.snapshot()
        val voiceLifecycleStageCounts = voiceLifecycleEvents.groupingBy { it.stage.name }.eachCount()
        val voicePrefs = context.applicationContext.getSharedPreferences("friday_voice_diagnostics", android.content.Context.MODE_PRIVATE)
        val sttFailureCount = voicePrefs.getInt("stt_failure_count", 0).coerceAtLeast(0)
        val sttLastFailureCode = voicePrefs.getString("last_stt_failure_code", "UNKNOWN") ?: "UNKNOWN"
        val voiceModelInventory = runCatching {
            val capabilities = voiceHost?.capabilitiesJson()?.let { org.json.JSONObject(it) }
            val models = capabilities?.optJSONArray("models") ?: org.json.JSONArray()
            val providers = capabilities?.optJSONArray("providers") ?: org.json.JSONArray()
            org.json.JSONObject()
                .put("models", models)
                .put("providers", org.json.JSONArray().apply {
                    for (index in 0 until providers.length()) {
                        val item = providers.optJSONObject(index) ?: continue
                        put(org.json.JSONObject()
                            .put("id", item.optString("id").take(64))
                            .put("offline", item.optBoolean("offline"))
                            .put("languages", item.optJSONArray("languages") ?: org.json.JSONArray()))
                    }
                })
        }.getOrNull()
        // Only aggregate counts cross the inspection boundary. Read the bounded
        // lifecycle journal and filenames/metadata; never forward raw event or
        // crash contents, exception text, stack traces or conversation data.
        val diagnosticsDirectory = java.io.File(context.applicationContext.filesDir, "diagnostics")
        val turnEvents = runCatching {
            TurnDiagnosticJournal(diagnosticsDirectory).snapshot()
        }.getOrDefault(emptyList())
        val eventCount = turnEvents.size
        val stageCounts = TurnDiagnosticJournal.Stage.values().associate { stage ->
            stage.name to turnEvents.count { it.stage == stage }
        }
        val routeCounts = TurnDiagnosticJournal.Route.values().associate { route ->
            route.name to turnEvents.count { it.route == route }
        }
        val outcomeCounts = TurnDiagnosticJournal.Outcome.values().associate { outcome ->
            outcome.name to turnEvents.count { it.outcome == outcome }
        }
        val crashCount = diagnosticsDirectory.listFiles { file ->
            file.isFile && file.name.startsWith("last-crash-") && file.name.endsWith(".json")
        }?.size ?: 0
        val processExitRecords = runCatching {
            ProcessExitDiagnostics.readSummary(context.applicationContext)
        }.getOrElse { org.json.JSONArray() }
        val processExitCount = processExitRecords.length()
        val exitReasons = listOf(
            "ANR", "CRASH", "NATIVE_CRASH", "LOW_MEMORY", "EXCESSIVE_RESOURCE",
            "INITIALIZATION_FAILURE", "DEPENDENCY_DIED", "APP_FREEZER", "PERMISSION_CHANGE",
            "PACKAGE_UPDATED", "USER_REQUESTED", "USER_STOPPED", "OS_SIGNAL", "SELF_EXIT", "OTHER"
        )
        val exitReasonCounts = exitReasons.associateWith { reason ->
            (0 until processExitRecords.length()).count { index ->
                val raw = processExitRecords.optJSONObject(index)?.optString("reason").orEmpty()
                (raw.takeIf { it in exitReasons } ?: "OTHER") == reason
            }
        }
        val counts = aggregateDiagnosticCounts(eventCount, crashCount, processExitCount)
        return FridayInspectionSnapshot(
            capturedAtEpochMs = System.currentTimeMillis(),
            deviceCaptureAtEpochMs = host.capturedAtEpochMs,
            sourceRevision = host.sourceRevision.takeIf { it.matches(Regex("[0-9a-fA-F]{40}")) }
                ?.lowercase() ?: "unknown",
            appVersionName = host.appVersionName.takeIf {
                it.matches(Regex("[A-Za-z0-9.+_-]{1,40}"))
            } ?: "unknown",
            appVersionCode = host.appVersionCode,
            androidApi = host.apiLevel,
            network = if (host.networkTransport == "offline") "unavailable" else "ready",
            battery = batteryStatus,
            shizuku = if (host.shizukuBinderReachable) "ready" else "unavailable",
            microphonePermission = if (host.permissions["record_audio"] == true) "ready" else "permission_required",
            speechRecognition = speechStatus,
            onDeviceSpeechRecognitionAvailable = onDeviceSpeechAvailable,
            systemTtsEnginePresent = systemTtsEnginePresent,
            voiceModelInventory = voiceModelInventory,
            voiceTurnEventCount = voiceLifecycleEvents.size,
            voiceTurnStageCounts = voiceLifecycleStageCounts,
            sttFailureCount = sttFailureCount,
            sttLastFailureCode = sttLastFailureCode,
            voiceRuntime = voiceRuntimeStatus,
            voiceHostState = voiceSubstrate?.state?.name ?: "UNKNOWN",
            voiceState = voiceState?.name ?: "UNKNOWN",
            voiceRestartCount = voiceSubstrate?.restartCount ?: 0,
            voicePingLatencyMs = voiceSubstrate?.pingLatencyMs,
            modelRuntime = modelStatus,
            nativeInferenceLibraryPresent = nativeInferenceLibraryPresent,
            installedGgufCount = installedGgufCount,
            installedCatalogGgufCount = installedCatalogGgufCount,
            importedGgufFileCount = importedGgufFileCount,
            modelImportPhase = modelImport.phase.name,
            modelImportModelId = modelImport.modelId,
            modelImportBytesProcessed = modelImport.importedBytes,
            modelImportExpectedBytes = modelImport.expectedBytes.takeIf { it > 0L },
            modelImportActive = modelImport.isActive,
            modelImportErrorPresent = modelImport.error != null,
            modelImportErrorCode = modelImport.errorCode,
            modelImportFailurePhase = modelImport.failurePhase,
            modelBootstrapState = modelBootstrapState,
            inferenceRuntimeState = inferenceRuntime?.state?.name ?: "UNKNOWN",
            inferenceBackendId = inferenceRuntime?.backendId,
            inferenceActiveModelCount = inferenceRuntime?.activeModelCount ?: 0,
            inferenceActiveGenerationCount = inferenceRuntime?.activeGenerationCount ?: 0,
            inferenceCapabilities = inferenceRuntime?.capabilities?.supported?.map { it.name }?.toSet().orEmpty(),
            inferenceActivePointEmbeddingCount = inferenceRuntime?.activePointEmbeddingCount ?: 0,
            availableMemoryBytes = host.availableRamBytes,
            availableStorageBytes = host.appStorageAvailableBytes,
            eventCount = counts.first,
            failureCount = counts.second,
            turnStageCounts = stageCounts,
            turnRouteCounts = routeCounts,
            turnOutcomeCounts = outcomeCounts,
            processExitReasonCounts = exitReasonCounts,
            recentTurnEvents = turnEvents.takeLast(FridayInspectionSnapshot.MAX_REMOTE_TURN_EVENTS),
            liveCapabilityInventory = LiveCapabilityInventory.capture(
                capturedAtEpochMs = System.currentTimeMillis(),
                sourceRevision = host.sourceRevision
            ),
            managedOperation = modelLibrary.operationState.value,
            engineeringCommandQueue = FridayEngineeringQueueSnapshot.capture(context.applicationContext)
        )
    }

    /** Pure projection used by tests; only aggregate counts leave the handset. */
    internal fun aggregateDiagnosticCounts(
        turnEvents: Int,
        crashRecords: Int,
        processExitRecords: Int
    ): Pair<Int, Int> =
        turnEvents.coerceAtLeast(0) to
            (crashRecords.coerceAtLeast(0) + processExitRecords.coerceAtLeast(0))
    /** Uses the backend's live availability, not the unrelated active HTTP provider. */
    internal fun modelRuntimeStatus(
        modelManagerAvailable: Boolean,
        localModelAvailable: Boolean,
        bootstrapState: String = "UNKNOWN"
    ): String = when {
        localModelAvailable -> "ready"
        bootstrapState in setOf("ENGINE_INITIALIZATION_FAILED", "ENGINE_COMPOSITION_INCOMPLETE", "FAILED") -> "unavailable"
        bootstrapState in setOf("DOWNLOADING", "LOADING", "WAITING_FOR_ENGINE", "WAITING_FOR_HOST_REPORT") -> "starting"
        bootstrapState in setOf(
            "WAITING_FOR_NATIVE_RUNTIME", "WAITING_FOR_STORAGE", "WAITING_FOR_HOST_CAPACITY",
            "WAITING_FOR_SAFE_DOWNLOAD_WINDOW", "RETRYABLE_IO_FAILURE"
        ) -> "degraded"
        modelManagerAvailable -> "unavailable"
        else -> "unknown"
    }

    /** Maps actual voice supervisor state to a closed, privacy-safe status. */
    internal fun voiceRuntimeStatus(hostState: String?, voiceState: String?): String = when {
        hostState == "BOUND" && voiceState in setOf("READY", "BUSY") -> "ready"
        voiceState == "DEGRADED" -> "degraded"
        hostState == "BINDING" || hostState == "REBINDING" ||
            voiceState == "STARTING" || voiceState == "RESTARTING" -> "starting"
        hostState == "DISABLED" || voiceState == "FAILED" -> "unavailable"
        hostState == "OFFLINE" || voiceState == "CREATED" || voiceState == "STOPPED" -> "idle"
        else -> "unknown"
    }

    /** Null means the Android recognizer capability could not be queried. */
    internal fun speechRecognitionStatus(available: Boolean?): String = when (available) {
        true -> "ready"
        false -> "unavailable"
        null -> "unknown"
    }

}
