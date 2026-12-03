package main

/*
#include <stdlib.h>
*/
import "C"

import (
	"bytes"
	"context"
	"crypto/sha256"
	"encoding/binary"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"math"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
	"unsafe"

	"github.com/modelcontextprotocol/go-sdk/mcp"
	tunnelclient "github.com/openai/tunnel-client"
)

var (
	stateMu     sync.Mutex
	activeCancel context.CancelFunc
	activeDone   chan struct{}
	lastError    string
	tunnelState  int32 // 0 stopped, 1 starting, 2 ready, -1 failed
)

var (
	tunnelIDPattern = regexp.MustCompile("^tunnel_([a-z0-9]{4}_)?[a-z0-9]{32}$")
	revisionPattern = regexp.MustCompile("^[0-9a-fA-F]{40}$")
	organizationIDPattern = regexp.MustCompile("^org-[A-Za-z0-9_-]{8,120}$")
	taskIDPattern = regexp.MustCompile("^chatgpt-[0-9a-f]{32}$")
	taskInboxMu sync.Mutex
)

type taskProposal struct {
	TaskID             string   `json:"task_id" jsonschema:"Stable task ID: chatgpt- followed by 32 lowercase hex characters."`
	TaskKey            string   `json:"task_key" jsonschema:"Stable bounded task key."`
	Goal               string   `json:"goal" jsonschema:"One-sentence engineering outcome."`
	Instructions       string   `json:"instructions" jsonschema:"Bounded implementation instructions; never an executable shell command."`
	AcceptanceCriteria []string `json:"acceptance_criteria" jsonschema:"One to twelve objective completion checks."`
	SourceRevision     string   `json:"source_revision" jsonschema:"Exact 40-character source revision of the installed Friday build."`
	CreatedAtEpochMs   int64    `json:"created_at_epoch_ms" jsonschema:"Proposal creation time in Unix milliseconds."`
	ExpiresAtEpochMs   int64    `json:"expires_at_epoch_ms" jsonschema:"Proposal expiry time in Unix milliseconds, within 24 hours."`
}

type taskProposalInput struct {
	TaskID             string   `json:"task_id" jsonschema:"Stable task ID: chatgpt- followed by 32 lowercase hex characters."`
	TaskKey            string   `json:"task_key" jsonschema:"Stable bounded task key."`
	Goal               string   `json:"goal" jsonschema:"One-sentence engineering outcome."`
	Instructions       string   `json:"instructions" jsonschema:"Bounded implementation instructions; never an executable shell command."`
	AcceptanceCriteria []string `json:"acceptance_criteria" jsonschema:"One to twelve objective completion checks."`
	SourceRevision     string   `json:"source_revision" jsonschema:"Exact 40-character source revision from Friday's live inspection snapshot."`
}

type taskStatusRequest struct {
	TaskID string `json:"task_id" jsonschema:"Stable chatgpt- task ID returned by friday_submit_task."`
}

type engineeringCommandStatusRequest struct {
	CommandID string `json:"command_id" jsonschema:"Stable command ID returned by friday_engineering_command."`
}

type engineeringCommandInput struct {
	Operation string         `json:"operation" jsonschema:"Capability ID from friday_capabilities."`
	Arguments map[string]any `json:"arguments" jsonschema:"Arguments validated against the installed capability manifest."`
	ManifestHash string      `json:"manifest_hash" jsonschema:"Exact manifest_hash returned by friday_capabilities; stale manifests are rejected."`
	IdempotencyKey string    `json:"idempotency_key" jsonschema:"Stable key for this operation; retries with the same key return the original result."`
}

type engineeringCommandRequest struct {
	Schema string         `json:"schema"`
	CommandID string      `json:"command_id"`
	Operation string      `json:"operation"`
	Arguments map[string]any `json:"arguments"`
	ManifestHash string   `json:"manifest_hash"`
	SourceRevision string `json:"source_revision"`
	IdempotencyKey string `json:"idempotency_key"`
	IdentitySHA256 string `json:"identity_sha256"`
	CreatedAtEpochMs int64 `json:"created_at_epoch_ms"`
	ExpiresAtEpochMs int64 `json:"expires_at_epoch_ms"`
}


type capabilityDescriptor struct {
	ID string `json:"id"`
	Version int `json:"version"`
	Description string `json:"description"`
	ArgumentsSchema map[string]any `json:"arguments_schema"`
	Risk string `json:"risk"`
	Authorization string `json:"authorization"`
	TimeoutMs int `json:"timeout_ms"`
	SelfTest map[string]any `json:"self_test"`
}

type capabilityManifestCore struct {
	Schema string `json:"schema"`
	ManifestVersion int `json:"manifest_version"`
	Capabilities []capabilityDescriptor `json:"capabilities"`
}

func capabilityObjectSchema(properties map[string]any, required []string, minProperties int) map[string]any {
	schema := map[string]any{
		"type": "object",
		"properties": properties,
		"required": required,
		"additionalProperties": false,
	}
	if minProperties > 0 { schema["minProperties"] = minProperties }
	return schema
}

func capabilityStringSchema(maxLength int) map[string]any {
	return map[string]any{"type": "string", "minLength": 1, "maxLength": maxLength}
}

func capabilityDescriptors() []capabilityDescriptor {
	noArgs := func() map[string]any { return capabilityObjectSchema(map[string]any{}, []string{}, 0) }
	selfTest := func(valid map[string]any) map[string]any {
		return map[string]any{
			"valid_arguments": valid,
			"invalid_arguments": map[string]any{"__unknown_capability_test_key": true},
			"expected_valid": true,
			"expected_invalid": false,
		}
	}
	cap := func(id, description string, schema map[string]any, valid map[string]any, risk, authorization string, timeout int) capabilityDescriptor {
		return capabilityDescriptor{ID: id, Version: 1, Description: description, ArgumentsSchema: schema,
			Risk: risk, Authorization: authorization, TimeoutMs: timeout, SelfTest: selfTest(valid)}
	}
	providerEnum := []string{"LLAMA_CPP", "OLLAMA", "REMOTE_FRIDAY", "CLOUD", "HEURISTIC", "NONE"}
	providerSchema := map[string]any{"type": "string", "enum": providerEnum}
	return []capabilityDescriptor{
		cap("memory.query", "Query Friday's memory graph by subject and/or predicate.",
			capabilityObjectSchema(map[string]any{"predicate": capabilityStringSchema(160), "subject": capabilityStringSchema(240)}, []string{}, 1),
			map[string]any{"subject": "Friday"}, "READ_ONLY", "ENGINEERING_CONTROL", 5000),
		cap("memory.history", "Read history for one exact subject and predicate.",
			capabilityObjectSchema(map[string]any{"predicate": capabilityStringSchema(160), "subject": capabilityStringSchema(240)}, []string{"predicate", "subject"}, 0),
			map[string]any{"subject": "Friday", "predicate": "identity"}, "READ_ONLY", "ENGINEERING_CONTROL", 5000),
		cap("memory.add_fact", "Append one bounded fact to Friday's memory graph.",
			capabilityObjectSchema(map[string]any{"object": capabilityStringSchema(2000), "predicate": capabilityStringSchema(160), "subject": capabilityStringSchema(240)}, []string{"object", "predicate", "subject"}, 0),
			map[string]any{"subject": "Friday", "predicate": "capability_self_test", "object": "schema-only vector"}, "MUTATING_LOCAL", "ENGINEERING_CONTROL", 5000),
		cap("tasks.list", "List bounded task inbox metadata.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("models.status", "Read active provider and model readiness.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("models.set_active_provider", "Select an installed model provider.",
			capabilityObjectSchema(map[string]any{"provider_type": providerSchema}, []string{"provider_type"}, 0),
			map[string]any{"provider_type": "HEURISTIC"}, "RESOURCE_MUTATING", "ENGINEERING_CONTROL", 12000),
		cap("models.load_model", "Load a model from an already configured provider.",
			capabilityObjectSchema(map[string]any{"model_id": capabilityStringSchema(240), "provider_type": providerSchema}, []string{"model_id", "provider_type"}, 0),
			map[string]any{"provider_type": "HEURISTIC", "model_id": "resident"}, "RESOURCE_MUTATING", "ENGINEERING_CONTROL", 12000),
		cap("models.unload_model", "Unload a configured model provider.",
			capabilityObjectSchema(map[string]any{"provider_type": providerSchema}, []string{"provider_type"}, 0),
			map[string]any{"provider_type": "HEURISTIC"}, "RESOURCE_MUTATING", "ENGINEERING_CONTROL", 12000),
		cap("models.refresh_health", "Refresh configured model provider health.", noArgs(), map[string]any{}, "RESOURCE_MUTATING", "ENGINEERING_CONTROL", 12000),
		cap("runtime.status", "Read the active runtime connection and health.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("diagnostics.status", "Read privacy-filtered aggregate diagnostics.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("diagnostics.process_exits", "Read safe per-process Android exit history for Friday's own package; omit free-form descriptions.",
			noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("diagnostics.failures", "Read bounded classified failure summaries.",
			capabilityObjectSchema(map[string]any{"limit": map[string]any{"type": "integer", "minimum": 1, "maximum": 50}}, []string{}, 0),
			map[string]any{"limit": 20}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("events.observe", "Read the verified hash-chained engineering event ledger after a sequence cursor.",
			capabilityObjectSchema(map[string]any{
				"after_sequence": map[string]any{"type": "integer", "minimum": 0},
				"limit": map[string]any{"type": "integer", "minimum": 1, "maximum": 100},
			}, []string{}, 0),
			map[string]any{"after_sequence": 0, "limit": 50}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("ui.snapshot", "Read a privacy-filtered semantic snapshot of Friday's own foreground Android UI.",
			noArgs(), map[string]any{}, "READ_ONLY", "ENGINEERING_CONTROL_AND_FRIDAY_PACKAGE_SCOPE", 5000),
		cap("ui.act", "Perform one bounded action inside Friday's own foreground UI and verify a caller-supplied postcondition.",
			capabilityObjectSchema(map[string]any{
				"action": map[string]any{"type": "string", "enum": []string{"tap_text", "type_text", "scroll_forward", "scroll_backward"}},
				"target": capabilityStringSchema(180),
				"text": capabilityStringSchema(1000),
				"expected_package": capabilityStringSchema(160),
				"expected_tree_sha256": capabilityStringSchema(64),
				"expected_label": capabilityStringSchema(64),
				"expected_resource_id": capabilityStringSchema(180),
				"expected_input_length": map[string]any{"type": "integer", "minimum": 0, "maximum": 1000},
				"timeout_ms": map[string]any{"type": "integer", "minimum": 500, "maximum": 5000},
			}, []string{"action", "expected_package", "expected_tree_sha256"}, 0),
			map[string]any{"action": "scroll_forward", "expected_package": "ai.friday.assistant", "expected_tree_sha256": strings.Repeat("a", 64), "timeout_ms": 3000},
			"MEDIUM", "ENGINEERING_CONTROL_AND_FRIDAY_PACKAGE_SCOPE", 8000),
		cap("system.graph", "Read bounded system graph structure.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("runtime.refresh_inventory", "Refresh Friday's bounded engineering inventory.", noArgs(), map[string]any{}, "MUTATING_LOCAL", "ENGINEERING_CONTROL", 12000),
		cap("objectives.status", "Read canonical objective and task ledger status.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("builder.status", "Read Builder readiness, consent and scheduler state.", noArgs(), map[string]any{}, "READ_ONLY", "TUNNEL_SESSION", 5000),
		cap("builder.kick", "Schedule the constrained Builder worker if an authorized execution model is ready.",
			noArgs(), map[string]any{}, "SCHEDULING", "ENGINEERING_CONTROL_AND_BUILDER_READINESS", 12000),
	}
}

func buildBridgeHealthFields(sourceRevision string) (map[string]string, error) {
	manifest, hash, err := buildCapabilityManifest(sourceRevision)
	if err != nil { return nil, err }
	encoded, err := json.Marshal(manifest)
	if err != nil { return nil, errors.New("Friday capability manifest could not be encoded") }
	return map[string]string{
		"bridge_status": "ready",
		"mcp_server_status": "ready",
		"tunnel_transport_status": "connected",
		"source_revision": sourceRevision,
		"manifest_version": "1",
		"manifest_hash": hash,
		"capability_count": fmt.Sprintf("%d", len(capabilityDescriptors())),
		"manifest_json": string(encoded),
		"invoke_transport": "friday_submit_task with task_key=engineering-command-v1; goal=operation ID; instructions=JSON arguments; acceptance_criteria=[]",
		"observe_transport": "friday_task_status with the same task_id; result_json contains the typed operation result",
	}, nil
}

func currentCapabilityManifestHash() string {
	core := capabilityManifestCore{Schema: "friday-capability-manifest-v1", ManifestVersion: 1, Capabilities: capabilityDescriptors()}
	encoded, err := json.Marshal(core)
	if err != nil { return "" }
	digest := sha256.Sum256(encoded)
	return hex.EncodeToString(digest[:])
}

func validateCapabilityValue(schema map[string]any, value any) bool {
	switch schema["type"] {
	case "string":
		text, ok := value.(string)
		if !ok || len(text) == 0 { return false }
		if maximum, ok := schema["maxLength"].(int); ok && len(text) > maximum { return false }
		if minimum, ok := schema["minLength"].(int); ok && len(text) < minimum { return false }
		if rawEnum, ok := schema["enum"].([]string); ok {
			found := false
			for _, candidate := range rawEnum { if text == candidate { found = true; break } }
			if !found { return false }
		}
		return true
	case "integer":
		var number int64
		switch n := value.(type) {
		case int: number = int64(n)
		case int32: number = int64(n)
		case int64: number = n
		case float64:
			if math.Trunc(n) != n { return false }
			number = int64(n)
		default: return false
		}
		if minimum, ok := schema["minimum"].(int); ok && number < int64(minimum) { return false }
		if maximum, ok := schema["maximum"].(int); ok && number > int64(maximum) { return false }
		return true
	default:
		return false
	}
}

func validateCapabilityArguments(schema map[string]any, arguments map[string]any) bool {
	if schema["type"] != "object" || schema["additionalProperties"] != false { return false }
	properties, ok := schema["properties"].(map[string]any)
	if !ok { return false }
	if minimum, ok := schema["minProperties"].(int); ok && len(arguments) < minimum { return false }
	for key, value := range arguments {
		property, exists := properties[key]
		if !exists { return false }
		propertySchema, ok := property.(map[string]any)
		if !ok || !validateCapabilityValue(propertySchema, value) { return false }
	}
	required, ok := schema["required"].([]string)
	if !ok { return false }
	for _, key := range required { if _, exists := arguments[key]; !exists { return false } }
	return true
}

func validateCapabilitySelfTests(capabilities []capabilityDescriptor) error {
	for _, capability := range capabilities {
		valid, validOK := capability.SelfTest["valid_arguments"].(map[string]any)
		invalid, invalidOK := capability.SelfTest["invalid_arguments"].(map[string]any)
		if !validOK || !invalidOK || !validateCapabilityArguments(capability.ArgumentsSchema, valid) ||
			validateCapabilityArguments(capability.ArgumentsSchema, invalid) {
			return fmt.Errorf("capability %s failed its schema self-test", capability.ID)
		}
	}
	return nil
}

func buildCapabilityManifest(sourceRevision string) (map[string]any, string, error) {
	if !revisionPattern.MatchString(sourceRevision) { return nil, "", errors.New("capability manifest source revision is invalid") }
	core := capabilityManifestCore{Schema: "friday-capability-manifest-v1", ManifestVersion: 1, Capabilities: capabilityDescriptors()}
	if err := validateCapabilitySelfTests(core.Capabilities); err != nil { return nil, "", err }
	encodedCore, err := json.Marshal(core)
	if err != nil { return nil, "", errors.New("capability manifest could not be encoded") }
	digest := sha256.Sum256(encodedCore)
	hash := hex.EncodeToString(digest[:])
	payload := map[string]any{
		"schema": core.Schema,
		"manifest_version": core.ManifestVersion,
		"source_revision": strings.ToLower(sourceRevision),
		"manifest_hash": hash,
		"schema_self_test_status": "PASS",
		"runtime_self_test_status": "NOT_RUN",
		"capabilities": core.Capabilities,
	}
	encoded, err := json.Marshal(payload)
	if err != nil { return nil, "", errors.New("capability manifest response could not be encoded") }
	var manifest map[string]any
	if err := json.Unmarshal(encoded, &manifest); err != nil { return nil, "", errors.New("capability manifest response could not be decoded") }
	return manifest, hash, nil
}

type taskStatusSnapshot struct {
	TaskID             string `json:"task_id"`
	Status             string `json:"status"`
	ProposalSHA256     string `json:"proposal_sha256"`
	CreatedAtEpochMs   int64  `json:"created_at_epoch_ms"`
	StartedAtEpochMs   *int64 `json:"started_at_epoch_ms,omitempty"`
	CompletedAtEpochMs *int64 `json:"completed_at_epoch_ms,omitempty"`
	Decision           string `json:"decision,omitempty"`
	FailureCode        string `json:"failure_code,omitempty"`
}

func validSnapshotPath(path string) bool {
	clean := filepath.Clean(path)
	return filepath.IsAbs(clean) &&
		len(clean) <= 1024 &&
		filepath.Base(clean) == "inspection-snapshot.json" &&
		filepath.Base(filepath.Dir(clean)) == "friday-tunnel"
}

func validTunnelConfig(tunnelID, apiKey, organizationID, sourceRevision string) bool {
	return tunnelIDPattern.MatchString(tunnelID) &&
		len(apiKey) >= 16 && len(apiKey) <= 512 &&
		organizationIDPattern.MatchString(organizationID) &&
		revisionPattern.MatchString(sourceRevision)
}

func proposalIdentityDigest(proposal taskProposal) string {
	h := sha256.New()
	writeField := func(value string) {
		encoded := []byte(value)
		var size [8]byte
		binary.BigEndian.PutUint64(size[:], uint64(len(encoded)))
		_, _ = h.Write(size[:])
		_, _ = h.Write(encoded)
	}
	writeField(proposal.TaskID)
	writeField(proposal.TaskKey)
	writeField(strings.TrimSpace(proposal.Goal))
	writeField(strings.TrimSpace(proposal.Instructions))
	writeField(strconv.Itoa(len(proposal.AcceptanceCriteria)))
	for _, criterion := range proposal.AcceptanceCriteria {
		writeField(strings.TrimSpace(criterion))
	}
	writeField(strings.ToLower(proposal.SourceRevision))
	// Expiry is server-assigned delivery metadata, not caller-controlled task
	// content. Excluding it keeps retries stable while the first queued receipt
	// retains its original expiry.
	return hex.EncodeToString(h.Sum(nil))
}

func parseTaskProposal(arguments map[string]any, sourceRevision string, now time.Time) (taskProposal, error) {
	encoded, err := json.Marshal(arguments)
	if err != nil {
		return taskProposal{}, errors.New("task proposal is malformed")
	}
	return parseTaskProposalJSON(encoded, sourceRevision, now)
}

func parseTaskProposalJSON(encoded []byte, sourceRevision string, now time.Time) (taskProposal, error) {
	var proposal taskProposal
	if len(encoded) == 0 || len(encoded) > 8*1024 {
		return proposal, errors.New("task proposal is malformed or exceeds 8 KiB")
	}
	decoder := json.NewDecoder(bytes.NewReader(encoded))
	decoder.DisallowUnknownFields()
	if err := decoder.Decode(&proposal); err != nil {
		return proposal, errors.New("task proposal fields are invalid")
	}
	if err := decoder.Decode(&struct{}{}); err != io.EOF {
		return proposal, errors.New("task proposal contains trailing data")
	}
	var presentFields map[string]json.RawMessage
	if err := json.Unmarshal(encoded, &presentFields); err != nil {
		return proposal, errors.New("task proposal fields are invalid")
	}
	nowMs := now.UnixMilli()
	if _, supplied := presentFields["created_at_epoch_ms"]; !supplied {
		proposal.CreatedAtEpochMs = nowMs
	}
	if _, supplied := presentFields["expires_at_epoch_ms"]; !supplied {
		proposal.ExpiresAtEpochMs = now.Add(time.Hour).UnixMilli()
	}
	if !taskIDPattern.MatchString(proposal.TaskID) ||
		!regexp.MustCompile("^[A-Za-z0-9][A-Za-z0-9._:-]{7,127}$").MatchString(proposal.TaskKey) {
		return proposal, errors.New("task proposal identity is invalid")
	}
	if len(strings.TrimSpace(proposal.Goal)) == 0 || len(proposal.Goal) > 1000 ||
		len(strings.TrimSpace(proposal.Instructions)) == 0 || len(proposal.Instructions) > 4000 ||
		len(proposal.AcceptanceCriteria) < 1 || len(proposal.AcceptanceCriteria) > 12 {
		return proposal, errors.New("task proposal content is invalid")
	}
	for _, criterion := range proposal.AcceptanceCriteria {
		if len(strings.TrimSpace(criterion)) == 0 || len(criterion) > 500 {
			return proposal, errors.New("task proposal acceptance criteria are invalid")
		}
	}
	if !revisionPattern.MatchString(proposal.SourceRevision) ||
		!strings.EqualFold(proposal.SourceRevision, sourceRevision) {
		return proposal, errors.New("task proposal source revision does not match the running Friday build")
	}
	if proposal.CreatedAtEpochMs <= 0 || proposal.CreatedAtEpochMs > nowMs+30_000 ||
		proposal.ExpiresAtEpochMs <= nowMs ||
		proposal.ExpiresAtEpochMs > proposal.CreatedAtEpochMs+24*60*60*1000 ||
		proposal.ExpiresAtEpochMs <= proposal.CreatedAtEpochMs {
		return proposal, errors.New("task proposal is expired or has an invalid expiry window")
	}
	return proposal, nil
}

const maxTaskStatusHistory = 512
const retainedTerminalTaskStatuses = 384

func pruneTerminalTaskStatuses(root string) error {
	statusDir := filepath.Join(root, "status")
	info, err := os.Lstat(statusDir)
	if os.IsNotExist(err) {
		return nil
	}
	if err != nil || !info.IsDir() || info.Mode()&os.ModeSymlink != 0 {
		return errors.New("task status directory is invalid")
	}
	entries, err := os.ReadDir(statusDir)
	if err != nil {
		return errors.New("task status history could not be inspected")
	}
	type terminalEntry struct {
		name string
		when int64
	}
	count := 0
	terminal := make([]terminalEntry, 0, len(entries))
	for _, entry := range entries {
		if !strings.HasSuffix(entry.Name(), ".json") {
			continue
		}
		count++
		status, readErr := readTaskStatus(root, strings.TrimSuffix(entry.Name(), ".json"))
		if readErr != nil {
			return errors.New("task status history contains an untrusted entry")
		}
		switch status.Status {
		case "COMPLETED", "FAILED", "EXPIRED", "CANCELLED", "REJECTED":
			when := status.CreatedAtEpochMs
			if status.CompletedAtEpochMs != nil {
				when = *status.CompletedAtEpochMs
			}
			terminal = append(terminal, terminalEntry{name: entry.Name(), when: when})
		}
	}
	if count <= maxTaskStatusHistory {
		return nil
	}
	sort.Slice(terminal, func(i, j int) bool { return terminal[i].when < terminal[j].when })
	for _, candidate := range terminal {
		if count <= retainedTerminalTaskStatuses {
			break
		}
		if err := os.Remove(filepath.Join(statusDir, candidate.name)); err != nil {
			return errors.New("old terminal task status could not be pruned")
		}
		count--
	}
	if directory, openErr := os.Open(statusDir); openErr == nil {
		_ = directory.Sync()
		_ = directory.Close()
	}
	return nil
}

func writeTaskProposal(root string, proposal taskProposal) (string, error) {
	if !taskIDPattern.MatchString(proposal.TaskID) {
		return "", errors.New("task proposal ID is invalid")
	}
	taskInboxMu.Lock()
	defer taskInboxMu.Unlock()
	if err := os.MkdirAll(root, 0700); err != nil {
		return "", errors.New("could not create the private task inbox root")
	}
	rootInfo, rootErr := os.Lstat(root)
	if rootErr != nil || !rootInfo.IsDir() || rootInfo.Mode()&os.ModeSymlink != 0 {
		return "", errors.New("private task inbox root is invalid")
	}
	pendingDir := filepath.Join(root, "pending")
	if err := os.MkdirAll(pendingDir, 0700); err != nil {
		return "", errors.New("could not create the private task handoff directory")
	}
	info, err := os.Lstat(pendingDir)
	if err != nil || !info.IsDir() || info.Mode()&os.ModeSymlink != 0 {
		return "", errors.New("private task handoff directory is invalid")
	}
	encoded, err := json.Marshal(proposal)
	if err != nil || len(encoded) > 8*1024 {
		return "", errors.New("task proposal could not be encoded safely")
	}
	target := filepath.Join(pendingDir, proposal.TaskID+".json")
	digestHex := proposalIdentityDigest(proposal)
	if existingStatus, statusErr := readTaskStatus(root, proposal.TaskID); statusErr == nil {
		if existingStatus.ProposalSHA256 == digestHex {
			return existingStatus.Status, nil
		}
		return "", errors.New("task ID is already bound to different proposal content")
	} else if !os.IsNotExist(statusErr) {
		return "", errors.New("existing task status cannot be trusted for idempotency")
	}
	if err := pruneTerminalTaskStatuses(root); err != nil {
		return "", err
	}
	statusDir := filepath.Join(root, "status")
	if statusEntries, statusReadErr := os.ReadDir(statusDir); statusReadErr == nil {
		statusCount := 0
		for _, entry := range statusEntries {
			if strings.HasSuffix(entry.Name(), ".json") {
				statusCount++
			}
		}
		if statusCount >= maxTaskStatusHistory {
			return "", errors.New("Friday's active task status history is full")
		}
	} else if !os.IsNotExist(statusReadErr) {
		return "", errors.New("task status history could not be inspected")
	}
	if existingInfo, statErr := os.Lstat(target); statErr == nil {
		if !existingInfo.Mode().IsRegular() || existingInfo.Mode()&os.ModeSymlink != 0 || existingInfo.Size() > 8*1024 {
			return "", errors.New("existing task handoff entry is not a regular bounded file")
		}
		existing, readErr := os.ReadFile(target)
		if readErr != nil {
			return "", errors.New("existing task handoff entry could not be read")
		}
		var existingProposal taskProposal
		decoder := json.NewDecoder(bytes.NewReader(existing))
		decoder.DisallowUnknownFields()
		if err := decoder.Decode(&existingProposal); err != nil ||
			proposalIdentityDigest(existingProposal) != digestHex {
			return "", errors.New("task ID is already bound to different proposal content")
		}
		return "QUEUED_FOR_IMPORT", nil
	} else if !os.IsNotExist(statErr) {
		return "", errors.New("task handoff entry could not be inspected")
	}
	entries, readDirErr := os.ReadDir(pendingDir)
	if readDirErr != nil {
		return "", errors.New("task handoff queue could not be inspected")
	}
	pendingCount := 0
	for _, entry := range entries {
		if strings.HasSuffix(entry.Name(), ".json") {
			pendingCount++
		}
	}
	if pendingCount >= 64 {
		return "", errors.New("Friday's bounded task handoff queue is full")
	}
	temporary := target + ".tmp"
	if tempInfo, statErr := os.Lstat(temporary); statErr == nil {
		if !tempInfo.Mode().IsRegular() || tempInfo.Mode()&os.ModeSymlink != 0 {
			return "", errors.New("temporary task handoff entry is invalid")
		}
		if err := os.Remove(temporary); err != nil {
			return "", errors.New("stale task handoff entry could not be recovered")
		}
	}
	file, err := os.OpenFile(temporary, os.O_WRONLY|os.O_CREATE|os.O_EXCL, 0600)
	if err != nil {
		return "", errors.New("task handoff entry could not be created")
	}
	_, writeErr := file.Write(encoded)
	syncErr := file.Sync()
	closeErr := file.Close()
	if writeErr != nil || syncErr != nil || closeErr != nil {
		_ = os.Remove(temporary)
		return "", errors.New("task handoff entry could not be durably written")
	}
	if err := os.Rename(temporary, target); err != nil {
		_ = os.Remove(temporary)
		return "", errors.New("task handoff entry could not be committed")
	}
	if directory, openErr := os.Open(pendingDir); openErr == nil {
		_ = directory.Sync()
		_ = directory.Close()
	}
	return "QUEUED_FOR_IMPORT", nil
}

func readPendingTaskStatus(root, taskID string) (taskStatusSnapshot, error) {
	var status taskStatusSnapshot
	if !taskIDPattern.MatchString(taskID) {
		return status, errors.New("task ID is invalid")
	}
	pendingDir := filepath.Join(root, "pending")
	dirInfo, dirErr := os.Lstat(pendingDir)
	if dirErr != nil { return status, dirErr }
	if !dirInfo.IsDir() || dirInfo.Mode()&os.ModeSymlink != 0 {
		return status, errors.New("pending task directory is invalid")
	}
	path := filepath.Join(pendingDir, taskID+".json")
	info, err := os.Lstat(path)
	if err != nil { return status, err }
	if !info.Mode().IsRegular() || info.Mode()&os.ModeSymlink != 0 || info.Size() > 8*1024 {
		return status, errors.New("pending task receipt is invalid")
	}
	encoded, err := os.ReadFile(path)
	if err != nil { return status, errors.New("pending task receipt could not be read") }
	decoder := json.NewDecoder(bytes.NewReader(encoded))
	decoder.DisallowUnknownFields()
	var proposal taskProposal
	if err := decoder.Decode(&proposal); err != nil || proposal.TaskID != taskID {
		return status, errors.New("pending task receipt failed identity validation")
	}
	status = taskStatusSnapshot{
		TaskID: taskID,
		Status: "QUEUED_FOR_IMPORT",
		ProposalSHA256: proposalIdentityDigest(proposal),
		CreatedAtEpochMs: proposal.CreatedAtEpochMs,
	}
	return status, nil
}

func readTaskStatus(root, taskID string) (taskStatusSnapshot, error) {
	var status taskStatusSnapshot
	if !taskIDPattern.MatchString(taskID) {
		return status, errors.New("task ID is invalid")
	}
	statusDir := filepath.Join(root, "status")
	dirInfo, dirErr := os.Lstat(statusDir)
	if dirErr != nil {
		return status, dirErr
	}
	if !dirInfo.IsDir() || dirInfo.Mode()&os.ModeSymlink != 0 {
		return status, errors.New("task status directory is invalid")
	}
	path := filepath.Join(statusDir, taskID+".json")
	info, err := os.Lstat(path)
	if err != nil {
		return status, err
	}
	if !info.Mode().IsRegular() || info.Mode()&os.ModeSymlink != 0 || info.Size() > 2*1024 {
		return status, errors.New("task status snapshot is invalid")
	}
	encoded, err := os.ReadFile(path)
	if err != nil {
		return status, errors.New("task status snapshot could not be read")
	}
	decoder := json.NewDecoder(bytes.NewReader(encoded))
	decoder.DisallowUnknownFields()
	if err := decoder.Decode(&status); err != nil {
		return status, errors.New("task status snapshot is malformed")
	}
	if err := decoder.Decode(&struct{}{}); err != io.EOF {
		return status, errors.New("task status snapshot contains trailing data")
	}
	allowed := map[string]bool{
		"QUEUED_FOR_IMPORT": true, "WAITING_APPROVAL": true, "APPROVED": true, "RUNNING": true,
		"COMPLETED": true, "FAILED": true, "EXPIRED": true, "CANCELLED": true, "REJECTED": true,
	}
	allowedDecisions := map[string]bool{
		"": true, "accepted_for_consideration": true, "declined": true, "expired": true,
	}
	allowedFailures := map[string]bool{
		"": true, "owner_declined": true, "proposal_expired": true,
		"task_failed": true, "proposal_invalid": true, "proposal_too_large": true,
		"task_id_content_conflict": true, "task_inbox_capacity": true,
	}
	if status.TaskID != taskID || !allowed[status.Status] || status.CreatedAtEpochMs <= 0 ||
		!regexp.MustCompile("^[0-9a-f]{64}$").MatchString(status.ProposalSHA256) ||
		!allowedDecisions[status.Decision] || !allowedFailures[status.FailureCode] ||
		(status.StartedAtEpochMs != nil && *status.StartedAtEpochMs < status.CreatedAtEpochMs) ||
		(status.CompletedAtEpochMs != nil && *status.CompletedAtEpochMs < status.CreatedAtEpochMs) ||
		(status.StartedAtEpochMs != nil && status.CompletedAtEpochMs != nil &&
			*status.CompletedAtEpochMs < *status.StartedAtEpochMs) {
		return status, errors.New("task status snapshot failed identity or timestamp validation")
	}
	return status, nil
}

//export FridayTunnelStart
func FridayTunnelStart(tunnelIDValue *C.char, apiKeyValue *C.char, organizationIDValue *C.char, sourceRevisionValue *C.char, snapshotPathValue *C.char) C.int {
	tunnelID := strings.TrimSpace(C.GoString(tunnelIDValue))
	apiKey := strings.TrimSpace(C.GoString(apiKeyValue))
	organizationID := strings.TrimSpace(C.GoString(organizationIDValue))
	sourceRevision := strings.ToLower(strings.TrimSpace(C.GoString(sourceRevisionValue)))
	snapshotPath := strings.TrimSpace(C.GoString(snapshotPathValue))
	if !validTunnelConfig(tunnelID, apiKey, organizationID, sourceRevision) || !validSnapshotPath(snapshotPath) {
		return 1
	}

	stateMu.Lock()
	if activeCancel != nil {
		stateMu.Unlock()
		return 2
	}
	ctx, cancel := context.WithCancel(context.Background())
	done := make(chan struct{})
	activeCancel = cancel
	activeDone = done
	lastError = ""
	atomic.StoreInt32(&tunnelState, 1)
	stateMu.Unlock()

	go runTunnel(ctx, cancel, done, tunnelID, apiKey, organizationID, sourceRevision, snapshotPath)
	return 0
}

//export FridayTunnelStatus
func FridayTunnelStatus() C.int {
	return C.int(atomic.LoadInt32(&tunnelState))
}

//export FridayTunnelLastError
func FridayTunnelLastError() *C.char {
	stateMu.Lock()
	value := lastError
	stateMu.Unlock()
	return C.CString(value)
}

//export FridayTunnelFreeString
func FridayTunnelFreeString(value *C.char) {
	C.free(unsafe.Pointer(value))
}

//export FridayTunnelStop
func FridayTunnelStop() C.int {
	stateMu.Lock()
	cancel := activeCancel
	done := activeDone
	stateMu.Unlock()
	if cancel == nil || done == nil {
		return 0
	}
	cancel()
	select {
	case <-done:
		return 0
	case <-time.After(8 * time.Second):
		return 1
	}
}

func runTunnel(
	ctx context.Context,
	cancel context.CancelFunc,
	done chan struct{},
	tunnelID string,
	apiKey string,
	organizationID string,
	sourceRevision string,
	snapshotPath string,
) {
	var client *tunnelclient.Client
	var stopServer context.CancelFunc
	defer func() {
		if ctx.Err() != nil {
			atomic.StoreInt32(&tunnelState, 0)
		}
		if stopServer != nil {
			stopServer()
		}
		if client != nil {
			stopCtx, stopCancel := context.WithTimeout(context.Background(), 5*time.Second)
			_ = client.Stop(stopCtx)
			stopCancel()
		}
		cancel()
		stateMu.Lock()
		if activeDone == done {
			activeCancel = nil
			activeDone = nil
		}
		close(done)
		stateMu.Unlock()
	}()

	server := mcp.NewServer(&mcp.Implementation{
		Name:    "friday-android",
		Version: "0.1.0",
	}, nil)
	mcp.AddTool(server, &mcp.Tool{
		Name:        "friday_bridge_health",
		Description: "Verify the Android-hosted bridge and describe its installed typed capability contract. Also documents the frozen connector compatibility routes: friday_submit_task invokes typed operations and friday_task_status observes their results.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, _ map[string]any) (*mcp.CallToolResult, map[string]string, error) {
		fields, err := buildBridgeHealthFields(sourceRevision)
		if err != nil { return nil, nil, err }
		text := fmt.Sprintf("Friday Android MCP bridge ready; source_revision=%s; manifest_hash=%s; capabilities=%s",
			sourceRevision, fields["manifest_hash"], fields["capability_count"])
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: text}},
		}, fields, nil
	})

	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_capabilities",
		Description: "Return the installed, versioned capability manifest: operation IDs, JSON argument schemas, risk and authorization requirements, bounded timeouts, self-test vectors and manifest hash. This describes typed capabilities; it grants no permissions and does not expose shell or arbitrary RPC.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, _ map[string]any) (*mcp.CallToolResult, map[string]string, error) {
		manifest, hash, err := buildCapabilityManifest(sourceRevision)
		if err != nil { return nil, nil, err }
		encoded, err := json.Marshal(manifest)
		if err != nil { return nil, nil, errors.New("Friday capability manifest could not be encoded") }
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, map[string]string{
			"schema": "friday-capability-manifest-v1",
			"source_revision": sourceRevision,
			"manifest_hash": hash,
			"schema_self_test_status": "PASS",
			"runtime_self_test_status": "NOT_RUN",
		}, nil
	})

	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_inspection_snapshot",
		Description: "Read Friday's current privacy-minimised Android operational snapshot. Includes only app/build identity, coarse subsystem readiness, resource availability, closed-enum lifecycle diagnostics and classified updater state. Never includes raw failure text, conversations, transcripts, screen content, personal files, memory or credentials.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, _ map[string]any) (*mcp.CallToolResult, map[string]string, error) {
		info, err := os.Lstat(snapshotPath)
		if err != nil || !info.Mode().IsRegular() || info.Mode()&os.ModeSymlink != 0 || info.Size() > 64*1024 {
			return nil, nil, errors.New("Friday private inspection snapshot is unavailable or invalid")
		}
		payload, err := os.ReadFile(snapshotPath)
		if err != nil {
			return nil, nil, errors.New("Friday private inspection snapshot could not be read")
		}
		encoded, freshness, err := buildInspectionSnapshotResponse(payload, sourceRevision, time.Now())
		if err != nil {
			return nil, nil, err
		}
		fields, err := structuredInspectionFields(encoded, freshness)
		if err != nil { return nil, nil, err }
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, fields, nil
	})

	engineeringInventoryPath := filepath.Join(filepath.Dir(snapshotPath), "engineering-inventory.json")
	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_engineering_inventory",
		Description: "Inspect Friday's own runtime architecture: engine readiness, wired subsystem presence, capability flags, memory graph count, local task counts, tunnel state, owner-enabled keep-alive preference, foreground runtime service state and exact installed build identity. The service failure is exposed only as a boolean. This is a bounded inventory, not a content export. It never returns conversations, memory contents, personal files, credentials, tokens or raw failure text.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, _ map[string]any) (*mcp.CallToolResult, map[string]string, error) {
		info, err := os.Lstat(engineeringInventoryPath)
		if err != nil || !info.Mode().IsRegular() || info.Mode()&os.ModeSymlink != 0 || info.Size() > 64*1024 {
			return nil, nil, errors.New("Friday engineering inventory is unavailable or invalid")
		}
		payload, err := os.ReadFile(engineeringInventoryPath)
		if err != nil {
			return nil, nil, errors.New("Friday engineering inventory could not be read")
		}
		encoded, freshness, err := buildEngineeringInventoryResponse(payload, sourceRevision, time.Now())
		if err != nil {
			return nil, nil, err
		}
		var inventory map[string]any
		if err := json.Unmarshal(encoded, &inventory); err != nil {
			return nil, nil, errors.New("validated Friday engineering inventory could not be decoded")
		}
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, map[string]string{
			"schema": fmt.Sprint(inventory["schema"]),
			"source_revision": fmt.Sprint(inventory["source_revision"]),
			"inventory_freshness": freshness,
			"inventory_json": string(encoded),
		}, nil
	})

	taskInboxRoot := filepath.Join(filepath.Dir(snapshotPath), "task-inbox")
	engineeringCommandsRoot := filepath.Join(filepath.Dir(snapshotPath), "engineering-commands")
	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_submit_task",
		Description: "Submit a bounded engineering proposal, or use the backwards-compatible typed command transport by setting task_key exactly to engineering-command-v1, goal to an allowlisted operation, instructions to a JSON arguments object, and acceptance_criteria to an empty list. Read-only operational status commands require only the already enabled direct tunnel and retain source binding, manifest digest, expiry, idempotency and audit checks. Sensitive memory reads, mutations, model changes, UI actions, inventory refresh and Builder kick still require the owner engineering-control grant. All other task keys remain proposal-only and require owner approval. No shell or arbitrary file access.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, input taskProposalInput) (*mcp.CallToolResult, map[string]string, error) {
		commandInput, isCommand, commandErr := engineeringCommandFromTaskProposal(input, sourceRevision)
		if commandErr != nil { return nil, nil, commandErr }
		if isCommand {
			commandID, err := queueEngineeringCommand(engineeringCommandsRoot, commandInput, sourceRevision, time.Now())
			if err != nil { return nil, nil, err }
			result, waitErr := waitEngineeringCommand(engineeringCommandsRoot, commandID, 12*time.Second)
			if waitErr != nil {
				return &mcp.CallToolResult{
					Content: []mcp.Content{&mcp.TextContent{Text: "Friday accepted the typed engineering command and it is still pending. Poll friday_task_status with the same task_id."}},
				}, map[string]string{"task_id": input.TaskID, "command_id": commandID, "status": "PENDING"}, nil
			}
			encoded, _ := json.Marshal(result)
			return &mcp.CallToolResult{
				Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
			}, map[string]string{
				"task_id": input.TaskID,
				"command_id": commandID,
				"status": fmt.Sprint(result["status"]),
				"result_json": string(encoded),
			}, nil
		}
		arguments := map[string]any{
			"task_id": input.TaskID,
			"task_key": input.TaskKey,
			"goal": input.Goal,
			"instructions": input.Instructions,
			"acceptance_criteria": input.AcceptanceCriteria,
			"source_revision": input.SourceRevision,
		}
		proposal, err := parseTaskProposal(arguments, sourceRevision, time.Now())
		if err != nil {
			return nil, nil, err
		}
		state, err := writeTaskProposal(taskInboxRoot, proposal)
		if err != nil {
			return nil, nil, err
		}
		message := fmt.Sprintf("Friday accepted task %s for local inbox import; owner approval is still required.", proposal.TaskID)
		if state != "QUEUED_FOR_IMPORT" {
			message = fmt.Sprintf("Friday already has task %s recorded with status %s.", proposal.TaskID, state)
		}
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: message}},
		}, map[string]string{"task_id": proposal.TaskID, "status": state}, nil
	})
	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_task_status",
		Description: "Read the bounded status of one ChatGPT-originated proposal or backwards-compatible typed engineering command. Command mode returns the command status and bounded result.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, input taskStatusRequest) (*mcp.CallToolResult, map[string]string, error) {
		taskID := input.TaskID
		if !taskIDPattern.MatchString(taskID) {
			return nil, nil, errors.New("task ID is invalid")
		}
		commandID := engineeringCommandIDForIdempotencyKey("legacy-command:" + taskID)
		if commandResult, commandErr := readEngineeringCommandResult(engineeringCommandsRoot, commandID); commandErr == nil {
			encoded, _ := json.Marshal(commandResult)
			return &mcp.CallToolResult{
				Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
			}, map[string]string{
				"task_id": taskID,
				"command_id": commandID,
				"status": fmt.Sprint(commandResult["status"]),
				"result_json": string(encoded),
			}, nil
		} else if !os.IsNotExist(commandErr) {
			return nil, nil, commandErr
		}
		if engineeringCommandIsPending(engineeringCommandsRoot, commandID) {
			return &mcp.CallToolResult{
				Content: []mcp.Content{&mcp.TextContent{Text: "Friday is still processing this typed engineering command."}},
			}, map[string]string{"task_id": taskID, "command_id": commandID, "status": "PENDING"}, nil
		}
		status, err := readTaskStatus(taskInboxRoot, taskID)
		if err != nil && os.IsNotExist(err) {
			status, err = readPendingTaskStatus(taskInboxRoot, taskID)
		}
		if err != nil {
			if os.IsNotExist(err) {
				return &mcp.CallToolResult{
					Content: []mcp.Content{&mcp.TextContent{Text: "Friday has not received this task proposal yet."}},
				}, map[string]string{"task_id": taskID, "status": "NOT_FOUND"}, nil
			}
			return nil, nil, err
		}
		publicStatus := map[string]any{
			"task_id": status.TaskID,
			"status": status.Status,
			"created_at_epoch_ms": status.CreatedAtEpochMs,
		}
		if status.StartedAtEpochMs != nil { publicStatus["started_at_epoch_ms"] = *status.StartedAtEpochMs }
		if status.CompletedAtEpochMs != nil { publicStatus["completed_at_epoch_ms"] = *status.CompletedAtEpochMs }
		if status.Decision != "" { publicStatus["decision"] = status.Decision }
		if status.FailureCode != "" { publicStatus["failure_code"] = status.FailureCode }
		encoded, _ := json.Marshal(publicStatus)
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, map[string]string{"task_id": status.TaskID, "status": status.Status}, nil
	})

	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_engineering_command",
		Description: "Run one typed operation against Friday-owned systems. Call friday_capabilities first and supply its exact manifest_hash. Read-only operational status operations (tasks.list, models.status, runtime.status, diagnostics.status, diagnostics.failures, diagnostics.process_exits, events.observe, system.graph, objectives.status and builder.status) require only the already enabled direct tunnel. Sensitive memory reads, memory writes, model changes, inventory refresh, UI operations and Builder kick still require the owner to enable Allow ChatGPT engineering control inside Friday. Does not expose shell, arbitrary files, credentials, unrelated Android apps or generic device control. All commands retain exact source binding, current manifest digest, expiry, idempotency and audit checks.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, input engineeringCommandInput) (*mcp.CallToolResult, map[string]string, error) {
		commandID, err := queueEngineeringCommand(engineeringCommandsRoot, input, sourceRevision, time.Now())
		if err != nil { return nil, nil, err }
		result, err := waitEngineeringCommand(engineeringCommandsRoot, commandID, 12*time.Second)
		if err != nil {
			return nil, map[string]string{"command_id": commandID, "status": "PENDING"}, err
		}
		encoded, _ := json.Marshal(result)
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, map[string]string{
			"command_id": commandID,
			"status": fmt.Sprint(result["status"]),
			"result_json": string(encoded),
		}, nil
	})

	mcp.AddTool(server, &mcp.Tool{
		Name: "friday_engineering_command_status",
		Description: "Retrieve the result of a previously submitted Friday engineering command by its stable command ID.",
	}, func(_ context.Context, _ *mcp.CallToolRequest, input engineeringCommandStatusRequest) (*mcp.CallToolResult, map[string]string, error) {
		if !regexp.MustCompile("^cmd-[0-9a-f]{32}$").MatchString(input.CommandID) {
			return nil, nil, errors.New("engineering command ID is invalid")
		}
		result, err := readEngineeringCommandResult(engineeringCommandsRoot, input.CommandID)
		if err != nil {
			if os.IsNotExist(err) {
				return &mcp.CallToolResult{
					Content: []mcp.Content{&mcp.TextContent{Text: "Friday has not completed this engineering command yet."}},
				}, map[string]string{"command_id": input.CommandID, "status": "PENDING"}, nil
			}
			return nil, nil, err
		}
		encoded, _ := json.Marshal(result)
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: string(encoded)}},
		}, map[string]string{"command_id": input.CommandID, "status": fmt.Sprint(result["status"])}, nil
	})

	serverTransport, clientTransport := mcp.NewInMemoryTransports()
	serverCtx, stop := context.WithCancel(ctx)
	stopServer = stop
	serverDone := make(chan error, 1)
	go func() {
		serverDone <- server.Run(serverCtx, serverTransport)
	}()

	client, err := tunnelclient.New(tunnelclient.Config{
		TunnelID:       tunnelID,
		APIKey:         apiKey,
		OrganizationID: organizationID,
		LogWriter:      io.Discard,
	}, clientTransport)
	if err != nil {
		setFailure(err, apiKey)
		return
	}
	if err := client.Start(ctx); err != nil {
		setFailure(err, apiKey)
		return
	}
	if err := client.WaitUntilReady(ctx); err != nil {
		if !errors.Is(err, context.Canceled) {
			setFailure(err, apiKey)
		}
		return
	}
	atomic.StoreInt32(&tunnelState, 2)

	select {
	case <-ctx.Done():
		atomic.StoreInt32(&tunnelState, 0)
	case <-client.Done():
		if ctx.Err() != nil {
			atomic.StoreInt32(&tunnelState, 0)
		} else {
			setFailure(errors.New("OpenAI tunnel client stopped unexpectedly"), apiKey)
		}
	case err := <-serverDone:
		if ctx.Err() != nil || errors.Is(err, context.Canceled) {
			atomic.StoreInt32(&tunnelState, 0)
		} else if err != nil {
			setFailure(fmt.Errorf("Friday MCP server stopped: %w", err), apiKey)
		} else {
			setFailure(errors.New("Friday MCP server stopped unexpectedly"), apiKey)
		}
	}
}


func engineeringCommandFromTaskProposal(input taskProposalInput, sourceRevision string) (engineeringCommandInput, bool, error) {
	if input.TaskKey != "engineering-command-v1" {
		return engineeringCommandInput{}, false, nil
	}
	if !taskIDPattern.MatchString(input.TaskID) {
		return engineeringCommandInput{}, true, errors.New("engineering command task ID is invalid")
	}
	if !revisionPattern.MatchString(input.SourceRevision) || !strings.EqualFold(input.SourceRevision, sourceRevision) {
		return engineeringCommandInput{}, true, errors.New("engineering command source revision does not match the installed Friday build")
	}
	if len(input.AcceptanceCriteria) != 0 {
		return engineeringCommandInput{}, true, errors.New("typed engineering command mode requires empty acceptance_criteria")
	}
	if len(input.Instructions) == 0 || len(input.Instructions) > 8*1024 {
		return engineeringCommandInput{}, true, errors.New("typed engineering command arguments are empty or too large")
	}
	var arguments map[string]any
	if err := json.Unmarshal([]byte(input.Instructions), &arguments); err != nil || arguments == nil {
		return engineeringCommandInput{}, true, errors.New("typed engineering command instructions must be a JSON object")
	}
	return engineeringCommandInput{
		Operation: strings.TrimSpace(input.Goal),
		Arguments: arguments,
		ManifestHash: currentCapabilityManifestHash(),
		IdempotencyKey: "legacy-command:" + input.TaskID,
	}, true, nil
}

func engineeringCommandIDForIdempotencyKey(key string) string {
	digest := sha256.Sum256([]byte(key))
	return "cmd-" + hex.EncodeToString(digest[:16])
}

func engineeringCommandIsPending(root, commandID string) bool {
	if !regexp.MustCompile("^cmd-[0-9a-f]{32}$").MatchString(commandID) { return false }
	directory := filepath.Join(root, "pending")
	info, err := os.Lstat(directory)
	if err != nil || !info.IsDir() || info.Mode()&os.ModeSymlink != 0 { return false }
	path := filepath.Join(directory, commandID+".json")
	info, err = os.Lstat(path)
	if err != nil || !info.Mode().IsRegular() || info.Mode()&os.ModeSymlink != 0 || info.Size() <= 0 || info.Size() > 12*1024 {
		return false
	}
	encoded, err := os.ReadFile(path)
	if err != nil { return false }
	var request engineeringCommandRequest
	if json.Unmarshal(encoded, &request) != nil { return false }
	return request.Schema == "friday-engineering-command-v2" &&
		request.CommandID == commandID &&
		request.ManifestHash == currentCapabilityManifestHash() &&
		regexp.MustCompile("^[0-9a-f]{64}$").MatchString(request.IdentitySHA256)
}

// normalizeEngineeringCommandValue constrains command arguments to a portable
// JSON subset whose values serialize identically in Go and Android.
func normalizeEngineeringCommandValue(value any) (any, error) {
	switch v := value.(type) {
	case nil, bool, string:
		return v, nil
	case int:
		if int64(v) > 9007199254740991 || int64(v) < -9007199254740991 { return nil, errors.New("command number exceeds safe integer range") }
		return int64(v), nil
	case int32:
		return int64(v), nil
	case int64:
		if v > 9007199254740991 || v < -9007199254740991 { return nil, errors.New("command number exceeds safe integer range") }
		return v, nil
	case float64:
		if math.IsNaN(v) || math.IsInf(v, 0) || math.Trunc(v) != v || math.Abs(v) > 9007199254740991 { return nil, errors.New("command numbers must be safe integers") }
		if v == 0 { return int64(0), nil }
		return int64(v), nil
	case json.Number:
		i, err := strconv.ParseInt(string(v), 10, 64)
		if err != nil || i > 9007199254740991 || i < -9007199254740991 { return nil, errors.New("command numbers must be safe integers") }
		return i, nil
	case []any:
		out := make([]any, len(v))
		for i, item := range v { normalized, err := normalizeEngineeringCommandValue(item); if err != nil { return nil, err }; out[i] = normalized }
		return out, nil
	case map[string]any:
		out := make(map[string]any, len(v))
		for key, item := range v { for _, r := range key { if r > 0x7f { return nil, errors.New("command object keys must be ASCII") } }; normalized, err := normalizeEngineeringCommandValue(item); if err != nil { return nil, err }; out[key] = normalized }
		return out, nil
	default:
		return nil, errors.New("command argument type is not supported")
	}
}

func normalizeEngineeringCommandArguments(arguments map[string]any) (map[string]any, error) {
	normalized, err := normalizeEngineeringCommandValue(arguments)
	if err != nil { return nil, err }
	result, ok := normalized.(map[string]any)
	if !ok { return nil, errors.New("command arguments must be an object") }
	return result, nil
}
func queueEngineeringCommand(root string, input engineeringCommandInput, sourceRevision string, now time.Time) (string, error) {
	capabilities := capabilityDescriptors()
	var selected *capabilityDescriptor
	for index := range capabilities {
		if capabilities[index].ID == input.Operation { selected = &capabilities[index]; break }
	}
	if selected == nil { return "", errors.New("engineering operation is not allowlisted") }
	if input.ManifestHash != currentCapabilityManifestHash() { return "", errors.New("engineering capability manifest hash is missing or stale") }
	if input.Arguments == nil { input.Arguments = map[string]any{} }
	var normalizeErr error
	input.Arguments, normalizeErr = normalizeEngineeringCommandArguments(input.Arguments)
	if normalizeErr != nil { return "", errors.New("engineering command arguments are invalid") }
	if !validateCapabilityArguments(selected.ArgumentsSchema, input.Arguments) {
		return "", errors.New("engineering command arguments do not match the installed capability schema")
	}
	if !regexp.MustCompile("^[A-Za-z0-9._:-]{8,128}$").MatchString(input.IdempotencyKey) {
		return "", errors.New("engineering command idempotency key is invalid")
	}
	if !revisionPattern.MatchString(sourceRevision) { return "", errors.New("installed source revision is invalid") }
	argumentsJSON, err := json.Marshal(input.Arguments)
	if err != nil || len(argumentsJSON) > 8*1024 { return "", errors.New("engineering command arguments are invalid or too large") }
	identityValue := struct {
		Operation string `json:"operation"`
		Arguments map[string]any `json:"arguments"`
		ManifestHash string `json:"manifest_hash"`
		SourceRevision string `json:"source_revision"`
		IdempotencyKey string `json:"idempotency_key"`
	}{input.Operation, input.Arguments, input.ManifestHash, strings.ToLower(sourceRevision), input.IdempotencyKey}
	var identityBuffer bytes.Buffer
	identityEncoder := json.NewEncoder(&identityBuffer)
	identityEncoder.SetEscapeHTML(false)
	if err := identityEncoder.Encode(identityValue); err != nil {
		return "", errors.New("engineering command identity is invalid")
	}
	identityPayload := bytes.TrimSpace(identityBuffer.Bytes())
	identityDigest := sha256.Sum256(identityPayload)
	identitySHA256 := hex.EncodeToString(identityDigest[:])
	commandID := engineeringCommandIDForIdempotencyKey(input.IdempotencyKey)
	nowMs := now.UnixMilli()
	request := engineeringCommandRequest{
		Schema: "friday-engineering-command-v2",
		CommandID: commandID,
		Operation: input.Operation,
		Arguments: input.Arguments,
		ManifestHash: input.ManifestHash,
		SourceRevision: strings.ToLower(sourceRevision),
		IdempotencyKey: input.IdempotencyKey,
		IdentitySHA256: identitySHA256,
		CreatedAtEpochMs: nowMs,
		ExpiresAtEpochMs: now.Add(2*time.Minute).UnixMilli(),
	}
	encoded, err := json.Marshal(request)
	if err != nil || len(encoded) > 12*1024 { return "", errors.New("engineering command envelope is too large") }
	pending := filepath.Join(root, "pending")
	completed := filepath.Join(root, "completed")
	for _, directory := range []string{root, pending, completed} {
		if err := os.MkdirAll(directory, 0700); err != nil { return "", errors.New("engineering command queue is unavailable") }
		info, err := os.Lstat(directory)
		if err != nil || !info.IsDir() || info.Mode()&os.ModeSymlink != 0 {
			return "", errors.New("engineering command queue directory is invalid")
		}
	}
	if result, err := readEngineeringCommandResult(root, commandID); err == nil {
		if result["identity_sha256"] != identitySHA256 { return "", errors.New("idempotency key was reused with different command content") }
		return commandID, nil
	}
	target := filepath.Join(pending, commandID+".json")
	if existing, err := os.ReadFile(target); err == nil {
		var queued engineeringCommandRequest
		if json.Unmarshal(existing, &queued) != nil || queued.IdentitySHA256 != identitySHA256 {
			return "", errors.New("idempotency key was reused with different command content")
		}
		return commandID, nil
	} else if !os.IsNotExist(err) { return "", errors.New("existing engineering command could not be read") }
	entries, err := os.ReadDir(pending)
	if err != nil { return "", errors.New("engineering command queue could not be inspected") }
	if len(entries) >= 32 { return "", errors.New("engineering command queue is full") }
	file, err := os.OpenFile(target, os.O_WRONLY|os.O_CREATE|os.O_EXCL, 0600)
	if err != nil {
		if os.IsExist(err) { return commandID, nil }
		return "", errors.New("engineering command could not be queued")
	}
	if _, err := file.Write(encoded); err != nil { _ = file.Close(); _ = os.Remove(target); return "", errors.New("engineering command could not be persisted") }
	if err := file.Sync(); err != nil { _ = file.Close(); _ = os.Remove(target); return "", errors.New("engineering command could not be synchronized") }
	if err := file.Close(); err != nil { _ = os.Remove(target); return "", errors.New("engineering command could not be closed") }
	return commandID, nil
}

func waitEngineeringCommand(root, commandID string, timeout time.Duration) (map[string]any, error) {
	deadline := time.Now().Add(timeout)
	for time.Now().Before(deadline) {
		result, err := readEngineeringCommandResult(root, commandID)
		if err == nil { return result, nil }
		if !os.IsNotExist(err) { return nil, err }
		time.Sleep(200*time.Millisecond)
	}
	return nil, errors.New("Friday engineering command is still pending; query friday_engineering_command_status")
}

func readEngineeringCommandResult(root, commandID string) (map[string]any, error) {
	if !regexp.MustCompile("^cmd-[0-9a-f]{32}$").MatchString(commandID) { return nil, errors.New("engineering command ID is invalid") }
	directory := filepath.Join(root, "completed")
	info, err := os.Lstat(directory)
	if err != nil { return nil, err }
	if !info.IsDir() || info.Mode()&os.ModeSymlink != 0 { return nil, errors.New("engineering command result directory is invalid") }
	path := filepath.Join(directory, commandID+".json")
	info, err = os.Lstat(path)
	if err != nil { return nil, err }
	if !info.Mode().IsRegular() || info.Mode()&os.ModeSymlink != 0 || info.Size() <= 0 || info.Size() > 64*1024 {
		return nil, errors.New("engineering command result is invalid")
	}
	encoded, err := os.ReadFile(path)
	if err != nil { return nil, errors.New("engineering command result could not be read") }
	var result map[string]any
	if err := json.Unmarshal(encoded, &result); err != nil { return nil, errors.New("engineering command result is malformed") }
	if result["schema"] != "friday-engineering-command-result-v1" || result["command_id"] != commandID || !regexp.MustCompile("^[0-9a-f]{64}$").MatchString(fmt.Sprint(result["identity_sha256"])) {
		return nil, errors.New("engineering command result identity is invalid")
	}
	status, ok := result["status"].(string)
	if !ok || (status != "completed" && status != "failed" && status != "rejected") {
		return nil, errors.New("engineering command result status is invalid")
	}
	return result, nil
}

func buildEngineeringInventoryResponse(payload []byte, sourceRevision string, now time.Time) ([]byte, string, error) {
	if len(payload) == 0 || len(payload) > 64*1024 {
		return nil, "", errors.New("Friday engineering inventory is empty or exceeds the 64 KiB limit")
	}
	var inventory map[string]any
	if err := json.Unmarshal(payload, &inventory); err != nil {
		return nil, "", errors.New("Friday engineering inventory is not valid JSON")
	}
	allowed := map[string]bool{
		"schema": true, "captured_at_epoch_ms": true, "source_revision": true,
		"app_version_name": true, "app_version_code": true, "engine_readiness": true,
		"capability_stage": true, "capabilities": true, "organs": true,
		"memory": true, "tasks": true, "tunnel": true, "engineering_control": true, "runtime_service": true, "privacy": true,
	}
	for field := range inventory {
		if !allowed[field] { return nil, "", errors.New("Friday engineering inventory contains an unapproved field") }
	}
	if len(inventory) != len(allowed) || inventory["schema"] != "friday-engineering-inventory-v2" ||
		inventory["source_revision"] != sourceRevision {
		return nil, "", errors.New("Friday engineering inventory schema or source revision does not match this running build")
	}
	captured, ok := inventory["captured_at_epoch_ms"].(float64)
	if !ok || captured <= 0 || captured > float64(now.UnixMilli()+30_000) {
		return nil, "", errors.New("Friday engineering inventory timestamp is invalid")
	}
	age := now.UnixMilli() - int64(captured)
	if age > 5*60_000 { return nil, "", errors.New("Friday engineering inventory is stale") }
	version, ok := inventory["app_version_name"].(string)
	if !ok || !regexp.MustCompile("^[A-Za-z0-9.+_-]{1,40}$").MatchString(version) {
		return nil, "", errors.New("Friday engineering inventory app version is invalid")
	}
	for _, field := range []string{"app_version_code", "capability_stage"} {
		value, ok := inventory[field].(float64)
		if !ok || value != float64(int64(value)) || value < -1 {
			return nil, "", errors.New("Friday engineering inventory build metadata is invalid")
		}
	}
	readiness, ok := inventory["engine_readiness"].(string)
	if !ok || !map[string]bool{"not_started": true, "waking": true, "ready": true, "failed": true}[readiness] {
		return nil, "", errors.New("Friday engineering inventory readiness is invalid")
	}
	capabilities, ok := inventory["capabilities"].(map[string]any)
	if !ok || len(capabilities) > 256 { return nil, "", errors.New("Friday capability inventory is invalid") }
	for key, value := range capabilities {
		if !regexp.MustCompile("^[a-zA-Z0-9_.-]{1,80}$").MatchString(key) { return nil, "", errors.New("Friday capability name is invalid") }
		if _, ok := value.(bool); !ok { return nil, "", errors.New("Friday capability value is invalid") }
	}
	organs, ok := inventory["organs"].(map[string]any)
	allowedOrgans := map[string]bool{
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
	if !ok || len(organs) != len(allowedOrgans) { return nil, "", errors.New("Friday subsystem inventory is invalid") }
	for key, value := range organs {
		if !allowedOrgans[key] { return nil, "", errors.New("Friday subsystem inventory contains an unapproved organ") }
		if _, ok := value.(bool); !ok { return nil, "", errors.New("Friday subsystem readiness is invalid") }
	}
	memory, ok := inventory["memory"].(map[string]any)
	if !ok || len(memory) != 2 || memory["memory_content_exported"] != false {
		return nil, "", errors.New("Friday memory inventory violates its privacy contract")
	}
	memoryCount, ok := memory["graph_node_count"].(float64)
	if !ok || memoryCount < -1 || memoryCount != float64(int64(memoryCount)) {
		return nil, "", errors.New("Friday memory inventory count is invalid")
	}
	tasks, ok := inventory["tasks"].(map[string]any)
	allowedTaskCounts := map[string]bool{"total": true, "waiting_approval": true, "pending": true, "running": true, "completed": true, "failed": true, "cancelled": true}
	if !ok || len(tasks) != len(allowedTaskCounts) { return nil, "", errors.New("Friday task inventory is invalid") }
	for key, value := range tasks {
		count, ok := value.(float64)
		if !allowedTaskCounts[key] || !ok || count < 0 || count > 1_000_000 || count != float64(int64(count)) {
			return nil, "", errors.New("Friday task inventory count is invalid")
		}
	}
	engineeringControl, ok := inventory["engineering_control"].(map[string]any)
	if !ok || len(engineeringControl) != 2 || engineeringControl["authorization_required"] != true {
		return nil, "", errors.New("Friday engineering authorization inventory is invalid")
	}
	if _, ok := engineeringControl["enabled"].(bool); !ok {
		return nil, "", errors.New("Friday engineering authorization state is invalid")
	}
	tunnel, ok := inventory["tunnel"].(map[string]any)
	if !ok || len(tunnel) != 2 { return nil, "", errors.New("Friday tunnel inventory is invalid") }
	if _, ok := tunnel["enabled"].(bool); !ok { return nil, "", errors.New("Friday tunnel enabled state is invalid") }
	tunnelStatus, ok := tunnel["status"].(string)
	if !ok || !regexp.MustCompile("^[a-z_]{1,40}$").MatchString(tunnelStatus) {
		return nil, "", errors.New("Friday tunnel status is invalid")
	}
	runtimeService, ok := inventory["runtime_service"].(map[string]any)
	if !ok || len(runtimeService) != 3 {
		return nil, "", errors.New("Friday runtime service inventory is invalid")
	}
	for _, field := range []string{"keep_alive_enabled", "running", "last_start_failure_present"} {
		if _, ok := runtimeService[field].(bool); !ok {
			return nil, "", errors.New("Friday runtime service state is invalid")
		}
	}
	privacy, ok := inventory["privacy"].(map[string]any)
	if !ok || len(privacy) != 6 ||
		privacy["conversation_content_exported"] != false ||
		privacy["transcripts_or_audio_exported"] != false ||
		privacy["personal_files_exported"] != false ||
		privacy["memory_content_exported"] != false ||
		privacy["credentials_or_tokens_exported"] != false ||
		privacy["raw_failure_text_exported"] != false {
		return nil, "", errors.New("Friday engineering inventory failed its privacy contract")
	}
	freshness := "fresh"
	if age > 60_000 { freshness = "stale" }
	inventory["inventory_age_ms"] = max(int64(0), age)
	inventory["inventory_freshness"] = freshness
	encoded, err := json.Marshal(inventory)
	if err != nil { return nil, "", errors.New("Friday engineering inventory could not be encoded") }
	return encoded, freshness, nil
}

func buildInspectionSnapshotResponse(payload []byte, sourceRevision string, now time.Time) ([]byte, string, error) {
	if len(payload) == 0 || len(payload) > 64*1024 {
		return nil, "", errors.New("Friday inspection snapshot is empty or exceeds the 64 KiB limit")
	}
	var envelope map[string]any
	if err := json.Unmarshal(payload, &envelope); err != nil {
		return nil, "", errors.New("Friday direct inspection envelope is not valid JSON")
	}
	allowedEnvelope := map[string]bool{
		"schema": true, "captured_at_epoch_ms": true, "source_revision": true,
		"inspection": true, "update": true,
	}
	for field := range envelope {
		if !allowedEnvelope[field] {
			return nil, "", errors.New("Friday direct inspection envelope contains an unapproved field")
		}
	}
	if len(envelope) != len(allowedEnvelope) ||
		envelope["schema"] != "friday-android-direct-inspection-v1" ||
		envelope["source_revision"] != sourceRevision {
		return nil, "", errors.New("Friday direct inspection envelope schema or source revision does not match this running build")
	}
	capturedAt, ok := envelope["captured_at_epoch_ms"].(float64)
	if !ok || capturedAt <= 0 {
		return nil, "", errors.New("Friday direct inspection envelope has no valid capture timestamp")
	}
	age := now.UnixMilli() - int64(capturedAt)
	if age < -60_000 {
		return nil, "", errors.New("Friday direct inspection envelope timestamp is in the future")
	}
	inspection, ok := envelope["inspection"].(map[string]any)
	if !ok {
		return nil, "", errors.New("Friday direct inspection envelope has no allowlisted device snapshot")
	}
	if err := validateAllowlistedInspectionSnapshot(inspection, sourceRevision, now); err != nil {
		return nil, "", err
	}
	update, ok := envelope["update"].(map[string]any)
	if !ok || len(update) != 4 {
		return nil, "", errors.New("Friday direct inspection envelope has invalid updater diagnostics")
	}
	for field := range update {
		if !map[string]bool{"status": true, "target_version_code": true, "progress_percent": true, "failure_code": true}[field] {
			return nil, "", errors.New("Friday updater diagnostics contain an unapproved field")
		}
	}
	status, ok := update["status"].(string)
	if !ok || !map[string]bool{"checking": true, "downloading": true, "current": true, "staged": true, "transferring": true, "installing": true, "awaiting_approval": true, "awaiting_health": true, "healthy": true, "failed": true, "unknown": true}[status] {
		return nil, "", errors.New("Friday updater diagnostics contain an invalid status")
	}
	failureCode, ok := update["failure_code"].(string)
	if !ok || !map[string]bool{"none": true, "package_manager_timeout": true, "timeout": true, "signature": true, "checksum": true, "permission": true, "storage": true, "network": true, "other": true}[failureCode] {
		return nil, "", errors.New("Friday updater diagnostics contain an invalid failure category")
	}
	for _, field := range []string{"target_version_code", "progress_percent"} {
		value, ok := update[field].(float64)
		if !ok || value != float64(int64(value)) {
			return nil, "", errors.New("Friday updater diagnostics contain invalid numeric fields")
		}
		if field == "target_version_code" && value < -1 {
			return nil, "", errors.New("Friday updater target version is invalid")
		}
		if field == "progress_percent" && (value < -1 || value > 100) {
			return nil, "", errors.New("Friday updater progress percentage is invalid")
		}
	}
	freshness := "fresh"
	if age > 60_000 {
		freshness = "stale"
	}
	envelope["bridge_snapshot_age_ms"] = max(int64(0), age)
	envelope["bridge_snapshot_freshness"] = freshness
	encoded, err := json.Marshal(envelope)
	if err != nil {
		return nil, "", errors.New("Friday direct inspection envelope could not be encoded")
	}
	return encoded, freshness, nil
}

func structuredInspectionFields(encoded []byte, freshness string) (map[string]string, error) {
	var envelope map[string]any
	if err := json.Unmarshal(encoded, &envelope); err != nil {
		return nil, errors.New("validated Friday snapshot could not be decoded for structured output")
	}
	if _, ok := envelope["inspection"].(map[string]any); !ok {
		return nil, errors.New("validated Friday snapshot has no inspection object")
	}
	if _, ok := envelope["update"].(map[string]any); !ok {
		return nil, errors.New("validated Friday snapshot has no updater object")
	}
	// The bridge SDK's structured result contract is map[string]string.
	// Preserve the original typed JSON envelope intact in snapshot_json.
	return map[string]string{
		"schema": fmt.Sprint(envelope["schema"]),
		"snapshot_freshness": freshness,
		"source_revision": fmt.Sprint(envelope["source_revision"]),
		"captured_at_epoch_ms": fmt.Sprint(envelope["captured_at_epoch_ms"]),
		"bridge_snapshot_age_ms": fmt.Sprint(envelope["bridge_snapshot_age_ms"]),
		"snapshot_json": string(encoded),
	}, nil
}

func validateAllowlistedInspectionSnapshot(snapshot map[string]any, sourceRevision string, now time.Time) error {
	allowedFields := map[string]bool{
		"schema": true, "captured_at_epoch_ms": true, "device_capture_at_epoch_ms": true,
		"source_revision": true, "app_version_name": true, "app_version_code": true,
		"android_api": true, "network": true, "battery": true, "shizuku": true,
		"microphone_permission": true, "speech_recognition": true, "voice_runtime": true,
		"model_runtime": true, "native_inference_library_present": true, "installed_gguf_count": true,
		"model_import": true, "live_capability_inventory": true, "managed_operation": true,
		"model_bootstrap_state": true, "voice_host_state": true, "voice_state": true,
		"voice_restart_count": true, "voice_ping_latency_ms": true,
		"available_memory_bytes": true, "available_storage_bytes": true,
		"event_count": true, "failure_count": true, "turn_stage_counts": true,
		"turn_route_counts": true, "turn_outcome_counts": true, "process_exit_reason_counts": true,
		"recent_turn_events": true, "privacy": true,
	}
	for field := range snapshot {
		if !allowedFields[field] {
			return errors.New("Friday device snapshot contains a field outside the privacy allowlist")
		}
	}
	if len(snapshot) != len(allowedFields) ||
		snapshot["schema"] != "friday-live-inspection-v1" ||
		snapshot["source_revision"] != sourceRevision {
		return errors.New("Friday device snapshot schema, fields or source revision do not match this running build")
	}
	privacy, ok := snapshot["privacy"].(map[string]any)
	if !ok || len(privacy) != 8 ||
		privacy["structured_turn_lifecycle_events_included"] != true ||
		privacy["conversation_content_included"] != false ||
		privacy["transcripts_or_audio_included"] != false ||
		privacy["screen_or_notification_content_included"] != false ||
		privacy["personal_files_or_memory_included"] != false ||
		privacy["credentials_or_tokens_included"] != false ||
		privacy["model_import_error_text_included"] != false ||
		privacy["raw_events_or_failure_messages_included"] != false {
		return errors.New("Friday device snapshot failed its privacy contract")
	}
	for _, field := range []string{"network", "battery", "shizuku", "microphone_permission", "speech_recognition", "voice_runtime", "model_runtime"} {
		status, ok := snapshot[field].(string)
		if !ok || !map[string]bool{"ready": true, "unavailable": true, "unknown": true, "permission_required": true, "starting": true, "idle": true, "degraded": true}[status] {
			return errors.New("Friday device snapshot contains an invalid subsystem status")
		}
	}
	if value := snapshot["native_inference_library_present"]; value != nil {
		if _, ok := value.(bool); !ok { return errors.New("Friday device snapshot contains an invalid native inference flag") }
	}
	if value := snapshot["installed_gguf_count"]; value != nil {
		count, ok := value.(float64)
		if !ok || count < 0 || count > 10_000 || count != float64(int64(count)) {
			return errors.New("Friday device snapshot contains an invalid installed model count")
		}
	}
	modelBootstrapStates := map[string]bool{
		"UNKNOWN": true, "ENGINE_INITIALIZATION_FAILED": true, "WAITING_FOR_ENGINE": true,
		"ENGINE_COMPOSITION_INCOMPLETE": true, "WAITING_FOR_HOST_REPORT": true,
		"WAITING_FOR_NATIVE_RUNTIME": true, "WAITING_FOR_STORAGE": true,
		"WAITING_FOR_HOST_CAPACITY": true, "WAITING_FOR_SAFE_DOWNLOAD_WINDOW": true,
		"DOWNLOADING": true, "LOADING": true, "MODEL_READY": true,
		"RETRYABLE_IO_FAILURE": true, "FAILED": true,
	}
	modelBootstrapState, ok := snapshot["model_bootstrap_state"].(string)
	if !ok || !modelBootstrapStates[modelBootstrapState] {
		return errors.New("Friday device snapshot contains an invalid model bootstrap state")
	}
	voiceHostStates := map[string]bool{"UNKNOWN": true, "OFFLINE": true, "BINDING": true, "BOUND": true, "REBINDING": true, "DISABLED": true}
	voiceHostState, ok := snapshot["voice_host_state"].(string)
	if !ok || !voiceHostStates[voiceHostState] {
		return errors.New("Friday device snapshot contains an invalid voice host state")
	}
	voiceStates := map[string]bool{"UNKNOWN": true, "CREATED": true, "STARTING": true, "READY": true, "BUSY": true, "DEGRADED": true, "FAILED": true, "RESTARTING": true, "STOPPED": true}
	voiceState, ok := snapshot["voice_state"].(string)
	if !ok || !voiceStates[voiceState] {
		return errors.New("Friday device snapshot contains an invalid voice state")
	}
	for _, field := range []string{"voice_restart_count", "voice_ping_latency_ms"} {
		value := snapshot[field]
		if value == nil && field == "voice_ping_latency_ms" { continue }
		number, ok := value.(float64)
		if !ok || number < 0 || number > 3_600_000 || number != float64(int64(number)) {
			return errors.New("Friday device snapshot contains invalid voice lifecycle metrics")
		}
	}
	if err := validateModelImportSnapshot(snapshot["model_import"]); err != nil {
		return err
	}
	if err := validateLiveCapabilityInventory(snapshot["live_capability_inventory"], sourceRevision); err != nil {
		return err
	}
	if err := validateManagedOperationSnapshot(snapshot["managed_operation"]); err != nil {
		return err
	}
	versionName, ok := snapshot["app_version_name"].(string)
	if !ok || len(versionName) > 40 || !regexp.MustCompile("^[A-Za-z0-9.+_-]{1,40}$").MatchString(versionName) {
		return errors.New("Friday device snapshot contains an invalid app version")
	}
	for _, field := range []string{"turn_stage_counts", "turn_route_counts", "turn_outcome_counts", "process_exit_reason_counts"} {
		counts, ok := snapshot[field].(map[string]any)
		if !ok || len(counts) > 32 {
			return errors.New("Friday device snapshot contains invalid diagnostic counts")
		}
		for key, value := range counts {
			count, ok := value.(float64)
			if !ok || count < 0 || count > 1_000_000 || count != float64(int64(count)) ||
				!regexp.MustCompile("^[A-Z_]{1,40}$").MatchString(key) {
				return errors.New("Friday device snapshot contains an invalid diagnostic count")
			}
		}
	}
	events, ok := snapshot["recent_turn_events"].([]any)
	if !ok || len(events) > 100 {
		return errors.New("Friday device snapshot contains invalid lifecycle evidence")
	}
	for _, raw := range events {
		event, ok := raw.(map[string]any)
		if !ok || len(event) != 6 {
			return errors.New("Friday device snapshot contains an invalid lifecycle event")
		}
		for key := range event {
			if !map[string]bool{"at_epoch_ms": true, "exchange_id": true, "stage": true, "route": true, "outcome": true, "elapsed_ms": true}[key] {
				return errors.New("Friday device snapshot contains an unapproved lifecycle field")
			}
		}
		for _, key := range []string{"stage", "route", "outcome"} {
			value, ok := event[key].(string)
			if !ok || !regexp.MustCompile("^[A-Z_]{1,32}$").MatchString(value) {
				return errors.New("Friday device snapshot contains free-form lifecycle text")
			}
		}
		for _, key := range []string{"at_epoch_ms", "exchange_id"} {
			value, ok := event[key].(float64)
			if !ok || value < 0 || value != float64(int64(value)) {
				return errors.New("Friday device snapshot contains invalid lifecycle numbers")
			}
		}
		if elapsed := event["elapsed_ms"]; elapsed != nil {
			value, ok := elapsed.(float64)
			if !ok || value < 0 || value != float64(int64(value)) {
				return errors.New("Friday device snapshot contains invalid lifecycle duration")
			}
		}
	}
	for _, field := range []string{"captured_at_epoch_ms", "device_capture_at_epoch_ms"} {
		value, ok := snapshot[field].(float64)
		if !ok || value <= 0 || value > float64(now.UnixMilli()+30_000) ||
			now.UnixMilli()-int64(value) > 5*60_000 {
			return errors.New("Friday device snapshot timestamp is invalid or stale")
		}
	}
	return nil
}


func validSnapshotInteger(value any, minimum, maximum float64) bool {
	number, ok := value.(float64)
	return ok && number >= minimum && number <= maximum && number == float64(int64(number))
}

func validateModelImportSnapshot(value any) error {
	model, ok := value.(map[string]any)
	if !ok || len(model) != 6 {
		return errors.New("Friday model-import snapshot has an invalid shape")
	}
	for field := range model {
		if !map[string]bool{"phase": true, "model_id": true, "bytes_processed": true, "expected_bytes": true, "active": true, "error_present": true}[field] {
			return errors.New("Friday model-import snapshot contains an unapproved field")
		}
	}
	phases := map[string]bool{"IDLE": true, "OPENING_SOURCE": true, "COPYING": true, "VERIFYING": true, "PROMOTING": true, "COMPLETE": true, "FAILED": true, "CANCELLED": true}
	phase, ok := model["phase"].(string)
	if !ok || !phases[phase] {
		return errors.New("Friday model-import snapshot contains an invalid phase")
	}
	if id := model["model_id"]; id != nil {
		value, ok := id.(string)
		if !ok || !regexp.MustCompile("^[a-z0-9._-]{1,64}$").MatchString(value) {
			return errors.New("Friday model-import snapshot contains an invalid model identifier")
		}
	}
	if !validSnapshotInteger(model["bytes_processed"], 0, 9e15) {
		return errors.New("Friday model-import snapshot contains invalid progress")
	}
	if expected := model["expected_bytes"]; expected != nil && !validSnapshotInteger(expected, 1, 9e15) {
		return errors.New("Friday model-import snapshot contains invalid expected bytes")
	}
	active, ok := model["active"].(bool)
	if !ok || active != map[string]bool{"OPENING_SOURCE": true, "COPYING": true, "VERIFYING": true, "PROMOTING": true}[phase] {
		return errors.New("Friday model-import snapshot has inconsistent activity state")
	}
	if _, ok := model["error_present"].(bool); !ok {
		return errors.New("Friday model-import snapshot has an invalid error flag")
	}
	return nil
}

func validateLiveCapabilityInventory(value any, sourceRevision string) error {
	inventory, ok := value.(map[string]any)
	if !ok || len(inventory) != 9 {
		return errors.New("Friday live capability inventory has an invalid shape")
	}
	for field := range inventory {
		if !map[string]bool{"schema": true, "captured_at_epoch_ms": true, "source_revision": true, "engine_state": true, "registry_present": true, "build_attestation": true, "record_count": true, "records": true, "truth_policy": true}[field] {
			return errors.New("Friday live capability inventory contains an unapproved field")
		}
	}
	if inventory["schema"] != "friday-live-capability-inventory-v1" || inventory["source_revision"] != sourceRevision ||
		!validSnapshotInteger(inventory["captured_at_epoch_ms"], 1, 9e15) {
		return errors.New("Friday live capability inventory identity or timestamp is invalid")
	}
	engineState, ok := inventory["engine_state"].(string)
	if !ok || !map[string]bool{"NOT_STARTED": true, "WAKING": true, "READY": true, "FAILED_TO_WAKE": true, "UNKNOWN": true}[engineState] {
		return errors.New("Friday live capability inventory contains an invalid engine state")
	}
	if _, ok := inventory["registry_present"].(bool); !ok {
		return errors.New("Friday live capability inventory has an invalid registry flag")
	}
	attestation, ok := inventory["build_attestation"].(map[string]any)
	if !ok || len(attestation) != 7 {
		return errors.New("Friday build attestation has an invalid shape")
	}
	for field := range attestation {
		if !map[string]bool{"build_variant": true, "debuggable": true, "application_id": true, "source_revision": true, "evidence_source": true, "component_provenance_attested": true, "interpretation": true}[field] {
			return errors.New("Friday build attestation contains an unapproved field")
		}
	}
	variant, ok := attestation["build_variant"].(string)
	if !ok || !map[string]bool{"DEBUG": true, "RELEASE": true}[variant] {
		return errors.New("Friday build attestation has an invalid build variant")
	}
	if _, ok := attestation["debuggable"].(bool); !ok {
		return errors.New("Friday build attestation has an invalid debug flag")
	}
	applicationID, ok := attestation["application_id"].(string)
	if !ok || len(applicationID) == 0 || len(applicationID) > 128 || !regexp.MustCompile("^[A-Za-z0-9._]+$").MatchString(applicationID) {
		return errors.New("Friday build attestation has an invalid application identifier")
	}
	attestedRevision, ok := attestation["source_revision"].(string)
	if !ok || (attestedRevision != "unknown" && !revisionPattern.MatchString(attestedRevision)) {
		return errors.New("Friday build attestation has an invalid source revision")
	}
	if attestation["evidence_source"] != "ANDROID_GRADLE_BUILD_CONFIG" {
		return errors.New("Friday build attestation has an unrecognized evidence source")
	}
	if _, ok := attestation["component_provenance_attested"].(bool); !ok {
		return errors.New("Friday build attestation has an invalid provenance flag")
	}
	if attestation["interpretation"] != "Build identity only; does not prove individual component provenance or workflow correctness" {
		return errors.New("Friday build attestation has an invalid interpretation")
	}
	if !validSnapshotInteger(inventory["record_count"], 0, 200) {
		return errors.New("Friday capability inventory has an invalid record count")
	}
	records, ok := inventory["records"].([]any)
	if !ok || len(records) > 200 || int(inventory["record_count"].(float64)) != len(records) {
		return errors.New("Friday capability inventory records do not match their count")
	}
	for _, raw := range records {
		record, ok := raw.(map[string]any)
		if !ok || len(record) != 11 {
			return errors.New("Friday capability inventory contains an invalid record")
		}
		for field := range record {
			if !map[string]bool{"id": true, "implementation": true, "wiring": true, "runtime": true, "provenance": true, "verification": true, "offline": true, "lifecycle": true, "dependency_count": true, "missing_dependency_count": true, "operation_count": true}[field] {
				return errors.New("Friday capability record contains an unapproved field")
			}
		}
		id, ok := record["id"].(string)
		if !ok || !regexp.MustCompile("^[A-Za-z0-9._:-]{1,96}$").MatchString(id) {
			return errors.New("Friday capability record has an invalid identifier")
		}
		enumFields := map[string]map[string]bool{
			"implementation": {"PRESENT": true, "ABSENT": true, "UNKNOWN": true},
			"wiring": {"CONNECTED": true, "PARTIAL": true, "DISCONNECTED": true, "UNKNOWN": true},
			"runtime": {"ACTIVE": true, "IDLE": true, "DEGRADED": true, "FAILED": true, "NOT_OBSERVED": true},
			"provenance": {"PRODUCTION": true, "FALLBACK": true, "MOCK": true, "FAKE": true, "DEMO": true, "TEST_ONLY": true, "UNKNOWN": true},
			"verification": {"VERIFIED": true, "PARTIALLY_VERIFIED": true, "FAILED": true, "NOT_TESTED": true, "STALE": true},
			"offline": {"OFFLINE_VERIFIED": true, "NETWORK_REQUIRED": true, "OFFLINE_UNTESTED": true, "UNKNOWN": true},
		}
		for field, allowed := range enumFields {
			value, ok := record[field].(string)
			if !ok || !allowed[value] {
				return errors.New("Friday capability record contains an invalid " + field)
			}
		}
		lifecycle, ok := record["lifecycle"].(string)
		if !ok || !regexp.MustCompile("^[A-Z_]{1,32}$").MatchString(lifecycle) {
			return errors.New("Friday capability record contains invalid lifecycle evidence")
		}
		dependencies := record["dependency_count"]
		missing := record["missing_dependency_count"]
		operations := record["operation_count"]
		if !validSnapshotInteger(dependencies, 0, 10_000) || !validSnapshotInteger(missing, 0, 10_000) ||
			!validSnapshotInteger(operations, 0, 10_000) || missing.(float64) > dependencies.(float64) {
			return errors.New("Friday capability record contains invalid bounded counts")
		}
	}
	truthPolicy, ok := inventory["truth_policy"].(map[string]any)
	if !ok || len(truthPolicy) != 3 ||
		truthPolicy["missing_telemetry_means_failure"] != false ||
		truthPolicy["presence_means_workflow_verified"] != false ||
		truthPolicy["unknown_provenance_means_fake"] != false {
		return errors.New("Friday capability inventory violates its truth policy")
	}
	return nil
}

func validateManagedOperationSnapshot(value any) error {
	if value == nil {
		return nil
	}
	operation, ok := value.(map[string]any)
	if !ok || len(operation) != 8 {
		return errors.New("Friday managed-operation snapshot has an invalid shape")
	}
	for field := range operation {
		if !map[string]bool{"kind": true, "operation_id": true, "phase": true, "detail": true, "completed_units": true, "total_units": true, "error_code": true, "active": true}[field] {
			return errors.New("Friday managed-operation snapshot contains an unapproved field")
		}
	}
	if kind := operation["kind"]; kind != nil {
		value, ok := kind.(string)
		if !ok || !regexp.MustCompile("^[a-z][a-z0-9._-]{1,63}$").MatchString(value) {
			return errors.New("Friday managed-operation snapshot has an invalid kind")
		}
	}
	if id := operation["operation_id"]; id != nil {
		value, ok := id.(string)
		if !ok || !regexp.MustCompile("^[A-Za-z0-9._:-]{1,96}$").MatchString(value) {
			return errors.New("Friday managed-operation snapshot has an invalid identifier")
		}
	}
	phase, ok := operation["phase"].(string)
	if !ok || !map[string]bool{"IDLE": true, "STARTING": true, "RUNNING": true, "VERIFYING": true, "COMMITTING": true, "SUCCEEDED": true, "FAILED": true, "CANCELLED": true}[phase] {
		return errors.New("Friday managed-operation snapshot has an invalid phase")
	}
	if detail := operation["detail"]; detail != nil {
		value, ok := detail.(string)
		if !ok || !regexp.MustCompile("^[A-Z][A-Z0-9_]{0,47}$").MatchString(value) {
			return errors.New("Friday managed-operation snapshot has invalid detail")
		}
	}
	if !validSnapshotInteger(operation["completed_units"], 0, 9e15) {
		return errors.New("Friday managed-operation snapshot has invalid progress")
	}
	completed := operation["completed_units"].(float64)
	if total := operation["total_units"]; total != nil && (!validSnapshotInteger(total, completed, 9e15)) {
		return errors.New("Friday managed-operation snapshot has invalid total units")
	}
	if code := operation["error_code"]; code != nil {
		value, ok := code.(string)
		if !ok || !regexp.MustCompile("^[A-Za-z0-9_]{1,64}$").MatchString(value) {
			return errors.New("Friday managed-operation snapshot has an invalid error code")
		}
	}
	active, ok := operation["active"].(bool)
	if !ok || active != map[string]bool{"STARTING": true, "RUNNING": true, "VERIFYING": true, "COMMITTING": true}[phase] {
		return errors.New("Friday managed-operation snapshot has inconsistent activity state")
	}
	return nil
}

func setFailure(err error, apiKey string) {
	message := strings.ReplaceAll(err.Error(), apiKey, "[redacted]")
	stateMu.Lock()
	lastError = message
	stateMu.Unlock()
	atomic.StoreInt32(&tunnelState, -1)
}

func main() {}
