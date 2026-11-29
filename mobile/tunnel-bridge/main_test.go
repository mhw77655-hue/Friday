package main

import (
	"encoding/json"
	"strings"
	"testing"
	"time"
)

func TestValidTunnelConfigAcceptsProviderIdentifiersAndExactSourceRevision(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	for _, tunnelID := range []string{
		"tunnel_0123456789abcdef0123456789abcdef",
		"12345678-1234-1234-1234-123456789abc",
	} {
		if !validTunnelConfig(tunnelID, "sk-test-placeholder-key", revision) {
			t.Fatalf("expected valid tunnel configuration for %q", tunnelID)
		}
	}
}

func TestValidTunnelConfigRejectsMalformedOrUnboundedInputs(t *testing.T) {
	revision := "0123456789abcdef0123456789abcdef01234567"
	cases := []struct {
		name, tunnelID, apiKey, sourceRevision string
	}{
		{name: "empty tunnel ID", tunnelID: "", apiKey: "sk-test-placeholder-key", sourceRevision: revision},
		{name: "path-like tunnel ID", tunnelID: "../tunnel", apiKey: "sk-test-placeholder-key", sourceRevision: revision},
		{name: "short API key", tunnelID: "tunnel_0123456789abcdef", apiKey: "short", sourceRevision: revision},
		{name: "oversized API key", tunnelID: "tunnel_0123456789abcdef", apiKey: string(make([]byte, 513)), sourceRevision: revision},
		{name: "non-hex source revision", tunnelID: "tunnel_0123456789abcdef", apiKey: "sk-test-placeholder-key", sourceRevision: "z" + revision[1:]},
		{name: "short source revision", tunnelID: "tunnel_0123456789abcdef", apiKey: "sk-test-placeholder-key", sourceRevision: revision[:39]},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if validTunnelConfig(tc.tunnelID, tc.apiKey, tc.sourceRevision) {
				t.Fatal("expected configuration to be rejected")
			}
		})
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
