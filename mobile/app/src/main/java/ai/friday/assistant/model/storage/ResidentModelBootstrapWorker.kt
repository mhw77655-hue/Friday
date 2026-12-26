package ai.friday.assistant.model.storage

import ai.friday.assistant.FridayEngine
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.model.ModelTier
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.asm.modelWorkingSetEstimate
import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * First-run resident model loading.
 *
 * Friday first measures the actual host, then loads only the pinned resident
 * model already provisioned in its private vault. This worker never downloads
 * weights; only the separate, owner-confirmed setup action may do that. It is
 * safe to run with all network interfaces disabled. Nano remeasures RAM/CPU/
 * thermal state using the parsed model working set before every load.
 */
internal fun residentBootstrapCandidates(
    installedAssetIds: Set<String>
): List<OfflineModelAsset> =
    listOf(OfflineModelCatalog.resident).filter { asset ->
        asset.id in installedAssetIds && !asset.sha256.isNullOrBlank()
    }

class ResidentModelBootstrapWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // WorkManager can launch this worker while Application.onCreate has
        // only queued FridayEngine.initAsync. Do not turn that normal startup
        // race into a 15-minute backoff before the first resident-model attempt.
        val readiness = FridayEngine.readinessGate.awaitTerminal(90_000L)
        when (readiness) {
            is ai.friday.assistant.EngineReadinessState.Ready -> Unit
            is ai.friday.assistant.EngineReadinessState.FailedToWake -> {
                val reason = "Friday engine failed to initialize; resident model loading cannot start (" +
                    readiness.error.javaClass.simpleName + ")."
                recordState("ENGINE_INITIALIZATION_FAILED", reason)
                return Result.failure(workDataOf("state" to "ENGINE_INITIALIZATION_FAILED", "reason" to reason))
            }
            else -> {
                val reason = "Friday engine did not become ready within 90 seconds; resident model setup will retry."
                recordState("WAITING_FOR_ENGINE", reason)
                return Result.retry()
            }
        }
        val manager = FridayEngine.modelManager ?: run {
            val reason = "Friday reported readiness without publishing its ModelManager."
            recordState("ENGINE_COMPOSITION_INCOMPLETE", reason)
            return Result.retry()
        }
        val resourceGovernor = FridayEngine.nanoSymbiosis ?: run {
            val reason = "Friday reported readiness without publishing its live resource governor."
            recordState("ENGINE_COMPOSITION_INCOMPLETE", reason)
            return Result.retry()
        }
        return try {
            val hostReportFile = File(applicationContext.filesDir, "friday-development/host-bootstrap.json")
            // Host discovery is a separate WorkManager task. It is normally
            // enqueued first, but WorkManager does not guarantee execution
            // order across independent unique-work chains. Wait for the exact
            // current-build report instead of failing immediately and entering
            // the long model-download retry backoff.
            val hostReport = kotlinx.coroutines.withTimeoutOrNull(60_000L) {
                var currentReport: JSONObject? = null
                while (currentReport == null) {
                    currentReport = runCatching {
                        if (!hostReportFile.isFile) null
                        else JSONObject(hostReportFile.readText(Charsets.UTF_8))
                    }.getOrNull()?.takeIf {
                        it.optString("source_revision") == BuildConfig.SOURCE_REVISION
                    }
                    if (currentReport == null) kotlinx.coroutines.delay(500L)
                }
                currentReport
            }
            if (hostReport == null) {
                val reason = "The host capability report for this APK was not ready within 60 seconds; model setup will retry."
                recordState("WAITING_FOR_HOST_REPORT", reason)
                return Result.retry()
            }
            val nativeInferencePresent = hostReport.optJSONObject("capacity")
                ?.optBoolean("native_inference_library_present") == true
            if (!nativeInferencePresent) {
                val reason = "This APK does not expose Friday's native inference runtime; model weights were not downloaded."
                recordState("WAITING_FOR_NATIVE_RUNTIME", reason)
                return Result.success(workDataOf("state" to "WAITING_FOR_NATIVE_RUNTIME", "reason" to reason))
            }

            val modelLibrary = OfflineModelLibrary.shared(applicationContext)
            // Bootstrap only consumes a model that the explicit download/import
            // transaction has fully verified and atomically installed.
            val installedAssetIds = mutableSetOf<String>()
            for (asset in listOf(OfflineModelCatalog.resident)) {
                if (modelLibrary.isVerifiedInstalled(asset)) installedAssetIds += asset.id
            }
            val candidates = residentBootstrapCandidates(installedAssetIds)
            if (candidates.isEmpty()) {
                val reason = "No verified Qwen3 resident model is installed. Use the owner-confirmed Download verified model action or import the pinned GGUF from device storage. Bootstrap itself never downloads."
                recordState("WAITING_FOR_LOCAL_MODEL", reason)
                return Result.success(workDataOf("state" to "WAITING_FOR_LOCAL_MODEL", "reason" to reason))
            }
            val asset = candidates.first()
            val modelFile = modelLibrary.installedFile(asset)
            check(modelFile.isFile && modelLibrary.isVerifiedInstalled(asset)) {
                "The resident model is missing its verified GGUF marker."
            }
            val inspection = GgufInspector.inspect(modelFile)
            val compatibilityFailure = Aarch64GgufRuntimeCapabilities.rejectionReason(inspection)
            check(compatibilityFailure == null) {
                "The resident GGUF is incompatible with Friday's packaged AArch64 worker: ${compatibilityFailure ?: "unsupported model"}"
            }
            // The converter streams one tensor row at a time and writes an immutable
            // app-private artifact. The pinned output digest is checked before the
            // working-set profile is allowed to count any matrix bytes as file-backed.
            val nativeArtifact = modelLibrary.ensureNativeArtifact(asset)
            check(modelLibrary.isVerifiedNativeArtifact(asset) && nativeArtifact.file.isFile) {
                "The resident model's native ASMBIN artifact is not fully verified."
            }
            val nativeProfile = inspection.runtimeMemoryProfile.withVerifiedNativeAsmbin(nativeArtifact)
            val workingSet = modelWorkingSetEstimate(
                modelFile.length(),
                nativeProfile
            )
            check(workingSet.complete) {
                "The resident GGUF has an incomplete runtime memory estimate; admission was refused."
            }
            val gate = resourceGovernor.admitModel(
                workingSet = workingSet,
                requestedContextTokens = RESIDENT_CONTEXT_TOKENS
            )
            if (!gate.allowed) {
                val reason = "Current live RAM, CPU, thermal or parsed model working-set conditions cannot safely admit the resident model; Friday will remeasure automatically."
                recordState("WAITING_FOR_HOST_CAPACITY", reason)
                return Result.retry()
            }

            recordState("LOADING", "Verified local resident weights are installed; Friday is attempting the live model load.")

            // The inference backend independently admits and verifies the load.
            manager.request(
                role = OrganRole.RESIDENT,
                task = "first-run-resident-model",
                modelId = "friday-resident:latest"
            )
            check(manager.isTierAvailable(ModelTier.RESIDENT)) {
                "The local AArch64 inference worker did not load the resident model."
            }

            recordState(
                "MODEL_READY",
                "The pinned resident model passed SHA-256 verification and loaded through Friday's inference backend."
            )
            // The local planner can now begin decomposing the canonical work queue.
            ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker.wakeAfterResourceChange(applicationContext)
            Result.success(
                workDataOf(
                    "state" to "MODEL_READY",
                    "model_id" to asset.id,
                    "model_bytes" to modelFile.length(),
                    "model_sha256" to asset.sha256,
                    "native_artifact_bytes" to nativeArtifact.bytes,
                    "native_artifact_sha256" to nativeArtifact.sha256
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (transient: IOException) {
            val reason = transient.message ?: "temporary local model I/O failure"
            recordState("RETRYABLE_IO_FAILURE", reason)
            setProgress(workDataOf("reason" to reason))
            Result.retry()
        } catch (error: Exception) {
            val reason = error.message ?: error.javaClass.simpleName
            recordState("FAILED", reason)
            Result.failure(workDataOf("state" to "FAILED", "reason" to reason))
        }
    }

    private fun recordState(state: String, reason: String) {
        runCatching {
            val directory = File(applicationContext.filesDir, "friday-development")
            if (!directory.exists()) directory.mkdirs()
            val report = JSONObject()
                .put("schema_version", 1)
                .put("source_revision", BuildConfig.SOURCE_REVISION)
                .put("state", state)
                .put("reason", reason.take(500))
                .put("updated_at_epoch_ms", System.currentTimeMillis())
            val target = File(directory, "model-bootstrap.json")
            val temp = File(directory, "model-bootstrap.json.tmp")
            temp.writeText(report.toString(2), Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "friday-resident-model-bootstrap"
        private const val PERIODIC_WORK_NAME = "friday-resident-model-bootstrap-periodic"
        private const val RESIDENT_CONTEXT_TOKENS = 512
        private const val RETRY_BACKOFF_MINUTES = 15L

        fun enqueue(context: Context) {
            val manager = WorkManager.getInstance(context)
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()
            // Bootstrap only loads an already-verified local file; it never starts a download.
            val initial = OneTimeWorkRequestBuilder<ResidentModelBootstrapWorker>()
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    RETRY_BACKOFF_MINUTES,
                    TimeUnit.MINUTES
                )
                .build()
            manager.enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, initial)
            val periodic = PeriodicWorkRequestBuilder<ResidentModelBootstrapWorker>(
                12, TimeUnit.HOURS
            ).setConstraints(constraints).build()
            manager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic
            )
        }
    }
}
