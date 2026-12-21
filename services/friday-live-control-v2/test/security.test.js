import test from "node:test";
import assert from "node:assert/strict";
import { generateKeyPairSync, sign } from "node:crypto";
import {
  constantTimeEqual,
  isFresh,
  validateInspectionSnapshot,
  verifyDeviceProof,
  validateOwnerClaims,
  ownerRejectionDiagnostic,
  formatOwnerRejectionLog
} from "../src/security.js";

const now = 1_800_000_000_000;
const validV2 = () => {
  const input = valid();
  input.schema = "friday-live-inspection-v2";
  input.native_inference_library_present = true;
  input.installed_gguf_count = 1;
  input.model_import = {
    phase: "COMPLETE",
    model_id: "qwen3.5-2b",
    bytes_processed: 1_200_000_000,
    expected_bytes: 1_200_000_000,
    active: false,
    error_present: false,
    error_code: null,
    failure_phase: null
  };
  input.model_bootstrap_state = "MODEL_READY";
  input.voice_host_state = "BOUND";
  input.voice_state = "READY";
  input.voice_restart_count = 2;
  input.voice_ping_latency_ms = 4;
  input.privacy = {
    conversation_content_included: false,
    transcripts_or_audio_included: false,
    screen_or_notification_content_included: false,
    personal_files_or_memory_included: false,
    credentials_or_tokens_included: false,
    model_import_error_text_included: false,
    raw_events_or_failure_messages_included: false
  };
  return input;
};

const validV3 = () => {
  const input = validV2();
  input.schema = "friday-live-inspection-v3";
  input.inference_runtime_state = "SERVICE_READY";
  input.inference_backend_id = "aarch64.asm.nano";
  input.inference_active_model_count = 1;
  input.inference_active_generation_count = 0;
  input.inference_capabilities = ["RUNTIME_DIAGNOSTICS", "STREAMING", "PER_REQUEST_GENERATION_OPTIONS", "POINT_EMBEDDINGS"];
  return input;
};

const valid = () => ({
  schema: "friday-live-inspection-v1",
  captured_at_epoch_ms: now,
  device_capture_at_epoch_ms: now,
  source_revision: "a".repeat(40),
  app_version_name: "1.2.3",
  app_version_code: 123,
  android_api: 35,
  network: "ready",
  battery: "unknown",
  shizuku: "ready",
  microphone_permission: "ready",
  speech_recognition: "unknown",
  voice_runtime: "ready",
  model_runtime: "unavailable",
  available_memory_bytes: 1024,
  available_storage_bytes: 2048,
  event_count: 3,
  failure_count: 1,
  privacy: {
    conversation_content_included: false,
    transcripts_or_audio_included: false,
    screen_or_notification_content_included: false,
    personal_files_or_memory_included: false,
    credentials_or_tokens_included: false,
    raw_events_or_failure_messages_included: false
  }
});

test("accepts only the exact allowlisted fresh inspection projection", () => {
  const result = validateInspectionSnapshot(valid(), now);
  assert.equal(result.schema, "friday-live-inspection-v1");
  assert.equal(result.source_revision, "a".repeat(40));
  assert.equal(result.failure_count, 1);
  assert.equal(Object.keys(result).length, 19);
  assert.equal(result.privacy.credentials_or_tokens_included, false);
});

test("accepts the strict v2 model and voice operational projection", () => {
  const result = validateInspectionSnapshot(validV2(), now);
  assert.equal(result.schema, "friday-live-inspection-v2");
  assert.equal(result.installed_gguf_count, 1);
  assert.equal(result.model_import.phase, "COMPLETE");
  assert.equal(result.model_import.model_id, "qwen3.5-2b");
  assert.equal(result.model_import.error_code, null);
  assert.equal(result.model_import.failure_phase, null);
  assert.equal(result.model_bootstrap_state, "MODEL_READY");
  assert.equal(result.voice_state, "READY");
  assert.equal(result.privacy.model_import_error_text_included, false);
});

test("accepts strict v3 isolated inference runtime facts and rejects unapproved values", () => {
  const result = validateInspectionSnapshot(validV3(), now);
  assert.equal(result.schema, "friday-live-inspection-v3");
  assert.equal(result.inference_runtime_state, "SERVICE_READY");
  assert.equal(result.inference_backend_id, "aarch64.asm.nano");
  assert.equal(result.inference_active_model_count, 1);
  assert.equal(result.inference_active_generation_count, 0);
  assert.deepEqual(result.inference_capabilities, ["RUNTIME_DIAGNOSTICS", "STREAMING", "PER_REQUEST_GENERATION_OPTIONS", "POINT_EMBEDDINGS"]);

  const unknownCapability = validV3();
  unknownCapability.inference_capabilities = ["PRIVATE_TRACE"];
  assert.throws(() => validateInspectionSnapshot(unknownCapability, now), /inference runtime state/);

  const privateBackend = validV3();
  privateBackend.inference_backend_id = "/data/user/0/private";
  assert.throws(() => validateInspectionSnapshot(privateBackend, now), /inference runtime state/);

  const duplicateCapability = validV3();
  duplicateCapability.inference_capabilities = ["STREAMING", "STREAMING"];
  assert.throws(() => validateInspectionSnapshot(duplicateCapability, now), /inference runtime state/);
});


const validV4 = (legacySchema = false) => {
  const input = validV3();
  input.schema = legacySchema ? "friday-live-inspection-v3" : "friday-live-inspection-v4";
  input.live_capability_inventory = {
    schema: "friday-live-capability-inventory-v1",
    captured_at_epoch_ms: now,
    source_revision: "a".repeat(40),
    engine_state: "READY",
    registry_present: true,
    build_attestation: {
      build_variant: "RELEASE",
      debuggable: false,
      application_id: "ai.friday.assistant",
      source_revision: "a".repeat(40),
      evidence_source: "ANDROID_GRADLE_BUILD_CONFIG",
      component_provenance_attested: false,
      interpretation: "Build identity only; does not prove individual component provenance or workflow correctness"
    },
    record_count: 1,
    records: [{
      id: "model-manager",
      implementation: "PRESENT",
      wiring: "CONNECTED",
      runtime: "DEGRADED",
      provenance: "UNKNOWN",
      verification: "NOT_TESTED",
      offline: "OFFLINE_UNTESTED",
      lifecycle: "AVAILABLE",
      dependency_count: 2,
      missing_dependency_count: 0,
      operation_count: 1
    }],
    truth_policy: {
      missing_telemetry_means_failure: false,
      presence_means_workflow_verified: false,
      unknown_provenance_means_fake: false
    }
  };
  input.managed_operation = {
    kind: null, operation_id: null, phase: "IDLE", detail: null,
    completed_units: 0, total_units: null, error_code: null, active: false
  };
  input.privacy = {
    structured_turn_lifecycle_events_included: true,
    conversation_content_included: false,
    transcripts_or_audio_included: false,
    screen_or_notification_content_included: false,
    personal_files_or_memory_included: false,
    credentials_or_tokens_included: false,
    model_import_error_text_included: false,
    raw_events_or_failure_messages_included: false
  };
  return input;
};

const validV5 = () => {
  const input = validV3();
  input.schema = "friday-live-inspection-v5";
  input.network_semantics = "active_transport_only_not_verified_internet";
  input.voice_runtime_semantics = "voice_host_and_state_only_not_end_to_end_audio_quality";
  input.model_runtime_semantics = "model_tier_availability_for_activation_not_proof_of_loaded_model";
  input.inference_readiness = "model_loaded";
  input.inference_active_point_embedding_count = 0;
  input.installed_gguf_count_semantics = "catalogue_plus_imported_private_vault_files_verified_by_path_and_size";
  input.installed_catalog_gguf_count = 0;
  input.imported_gguf_file_count = 1;
  input.privacy = {
    conversation_content_included: false,
    transcripts_or_audio_included: false,
    screen_or_notification_content_included: false,
    personal_files_or_memory_included: false,
    credentials_or_tokens_included: false,
    model_import_error_text_included: false,
    raw_events_or_failure_messages_included: false
  };
  input.on_device_speech_recognition_available = true;
  input.speech_recognition_en_us = "INSTALLED_EXACT";
  input.speech_recognition_ar_eg = "DOWNLOADABLE_LANGUAGE_ONLY";
  input.system_tts_engine_present = true;
  input.voice_model_inventory = {
    status: "AVAILABLE",
    speech_recognition: { provider: "sherpa-onnx-moonshine-v2", offline: true, languages: ["ar", "en"] },
    models: [{ id: "piper-en", state: "MODEL_READY", present: true, memoryMb: 48 }],
    providers: [{ id: "piper", offline: true, languages: ["en", "ar-EG"] }]
  };
  input.voice_turn_event_count = 2;
  input.voice_turn_stage_counts = { RECOGNIZER_CREATED: 1, FINAL_TRANSCRIPT_RECEIVED: 1 };
  input.stt_failure_count = 1;
  input.stt_last_failure_code = "LOCAL_STT_FAILURE";
  input.engineering_command_queue = {
    pending_count: 4,
    eligible_pending_count: 3,
    unusable_pending_count: 1,
    pending_name_invalid_count: 1,
    pending_symlink_count: 0,
    pending_non_regular_count: 0,
    pending_path_mismatch_count: 0,
    pending_size_invalid_count: 0,
    completed_count: 12,
    quarantined_count: 2,
    expired_pending_count: 1,
    oldest_pending_age_ms: 45_000,
    ledger_integrity: "VERIFIED",
    ledger_event_count: 28,
    queue_capacity: 32,
    privacy: {
      command_ids_included: false,
      command_arguments_included: false,
      command_results_included: false,
      raw_errors_included: false,
      file_contents_included: false
    }
  };
  return input;
}

test("accepts an explicit recognizer support-query limitation without claiming a language failure", () => {
  const input = validV5();
  input.speech_recognition_en_us = "CHECK_UNSUPPORTED";
  const result = validateInspectionSnapshot(input, now);
  assert.equal(result.speech_recognition_en_us, "CHECK_UNSUPPORTED");
});

test("accepts the privacy-minimised v5 Android projection with strict engineering queue telemetry", () => {
  const result = validateInspectionSnapshot(validV5(), now);
  assert.equal(result.schema, "friday-live-inspection-v5");
  assert.equal(result.engineering_command_queue.pending_count, 4);
  assert.equal(result.engineering_command_queue.eligible_pending_count, 3);
  assert.equal(result.engineering_command_queue.unusable_pending_count, 1);
  assert.equal(result.engineering_command_queue.pending_name_invalid_count, 1);
  assert.equal(result.engineering_command_queue.pending_symlink_count, 0);
  assert.equal(result.engineering_command_queue.ledger_integrity, "VERIFIED");
  assert.equal(result.network_semantics, "active_transport_only_not_verified_internet");
  assert.equal(result.voice_runtime_semantics, "voice_host_and_state_only_not_end_to_end_audio_quality");
  assert.equal(result.model_runtime_semantics, "model_tier_availability_for_activation_not_proof_of_loaded_model");
  assert.equal(result.inference_readiness, "model_loaded");
  assert.equal(result.inference_active_point_embedding_count, 0);
  assert.equal(result.on_device_speech_recognition_available, true);
  assert.equal(result.speech_recognition_en_us, "INSTALLED_EXACT");
  assert.equal(result.speech_recognition_ar_eg, "DOWNLOADABLE_LANGUAGE_ONLY");
  assert.equal(result.system_tts_engine_present, true);
  assert.equal(result.voice_model_inventory.providers[0].id, "piper");
  assert.equal(result.voice_turn_event_count, 2);
  assert.equal(result.voice_turn_stage_counts.FINAL_TRANSCRIPT_RECEIVED, 1);
  assert.equal(result.stt_failure_count, 1);
  assert.equal(result.stt_last_failure_code, "LOCAL_STT_FAILURE");

  assert.equal(result.installed_catalog_gguf_count, 0);
  assert.equal(result.imported_gguf_file_count, 1);
  assert.equal(result.installed_gguf_count, 1);
  assert.equal(Object.hasOwn(result, "live_capability_inventory"), false);

  const invalidVoiceState = validV5();
  invalidVoiceState.speech_recognition_ar_eg = "SUPPORTED_MAYBE";
  assert.throws(() => validateInspectionSnapshot(invalidVoiceState, now), /speech language support/);

  const voicePrivacyInjection = validV5();
  voicePrivacyInjection.voice_model_inventory.providers[0].private_path = "/data/user/0";
  assert.throws(() => validateInspectionSnapshot(voicePrivacyInjection, now), /voice provider entry/);

  const invalidVoiceStageCount = validV5();
  invalidVoiceStageCount.voice_turn_stage_counts.PRIVATE_STAGE = 1;
  assert.throws(() => validateInspectionSnapshot(invalidVoiceStageCount, now), /voice turn stage counts/);

  const invalidSemantics = validV5();
  invalidSemantics.network_semantics = "connected_to_internet";
  assert.throws(() => validateInspectionSnapshot(invalidSemantics, now), /v5 semantics/);

  const inconsistentModelCounts = validV5();
  inconsistentModelCounts.installed_gguf_count = 2;
  assert.throws(() => validateInspectionSnapshot(inconsistentModelCounts, now), /model counts are inconsistent/);

  const misleadingInferenceReadiness = validV5();
  misleadingInferenceReadiness.inference_readiness = "ready";
  assert.throws(() => validateInspectionSnapshot(misleadingInferenceReadiness, now), /inference readiness is inconsistent/);

  const embeddingInProgress = validV5();
  embeddingInProgress.inference_active_generation_count = 0;
  embeddingInProgress.inference_active_model_count = 0;
  embeddingInProgress.inference_active_point_embedding_count = 1;
  embeddingInProgress.inference_readiness = "embedding";
  assert.equal(
    validateInspectionSnapshot(embeddingInProgress, now).inference_readiness,
    "embedding"
  );

  const degradedRuntime = validV5();
  degradedRuntime.model_runtime = "degraded";
  degradedRuntime.voice_runtime = "degraded";
  const degradedResult = validateInspectionSnapshot(degradedRuntime, now);
  assert.equal(degradedResult.model_runtime, "degraded");
  assert.equal(degradedResult.voice_runtime, "degraded");

  const invalidPointEmbeddingCount = validV5();
  invalidPointEmbeddingCount.inference_active_point_embedding_count = -1;
  assert.throws(() => validateInspectionSnapshot(invalidPointEmbeddingCount, now), /inference point embedding count is invalid/);
  assert.equal(Object.hasOwn(result, "managed_operation"), false);
  assert.equal(Object.keys(result.privacy).length, 7);

  // Installed v1.0.1475 clients use the original v5 projection without the
  // newer POINT-activity field. The exact legacy shape remains valid and is
  // normalized to zero; arbitrary extra fields remain rejected.
  const legacyV5WithoutPointCount = validV5();
  delete legacyV5WithoutPointCount.inference_active_point_embedding_count;
  const legacyResult = validateInspectionSnapshot(legacyV5WithoutPointCount, now);
  assert.equal(legacyResult.inference_active_point_embedding_count, 0);

  const legacyV5 = validV5();
  for (const key of [
    "pending_name_invalid_count", "pending_symlink_count", "pending_non_regular_count",
    "pending_path_mismatch_count", "pending_size_invalid_count"
  ]) delete legacyV5.engineering_command_queue[key];
  assert.equal(validateInspectionSnapshot(legacyV5, now).schema, "friday-live-inspection-v5");

  const invalidQueueDiagnostic = validV5();
  invalidQueueDiagnostic.engineering_command_queue.pending_symlink_count = 5;
  assert.throws(() => validateInspectionSnapshot(invalidQueueDiagnostic, now), /engineering queue state/);

  const privateCommandIds = validV5();
  privateCommandIds.engineering_command_queue.privacy.command_ids_included = true;
  assert.throws(() => validateInspectionSnapshot(privateCommandIds, now), /engineering queue state/);

  const invalidCapacity = validV5();
  invalidCapacity.engineering_command_queue.pending_count = 4097;
  assert.throws(() => validateInspectionSnapshot(invalidCapacity, now), /engineering queue state/);

  const inconsistentOccupancy = validV5();
  inconsistentOccupancy.engineering_command_queue.unusable_pending_count = 0;
  assert.throws(() => validateInspectionSnapshot(inconsistentOccupancy, now), /engineering queue state/);

  const unknownLedgerState = validV5();
  unknownLedgerState.engineering_command_queue.ledger_integrity = "CORRUPTED_WITH_RAW_DATA";
  assert.throws(() => validateInspectionSnapshot(unknownLedgerState, now), /engineering queue state/);

  const unavailableLedger = validV5();
  unavailableLedger.engineering_command_queue.ledger_integrity = "UNAVAILABLE";
  unavailableLedger.engineering_command_queue.ledger_event_count = null;
  assert.equal(
    validateInspectionSnapshot(unavailableLedger, now).engineering_command_queue.ledger_event_count,
    null
  );

  const unapprovedField = validV5();
  unapprovedField.engineering_command_queue.command_ids = ["cmd-secret"];
  assert.throws(() => validateInspectionSnapshot(unapprovedField, now), /engineering queue shape/);
});

test("accepts v4 live capability inventory and managed operation with strict nested allowlists", () => {
  const result = validateInspectionSnapshot(validV4(), now);
  assert.equal(result.schema, "friday-live-inspection-v4");
  assert.equal(result.live_capability_inventory.record_count, 1);
  assert.equal(result.live_capability_inventory.records[0].id, "model-manager");
  assert.equal(result.managed_operation.phase, "IDLE");
  assert.equal(result.privacy.structured_turn_lifecycle_events_included, true);

  const mislabeledLegacy = validateInspectionSnapshot(validV4(true), now);
  assert.equal(mislabeledLegacy.schema, "friday-live-inspection-v3");

  const injected = validV4();
  injected.live_capability_inventory.records[0].private_path = "/data/user/0";
  assert.throws(() => validateInspectionSnapshot(injected, now), /capability record/);

  const privacyLeak = validV4();
  privacyLeak.privacy.conversation_content_included = true;
  assert.throws(() => validateInspectionSnapshot(privacyLeak, now), /privacy declaration/);
});

test("accepts only closed model-import error codes and failure phases", () => {
  const failed = validV2();
  failed.model_import.phase = "FAILED";
  failed.model_import.error_present = true;
  failed.model_import.error_code = "INVALID_GGUF_HEADER";
  failed.model_import.failure_phase = "VERIFYING";
  const result = validateInspectionSnapshot(failed, now);
  assert.equal(result.model_import.error_code, "INVALID_GGUF_HEADER");
  assert.equal(result.model_import.failure_phase, "VERIFYING");

  const rawError = validV2();
  rawError.model_import.error_code = "GGUF failed: private path /data/user/0";
  assert.throws(() => validateInspectionSnapshot(rawError, now), /model import state/);

  const unknownPhase = validV2();
  unknownPhase.model_import.failure_phase = "PRIVATE_FAILURE_TEXT";
  assert.throws(() => validateInspectionSnapshot(unknownPhase, now), /model import state/);

  const missingField = validV2();
  delete missingField.model_import.error_code;
  assert.throws(() => validateInspectionSnapshot(missingField, now), /model import state/);
});

test("rejects unsafe v2 model identifiers, inconsistent activity and unapproved nested fields", () => {
  const unsafeId = validV2();
  unsafeId.model_import.model_id = "../../private/path";
  assert.throws(() => validateInspectionSnapshot(unsafeId, now), /model import state/);

  const inconsistent = validV2();
  inconsistent.model_import.active = true;
  assert.throws(() => validateInspectionSnapshot(inconsistent, now), /activity is inconsistent/);

  const nested = validV2();
  nested.model_import.private_message = "secret";
  assert.throws(() => validateInspectionSnapshot(nested, now), /model import state/);

  const privacyLeak = validV2();
  privacyLeak.privacy.model_import_error_text_included = true;
  assert.throws(() => validateInspectionSnapshot(privacyLeak, now), /privacy declaration/);
});

test("rejects unknown fields rather than forwarding arbitrary device data", () => {
  const input = { ...valid(), conversation: "private transcript" };
  assert.throws(() => validateInspectionSnapshot(input, now), /unapproved fields/);
});

test("rejects stale snapshots and future timestamps", () => {
  assert.throws(() => validateInspectionSnapshot({
    ...valid(), captured_at_epoch_ms: now - 91_000, device_capture_at_epoch_ms: now - 91_000
  }, now), /stale/);
  assert.throws(() => validateInspectionSnapshot({
    ...valid(), captured_at_epoch_ms: now + 31_000
  }, now), /timestamp/);
});

test("rejects non-closed status values and unsafe revision strings", () => {
  assert.throws(() => validateInspectionSnapshot({ ...valid(), network: "connected to private SSID" }, now), /status/);
  assert.throws(() => validateInspectionSnapshot({ ...valid(), source_revision: "main\nBearer token" }, now), /revision/);
});

test("requires every privacy exclusion to be explicitly false", () => {
  const input = valid();
  input.privacy.conversation_content_included = true;
  assert.throws(() => validateInspectionSnapshot(input, now), /privacy declaration/);
});

test("compares bearer credentials without early character comparison", () => {
  assert.equal(constantTimeEqual("a".repeat(40), "a".repeat(40)), true);
  assert.equal(constantTimeEqual("a".repeat(40), "b".repeat(40)), false);
  assert.equal(constantTimeEqual("short", "longer"), false);
});

test("verifies a P-256 device signature bound to nonce, identity and timestamp", () => {
  const { publicKey, privateKey } = generateKeyPairSync("ec", { namedCurve: "prime256v1" });
  const message = "friday-inspection-v1\nnonce\ndevice-id\n123";
  const signature = sign("sha256", Buffer.from(message), privateKey).toString("base64");
  const publicKeyDerBase64 = publicKey.export({ format: "der", type: "spki" }).toString("base64");
  assert.equal(verifyDeviceProof(publicKeyDerBase64, message, signature), true);
  assert.equal(verifyDeviceProof(publicKeyDerBase64, message + "x", signature), false);
});

test("reports freshness only within the bounded evidence window", () => {
  assert.equal(isFresh(now - 90_000, now), true);
  assert.equal(isFresh(now - 90_001, now), false);
  assert.equal(isFresh(now + 31_000, now), false);
});


test("accepts only owner OAuth JWT claims bound to the Friday MCP resource", () => {
  const claims = {
    iss: "https://example.supabase.co/auth/v1",
    aud: "https://friday.example/mcp",
    exp: Math.floor(now / 1000) + 300,
    iat: Math.floor(now / 1000),
    sub: "owner-user-id",
    client_id: "registered-mcp-client",
    role: "authenticated",
    is_anonymous: false,
    email: "owner@example.com"
  };
  assert.equal(validateOwnerClaims(claims, {
    issuer: "https://example.supabase.co/auth/v1",
    resource: "https://friday.example/mcp",
    ownerEmail: "OWNER@example.com",
    now
  }), claims);
});

test("rejects OAuth tokens not bound to the exact Friday MCP audience", () => {
  const claims = {
    iss: "https://example.supabase.co/auth/v1",
    aud: "authenticated",
    exp: Math.floor(now / 1000) + 300,
    iat: Math.floor(now / 1000),
    sub: "owner-user-id",
    client_id: "registered-mcp-client",
    role: "authenticated",
    is_anonymous: false,
    email: "owner@example.com"
  };
  assert.throws(() => validateOwnerClaims(claims, {
    issuer: "https://example.supabase.co/auth/v1",
    resource: "https://friday.example/mcp",
    ownerEmail: "owner@example.com",
    now
  }), /token_audience_invalid/);
});

test("rejects wrong issuer, expired token, missing OAuth client and non-owner", () => {
  const base = {
    iss: "https://example.supabase.co/auth/v1",
    aud: "https://friday.example/mcp",
    exp: Math.floor(now / 1000) + 300,
    iat: Math.floor(now / 1000),
    sub: "owner-user-id",
    client_id: "registered-mcp-client",
    role: "authenticated",
    is_anonymous: false,
    email: "owner@example.com"
  };
  const options = { issuer: base.iss, resource: base.aud, ownerEmail: "owner@example.com", now };
  assert.throws(() => validateOwnerClaims({ ...base, iss: "https://attacker.example" }, options), /token_issuer_invalid/);
  assert.throws(() => validateOwnerClaims({ ...base, exp: Math.floor(now / 1000) }, options), /token_expired/);
  assert.throws(() => validateOwnerClaims({ ...base, nbf: Math.floor(now / 1000) + 1 }, options), /token_not_yet_valid/);
  assert.throws(() => validateOwnerClaims({ ...base, nbf: "tomorrow" }, options), /token_not_yet_valid/);
  assert.throws(() => validateOwnerClaims({ ...base, client_id: "" }, options), /token_subject_or_client_invalid/);
  assert.throws(() => validateOwnerClaims({ ...base, email: "other@example.com" }, options), /owner_access_denied/);
});


test("allows owner Supabase sessions for admin setup without weakening MCP client binding", () => {
  const claims = {
    iss: "https://example.supabase.co/auth/v1",
    aud: "authenticated",
    exp: Math.floor(now / 1000) + 300,
    iat: Math.floor(now / 1000),
    sub: "owner-user-id",
    role: "authenticated",
    is_anonymous: false,
    email: "owner@example.com"
  };
  const options = {
    issuer: "https://example.supabase.co/auth/v1",
    resource: "authenticated",
    ownerEmail: "owner@example.com",
    requireClientId: false,
    now
  };
  assert.equal(validateOwnerClaims(claims, options), claims);
  assert.throws(() => validateOwnerClaims(claims, { ...options, requireClientId: true }), /token_subject_or_client_invalid/);
});


test("binds Claude OAuth credentials to the dedicated Claude MCP resource, not ChatGPT /mcp", () => {
  const claims = {
    iss: "https://example.supabase.co/auth/v1",
    aud: "https://friday.example/claude/mcp",
    exp: Math.floor(now / 1000) + 300,
    iat: Math.floor(now / 1000),
    sub: "owner-user-id",
    client_id: "registered-claude-mcp-client",
    role: "authenticated",
    is_anonymous: false,
    email: "owner@example.com"
  };
  const options = {
    issuer: "https://example.supabase.co/auth/v1",
    resource: "https://friday.example/claude/mcp",
    ownerEmail: "owner@example.com",
    now
  };
  assert.equal(validateOwnerClaims(claims, options), claims);
  assert.throws(() => validateOwnerClaims(claims, {
    ...options, resource: "https://friday.example/mcp"
  }), /token_audience_invalid/);
});


test("owner rejection log is one structured, secret-free JSON record", () => {
  const claims = {
    aud: ["authenticated", "https://friday.example/claude/mcp"],
    iss: "https://project.supabase.co/auth/v1",
    client_id: "private-client-id",
    email: "private-owner@example.com",
    sub: "private-subject"
  };
  const line = formatOwnerRejectionLog("token_audience_invalid", claims);
  const parsed = JSON.parse(line);
  assert.deepEqual(parsed, {
    event: "owner_oauth_rejected",
    reason_code: "token_audience_invalid",
    aud: ["authenticated", "https://friday.example/claude/mcp"],
    iss: "https://project.supabase.co/auth/v1",
    client_id_present: true
  });
  assert.equal(line.includes("private-client-id"), false);
  assert.equal(line.includes("private-owner@example.com"), false);
  assert.equal(line.includes("private-subject"), false);
});

test("owner rejection diagnostics expose only reason, audience, issuer and client-id presence", () => {
  const claims = {
    aud: ["authenticated", "https://friday.example/claude/mcp"],
    iss: "https://project.supabase.co/auth/v1",
    client_id: "private-client-id",
    email: "private-owner@example.com",
    sub: "private-subject"
  };
  const diagnostic = ownerRejectionDiagnostic("token_audience_invalid", claims);
  assert.deepEqual(diagnostic, {
    reason_code: "token_audience_invalid",
    aud: ["authenticated", "https://friday.example/claude/mcp"],
    iss: "https://project.supabase.co/auth/v1",
    client_id_present: true
  });
  assert.equal(JSON.stringify(diagnostic).includes("private-client-id"), false);
  assert.equal(JSON.stringify(diagnostic).includes("private-owner@example.com"), false);
  assert.equal(JSON.stringify(diagnostic).includes("private-subject"), false);

  const missing = ownerRejectionDiagnostic("token_missing", null);
  assert.deepEqual(missing, {
    reason_code: "token_missing",
    aud: [],
    iss: null,
    client_id_present: false
  });

  const oversized = ownerRejectionDiagnostic("token_verification_failed", {
    aud: ["x".repeat(1000)],
    iss: "i".repeat(1000),
    client_id: "present"
  });
  assert.equal(oversized.aud[0].length, 512);
  assert.equal(oversized.iss.length, 512);
});
