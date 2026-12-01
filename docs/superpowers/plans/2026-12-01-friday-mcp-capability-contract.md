# Friday MCP Capability Contract Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Make Friday's existing MCP surface dynamically self-describing and ensure every typed invocation is bound to the exact capability manifest installed in the APK, without adding more top-level MCP tools.

**Architecture:** Keep the existing stable MCP tools. Upgrade `friday_capabilities` from a descriptive string map to a versioned machine-readable manifest containing operation IDs, argument schemas, risk/authorization metadata and deterministic schema self-test vectors. Bind typed commands to the manifest digest in both Go transport and Android command execution. Preserve the legacy `friday_submit_task` compatibility path by having the bridge attach its current manifest digest. The subsequent event-observation stream is a separate phase because it requires a durable Android event ledger and cursor semantics.

**Tech Stack:** Go tunnel bridge, Kotlin Android command dispatcher, JUnit, Go testing, GitHub Actions.

**Spec:** `.ralph/FRIDAY_DELIVERY_PLAN.md` Section 23 (merged to main in PR #263); companion engineering conversation log: https://app.notion.com/p/429133f3c0b581a2b50cffbc6757b425?pvs=204

## Global Constraints

- Keep the existing stable MCP tool count; capabilities are manifest entries, not newly registered MCP tools.
- No shell, arbitrary file access, arbitrary RPC, remote DEX/JAR/native code, permission grants or unrestricted Android control.
- Preserve exact source-revision binding, short command expiry, idempotency, closed argument allowlists, owner engineering-control authorization and audit.
- No capability is represented as available unless its implementation is present and its schema self-test is valid.
- Legacy `friday_submit_task` typed-command compatibility must continue to work.
- Android is authoritative for execution and revalidates the manifest digest; Go-side validation alone is insufficient.
- Keep both the canonical and APK-bundled delivery plans synchronized when the architecture is accepted.
- No APK installation or release claim until exact-head CI, signed release verification and physical-device checks are complete.

## Review Focus

- Stale remote manifest paired with a newer installed APK.
- Missing or malformed manifest digest and idempotency-key reuse with changed content.
- Unknown operation or unknown argument keys.
- A capability whose self-test vector is malformed or inconsistent with its declared schema.
- Legacy compatibility commands arriving without an explicit manifest digest.

---

### Task 1: Machine-readable capability manifest

**Files:**
- Modify: `mobile/tunnel-bridge/main.go`
- Test: `mobile/tunnel-bridge/main_test.go`

**Interfaces:**
- Produces: `buildCapabilityManifest(sourceRevision string) (map[string]any, string, error)`
- Produces: stable `capabilityManifestHash` and manifest schema `friday-capability-manifest-v1`.

- [ ] Add tests that require a versioned manifest, exact source revision, stable SHA-256, operation schemas, risk/authorization metadata and self-test vectors.
- [ ] Run the Go test target and observe the new tests fail for the missing manifest implementation.
- [ ] Implement the canonical manifest and return it from the existing `friday_capabilities` tool.
- [ ] Verify manifest hash stability and reject malformed source revisions.
- [ ] Run `go test ./...` in `mobile/tunnel-bridge`.

### Task 2: Manifest-bound typed invocation

**Files:**
- Modify: `mobile/tunnel-bridge/main.go`
- Modify: `mobile/tunnel-bridge/main_test.go`
- Modify: `mobile/app/src/main/java/ai/friday/assistant/tunnel/FridayEngineeringCommandBridge.kt`
- Test: `mobile/app/src/test/java/ai/friday/assistant/tunnel/FridayEngineeringCommandObjectiveStatusTest.kt`

**Interfaces:**
- Adds `manifest_hash` to the typed command input and persisted request.
- Android pins the same manifest hash and rejects mismatches before dispatch.
- Legacy `friday_submit_task` command mode is upgraded by the bridge with the current digest.

- [ ] Add Go tests for missing, stale and exact manifest hashes, including idempotency binding.
- [ ] Add Android tests proving the installed dispatcher rejects stale hashes and accepts the exact current hash.
- [ ] Run targeted tests and observe expected failures.
- [ ] Implement digest propagation and Android verification without weakening source, expiry, authorization or argument checks.
- [ ] Run the complete Go and Android JVM test suites plus Android debug build.

### Task 3: Exact-head integration and evidence

**Files:**
- Modify: `.ralph/FRIDAY_DELIVERY_PLAN.md`
- Modify: `mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md`

- [ ] Verify both plan copies remain byte-identical.
- [ ] Open/update the implementation PR and inspect every exact-head CI job.
- [ ] Perform a fresh code review of the complete branch.
- [ ] Record the release gate and remaining physical-phone checks without claiming them completed.

### Deferred follow-on (not part of this increment)

Implement the hash-chained event ledger and `observe(cursor)` semantics, then the semantic Android UI operator (`ui.snapshot`, `ui.act`, screenshot evidence and postcondition diffs). These are separate deliverables with their own probes and failure domains; this increment must not pretend they already exist.
