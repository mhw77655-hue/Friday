import { createPublicKey, timingSafeEqual, verify } from "node:crypto";

export const SNAPSHOT_SCHEMA = "friday-live-inspection-v1";
export const SNAPSHOT_SCHEMA_V2 = "friday-live-inspection-v2";
export const SNAPSHOT_SCHEMA_V3 = "friday-live-inspection-v3";
export const MAX_SNAPSHOT_AGE_MS = 90_000;
export const ALLOWED_STATUSES = new Set([
  "ready", "starting", "idle", "permission_required", "unavailable", "unknown"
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

const PRIVACY_KEYS_V1 = [
  "conversation_content_included", "transcripts_or_audio_included",
  "screen_or_notification_content_included", "personal_files_or_memory_included",
  "credentials_or_tokens_included", "raw_events_or_failure_messages_included"
].sort();

const PRIVACY_KEYS_V2 = [
  ...PRIVACY_KEYS_V1.filter(key => key !== "raw_events_or_failure_messages_included"),
  "model_import_error_text_included", "raw_events_or_failure_messages_included"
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
  const isV3 = input.schema === SNAPSHOT_SCHEMA_V3;
  const isV2 = input.schema === SNAPSHOT_SCHEMA_V2 || isV3;
  const expectedKeys = isV3 ? SNAPSHOT_KEYS_V3 : (isV2 ? SNAPSHOT_KEYS_V2 : SNAPSHOT_KEYS_V1);
  const privacyKeys = isV2 ? PRIVACY_KEYS_V2 : PRIVACY_KEYS_V1;
  const keys = Object.keys(input).sort();
  if (JSON.stringify(keys) !== JSON.stringify(expectedKeys)) {
    throw new TypeError("Inspection snapshot contains missing or unapproved fields.");
  }
  if (input.schema !== SNAPSHOT_SCHEMA && !isV2) {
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
      privacyKeys.some(key => input.privacy[key] !== false)) {
    throw new TypeError("Inspection privacy declaration is invalid.");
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
      "TOOL_CALL_EVENTS", "MODEL_INTROSPECTION", "MEMORY_BUDGET_CONTROL", "RUNTIME_DIAGNOSTICS"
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
    privacy: Object.freeze(Object.fromEntries(privacyKeys.map(key => [key, false])))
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
  return Object.freeze(normalized);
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
