import { createPublicKey, timingSafeEqual, verify } from "node:crypto";

export const SNAPSHOT_SCHEMA = "friday-live-inspection-v1";
export const SNAPSHOT_SCHEMA_V2 = "friday-live-inspection-v2";
export const SNAPSHOT_SCHEMA_V3 = "friday-live-inspection-v3";
export const SNAPSHOT_SCHEMA_V4 = "friday-live-inspection-v4";
export const SNAPSHOT_SCHEMA_V5 = "friday-live-inspection-v5";
export const MAX_SNAPSHOT_AGE_MS = 90_000;
export const ALLOWED_STATUSES = new Set([
  "ready", "starting", "idle", "permission_required", "unavailable", "unknown", "degraded"
]);

const SNAPSHOT_KEYS_V1 = [
  "schema", "captured_at_epoch_ms", "device_capture_at_epoch_ms",
  "source_revision", "app_version_name", "app_version_code", "android_api",
  "network", "battery", "shizuku", "microphone_permission",
  "speech_recognition", "voice_runtime", "model_runtime",
  "available_memory_bytes", "available_storage_bytes", "event_count",
  "failure_count", "privacy"
].sort();

const SNAPSHOT_KEYS_V2 = [
  ...SNAPSHOT_KEYS_V1.filter(key => key !== "privacy"),
  "native_inference_library_present", "installed_gguf_count", "model_import",
  "model_bootstrap_state", "voice_host_state", "voice_state",
  "voice_restart_count", "voice_ping_latency_ms", "privacy"
].sort();

const SNAPSHOT_KEYS_V3 = [
  ...SNAPSHOT_KEYS_V2.filter(key => key !== "privacy"),
  "inference_runtime_state", "inference_backend_id",
  "inference_active_model_count", "inference_active_generation_count",
  "inference_capabilities", "privacy"
].sort();

const SNAPSHOT_KEYS_V4 = [
  ...SNAPSHOT_KEYS_V3.filter(key => key !== "privacy"),
  "live_capability_inventory", "managed_operation", "privacy"
].sort();

// The v5 Android remote projection intentionally omits the richer v4
// capability inventory and managed-operation objects. It carries the v3
// operational projection plus privacy-safe queue counters only.
const SNAPSHOT_KEYS_V5_BASE = [
  ...SNAPSHOT_KEYS_V3.filter(key => key !== "privacy"),
  "engineering_command_queue", "network_semantics", "voice_runtime_semantics",
  "model_runtime_semantics", "inference_readiness", "installed_gguf_count_semantics",
  "installed_catalog_gguf_count", "imported_gguf_file_count",
  "on_device_speech_recognition_available", "speech_recognition_en_us",
  "speech_recognition_ar_eg", "system_tts_engine_present", "voice_model_inventory",
  "voice_turn_event_count", "voice_turn_stage_counts", "stt_failure_count",
  "stt_last_failure_code", "privacy"
].sort();

// v5 predates POINT activity telemetry on installed clients. Accept both the
// original exact v5 shape and the extended exact v5 shape; never accept arbitrary
// additional fields. Older clients project a zero active-embedding count.
const SNAPSHOT_KEYS_V5 = [
  ...SNAPSHOT_KEYS_V5_BASE.filter(key => key !== "privacy"),
  "inference_active_point_embedding_count", "privacy"
].sort();

const PRIVACY_KEYS_V1 = [
  "conversation_content_included", "transcripts_or_audio_included",
  "screen_or_notification_content_included", "personal_files_or_memory_included",
  "credentials_or_tokens_included", "raw_events_or_failure_messages_included"
].sort();

const PRIVACY_KEYS_V2 = [
  ...PRIVACY_KEYS_V1.filter(key => key !== "raw_events_or_failure_messages_included"),
  "model_import_error_text_included", "raw_events_or_failure_messages_included"
].sort();

const PRIVACY_KEYS_V4 = [
  "structured_turn_lifecycle_events_included",
  ...PRIVACY_KEYS_V2
].sort();

const MODEL_IMPORT_PHASES = new Set([
  "IDLE", "OPENING_SOURCE", "COPYING", "VERIFYING", "PROMOTING",
  "COMPLETE", "FAILED", "CANCELLED"
]);
const MODEL_IMPORT_ERROR_CODES = new Set([
  "SOURCE_ACCESS_DENIED", "SOURCE_OPEN_TIMEOUT", "SOURCE_READ_TIMEOUT",
  "PINNED_DIGEST_NOT_CONFIGURED", "SHA256_MISMATCH", "INVALID_GGUF_HEADER",
  "MODEL_FILE_TOO_SMALL", "INSUFFICIENT_PRIVATE_STORAGE", "SOURCE_OPEN_FAILED",
  "MODEL_PROMOTION_FAILED", "MODEL_IO_FAILURE", "MODEL_IMPORT_FAILED",
  "IMPORT_CANCELLED"
]);
const MODEL_BOOTSTRAP_STATES = new Set([
  "UNKNOWN", "ENGINE_INITIALIZATION_FAILED", "WAITING_FOR_ENGINE",
  "ENGINE_COMPOSITION_INCOMPLETE", "WAITING_FOR_HOST_REPORT",
  "WAITING_FOR_NATIVE_RUNTIME", "WAITING_FOR_STORAGE",
  "WAITING_FOR_HOST_CAPACITY", "WAITING_FOR_SAFE_DOWNLOAD_WINDOW",
  "DOWNLOADING", "LOADING", "MODEL_READY", "RETRYABLE_IO_FAILURE", "FAILED"
]);
const VOICE_HOST_STATES = new Set(["UNKNOWN", "OFFLINE", "BINDING", "BOUND", "REBINDING", "DISABLED"]);
const VOICE_STATES = new Set(["UNKNOWN", "CREATED", "STARTING", "READY", "BUSY", "DEGRADED", "FAILED", "RESTARTING", "STOPPED"]);

export function constantTimeEqual(left, right) {
  if (typeof left !== "string" || typeof right !== "string") return false;
  const a = Buffer.from(left, "utf8");
  const b = Buffer.from(right, "utf8");
  return a.length === b.length && timingSafeEqual(a, b);
}

export function verifyDeviceProof(publicKeyDerBase64, message, signatureBase64) {
  try {
    const publicKey = createPublicKey({
      key: Buffer.from(publicKeyDerBase64, "base64"),
      format: "der",
      type: "spki"
    });
    if (publicKey.asymmetricKeyType !== "ec" ||
        publicKey.asymmetricKeyDetails?.namedCurve !== "prime256v1") return false;
    return verify(
      "sha256",
      Buffer.from(message, "utf8"),
      publicKey,
      Buffer.from(signatureBase64, "base64")
    );
  } catch {
    return false;
  }
}

export function validateInspectionSnapshot(input, now = Date.now()) {
  if (!input || typeof input !== "object" || Array.isArray(input)) {
    throw new TypeError("Inspection snapshot must be an object.");
  }
  const keys = Object.keys(input).sort();
  // Early clients emitted the v4 field set while still labelling the envelope
  // v3. Accept only that exact allowlisted shape during migration.
  const hasV4Shape = JSON.stringify(keys) === JSON.stringify(SNAPSHOT_KEYS_V4);
  const isV5 = input.schema === SNAPSHOT_SCHEMA_V5;
  const isV4 = input.schema === SNAPSHOT_SCHEMA_V4 ||
    (input.schema === SNAPSHOT_SCHEMA_V3 && hasV4Shape);
  const isV3 = input.schema === SNAPSHOT_SCHEMA_V3 || isV4 || isV5;
  const isV2 = input.schema === SNAPSHOT_SCHEMA_V2 || isV3;
  const hasPointEmbeddingCount = Object.prototype.hasOwnProperty.call(
    input, "inference_active_point_embedding_count"
  );
  const expectedKeys = isV5
    ? (hasPointEmbeddingCount ? SNAPSHOT_KEYS_V5 : SNAPSHOT_KEYS_V5_BASE)
    : (isV4 ? SNAPSHOT_KEYS_V4 : (isV3 ? SNAPSHOT_KEYS_V3 : (isV2 ? SNAPSHOT_KEYS_V2 : SNAPSHOT_KEYS_V1)));
  const privacyKeys = isV4 ? PRIVACY_KEYS_V4 : (isV2 ? PRIVACY_KEYS_V2 : PRIVACY_KEYS_V1);
  if (JSON.stringify(keys) !== JSON.stringify(expectedKeys)) {
    throw new TypeError("Inspection snapshot contains missing or unapproved fields.");
  }
  if (![SNAPSHOT_SCHEMA, SNAPSHOT_SCHEMA_V2, SNAPSHOT_SCHEMA_V3, SNAPSHOT_SCHEMA_V4, SNAPSHOT_SCHEMA_V5].includes(input.schema)) {
    throw new TypeError("Unsupported inspection snapshot schema.");
  }

  const timestamp = finiteInteger(input.captured_at_epoch_ms, "captured_at_epoch_ms");
  const deviceTimestamp = finiteInteger(input.device_capture_at_epoch_ms, "device_capture_at_epoch_ms");
  if (timestamp <= 0 || deviceTimestamp <= 0 || timestamp > now + 30_000 || deviceTimestamp > now + 30_000) {
    throw new TypeError("Inspection snapshot timestamp is invalid.");
  }
  if (now - timestamp > MAX_SNAPSHOT_AGE_MS || now - deviceTimestamp > MAX_SNAPSHOT_AGE_MS) {
    throw new TypeError("Inspection snapshot is stale.");
  }

  const revision = input.source_revision;
  if (typeof revision !== "string" || !(revision === "unknown" || /^[0-9a-f]{40}$/.test(revision))) {
    throw new TypeError("Inspection source revision is invalid.");
  }
  const version = input.app_version_name;
  if (typeof version !== "string" || !(version === "unknown" || /^[A-Za-z0-9.+_-]{1,40}$/.test(version))) {
    throw new TypeError("Inspection app version is invalid.");
  }

  for (const field of [
    "network", "battery", "shizuku", "microphone_permission",
    "speech_recognition", "voice_runtime", "model_runtime"
  ]) {
    if (!ALLOWED_STATUSES.has(input[field])) throw new TypeError("Inspection status is invalid: " + field);
  }

  const numeric = {};
  for (const field of ["app_version_code", "android_api", "available_memory_bytes",
    "available_storage_bytes", "event_count", "failure_count"]) {
    numeric[field] = finiteInteger(input[field], field);
    if (numeric[field] < -1) throw new TypeError("Inspection numeric field is invalid: " + field);
  }

  if (!input.privacy || typeof input.privacy !== "object" || Array.isArray(input.privacy) ||
      JSON.stringify(Object.keys(input.privacy).sort()) !== JSON.stringify(privacyKeys) ||
      (isV4
        ? input.privacy.structured_turn_lifecycle_events_included !== true ||
          PRIVACY_KEYS_V4.filter(key => key !== "structured_turn_lifecycle_events_included")
            .some(key => input.privacy[key] !== false)
        : privacyKeys.some(key => input.privacy[key] !== false))) {
    throw new TypeError("Inspection privacy declaration is invalid.");
  }

  let pointEmbeddingCount = 0;
  if (isV5) {
    // Keep the Android v5 transport contract aligned with the exact remote
    // projection. These semantic labels prevent clients from interpreting
    // coarse readiness as proof of internet access or loaded inference.
    const expectedSemantics = {
      network_semantics: "active_transport_only_not_verified_internet",
      voice_runtime_semantics: "voice_host_and_state_only_not_end_to_end_audio_quality",
      model_runtime_semantics: "model_tier_availability_for_activation_not_proof_of_loaded_model",
      installed_gguf_count_semantics: "catalogue_plus_imported_private_vault_files_verified_by_path_and_size"
    };
    for (const [field, expected] of Object.entries(expectedSemantics)) {
      if (input[field] !== expected) {
        throw new TypeError("Inspection v5 semantics are invalid: " + field);
      }
    }
    for (const field of ["on_device_speech_recognition_available", "system_tts_engine_present"]) {
      if (input[field] !== null && typeof input[field] !== "boolean") {
        throw new TypeError("Inspection v5 voice availability is invalid: " + field);
      }
    }
    const speechSupportStates = new Set([
      "UNKNOWN", "CHECK_PENDING", "CHECK_ERROR", "CHECK_UNSUPPORTED", "SERVICE_UNAVAILABLE", "UNSUPPORTED_API",
      "INSTALLED_EXACT", "INSTALLED_LANGUAGE_ONLY", "PENDING_DOWNLOAD_EXACT",
      "PENDING_DOWNLOAD_LANGUAGE_ONLY", "DOWNLOADABLE_EXACT", "DOWNLOADABLE_LANGUAGE_ONLY",
      "UNSUPPORTED"
    ]);
    for (const field of ["speech_recognition_en_us", "speech_recognition_ar_eg"]) {
      if (!speechSupportStates.has(input[field])) {
        throw new TypeError("Inspection v5 speech language support is invalid: " + field);
      }
    }
    for (const field of ["voice_turn_event_count", "stt_failure_count"]) {
      if (!Number.isSafeInteger(input[field]) || input[field] < 0) {
        throw new TypeError("Inspection v5 voice counter is invalid: " + field);
      }
    }
    const sttFailureCodes = new Set([
      "UNKNOWN", "ON_DEVICE_UNAVAILABLE", "PLATFORM_RECOGNIZER_ERROR", "STT_TIMEOUT",
      "LOCAL_STT_FAILURE", "MIC_CAPTURE_FAILURE", "STT_FAILURE"
    ]);
    if (!sttFailureCodes.has(input.stt_last_failure_code)) {
      throw new TypeError("Inspection v5 STT failure code is invalid.");
    }
    const voiceTurnStages = new Set([
      "RECOGNIZER_CREATED", "SPEECH_SESSION_STARTED", "FINAL_TRANSCRIPT_RECEIVED",
      "EMPTY_RECOGNITION_RESULT", "RECOGNIZER_FAILED", "TURN_ACCEPTED",
      "COGNITION_COMPLETED", "REPLY_DELIVERED", "TTS_STARTED", "TTS_COMPLETED",
      "TTS_INTERRUPTED", "TURN_CANCELLED"
    ]);
    const stageCounts = input.voice_turn_stage_counts;
    if (!stageCounts || typeof stageCounts !== "object" || Array.isArray(stageCounts) ||
        Object.entries(stageCounts).some(([stage, count]) =>
          !voiceTurnStages.has(stage) || !Number.isSafeInteger(count) || count < 0) ||
        Object.values(stageCounts).reduce((sum, count) => sum + count, 0) !== input.voice_turn_event_count) {
      throw new TypeError("Inspection v5 voice turn stage counts are invalid.");
    }
    const inventory = input.voice_model_inventory;
    if (inventory !== null) {
      if (!inventory || typeof inventory !== "object" || Array.isArray(inventory) ||
          !["AVAILABLE", "UNAVAILABLE"].includes(inventory.status)) {
        throw new TypeError("Inspection v5 voice model inventory is invalid.");
      }
      if (inventory.status === "UNAVAILABLE") {
        if (JSON.stringify(Object.keys(inventory).sort()) !== JSON.stringify(["status"])) {
          throw new TypeError("Inspection v5 unavailable voice inventory shape is invalid.");
        }
      } else {
        const inventoryKeys = ["status", "speech_recognition", "models", "providers"].sort();
        if (JSON.stringify(Object.keys(inventory).sort()) !== JSON.stringify(inventoryKeys) ||
            !Array.isArray(inventory.models) || inventory.models.length > 128 ||
            !Array.isArray(inventory.providers) || inventory.providers.length > 128) {
          throw new TypeError("Inspection v5 voice inventory shape is invalid.");
        }
        const validLanguages = values => Array.isArray(values) && values.length <= 64 &&
          values.every(value => typeof value === "string" && /^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$/.test(value));
        const speech = inventory.speech_recognition;
        if (speech !== null &&
            (!speech || typeof speech !== "object" || Array.isArray(speech) ||
             JSON.stringify(Object.keys(speech).sort()) !== JSON.stringify(["languages", "offline", "provider"].sort()) ||
             typeof speech.provider !== "string" || !/^[a-z0-9._-]{1,64}$/.test(speech.provider) ||
             typeof speech.offline !== "boolean" || !validLanguages(speech.languages))) {
          throw new TypeError("Inspection v5 voice speech-recognition inventory is invalid.");
        }
        for (const model of inventory.models) {
          if (!model || typeof model !== "object" || Array.isArray(model) ||
              JSON.stringify(Object.keys(model).sort()) !== JSON.stringify(["id", "memoryMb", "present", "state"].sort()) ||
              typeof model.id !== "string" || !/^[a-z0-9._-]{1,64}$/.test(model.id) ||
              typeof model.state !== "string" || !/^[A-Z][A-Z0-9_]{0,39}$/.test(model.state) ||
              typeof model.present !== "boolean" ||
              !Number.isSafeInteger(model.memoryMb) || model.memoryMb < 0) {
            throw new TypeError("Inspection v5 voice model entry is invalid.");
          }
        }
        for (const provider of inventory.providers) {
          if (!provider || typeof provider !== "object" || Array.isArray(provider) ||
              JSON.stringify(Object.keys(provider).sort()) !== JSON.stringify(["id", "languages", "offline"].sort()) ||
              typeof provider.id !== "string" || !/^[a-z0-9._-]{1,64}$/.test(provider.id) ||
              typeof provider.offline !== "boolean" || !validLanguages(provider.languages)) {
            throw new TypeError("Inspection v5 voice provider entry is invalid.");
          }
        }
      }
    }
    for (const field of ["installed_catalog_gguf_count", "imported_gguf_file_count"]) {
      if (input[field] !== null &&
          (!Number.isSafeInteger(input[field]) || input[field] < 0)) {
        throw new TypeError("Inspection v5 model count is invalid: " + field);
      }
    }
    if (input.installed_gguf_count !== null &&
        input.installed_catalog_gguf_count !== null &&
        input.imported_gguf_file_count !== null &&
        input.installed_gguf_count !== input.installed_catalog_gguf_count + input.imported_gguf_file_count) {
      throw new TypeError("Inspection v5 model counts are inconsistent.");
    }
    pointEmbeddingCount = input.inference_active_point_embedding_count ?? 0;
    if (hasPointEmbeddingCount &&
        (!Number.isSafeInteger(pointEmbeddingCount) || pointEmbeddingCount < 0)) {
      throw new TypeError("Inspection v5 inference point embedding count is invalid.");
    }
    const expectedInferenceReadiness =
      input.inference_active_generation_count > 0 ? "generating" :
      pointEmbeddingCount > 0 ? "embedding" :
      input.inference_active_model_count > 0 ? "model_loaded" :
      input.inference_runtime_state === "SERVICE_READY" ? "service_ready_no_model" :
      input.inference_runtime_state === "UNKNOWN" ? "unknown" : "unavailable";
    if (input.inference_readiness !== expectedInferenceReadiness) {
      throw new TypeError("Inspection v5 inference readiness is inconsistent.");
    }

    const queue = input.engineering_command_queue;
    const baseQueueKeys = [
      "pending_count", "eligible_pending_count", "unusable_pending_count", "completed_count",
      "quarantined_count", "expired_pending_count", "oldest_pending_age_ms",
      "ledger_integrity", "ledger_event_count", "queue_capacity", "privacy"
    ];
    const queueDiagnosticKeys = [
      "pending_name_invalid_count", "pending_symlink_count", "pending_non_regular_count",
      "pending_path_mismatch_count", "pending_size_invalid_count"
    ];
    const queueKeys = Object.keys(queue || {}).sort();
    const hasQueueDiagnostics = queueDiagnosticKeys.every(key => queueKeys.includes(key));
    const expectedQueueKeys = [
      ...baseQueueKeys,
      ...(hasQueueDiagnostics ? queueDiagnosticKeys : [])
    ].sort();
    const queuePrivacyKeys = [
      "command_ids_included", "command_arguments_included", "command_results_included",
      "raw_errors_included", "file_contents_included"
    ].sort();
    if (!queue || typeof queue !== "object" || Array.isArray(queue) ||
        JSON.stringify(queueKeys) !== JSON.stringify(expectedQueueKeys)) {
      throw new TypeError("Inspection engineering queue shape is invalid.");
    }
    for (const field of ["pending_count", "eligible_pending_count", "unusable_pending_count", "completed_count", "quarantined_count", "expired_pending_count", "queue_capacity"]) {
      if (!Number.isSafeInteger(queue[field]) || queue[field] < 0) {
        throw new TypeError("Inspection engineering queue count is invalid.");
      }
    }
    if (queue.queue_capacity !== 32 ||
        queue.pending_count > 4096 ||
        (hasQueueDiagnostics && queueDiagnosticKeys.some(key =>
          !Number.isSafeInteger(queue[key]) || queue[key] < 0 || queue[key] > queue.pending_count)) ||
        queue.eligible_pending_count + queue.unusable_pending_count !== queue.pending_count ||
        queue.expired_pending_count > queue.eligible_pending_count ||
        !(queue.oldest_pending_age_ms === null ||
          (Number.isSafeInteger(queue.oldest_pending_age_ms) && queue.oldest_pending_age_ms >= 0)) ||
        !["VERIFIED", "VERIFIED_EMPTY", "UNAVAILABLE"].includes(queue.ledger_integrity) ||
        !(queue.ledger_event_count === null ||
          (Number.isSafeInteger(queue.ledger_event_count) && queue.ledger_event_count >= 0)) ||
        !queue.privacy || typeof queue.privacy !== "object" || Array.isArray(queue.privacy) ||
        JSON.stringify(Object.keys(queue.privacy).sort()) !== JSON.stringify(queuePrivacyKeys) ||
        queuePrivacyKeys.some(key => queue.privacy[key] !== false)) {
      throw new TypeError("Inspection engineering queue state is invalid.");
    }
  }

  let modelImport = null;
  if (isV2) {
    if (input.native_inference_library_present !== null &&
        typeof input.native_inference_library_present !== "boolean") {
      throw new TypeError("Inspection native inference presence is invalid.");
    }
    if (input.installed_gguf_count !== null &&
        (!Number.isSafeInteger(input.installed_gguf_count) || input.installed_gguf_count < 0)) {
      throw new TypeError("Inspection installed model count is invalid.");
    }
    const value = input.model_import;
    const modelImportKeys = [
      "phase", "model_id", "bytes_processed", "expected_bytes", "active",
      "error_present", "error_code", "failure_phase"
    ].sort();
    if (!value || typeof value !== "object" || Array.isArray(value) ||
        JSON.stringify(Object.keys(value).sort()) !== JSON.stringify(modelImportKeys) ||
        !MODEL_IMPORT_PHASES.has(value.phase) ||
        !(value.model_id === null || (typeof value.model_id === "string" && /^[a-z0-9._-]{1,64}$/.test(value.model_id))) ||
        !Number.isSafeInteger(value.bytes_processed) || value.bytes_processed < 0 ||
        !(value.expected_bytes === null || (Number.isSafeInteger(value.expected_bytes) && value.expected_bytes > 0)) ||
        typeof value.active !== "boolean" || typeof value.error_present !== "boolean" ||
        !(value.error_code === null || MODEL_IMPORT_ERROR_CODES.has(value.error_code)) ||
        !(value.failure_phase === null || MODEL_IMPORT_PHASES.has(value.failure_phase))) {
      throw new TypeError("Inspection model import state is invalid.");
    }
    const activePhases = new Set(["OPENING_SOURCE", "COPYING", "VERIFYING", "PROMOTING"]);
    if (value.active && !activePhases.has(value.phase)) {
      throw new TypeError("Inspection model import activity is inconsistent.");
    }
    if (!MODEL_BOOTSTRAP_STATES.has(input.model_bootstrap_state) ||
        !VOICE_HOST_STATES.has(input.voice_host_state) ||
        !VOICE_STATES.has(input.voice_state)) {
      throw new TypeError("Inspection lifecycle state is invalid.");
    }
    for (const field of ["voice_restart_count"]) {
      if (!Number.isSafeInteger(input[field]) || input[field] < 0) {
        throw new TypeError("Inspection voice counter is invalid.");
      }
    }
    if (input.voice_ping_latency_ms !== null &&
        (!Number.isSafeInteger(input.voice_ping_latency_ms) || input.voice_ping_latency_ms < 0)) {
      throw new TypeError("Inspection voice latency is invalid.");
    }
    modelImport = Object.freeze({ ...value });
  }

  if (isV3) {
    const runtimeStates = new Set(["UNKNOWN", "SERVICE_READY", "SERVICE_DEGRADED"]);
    const capabilities = new Set([
      "STREAMING", "NATIVE_CANCELLATION", "SESSION_REUSE", "STRUCTURED_REASONING_EVENTS",
      "TOOL_CALL_EVENTS", "MODEL_INTROSPECTION", "MEMORY_BUDGET_CONTROL", "RUNTIME_DIAGNOSTICS",
      "PER_REQUEST_GENERATION_OPTIONS", "POINT_EMBEDDINGS"
    ]);
    if (!runtimeStates.has(input.inference_runtime_state) ||
        !(input.inference_backend_id === null ||
          (typeof input.inference_backend_id === "string" &&
            /^[a-z][a-z0-9._-]{0,63}$/.test(input.inference_backend_id))) ||
        !Number.isSafeInteger(input.inference_active_model_count) || input.inference_active_model_count < 0 ||
        !Number.isSafeInteger(input.inference_active_generation_count) || input.inference_active_generation_count < 0 ||
        !Array.isArray(input.inference_capabilities) ||
        new Set(input.inference_capabilities).size !== input.inference_capabilities.length ||
        input.inference_capabilities.some(value => typeof value !== "string" || !capabilities.has(value))) {
      throw new TypeError("Inspection inference runtime state is invalid.");
    }
  }


  let liveCapabilityInventory = null;
  let managedOperation = null;
  if (isV4) {
    const inventory = input.live_capability_inventory;
    const inventoryKeys = ["schema", "captured_at_epoch_ms", "source_revision", "engine_state", "registry_present", "build_attestation", "record_count", "records", "truth_policy"].sort();
    if (!inventory || typeof inventory !== "object" || Array.isArray(inventory) ||
        JSON.stringify(Object.keys(inventory).sort()) !== JSON.stringify(inventoryKeys) ||
        inventory.schema !== "friday-live-capability-inventory-v1" ||
        !Number.isSafeInteger(inventory.captured_at_epoch_ms) || inventory.captured_at_epoch_ms <= 0 ||
        !isSafeRevision(inventory.source_revision) ||
        !["NOT_STARTED", "WAKING", "READY", "FAILED_TO_WAKE", "UNKNOWN"].includes(inventory.engine_state) ||
        typeof inventory.registry_present !== "boolean" ||
        !Number.isSafeInteger(inventory.record_count) || inventory.record_count < 0 ||
        inventory.record_count > 200 || !Array.isArray(inventory.records) ||
        inventory.records.length !== inventory.record_count || inventory.records.length > 200) {
      throw new TypeError("Inspection live capability inventory is invalid.");
    }
    const attestation = inventory.build_attestation;
    const attestationKeys = ["build_variant", "debuggable", "application_id", "source_revision", "evidence_source", "component_provenance_attested", "interpretation"].sort();
    if (!attestation || typeof attestation !== "object" || Array.isArray(attestation) ||
        JSON.stringify(Object.keys(attestation).sort()) !== JSON.stringify(attestationKeys) ||
        !["DEBUG", "RELEASE"].includes(attestation.build_variant) ||
        typeof attestation.debuggable !== "boolean" ||
        typeof attestation.application_id !== "string" || !/^[A-Za-z0-9._]{1,128}$/.test(attestation.application_id) ||
        !isSafeRevision(attestation.source_revision) ||
        attestation.evidence_source !== "ANDROID_GRADLE_BUILD_CONFIG" ||
        typeof attestation.component_provenance_attested !== "boolean" ||
        attestation.interpretation !== "Build identity only; does not prove individual component provenance or workflow correctness") {
      throw new TypeError("Inspection build attestation is invalid.");
    }
    const sets = {
      implementation: new Set(["PRESENT", "ABSENT", "UNKNOWN"]),
      wiring: new Set(["CONNECTED", "PARTIAL", "DISCONNECTED", "UNKNOWN"]),
      runtime: new Set(["ACTIVE", "IDLE", "DEGRADED", "FAILED", "NOT_OBSERVED"]),
      provenance: new Set(["PRODUCTION", "FALLBACK", "MOCK", "FAKE", "DEMO", "TEST_ONLY", "UNKNOWN"]),
      verification: new Set(["VERIFIED", "PARTIALLY_VERIFIED", "FAILED", "NOT_TESTED", "STALE"]),
      offline: new Set(["OFFLINE_VERIFIED", "NETWORK_REQUIRED", "OFFLINE_UNTESTED", "UNKNOWN"]),
      lifecycle: new Set(["REGISTERED", "AVAILABLE", "RUNNING", "DEGRADED", "ISOLATED", "UNAVAILABLE", "FAILED", "PAUSED", "DISABLED", "UNKNOWN"])
    };
    const recordKeys = ["id", "implementation", "wiring", "runtime", "provenance", "verification", "offline", "lifecycle", "dependency_count", "missing_dependency_count", "operation_count"].sort();
    const records = inventory.records.map(record => {
      if (!record || typeof record !== "object" || Array.isArray(record) ||
          JSON.stringify(Object.keys(record).sort()) !== JSON.stringify(recordKeys) ||
          typeof record.id !== "string" || !/^[A-Za-z0-9._:-]{1,96}$/.test(record.id) ||
          Object.entries(sets).some(([key, allowed]) => !allowed.has(record[key])) ||
          ["dependency_count", "missing_dependency_count", "operation_count"].some(key =>
            !Number.isSafeInteger(record[key]) || record[key] < 0 || record[key] > 10_000)) {
        throw new TypeError("Inspection capability record is invalid.");
      }
      return Object.freeze({ ...record });
    });
    const policy = inventory.truth_policy;
    const policyKeys = ["missing_telemetry_means_failure", "presence_means_workflow_verified", "unknown_provenance_means_fake"].sort();
    if (!policy || typeof policy !== "object" || Array.isArray(policy) ||
        JSON.stringify(Object.keys(policy).sort()) !== JSON.stringify(policyKeys) ||
        policy.missing_telemetry_means_failure !== false ||
        policy.presence_means_workflow_verified !== false ||
        policy.unknown_provenance_means_fake !== false) {
      throw new TypeError("Inspection capability truth policy is invalid.");
    }
    liveCapabilityInventory = Object.freeze({
      schema: inventory.schema, captured_at_epoch_ms: inventory.captured_at_epoch_ms,
      source_revision: inventory.source_revision, engine_state: inventory.engine_state,
      registry_present: inventory.registry_present, build_attestation: Object.freeze({ ...attestation }),
      record_count: inventory.record_count, records: Object.freeze(records), truth_policy: Object.freeze({ ...policy })
    });

    const operation = input.managed_operation;
    const operationKeys = ["kind", "operation_id", "phase", "detail", "completed_units", "total_units", "error_code", "active"].sort();
    const phases = new Set(["IDLE", "STARTING", "RUNNING", "VERIFYING", "COMMITTING", "SUCCEEDED", "FAILED", "CANCELLED"]);
    if (!operation || typeof operation !== "object" || Array.isArray(operation) ||
        JSON.stringify(Object.keys(operation).sort()) !== JSON.stringify(operationKeys) ||
        !(operation.kind === null || (typeof operation.kind === "string" && /^[a-z][a-z0-9._-]{1,63}$/.test(operation.kind))) ||
        !(operation.operation_id === null || (typeof operation.operation_id === "string" && /^[A-Za-z0-9._:-]{1,96}$/.test(operation.operation_id))) ||
        !phases.has(operation.phase) ||
        !(operation.detail === null || (typeof operation.detail === "string" && /^[A-Z][A-Z0-9_]{0,47}$/.test(operation.detail))) ||
        !Number.isSafeInteger(operation.completed_units) || operation.completed_units < 0 ||
        !(operation.total_units === null || (Number.isSafeInteger(operation.total_units) && operation.total_units >= operation.completed_units)) ||
        !(operation.error_code === null || (typeof operation.error_code === "string" && /^[A-Za-z0-9_]{1,64}$/.test(operation.error_code))) ||
        typeof operation.active !== "boolean") {
      throw new TypeError("Inspection managed operation state is invalid.");
    }
    managedOperation = Object.freeze({ ...operation });
  }

  const normalized = {
    schema: input.schema,
    captured_at_epoch_ms: timestamp,
    device_capture_at_epoch_ms: deviceTimestamp,
    source_revision: revision,
    app_version_name: version,
    app_version_code: numeric.app_version_code,
    android_api: numeric.android_api,
    network: input.network,
    battery: input.battery,
    shizuku: input.shizuku,
    microphone_permission: input.microphone_permission,
    speech_recognition: input.speech_recognition,
    voice_runtime: input.voice_runtime,
    model_runtime: input.model_runtime,
    available_memory_bytes: numeric.available_memory_bytes,
    available_storage_bytes: numeric.available_storage_bytes,
    event_count: numeric.event_count,
    failure_count: numeric.failure_count,
    privacy: Object.freeze(Object.fromEntries(privacyKeys.map(key => [key, key === "structured_turn_lifecycle_events_included"])))
  };
  if (isV2) Object.assign(normalized, {
    native_inference_library_present: input.native_inference_library_present,
    installed_gguf_count: input.installed_gguf_count,
    model_import: modelImport,
    model_bootstrap_state: input.model_bootstrap_state,
    voice_host_state: input.voice_host_state,
    voice_state: input.voice_state,
    voice_restart_count: input.voice_restart_count,
    voice_ping_latency_ms: input.voice_ping_latency_ms
  });
  if (isV3) Object.assign(normalized, {
    inference_runtime_state: input.inference_runtime_state,
    inference_backend_id: input.inference_backend_id,
    inference_active_model_count: input.inference_active_model_count,
    inference_active_generation_count: input.inference_active_generation_count,
    inference_capabilities: Object.freeze([...input.inference_capabilities])
  });
  if (isV4) Object.assign(normalized, {
    live_capability_inventory: liveCapabilityInventory,
    managed_operation: managedOperation
  });
  if (isV5) Object.assign(normalized, {
    on_device_speech_recognition_available: input.on_device_speech_recognition_available,
    speech_recognition_en_us: input.speech_recognition_en_us,
    speech_recognition_ar_eg: input.speech_recognition_ar_eg,
    system_tts_engine_present: input.system_tts_engine_present,
    voice_model_inventory: input.voice_model_inventory === null ? null : Object.freeze(input.voice_model_inventory),
    voice_turn_event_count: input.voice_turn_event_count,
    voice_turn_stage_counts: Object.freeze({ ...input.voice_turn_stage_counts }),
    stt_failure_count: input.stt_failure_count,
    stt_last_failure_code: input.stt_last_failure_code,
    network_semantics: input.network_semantics,
    voice_runtime_semantics: input.voice_runtime_semantics,
    model_runtime_semantics: input.model_runtime_semantics,
    inference_readiness: input.inference_readiness,
    inference_active_point_embedding_count: pointEmbeddingCount,
    installed_gguf_count_semantics: input.installed_gguf_count_semantics,
    installed_catalog_gguf_count: input.installed_catalog_gguf_count,
    imported_gguf_file_count: input.imported_gguf_file_count,
    engineering_command_queue: Object.freeze({
      ...input.engineering_command_queue,
      privacy: Object.freeze({ ...input.engineering_command_queue.privacy })
    })
  });
  return Object.freeze(normalized);
}

function isSafeRevision(value) {
  return typeof value === "string" && (value === "unknown" || /^[0-9a-f]{40}$/.test(value));
}

function finiteInteger(value, field) {
  if (!Number.isSafeInteger(value)) throw new TypeError("Inspection field is not a safe integer: " + field);
  return value;
}

export function isFresh(timestamp, now = Date.now()) {
  return Number.isSafeInteger(timestamp) && timestamp > 0 &&
    timestamp <= now + 30_000 && now - timestamp <= MAX_SNAPSHOT_AGE_MS;
}


export function validateOwnerClaims(claims, { issuer, resource, ownerEmail, now = Date.now(), requireClientId = true }) {
  if (!claims || typeof claims !== "object" || Array.isArray(claims)) {
    throw new TypeError("token_claims_invalid");
  }
  if (claims.iss !== issuer) throw new TypeError("token_issuer_invalid");
  const audiences = Array.isArray(claims.aud) ? claims.aud : [claims.aud];
  if (!audiences.includes(resource)) throw new TypeError("token_audience_invalid");
  const nowSeconds = Math.floor(now / 1000);
  if (!Number.isSafeInteger(claims.exp) || claims.exp <= nowSeconds) {
    throw new TypeError("token_expired");
  }
  if (claims.nbf !== undefined && (!Number.isSafeInteger(claims.nbf) || claims.nbf > nowSeconds)) {
    throw new TypeError("token_not_yet_valid");
  }
  if (!Number.isSafeInteger(claims.iat) || claims.iat <= 0 || claims.iat > nowSeconds + 30) {
    throw new TypeError("token_issued_at_invalid");
  }
  const validClient = !requireClientId ||
    (typeof claims.client_id === "string" && claims.client_id.length > 0);
  if (typeof claims.sub !== "string" || claims.sub.length === 0 ||
      !validClient || claims.role !== "authenticated" || claims.is_anonymous === true) {
    throw new TypeError("token_subject_or_client_invalid");
  }
  if (!ownerEmail || typeof claims.email !== "string" ||
      claims.email.toLowerCase() !== ownerEmail.toLowerCase()) {
    throw new TypeError("owner_access_denied");
  }
  return claims;
}

/**
 * Safe diagnostic projection for rejected owner OAuth tokens.
 * Deliberately excludes token material, email, subject and client_id values.
 */
export function ownerRejectionDiagnostic(reasonCode, claims) {
  const rawAudience = claims && Object.prototype.hasOwnProperty.call(claims, "aud")
    ? claims.aud
    : null;
  const audiences = rawAudience === null || rawAudience === undefined
    ? []
    : (Array.isArray(rawAudience) ? rawAudience : [rawAudience]);
  return {
    reason_code: typeof reasonCode === "string" && /^[a-z0-9_]{1,64}$/.test(reasonCode)
      ? reasonCode
      : "authorization_rejected",
    aud: audiences.slice(0, 8).map(value =>
      typeof value === "string" ? value.slice(0, 512) : "[non_string]"
    ),
    iss: typeof claims?.iss === "string" ? claims.iss.slice(0, 512) : null,
    client_id_present: typeof claims?.client_id === "string" && claims.client_id.length > 0
  };
}

/**
 * Serialize the privacy-safe projection as one log message. Railway's log
 * collector preserves the first console argument but may discard additional
 * object arguments, so do not pass the diagnostic as a second argument.
 */
export function formatOwnerRejectionLog(reasonCode, claims) {
  return JSON.stringify({
    event: "owner_oauth_rejected",
    ...ownerRejectionDiagnostic(reasonCode, claims)
  });
}
