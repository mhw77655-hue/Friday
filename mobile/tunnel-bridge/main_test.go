package main

import (
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"testing"
	"time"
)

func TestValidTunnelConfigAcceptsProviderIdentifiersAndExactSourceRevision(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	organizationID := "org-WBHny2fx55kAfLt1W8tnt5Aw"
	for _, tunnelID := range []string{
		"tunnel_0123456789abcdef0123456789abcdef",
		"tunnel_ab12_0123456789abcdef0123456789abcdef",
	} {
		if !validTunnelConfig(tunnelID, "sk-test-placeholder-key", organizationID, revision) {
			t.Fatalf("expected valid tunnel configuration for %q", tunnelID)
		}
	}
}

func TestValidTunnelConfigRejectsMalformedTunnelIdentifiers(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	organizationID := "org-WBHny2fx55kAfLt1W8tnt5Aw"
	for _, tunnelID := range []string{
		"",
		"12345678-1234-1234-1234-123456789abc",
		"tunnel_0123456789abcdef",
		"tunnel_0123456789abcdef0123456789abcdefEXTRA",
		"tunnel_ABCD_0123456789abcdef0123456789abcdef",
		"tunnel_abc_0123456789abcdef0123456789abcdef",
		"tunnel_abcde_0123456789abcdef0123456789abcdef",
	} {
		t.Run(tunnelID, func(t *testing.T) {
			if validTunnelConfig(tunnelID, "sk-test-placeholder-key", organizationID, revision) {
				t.Fatalf("expected malformed tunnel ID %q to be rejected", tunnelID)
			}
		})
	}
}

func TestValidTunnelConfigRejectsMalformedOrUnboundedInputs(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	cases := []struct {
		name, tunnelID, apiKey, organizationID, sourceRevision string
	}{
		{name: "empty tunnel ID", tunnelID: "", apiKey: "sk-test-placeholder-key", organizationID: "org-WBHny2fx55kAfLt1W8tnt5Aw", sourceRevision: revision},
		{name: "path-like tunnel ID", tunnelID: "../tunnel", apiKey: "sk-test-placeholder-key", organizationID: "org-WBHny2fx55kAfLt1W8tnt5Aw", sourceRevision: revision},
		{name: "short API key", tunnelID: "tunnel_0123456789abcdef", apiKey: "short", organizationID: "org-WBHny2fx55kAfLt1W8tnt5Aw", sourceRevision: revision},
		{name: "oversized API key", tunnelID: "tunnel_0123456789abcdef", apiKey: string(make([]byte, 513)), organizationID: "org-WBHny2fx55kAfLt1W8tnt5Aw", sourceRevision: revision},
		{name: "non-hex source revision", tunnelID: "tunnel_0123456789abcdef", apiKey: "sk-test-placeholder-key", organizationID: "org-WBHny2fx55kAfLt1W8tnt5Aw", sourceRevision: "z" + revision[1:]},
		{name: "short source revision", tunnelID: "tunnel_0123456789abcdef", apiKey: "sk-test-placeholder-key", organizationID: "org-WBHny2fx55kAfLt1W8tnt5Aw", sourceRevision: revision[:39]},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if validTunnelConfig(tc.tunnelID, tc.apiKey, tc.organizationID, tc.sourceRevision) {
				t.Fatal("expected configuration to be rejected")
			}
		})
	}
	if validTunnelConfig("tunnel_0123456789abcdef0123456789abcdef", "sk-test-placeholder-key", "", revision) {
		t.Fatal("missing organization ID must be rejected")
	}
}

func inspectionSnapshotFixture(revision string, capturedAt int64) []byte {
	inspection := map[string]any{
		"schema": "friday-live-inspection-v1",
		"source_revision": revision,
		"captured_at_epoch_ms": capturedAt,
		"device_capture_at_epoch_ms": capturedAt,
		"app_version_name": "1.0.999",
		"app_version_code": float64(1999),
		"android_api": float64(36),
		"network": "ready",
		"battery": "ready",
		"shizuku": "ready",
		"microphone_permission": "ready",
		"speech_recognition": "unknown",
		"voice_runtime": "unknown",
		"model_runtime": "ready",
		"native_inference_library_present": true,
		"installed_gguf_count": float64(2),
		"model_bootstrap_state": "MODEL_READY",
		"voice_host_state": "BOUND",
		"voice_state": "READY",
		"voice_restart_count": float64(1),
		"voice_ping_latency_ms": float64(12),
		"available_memory_bytes": float64(1024),
		"available_storage_bytes": float64(2048),
		"event_count": float64(0),
		"failure_count": float64(0),
		"turn_stage_counts": map[string]any{"MODEL_REQUEST_STARTED": float64(0)},
		"turn_route_counts": map[string]any{"CHATGPT": float64(0)},
		"turn_outcome_counts": map[string]any{"SUCCESS": float64(0)},
		"process_exit_reason_counts": map[string]any{"CRASH": float64(0)},
		"recent_turn_events": []any{},
		"privacy": map[string]any{
			"structured_turn_lifecycle_events_included": true,
			"conversation_content_included": false,
			"transcripts_or_audio_included": false,
			"screen_or_notification_content_included": false,
			"personal_files_or_memory_included": false,
			"credentials_or_tokens_included": false,
			"raw_events_or_failure_messages_included": false,
		},
	}
	payload := map[string]any{
		"schema": "friday-android-direct-inspection-v1",
		"captured_at_epoch_ms": capturedAt,
		"source_revision": revision,
		"inspection": inspection,
		"update": map[string]any{
			"status": "unknown",
			"target_version_code": float64(-1),
			"progress_percent": float64(-1),
			"failure_code": "none",
		},
	}
	encoded, _ := json.Marshal(payload)
	return encoded
}


func inspectionSnapshotV2Fixture(revision string, capturedAt int64) []byte {
	inspection := map[string]any{
		"schema": "friday-live-inspection-v2",
		"captured_at_epoch_ms": capturedAt,
		"device_capture_at_epoch_ms": capturedAt,
		"source_revision": revision,
		"app_version_name": "1.0.981",
		"app_version_code": float64(1981),
		"android_api": float64(34),
		"network": "ready",
		"battery": "ready",
		"shizuku": "ready",
		"microphone_permission": "ready",
		"speech_recognition": "unknown",
		"voice_runtime": "unknown",
		"model_runtime": "degraded",
		"native_inference_library_present": true,
		"installed_gguf_count": float64(0),
		"model_import": map[string]any{
			"phase": "COMPLETE", "model_id": "qwen3.5-2b",
			"bytes_processed": float64(1200000000), "expected_bytes": float64(1200000000),
			"active": false, "error_present": false,
		},
		"model_bootstrap_state": "WAITING_FOR_NATIVE_RUNTIME",
		"voice_host_state": "OFFLINE",
		"voice_state": "STOPPED",
		"voice_restart_count": float64(0),
		"voice_ping_latency_ms": nil,
		"available_memory_bytes": float64(1024),
		"available_storage_bytes": float64(2048),
		"event_count": float64(0),
		"failure_count": float64(0),
		"privacy": map[string]any{
			"conversation_content_included": false,
			"transcripts_or_audio_included": false,
			"screen_or_notification_content_included": false,
			"personal_files_or_memory_included": false,
			"credentials_or_tokens_included": false,
			"model_import_error_text_included": false,
			"raw_events_or_failure_messages_included": false,
		},
	}
	payload := map[string]any{
		"schema": "friday-android-direct-inspection-v1",
		"captured_at_epoch_ms": capturedAt,
		"source_revision": revision,
		"inspection": inspection,
		"update": map[string]any{
			"status": "unknown",
			"target_version_code": float64(-1),
			"progress_percent": float64(-1),
			"failure_code": "none",
		},
	}
	encoded, _ := json.Marshal(payload)
	return encoded
}

func TestBuildInspectionSnapshotResponseMarksFreshAndStaleEvidence(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"

	fresh, freshness, err := buildInspectionSnapshotResponse(
		inspectionSnapshotFixture(revision, now.UnixMilli()-5_000),
		revision,
		now,
	)
	if err != nil {
		t.Fatalf("fresh snapshot rejected: %v", err)
	}
	if freshness != "fresh" || !strings.Contains(string(fresh), `"bridge_snapshot_freshness":"fresh"`) {
		t.Fatalf("freshness metadata missing: %s", fresh)
	}

	stale, freshness, err := buildInspectionSnapshotResponse(
		inspectionSnapshotFixture(revision, now.UnixMilli()-120_000),
		revision,
		now,
	)
	if err != nil {
		t.Fatalf("stale but valid snapshot rejected: %v", err)
	}
	if freshness != "stale" || !strings.Contains(string(stale), `"bridge_snapshot_age_ms":120000`) {
		t.Fatalf("stale evidence was not labelled: %s", stale)
	}
}

func TestBuildInspectionSnapshotResponseRejectsPrivacyAndIdentityViolations(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	valid := inspectionSnapshotFixture(revision, now.UnixMilli())

	if _, _, err := buildInspectionSnapshotResponse(valid, strings.Repeat("a", 40), now); err == nil {
		t.Fatal("snapshot from a different source revision must be rejected")
	}
	var envelope map[string]any
	if err := json.Unmarshal(valid, &envelope); err != nil {
		t.Fatal(err)
	}
	inspection := envelope["inspection"].(map[string]any)
	inspection["privacy"].(map[string]any)["screen_or_notification_content_included"] = true
	badPrivacy, _ := json.Marshal(envelope)
	if _, _, err := buildInspectionSnapshotResponse(badPrivacy, revision, now); err == nil {
		t.Fatal("snapshot violating the privacy contract must be rejected")
	}
	if _, _, err := buildInspectionSnapshotResponse([]byte("{"), revision, now); err == nil {
		t.Fatal("malformed JSON must be rejected")
	}
	if _, _, err := buildInspectionSnapshotResponse(make([]byte, 64*1024+1), revision, now); err == nil {
		t.Fatal("oversized snapshot must be rejected")
	}
	if _, _, err := buildInspectionSnapshotResponse(
		inspectionSnapshotFixture(revision, now.UnixMilli()+120_000), revision, now,
	); err == nil {
		t.Fatal("future-dated snapshot must be rejected")
	}
}


func TestBuildInspectionSnapshotResponseAcceptsStrictV2Projection(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	payload := inspectionSnapshotV2Fixture(revision, now.UnixMilli())
	encoded, freshness, err := buildInspectionSnapshotResponse(payload, revision, now)
	if err != nil {
		t.Fatalf("valid v2 snapshot rejected: %v", err)
	}
	if freshness != "fresh" || !strings.Contains(string(encoded), "\"friday-live-inspection-v2\"") {
		t.Fatalf("v2 schema or freshness metadata missing: %s", encoded)
	}

	cases := []struct {
		name string
		mutate func(map[string]any)
	}{
		{"unknown_model_import_phase", func(s map[string]any) { s["model_import"].(map[string]any)["phase"] = "private failure text" }},
		{"model_import_error_export_enabled", func(s map[string]any) { s["privacy"].(map[string]any)["model_import_error_text_included"] = true }},
		{"unapproved_model_import_field", func(s map[string]any) { s["model_import"].(map[string]any)["raw_error"] = "secret" }},
		{"inconsistent_import_activity", func(s map[string]any) { s["model_import"].(map[string]any)["active"] = true }},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			var envelope map[string]any
			if err := json.Unmarshal(payload, &envelope); err != nil { t.Fatal(err) }
			tc.mutate(envelope["inspection"].(map[string]any))
			invalid, err := json.Marshal(envelope)
			if err != nil { t.Fatal(err) }
			if _, _, err := buildInspectionSnapshotResponse(invalid, revision, now); err == nil {
				t.Fatal("invalid v2 snapshot must be rejected")
			}
		})
	}
}

func TestInspectionSnapshotAcceptsTypedRuntimeAndVoiceFields(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	if _, _, err := buildInspectionSnapshotResponse(inspectionSnapshotFixture(revision, now.UnixMilli()), revision, now); err != nil {
		t.Fatalf("valid expanded runtime snapshot rejected: %v", err)
	}
}

func TestInspectionSnapshotRejectsInvalidExpandedRuntimeFields(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	cases := []struct {
		name string
		mutate func(map[string]any)
	}{
		{"unknown_model_bootstrap_state", func(s map[string]any) { s["model_bootstrap_state"] = "private reason text" }},
		{"unknown_voice_host_state", func(s map[string]any) { s["voice_host_state"] = "PRIVATE_HOST" }},
		{"unknown_voice_state", func(s map[string]any) { s["voice_state"] = "PRIVATE_STATE" }},
		{"negative_gguf_count", func(s map[string]any) { s["installed_gguf_count"] = float64(-1) }},
		{"fractional_voice_restart_count", func(s map[string]any) { s["voice_restart_count"] = float64(1.5) }},
		{"negative_voice_ping", func(s map[string]any) { s["voice_ping_latency_ms"] = float64(-1) }},
		{"invalid_native_flag", func(s map[string]any) { s["native_inference_library_present"] = "true" }},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			var envelope map[string]any
			if err := json.Unmarshal(inspectionSnapshotFixture(revision, now.UnixMilli()), &envelope); err != nil { t.Fatal(err) }
			tc.mutate(envelope["inspection"].(map[string]any))
			payload, err := json.Marshal(envelope)
			if err != nil { t.Fatal(err) }
			if _, _, err := buildInspectionSnapshotResponse(payload, revision, now); err == nil {
				t.Fatal("invalid expanded runtime field must be rejected")
			}
		})
	}
}

func TestInspectionSnapshotRejectsUnboundedUpdaterFields(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	valid := inspectionSnapshotFixture(revision, now.UnixMilli())
	var envelope map[string]any
	if err := json.Unmarshal(valid, &envelope); err != nil {
		t.Fatal(err)
	}
	update := envelope["update"].(map[string]any)
	update["status"] = "package-manager timed out with private detail"
	invalidStatus, _ := json.Marshal(envelope)
	if _, _, err := buildInspectionSnapshotResponse(invalidStatus, revision, now); err == nil {
		t.Fatal("free-form updater status must be rejected")
	}
	update["status"] = "failed"
	update["failure_code"] = "private stack trace"
	invalidFailure, _ := json.Marshal(envelope)
	if _, _, err := buildInspectionSnapshotResponse(invalidFailure, revision, now); err == nil {
		t.Fatal("free-form updater failure code must be rejected")
	}
	update["failure_code"] = "package_manager_timeout"
	update["progress_percent"] = float64(101)
	invalidProgress, _ := json.Marshal(envelope)
	if _, _, err := buildInspectionSnapshotResponse(invalidProgress, revision, now); err == nil {
		t.Fatal("out-of-range updater progress must be rejected")
	}
}


func TestStructuredInspectionFieldsExposeValidatedPrivacyAllowlist(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	encoded, freshness, err := buildInspectionSnapshotResponse(
		inspectionSnapshotFixture(revision, now.UnixMilli()-5_000), revision, now,
	)
	if err != nil { t.Fatalf("valid snapshot rejected: %v", err) }
	fields, err := structuredInspectionFields(encoded, freshness)
	if err != nil { t.Fatalf("structured projection failed: %v", err) }
	for _, key := range []string{
		"schema", "snapshot_freshness", "source_revision", "captured_at_epoch_ms",
		"bridge_snapshot_age_ms", "snapshot_json",
	} {
		if fields[key] == "" { t.Errorf("structured diagnostic field %q is missing", key) }
	}
	var envelope map[string]any
	if err := json.Unmarshal([]byte(fields["snapshot_json"]), &envelope); err != nil {
		t.Fatalf("snapshot_json must preserve valid JSON: %v", err)
	}
	inspection, ok := envelope["inspection"].(map[string]any)
	if !ok { t.Fatalf("inspection must remain a nested JSON object: %#v", envelope["inspection"]) }
	update, ok := envelope["update"].(map[string]any)
	if !ok { t.Fatalf("updater must remain a nested JSON object: %#v", envelope["update"]) }
	if fields["snapshot_freshness"] != "fresh" || fields["source_revision"] != revision ||
		inspection["app_version_name"] != "1.0.999" || inspection["network"] != "ready" ||
		update["status"] != "unknown" {
		t.Fatalf("unexpected structured diagnostics: %+v", fields)
	}
	if _, ok := envelope["captured_at_epoch_ms"].(float64); !ok {
		t.Fatalf("capture timestamp must remain numeric, got %T", envelope["captured_at_epoch_ms"])
	}
	for _, forbidden := range []string{"conversation_content", "transcript_text", "screen_text", "api_key", "private_key", "raw_exception"} {
		if _, exists := inspection[forbidden]; exists {
			t.Fatalf("private field %q must never be exported", forbidden)
		}
	}
	privacy, ok := inspection["privacy"].(map[string]any)
	if !ok || privacy["conversation_content_included"] != false {
		t.Fatal("nested inspection must retain the validated privacy contract")
	}
}

func TestValidSnapshotPathIsConstrainedToPrivateSnapshotFilename(t *testing.T) {
	valid := "/data/user/0/ai.friday.assistant/files/friday-tunnel/inspection-snapshot.json"
	if !validSnapshotPath(valid) {
		t.Fatal("expected app-private snapshot path to be accepted")
	}
	for _, invalid := range []string{
		"relative/friday-tunnel/inspection-snapshot.json",
		"/data/user/0/ai.friday.assistant/files/other/inspection-snapshot.json",
		"/data/user/0/ai.friday.assistant/files/friday-tunnel/other.json",
		"/data/user/0/ai.friday.assistant/files/friday-tunnel/../other/inspection-snapshot.json",
		"/" + strings.Repeat("a", 1100) + "/friday-tunnel/inspection-snapshot.json",
	} {
		if validSnapshotPath(invalid) {
			t.Fatalf("expected path to be rejected: %q", invalid)
		}
	}
}


func TestInspectionSnapshotAcceptsClosedUpdaterProgressPhases(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	phases := []string{
		"checking", "downloading", "current", "staged", "transferring",
		"installing", "awaiting_approval", "awaiting_health", "healthy", "failed", "unknown",
	}
	for _, phase := range phases {
		t.Run(phase, func(t *testing.T) {
			var envelope map[string]any
			if err := json.Unmarshal(inspectionSnapshotFixture(revision, now.UnixMilli()), &envelope); err != nil {
				t.Fatal(err)
			}
			update := envelope["update"].(map[string]any)
			update["status"] = phase
			update["progress_percent"] = float64(40)
			payload, err := json.Marshal(envelope)
			if err != nil { t.Fatal(err) }
			if _, _, err := buildInspectionSnapshotResponse(payload, revision, now); err != nil {
				t.Fatalf("closed updater phase rejected: %v", err)
			}
		})
	}
}


func validTaskProposalArguments(now time.Time, revision string) map[string]any {
	return map[string]any{
		"task_id": "chatgpt-0123456789abcdef0123456789abcdef",
		"task_key": "friday.updater.recovery",
		"goal": "Repair the updater recovery state machine",
		"instructions": "Inspect the current updater path, implement the missing state transition, and add regression tests.",
		"acceptance_criteria": []any{"No duplicate install after an ambiguous commit", "A staged APK remains retryable when not installed"},
		"source_revision": revision,
		"created_at_epoch_ms": now.UnixMilli(),
		"expires_at_epoch_ms": now.Add(time.Hour).UnixMilli(),
	}
}

func TestParseTaskProposalBindsIdentityRevisionAndExpiry(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	valid := validTaskProposalArguments(now, revision)
	proposal, err := parseTaskProposal(valid, revision, now)
	if err != nil {
		t.Fatalf("valid task proposal rejected: %v", err)
	}
	if proposal.TaskID != valid["task_id"] || proposal.SourceRevision != revision {
		t.Fatalf("proposal identity was not preserved: %+v", proposal)
	}
	if got := proposalIdentityDigest(proposal); got != "376d8fb773980264e022c138fb428ac6dca61f9f1a18dba02361b24fc056382f" {
		t.Fatalf("proposal identity digest does not match the Android canonical digest: %s", got)
	}
	serverStamped := validTaskProposalArguments(now, revision)
	delete(serverStamped, "created_at_epoch_ms")
	delete(serverStamped, "expires_at_epoch_ms")
	stamped, err := parseTaskProposal(serverStamped, revision, now)
	if err != nil || stamped.CreatedAtEpochMs != now.UnixMilli() ||
		stamped.ExpiresAtEpochMs != now.Add(time.Hour).UnixMilli() {
		t.Fatalf("missing delivery timestamps should be assigned by Friday: proposal=%+v err=%v", stamped, err)
	}
	delayedArguments := validTaskProposalArguments(now, revision)
	delayedArguments["created_at_epoch_ms"] = now.Add(-10 * time.Minute).UnixMilli()
	delayedArguments["expires_at_epoch_ms"] = now.Add(30 * time.Minute).UnixMilli()
	delayed, err := parseTaskProposal(delayedArguments, revision, now.Add(10*time.Minute))
	if err != nil || delayed.CreatedAtEpochMs != now.Add(-10*time.Minute).UnixMilli() {
		t.Fatalf("queued proposal should remain valid before expiry: proposal=%+v err=%v", delayed, err)
	}
	cases := []struct {
		name string
		mutate func(map[string]any)
	}{
		{"wrong source revision", func(a map[string]any) { a["source_revision"] = strings.Repeat("a", 40) }},
		{"expired", func(a map[string]any) { a["expires_at_epoch_ms"] = now.Add(-time.Second).UnixMilli() }},
		{"malformed task ID", func(a map[string]any) { a["task_id"] = "../escape" }},
		{"unknown field", func(a map[string]any) { a["raw_prompt"] = "must not cross the tunnel" }},
		{"empty acceptance criteria", func(a map[string]any) { a["acceptance_criteria"] = []any{} }},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			arguments := validTaskProposalArguments(now, revision)
			tc.mutate(arguments)
			if _, err := parseTaskProposal(arguments, revision, now); err == nil {
				t.Fatal("invalid proposal was accepted")
			}
		})
	}
}

func TestTaskHandoffIsDurableIdempotentAndRejectsChangedContent(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	proposal, err := parseTaskProposal(validTaskProposalArguments(now, revision), revision, now)
	if err != nil { t.Fatal(err) }
	root := filepath.Join(t.TempDir(), "task-inbox")
	state, err := writeTaskProposal(root, proposal)
	if err != nil || state != "QUEUED_FOR_IMPORT" {
		t.Fatalf("proposal was not durably queued: state=%s err=%v", state, err)
	}
	queued, err := readPendingTaskStatus(root, proposal.TaskID)
	if err != nil || queued.Status != "QUEUED_FOR_IMPORT" ||
		queued.ProposalSHA256 != proposalIdentityDigest(proposal) {
		t.Fatalf("pending task status was not projected safely: %+v err=%v", queued, err)
	}
	state, err = writeTaskProposal(root, proposal)
	if err != nil || state != "QUEUED_FOR_IMPORT" {
		t.Fatalf("identical retry was not idempotent: state=%s err=%v", state, err)
	}
	retryTimestamp := proposal
	retryTimestamp.CreatedAtEpochMs += 5_000
	state, err = writeTaskProposal(root, retryTimestamp)
	if err != nil || state != "QUEUED_FOR_IMPORT" {
		t.Fatalf("delivery timestamp change must not break idempotency: state=%s err=%v", state, err)
	}
	changed := proposal
	changed.Goal = "Different goal under the same task ID"
	if _, err := writeTaskProposal(root, changed); err == nil {
		t.Fatal("changed content under a stable task ID must be rejected")
	}
	changedExpiry := proposal
	changedExpiry.ExpiresAtEpochMs += 60_000
	state, err = writeTaskProposal(root, changedExpiry)
	if err != nil || state != "QUEUED_FOR_IMPORT" {
		t.Fatalf("server-managed expiry changes on retry must preserve the first queued receipt: state=%s err=%v", state, err)
	}
	queuedBytes, err := os.ReadFile(filepath.Join(root, "pending", proposal.TaskID+".json"))
	if err != nil { t.Fatal(err) }
	var queuedProposal taskProposal
	if err := json.Unmarshal(queuedBytes, &queuedProposal); err != nil { t.Fatal(err) }
	if queuedProposal.ExpiresAtEpochMs != proposal.ExpiresAtEpochMs {
		t.Fatal("an idempotent retry must not extend the original proposal expiry")
	}
	path := filepath.Join(root, "pending", proposal.TaskID+".json")
	info, err := os.Stat(path)
	if err != nil || info.Size() == 0 || info.Size() > 8*1024 {
		t.Fatalf("durable proposal file is missing or unbounded: info=%v err=%v", info, err)
	}

	// After Friday imports and removes the transient handoff file, the local
	// status projection's digest still binds duplicate delivery to exact content.
	statusDir := filepath.Join(root, "status")
	if err := os.MkdirAll(statusDir, 0700); err != nil { t.Fatal(err) }
	status := taskStatusSnapshot{
		TaskID: proposal.TaskID, Status: "WAITING_APPROVAL",
		ProposalSHA256: proposalIdentityDigest(proposal),
		CreatedAtEpochMs: proposal.CreatedAtEpochMs,
	}
	statusBytes, _ := json.Marshal(status)
	if err := os.WriteFile(filepath.Join(statusDir, proposal.TaskID+".json"), statusBytes, 0600); err != nil { t.Fatal(err) }
	if err := os.Remove(path); err != nil { t.Fatal(err) }
	state, err = writeTaskProposal(root, retryTimestamp)
	if err != nil || state != "WAITING_APPROVAL" {
		t.Fatalf("replay after import with a new delivery timestamp was not idempotent: state=%s err=%v", state, err)
	}
	state, err = writeTaskProposal(root, changedExpiry)
	if err != nil || state != "WAITING_APPROVAL" {
		t.Fatalf("replay after import with a re-stamped expiry was not idempotent: state=%s err=%v", state, err)
	}
	changedAfterImport := proposal
	changedAfterImport.Instructions = "Changed instructions under the same ID."
	if _, err := writeTaskProposal(root, changedAfterImport); err == nil {
		t.Fatal("changed content after import must remain rejected")
	}
}

func TestTaskStatusReaderReturnsOnlyClosedStatusAndBoundedTimestamps(t *testing.T) {
	root := t.TempDir()
	taskID := "chatgpt-0123456789abcdef0123456789abcdef"
	if _, err := readTaskStatus(root, taskID); !os.IsNotExist(err) {
		t.Fatalf("missing status should remain not-found, got %v", err)
	}
	statusDir := filepath.Join(root, "status")
	if err := os.MkdirAll(statusDir, 0700); err != nil { t.Fatal(err) }
	started := int64(1_800_000_000_100)
	status := taskStatusSnapshot{
		TaskID: taskID, Status: "WAITING_APPROVAL",
		ProposalSHA256: strings.Repeat("a", 64),
		CreatedAtEpochMs: 1_800_000_000_000, StartedAtEpochMs: &started,
	}
	encoded, _ := json.Marshal(status)
	if err := os.WriteFile(filepath.Join(statusDir, taskID+".json"), encoded, 0600); err != nil { t.Fatal(err) }
	loaded, err := readTaskStatus(root, taskID)
	if err != nil || loaded.Status != "WAITING_APPROVAL" || loaded.TaskID != taskID {
		t.Fatalf("valid status rejected: %+v err=%v", loaded, err)
	}
	status.Status = "RUNNING_WITH_PRIVATE_STACKTRACE"
	encoded, _ = json.Marshal(status)
	if err := os.WriteFile(filepath.Join(statusDir, taskID+".json"), encoded, 0600); err != nil { t.Fatal(err) }
	if _, err := readTaskStatus(root, taskID); err == nil {
		t.Fatal("free-form task status must be rejected")
	}
}


func TestTaskHandoffRejectsQueueOverflow(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	proposal, err := parseTaskProposal(validTaskProposalArguments(now, revision), revision, now)
	if err != nil { t.Fatal(err) }
	pending := filepath.Join(t.TempDir(), "task-inbox", "pending")
	if err := os.MkdirAll(pending, 0700); err != nil { t.Fatal(err) }
	for i := 0; i < 64; i++ {
		name := filepath.Join(pending, fmt.Sprintf("queued-%02d.json", i))
		if err := os.WriteFile(name, []byte("{}"), 0600); err != nil { t.Fatal(err) }
	}
	if _, err := writeTaskProposal(filepath.Dir(pending), proposal); err == nil {
		t.Fatal("the bounded task queue must reject a 65th pending proposal")
	}
}


func TestPruneTerminalTaskStatusesRetainsActiveAndNewestHistory(t *testing.T) {
	root := t.TempDir()
	statusDir := filepath.Join(root, "status")
	if err := os.MkdirAll(statusDir, 0700); err != nil { t.Fatal(err) }
	base := int64(1_800_000_000_000)
	for i := 0; i < 520; i++ {
		taskID := fmt.Sprintf("chatgpt-%032x", i+1)
		status := taskStatusSnapshot{
			TaskID: taskID,
			Status: "COMPLETED",
			ProposalSHA256: strings.Repeat("a", 64),
			CreatedAtEpochMs: base + int64(i),
		}
		completed := base + int64(i) + 1
		status.CompletedAtEpochMs = &completed
		if i == 519 {
			status.Status = "WAITING_APPROVAL"
			status.CompletedAtEpochMs = nil
		}
		encoded, err := json.Marshal(status)
		if err != nil { t.Fatal(err) }
		if err := os.WriteFile(filepath.Join(statusDir, taskID+".json"), encoded, 0600); err != nil { t.Fatal(err) }
	}
	if err := pruneTerminalTaskStatuses(root); err != nil { t.Fatal(err) }
	entries, err := os.ReadDir(statusDir)
	if err != nil { t.Fatal(err) }
	if len(entries) != retainedTerminalTaskStatuses {
		t.Fatalf("expected %d retained receipts, got %d", retainedTerminalTaskStatuses, len(entries))
	}
	activeID := fmt.Sprintf("chatgpt-%032x", 520)
	if _, err := readTaskStatus(root, activeID); err != nil {
		t.Fatalf("active proposal status must never be pruned: %v", err)
	}
	oldestID := fmt.Sprintf("chatgpt-%032x", 1)
	if _, err := readTaskStatus(root, oldestID); !os.IsNotExist(err) {
		t.Fatalf("oldest terminal receipt should be pruned, got err=%v", err)
	}
	newestTerminalID := fmt.Sprintf("chatgpt-%032x", 519)
	if _, err := readTaskStatus(root, newestTerminalID); err != nil {
		t.Fatalf("newest terminal receipt should be retained: %v", err)
	}
}

func engineeringInventoryFixture(revision string, capturedAt int64) []byte {
	organs := map[string]any{
		"environment_manager": true, "model_manager": true, "nano_symbiosis": true,
		"offline_model_backend": true, "runtime_binder": true, "session_manager": true,
		"task_inbox": true, "approval_queue": true, "cognitive_engine": true,
		"friday_individual": true, "continuity_law": true, "anchor_engine": true,
		"graph_store": true, "blended_memory_retriever": true, "identity_context": true,
		"continuity_gate": true, "turn_trace_store": true, "thread_tracker": true,
		"provenance_ledger": true, "adapter_manifest": true, "memory_consolidation_loop": true,
		"capability_fabric": true, "universal_research_engine": true,
		"android_device_control_router": true, "system_graph": true, "application_self_study": true,
	}
	payload := map[string]any{
		"schema": "friday-engineering-inventory-v2",
		"captured_at_epoch_ms": capturedAt,
		"source_revision": revision,
		"app_version_name": "1.0.885",
		"app_version_code": float64(1885),
		"engine_readiness": "ready",
		"capability_stage": float64(5),
		"capabilities": map[string]any{"memory_graph": true, "device_control": false},
		"organs": organs,
		"memory": map[string]any{"graph_node_count": float64(42), "memory_content_exported": false},
		"tasks": map[string]any{"total": float64(4), "waiting_approval": float64(1), "pending": float64(1), "running": float64(0), "completed": float64(1), "failed": float64(1), "cancelled": float64(0)},
		"tunnel": map[string]any{"enabled": true, "status": "ready"},
		"runtime_service": map[string]any{"keep_alive_enabled": true, "running": true, "last_start_failure_present": false},
		"engineering_control": map[string]any{"enabled": true, "authorization_required": true},
		"privacy": map[string]any{
			"conversation_content_exported": false,
			"transcripts_or_audio_exported": false,
			"personal_files_exported": false,
			"memory_content_exported": false,
			"credentials_or_tokens_exported": false,
			"raw_failure_text_exported": false,
		},
	}
	encoded, _ := json.Marshal(payload)
	return encoded
}

func TestBuildEngineeringInventoryResponseValidatesIdentityAndFreshness(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	encoded, freshness, err := buildEngineeringInventoryResponse(
		engineeringInventoryFixture(revision, now.UnixMilli()-5_000), revision, now,
	)
	if err != nil { t.Fatalf("valid inventory rejected: %v", err) }
	if freshness != "fresh" || !strings.Contains(string(encoded), `"inventory_freshness":"fresh"`) {
		t.Fatalf("freshness metadata missing: %s", encoded)
	}
	if _, _, err := buildEngineeringInventoryResponse(
		engineeringInventoryFixture(revision, now.UnixMilli()-120_000), revision, now,
	); err != nil {
		t.Fatalf("stale-but-bounded inventory should remain readable and labelled: %v", err)
	}
	if _, _, err := buildEngineeringInventoryResponse(
		engineeringInventoryFixture(revision, now.UnixMilli()-6*60_000), revision, now,
	); err == nil {
		t.Fatal("inventory older than five minutes must be rejected")
	}
	if _, _, err := buildEngineeringInventoryResponse(
		engineeringInventoryFixture(revision, now.UnixMilli()), strings.Repeat("a", 40), now,
	); err == nil {
		t.Fatal("inventory from another installed source revision must be rejected")
	}
}

func TestBuildEngineeringInventoryResponseRejectsPrivacyAndUnknownFields(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	valid := engineeringInventoryFixture(revision, now.UnixMilli())
	var inventory map[string]any
	if err := json.Unmarshal(valid, &inventory); err != nil { t.Fatal(err) }
	inventory["unexpected_file_dump"] = "not allowed"
	unknown, _ := json.Marshal(inventory)
	if _, _, err := buildEngineeringInventoryResponse(unknown, revision, now); err == nil {
		t.Fatal("unknown inventory fields must be rejected")
	}
	delete(inventory, "unexpected_file_dump")
	inventory["privacy"].(map[string]any)["memory_content_exported"] = true
	privacyViolation, _ := json.Marshal(inventory)
	if _, _, err := buildEngineeringInventoryResponse(privacyViolation, revision, now); err == nil {
		t.Fatal("memory content export must violate the inventory privacy contract")
	}
	delete(inventory, "privacy")
	withoutPrivacy, _ := json.Marshal(inventory)
	if _, _, err := buildEngineeringInventoryResponse(withoutPrivacy, revision, now); err == nil {
		t.Fatal("missing privacy declaration must be rejected")
	}
	if _, _, err := buildEngineeringInventoryResponse(make([]byte, 64*1024+1), revision, now); err == nil {
		t.Fatal("oversized inventory must be rejected")
	}
}

func TestBuildEngineeringInventoryResponseRejectsMalformedRuntimeServiceState(t *testing.T) {
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	valid := engineeringInventoryFixture(revision, now.UnixMilli())
	for _, mutate := range []func(map[string]any){
		func(inventory map[string]any) {
			delete(inventory["runtime_service"].(map[string]any), "running")
		},
		func(inventory map[string]any) {
			inventory["runtime_service"].(map[string]any)["keep_alive_enabled"] = "yes"
		},
		func(inventory map[string]any) {
			inventory["runtime_service"] = map[string]any{"keep_alive_enabled": true}
		},
	} {
		var inventory map[string]any
		if err := json.Unmarshal(valid, &inventory); err != nil { t.Fatal(err) }
		mutate(inventory)
		encoded, err := json.Marshal(inventory)
		if err != nil { t.Fatal(err) }
		if _, _, err := buildEngineeringInventoryResponse(encoded, revision, now); err == nil {
			t.Fatal("malformed runtime service state must be rejected")
		}
	}
}

func TestQueueEngineeringCommandIsIdempotentAndRejectsChangedContent(t *testing.T) {
	root := t.TempDir()
	now := time.UnixMilli(1_800_000_000_000)
	input := engineeringCommandInput{
		Operation: "memory.query",
		Arguments: map[string]any{"subject": "Friday"},
		IdempotencyKey: "friday-memory-read-001",
		ManifestHash: currentCapabilityManifestHash(),
	}
	first, err := queueEngineeringCommand(root, input, "0123456789abcdef0123456789abcdef01234567", now)
	if err != nil { t.Fatalf("queue command: %v", err) }
	second, err := queueEngineeringCommand(root, input, "0123456789abcdef0123456789abcdef01234567", now.Add(time.Second))
	if err != nil { t.Fatalf("retry command: %v", err) }
	if first != second { t.Fatalf("idempotent retry changed command ID: %s != %s", first, second) }
	changed := input
	changed.Arguments = map[string]any{"subject": "Unrelated"}
	if _, err := queueEngineeringCommand(root, changed, "0123456789abcdef0123456789abcdef01234567", now.Add(2*time.Second)); err == nil {
		t.Fatal("reusing an idempotency key with changed content must be rejected")
	}
}

func TestQueueEngineeringCommandRejectsUnapprovedOperationsAndMalformedKeys(t *testing.T) {
	root := t.TempDir()
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	cases := []engineeringCommandInput{
		{Operation: "shell.exec", Arguments: map[string]any{"command": "id"}, IdempotencyKey: "friday-command-001", ManifestHash: currentCapabilityManifestHash()},
		{Operation: "memory.query", Arguments: map[string]any{"subject": "Friday"}, IdempotencyKey: "short", ManifestHash: currentCapabilityManifestHash()},
	}
	for _, input := range cases {
		if _, err := queueEngineeringCommand(root, input, revision, now); err == nil {
			t.Fatalf("expected invalid command to be rejected: %#v", input)
		}
	}
}

func TestReadEngineeringCommandResultValidatesIdentityAndStatus(t *testing.T) {
	root := t.TempDir()
	completed := filepath.Join(root, "completed")
	if err := os.MkdirAll(completed, 0700); err != nil { t.Fatal(err) }
	commandID := "cmd-0123456789abcdef0123456789abcdef"
	payload := map[string]any{
		"schema": "friday-engineering-command-result-v1",
		"command_id": commandID,
		"status": "completed",
		"identity_sha256": strings.Repeat("a", 64),
		"completed_at_epoch_ms": int64(1_800_000_000_000),
		"result": map[string]any{"stored": true},
	}
	encoded, _ := json.Marshal(payload)
	if err := os.WriteFile(filepath.Join(completed, commandID+".json"), encoded, 0600); err != nil { t.Fatal(err) }
	result, err := readEngineeringCommandResult(root, commandID)
	if err != nil { t.Fatalf("valid result rejected: %v", err) }
	if result["status"] != "completed" { t.Fatalf("unexpected status: %#v", result["status"]) }
	if _, err := readEngineeringCommandResult(root, "cmd-aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"); err == nil {
		t.Fatal("missing command result should not be accepted")
	}
}

func TestReadEngineeringCommandResultRejectsMissingIdentityDigest(t *testing.T) {
	root := t.TempDir()
	completed := filepath.Join(root, "completed")
	if err := os.MkdirAll(completed, 0700); err != nil { t.Fatal(err) }
	commandID := "cmd-aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
	payload := map[string]any{
		"schema": "friday-engineering-command-result-v1",
		"command_id": commandID,
		"status": "completed",
		"completed_at_epoch_ms": int64(1_800_000_000_000),
	}
	encoded, _ := json.Marshal(payload)
	if err := os.WriteFile(filepath.Join(completed, commandID+".json"), encoded, 0600); err != nil { t.Fatal(err) }
	if _, err := readEngineeringCommandResult(root, commandID); err == nil {
		t.Fatal("result without a valid identity digest must be rejected")
	}
}

func TestQueueEngineeringCommandAcceptsOnlyDeclaredTypedOperationFamilies(t *testing.T) {
	root := t.TempDir()
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	for _, capability := range capabilityDescriptors() {
		validArguments, ok := capability.SelfTest["valid_arguments"].(map[string]any)
		if !ok { t.Fatalf("capability %q has no valid self-test arguments", capability.ID) }
		input := engineeringCommandInput{
			Operation: capability.ID,
			Arguments: validArguments,
			IdempotencyKey: "friday-operation-test-" + strings.ReplaceAll(capability.ID, ".", "-"),
			ManifestHash: currentCapabilityManifestHash(),
		}
		if _, err := queueEngineeringCommand(root, input, revision, now); err != nil {
			t.Fatalf("declared operation %q rejected its manifest self-test arguments: %v", capability.ID, err)
		}
	}
}

func TestQueueEngineeringCommandRejectsArgumentsOutsideCapabilitySchema(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	cases := []engineeringCommandInput{
		{Operation: "builder.status", Arguments: map[string]any{"unexpected": true}, IdempotencyKey: "builder-schema-test-001", ManifestHash: currentCapabilityManifestHash()},
		{Operation: "memory.history", Arguments: map[string]any{"subject": "Friday"}, IdempotencyKey: "memory-history-schema-001", ManifestHash: currentCapabilityManifestHash()},
		{Operation: "models.set_active_provider", Arguments: map[string]any{"provider_type": "NOT_A_PROVIDER"}, IdempotencyKey: "model-provider-schema-001", ManifestHash: currentCapabilityManifestHash()},
	}
	for _, input := range cases {
		if _, err := queueEngineeringCommand(t.TempDir(), input, revision, time.Now()); err == nil {
			t.Fatalf("capability schema accepted invalid arguments: %#v", input)
		}
	}
}

func TestEngineeringCommandFromTaskProposalCompatibilityMode(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	input := taskProposalInput{
		TaskID: "chatgpt-aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
		TaskKey: "engineering-command-v1",
		Goal: "memory.query",
		Instructions: `{"subject":"Friday"}`,
		SourceRevision: revision,
	}
	command, isCommand, err := engineeringCommandFromTaskProposal(input, revision)
	if err != nil {
		t.Fatalf("valid compatibility command rejected: %v", err)
	}
	if !isCommand {
		t.Fatal("engineering-command-v1 must use the typed command path")
	}
	if command.Operation != "memory.query" || command.IdempotencyKey != "legacy-command:"+input.TaskID || command.ManifestHash != currentCapabilityManifestHash() {
		t.Fatalf("unexpected typed command identity: %#v", command)
	}
	if command.Arguments["subject"] != "Friday" {
		t.Fatalf("typed arguments were not preserved: %#v", command.Arguments)
	}
}

func TestEngineeringCommandFromTaskProposalLeavesOrdinaryTasksAsProposals(t *testing.T) {
	input := taskProposalInput{
		TaskID: "chatgpt-bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
		TaskKey: "friday-source-audit",
		Goal: "Audit Friday source",
		Instructions: "Inspect the source and report findings.",
		SourceRevision: "0123456789abcdef0123456789abcdef01234567",
	}
	_, isCommand, err := engineeringCommandFromTaskProposal(input, input.SourceRevision)
	if err != nil {
		t.Fatalf("ordinary proposal unexpectedly rejected: %v", err)
	}
	if isCommand {
		t.Fatal("ordinary proposal must retain the review-only task inbox path")
	}
}

func TestEngineeringCommandFromTaskProposalRejectsUnsafeEnvelopes(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	base := taskProposalInput{
		TaskID: "chatgpt-cccccccccccccccccccccccccccccccc",
		TaskKey: "engineering-command-v1",
		Goal: "memory.query",
		Instructions: `{"subject":"Friday"}`,
		SourceRevision: revision,
	}
	cases := []struct {
		name string
		change func(*taskProposalInput)
	}{
		{name: "stale revision", change: func(v *taskProposalInput) { v.SourceRevision = "1123456789abcdef0123456789abcdef01234567" }},
		{name: "approval criteria not empty", change: func(v *taskProposalInput) { v.AcceptanceCriteria = []string{"execute"} }},
		{name: "malformed JSON", change: func(v *taskProposalInput) { v.Instructions = "{not-json" }},
		{name: "invalid task id", change: func(v *taskProposalInput) { v.TaskID = "chatgpt-invalid" }},
	}
	for _, testCase := range cases {
		t.Run(testCase.name, func(t *testing.T) {
			input := base
			testCase.change(&input)
			if _, isCommand, err := engineeringCommandFromTaskProposal(input, revision); err == nil || !isCommand {
				t.Fatalf("unsafe compatibility envelope was not rejected: isCommand=%v err=%v", isCommand, err)
			}
		})
	}
}

func TestEngineeringCommandPendingRecognizesOnlyBoundedPrivateRequest(t *testing.T) {
	root := t.TempDir()
	commandID := "cmd-aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
	pending := filepath.Join(root, "pending")
	if err := os.MkdirAll(pending, 0700); err != nil {
		t.Fatal(err)
	}
	request := engineeringCommandRequest{
		Schema: "friday-engineering-command-v2",
		CommandID: commandID,
		Operation: "memory.query",
		Arguments: map[string]any{"subject": "Friday"},
		ManifestHash: currentCapabilityManifestHash(),
		SourceRevision: "0123456789abcdef0123456789abcdef01234567",
		IdempotencyKey: "chatgpt-dddddddddddddddddddddddddddddddd",
		IdentitySHA256: strings.Repeat("a", 64),
		CreatedAtEpochMs: 1_800_000_000_000,
		ExpiresAtEpochMs: 1_800_000_120_000,
	}
	encoded, err := json.Marshal(request)
	if err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(pending, commandID+".json"), encoded, 0600); err != nil {
		t.Fatal(err)
	}
	if !engineeringCommandIsPending(root, commandID) {
		t.Fatal("valid pending typed command was not recognized")
	}
	if engineeringCommandIsPending(root, "cmd-bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb") {
		t.Fatal("missing command was incorrectly recognized as pending")
	}
}


func TestNormalizeEngineeringCommandArgumentsPortableSubset(t *testing.T) {
	input := map[string]any{
		"limit": float64(10),
		"nested": map[string]any{"enabled": true, "nullable": nil, "items": []any{"a/b", "line\u2028separator"}},
	}
	got, err := normalizeEngineeringCommandArguments(input)
	if err != nil { t.Fatalf("valid portable arguments rejected: %v", err) }
	if got["limit"] != int64(10) { t.Fatalf("integer was not normalized: %#v", got["limit"]) }
	encoded, err := json.Marshal(got)
	if err != nil { t.Fatal(err) }
	if !strings.Contains(string(encoded), "a/b") { t.Fatalf("slash should remain unescaped: %s", encoded) }
}

func TestNormalizeEngineeringCommandArgumentsRejectsAmbiguousValues(t *testing.T) {
	cases := []struct { name string; value any }{
		{name: "fraction", value: float64(1.25)},
		{name: "unsafe integer", value: float64(9007199254740992)},
		{name: "unicode object key", value: map[string]any{"😀": "value"}},
		{name: "unsupported type", value: make(chan int)},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			_, err := normalizeEngineeringCommandArguments(map[string]any{"arg": tc.value})
			if err == nil { t.Fatal("ambiguous or unsupported value should be rejected") }
		})
	}
}


func TestQueueEngineeringCommandAllowsReadOnlyObjectiveStatus(t *testing.T) {
	root := t.TempDir()
	revision := "0123456789abcdef0123456789abcdef01234567"
	input := engineeringCommandInput{
		Operation: "objectives.status",
		Arguments: map[string]any{},
		IdempotencyKey: "chatgpt-objectives-status-0001",
		ManifestHash: currentCapabilityManifestHash(),
	}
	commandID, err := queueEngineeringCommand(root, input, revision, time.Now())
	if err != nil {
		t.Fatalf("read-only objective status should be allowlisted: %v", err)
	}
	if !engineeringCommandIsPending(root, commandID) {
		t.Fatal("objective status command was not persisted in the bounded queue")
	}
}


func TestCapabilityManifestIsVersionedStructuredAndHasSelfTestVectors(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	manifest, digest, err := buildCapabilityManifest(revision)
	if err != nil {
		t.Fatalf("build capability manifest: %v", err)
	}
	if manifest["schema"] != "friday-capability-manifest-v1" {
		t.Fatalf("unexpected manifest schema: %#v", manifest["schema"])
	}
	if manifest["manifest_version"] != float64(1) {
		t.Fatalf("unexpected manifest version: %#v", manifest["manifest_version"])
	}
	if manifest["source_revision"] != revision {
		t.Fatalf("manifest source revision is not bound to this build: %#v", manifest["source_revision"])
	}
	if digest != "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5" {
		t.Fatalf("capability manifest changed without updating the Android-pinned digest: %s", digest)
	}
	if manifest["manifest_hash"] != digest || !regexp.MustCompile("^[0-9a-f]{64}$").MatchString(digest) {
		t.Fatalf("manifest digest is missing or malformed: %q / %#v", digest, manifest["manifest_hash"])
	}
	capabilities, ok := manifest["capabilities"].([]any)
	if !ok || len(capabilities) != 21 {
		t.Fatalf("expected all 21 typed operations, got %#v", manifest["capabilities"])
	}
	seen := map[string]bool{}
	for _, raw := range capabilities {
		capability, ok := raw.(map[string]any)
		if !ok {
			t.Fatalf("capability descriptor has wrong type: %#v", raw)
		}
		id, _ := capability["id"].(string)
		if id == "" || seen[id] {
			t.Fatalf("capability ID is empty or duplicated: %q", id)
		}
		seen[id] = true
		if capability["version"] != float64(1) {
			t.Fatalf("capability %q has no version", id)
		}
		if _, ok := capability["arguments_schema"].(map[string]any); !ok {
			t.Fatalf("capability %q has no machine-readable argument schema", id)
		}
		if _, ok := capability["risk"].(string); !ok {
			t.Fatalf("capability %q has no risk classification", id)
		}
		if _, ok := capability["authorization"].(string); !ok {
			t.Fatalf("capability %q has no authorization contract", id)
		}
		if _, ok := capability["self_test"].(map[string]any); !ok {
			t.Fatalf("capability %q has no deterministic self-test vector", id)
		}
	}
	if !seen["builder.status"] || !seen["builder.kick"] || !seen["objectives.status"] {
		t.Fatalf("manifest omits required Builder operations: %#v", seen)
	}
	readOnly := []string{
		"tasks.list", "models.status", "runtime.status", "diagnostics.status",
		"diagnostics.failures", "diagnostics.process_exits", "events.observe",
		"system.graph", "objectives.status", "builder.status",
	}
	for _, id := range readOnly {
		capability := capabilityByID(capabilities, id)
		if capability == nil || capability["authorization"] != "TUNNEL_SESSION" {
			t.Fatalf("read-only operation %q must require only the enabled tunnel session: %#v", id, capability)
		}
	}
	protected := []string{
		"memory.query", "memory.history", "memory.add_fact", "models.set_active_provider",
		"models.load_model", "models.unload_model", "models.refresh_health",
		"runtime.refresh_inventory", "ui.snapshot", "ui.act", "builder.kick",
	}
	for _, id := range protected {
		capability := capabilityByID(capabilities, id)
		if capability == nil || capability["authorization"] == "TUNNEL_SESSION" {
			t.Fatalf("sensitive or state-changing operation %q must retain a stronger authorization scope: %#v", id, capability)
		}
	}
}

func capabilityByID(capabilities []any, id string) map[string]any {
	for _, raw := range capabilities {
		if capability, ok := raw.(map[string]any); ok && capability["id"] == id {
			return capability
		}
	}
	return nil
}

func TestCapabilityManifestRejectsMalformedSourceRevision(t *testing.T) {
	if _, _, err := buildCapabilityManifest("main"); err == nil {
		t.Fatal("manifest must not be issued without an exact 40-character source revision")
	}
}

func TestQueueEngineeringCommandRequiresExactCapabilityManifestHash(t *testing.T) {
	root := t.TempDir()
	now := time.UnixMilli(1_800_000_000_000)
	revision := "0123456789abcdef0123456789abcdef01234567"
	manifestHash := currentCapabilityManifestHash()
	if !regexp.MustCompile("^[0-9a-f]{64}$").MatchString(manifestHash) {
		t.Fatalf("current capability manifest hash is malformed: %q", manifestHash)
	}
	base := engineeringCommandInput{
		Operation: "builder.status",
		Arguments: map[string]any{},
		IdempotencyKey: "builder-status-manifest-001",
		ManifestHash: manifestHash,
	}
	if _, err := queueEngineeringCommand(root, base, revision, now); err != nil {
		t.Fatalf("exact manifest hash was rejected: %v", err)
	}
	missing := base
	missing.ManifestHash = ""
	if _, err := queueEngineeringCommand(t.TempDir(), missing, revision, now); err == nil {
		t.Fatal("missing manifest hash must be rejected")
	}
	stale := base
	stale.ManifestHash = strings.Repeat("0", 64)
	if _, err := queueEngineeringCommand(t.TempDir(), stale, revision, now); err == nil {
		t.Fatal("stale manifest hash must be rejected")
	}
}


func TestCommandIdentityDigestMatchesAndroidManifestBoundEnvelope(t *testing.T) {
	root := t.TempDir()
	input := engineeringCommandInput{
		Operation: "builder.status",
		Arguments: map[string]any{},
		ManifestHash: currentCapabilityManifestHash(),
		IdempotencyKey: "builder-status-manifest-001",
	}
	commandID, err := queueEngineeringCommand(root, input, "0123456789abcdef0123456789abcdef01234567", time.UnixMilli(1_800_000_000_000))
	if err != nil { t.Fatalf("queue canonical command: %v", err) }
	encoded, err := os.ReadFile(filepath.Join(root, "pending", commandID+".json"))
	if err != nil { t.Fatalf("read queued command: %v", err) }
	var request engineeringCommandRequest
	if err := json.Unmarshal(encoded, &request); err != nil { t.Fatalf("decode queued command: %v", err) }
	const expected = "cf136edae9e74b08fe68d83cd0590c6c1ae8d434ea9b877f21137d407eeb2778"
	if request.IdentitySHA256 != expected {
		t.Fatalf("Go command digest differs from Android's canonical contract: got %s want %s", request.IdentitySHA256, expected)
	}
}


func TestFrozenConnectorHealthRouteDescribesManifestInvokeAndObserve(t *testing.T) {
	fields, err := buildBridgeHealthFields("0123456789abcdef0123456789abcdef01234567")
	if err != nil { t.Fatalf("build bridge health fields: %v", err) }
	if fields["manifest_hash"] != currentCapabilityManifestHash() {
		t.Fatalf("health route manifest hash differs from command dispatcher")
	}
	var manifestEnvelope map[string]any
	if err := json.Unmarshal([]byte(fields["manifest_json"]), &manifestEnvelope); err != nil {
		t.Fatalf("decode capability manifest envelope: %v", err)
	}
	if manifestEnvelope["schema_self_test_status"] != "PASS" ||
		manifestEnvelope["runtime_self_test_status"] != "NOT_RUN" {
		t.Fatalf("manifest overstates runtime self-test coverage: %#v", manifestEnvelope)
	}
	if _, legacy := manifestEnvelope["self_test_status"]; legacy {
		t.Fatal("ambiguous self_test_status must not imply runtime capability validation")
	}
	if fields["capability_count"] != "21" {
		t.Fatalf("health route did not describe all typed capabilities: %s", fields["capability_count"])
	}
	if !strings.Contains(fields["invoke_transport"], "engineering-command-v1") ||
		!strings.Contains(fields["observe_transport"], "friday_task_status") {
		t.Fatalf("frozen connector routes are not documented: %#v", fields)
	}
	var manifest struct {
		Capabilities []capabilityDescriptor `json:"capabilities"`
	}
	if err := json.Unmarshal([]byte(fields["manifest_json"]), &manifest); err != nil {
		t.Fatalf("decode health manifest: %v", err)
	}
	foundObserver := false
	for _, capability := range manifest.Capabilities {
		if capability.ID == "events.observe" { foundObserver = true }
	}
	if !foundObserver { t.Fatal("health route omitted the cursor-based event observer") }
	foundProcessExits := false
	for _, capability := range manifest.Capabilities {
		if capability.ID == "diagnostics.process_exits" { foundProcessExits = true }
	}
	if !foundProcessExits { t.Fatal("health route omitted safe per-process exit diagnostics") }
}
