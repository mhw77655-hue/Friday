# NOCA-derived task execution integration

Date: 2026-12-24
Status: source-level prototype only. CI passed on an earlier head, but production reachability, capability opt-in and trusted verifier registration are not demonstrated. Not complete or accepted.

## Scope

Friday adapts selected ideas from NVIDIA Open Computer Agent (NOCA), not its deployment stack. NOCA is a research-oriented computer-use agent with typed planning, per-step execution, independent assessment, persistent SQLite task state and recorded outcomes. Its agent has no bundled model weights and normally relies on a model endpoint. Friday must not inherit OpenShell, Docker, a mandatory cloud model endpoint, or a second agent identity.

NOCA's repository identifies NVIDIA-authored agent code as Apache-2.0 with separate third-party dependency terms. This increment independently implements the contracts below; it does not copy NOCA source. Any future source port must retain the applicable LICENSE/NOTICE and audit dependency licenses.

## Friday components to reuse

| NOCA pattern | Existing Friday authority | Decision |
|---|---|---|
| Typed dependency plans | `cognitive/planning/GoalPlanner` and plan graph | Reuse; do not add another planner |
| Task lifecycle and durable task journal | `LocalTaskInbox` | Reuse existing JSONL inbox and restart recovery |
| Existing task/action boundaries | `approval/TaskExecutor` and cognitive `CapabilityExecutor` | Identify the actual shipped production entry point and reuse it; do not add a parallel executor |
| Permission and approval policy | Friday approval / write-path policy | Preserve; model output never grants authority |
| Model resource budgets | NAE / resource governor / adaptive model fabric | Reuse existing resource admission |
| Failure recovery | LocalTaskInbox interrupted-task recovery and GoalPlanner replanning | Reuse; keep bounded recovery and last-known-good work |

## Implemented in this increment

### Evidence-backed completion

Added `TaskOutcomeAssessor` and invoked it from `TaskExecutor.runTask`. This is source-level wiring inside that class, not proof that the shipped app constructs or calls this path.

A capability opts in by returning:
- `acceptance_requirements`: non-empty list of unique requirement IDs, descriptions and allowed evidence kinds.
- `evidence`: evidence records linked to requirement IDs.

A requirement is satisfied only when evidence is:
- linked to that exact requirement;
- of an explicitly accepted kind;
- marked verified;
- produced by an allowlisted Friday verifier identity;
- sourced and referenced;
- timestamped within the task execution window; and
- accepted by a trusted app-side verification callback.

The callback is deliberately separate from the capability/model result. Setting `verified=true` or copying a verifier name into model-generated JSON is not sufficient. If an opted-in task has no registered trusted verifier, it fails closed. A passing assessment is attached to the completed inbox result. Missing, malformed, stale, untrusted or mismatched evidence prevents completion. Failed assessment details are now persisted in the failed inbox result alongside the error reason, including nested maps/lists restored after JSONL restart; regression tests cover this path.

Legacy capabilities without `acceptance_requirements` retain their previous result contract.

### Ambiguous action retry policy

Added `TaskRetryPolicy` as a deterministic policy primitive for capability adapters. It distinguishes observation, idempotent and non-idempotent effects; definitely-not-applied, definitely-applied and unknown outcomes; transient versus permanent failures; and a bounded attempt count.

- Unknown outcome for a non-idempotent action returns RECONCILE, never RETRY.
- Definitely-applied returns VERIFY_POSTCONDITION, never RETRY.
- Transient idempotent/observation failures may retry only within the attempt budget.
- Permanent failures and exhausted budgets stop.

This policy is not yet wired into the remote ADB transport; that transport must call it before retrying any gesture or text action. It is deliberately not allowed to infer action effect from arbitrary model text.

### Tests

The JVM test suite covers:
- complete multi-requirement evidence;
- missing evidence;
- stale evidence;
- untrusted verifier identity;
- wrong evidence kind;
- malformed opt-in contract;
- legacy compatibility; and
- duplicate requirement IDs;
- failed assessment details persisted and restored after inbox restart;
- unknown non-idempotent outcomes;
- already-applied actions;
- transient idempotent retries;
- permanent failures; and
- exhausted retry budgets.

## Production reachability audit — 2026-12-24

The current PR changes only `TaskExecutor`, adds `TaskOutcomeAssessor`/`TaskRetryPolicy`, adds tests and writes this design note. It does not change a capability adapter to emit `acceptance_requirements` or evidence. Therefore no existing capability opts into the new assessor in this PR.

`TaskExecutor.verifyTaskEvidence` is declared but no trusted app-side verifier registration is included; its fallback is deliberately `{ false }`. Any future opted-in task will fail closed until a verifier is wired.

Inspected production entry candidates (`FridayApplication`, `MainActivity`, `FridayRuntimeService`, `ChatGPTTaskWorker`, `TaskInboxScreen`) do not establish a call to `TaskExecutor.runTask`. This is not proof that no call exists anywhere in the repository; it means the shipped production path has not been demonstrated. The cognitive `CapabilityExecutor` is another existing execution abstraction and must be reconciled before this work is accepted.

Do not describe this increment as active autonomous task completion. Before acceptance:
1. Trace and document the actual production task execution call graph from the app entry point.
2. Select and extend that existing authority; do not introduce a parallel executor.
3. Register one trusted app-side evidence verifier and opt in one real capability.
4. Prove the owner-facing task UI and diagnostic surfaces expose the persisted assessment without allowing model output to self-certify.
5. Prove pass, fail, restart and retry behavior through the real app entry point.

## Explicitly not claimed

- No live tablet action transport is added by this increment.
- No certificate pinning is added by this increment.
- No screenshot/UI hierarchy evidence adapter is registered yet.
- No task is considered physically verified merely because a model or dispatcher returns success.
- No change to native inference backend selection or streaming/embedding contracts.
- No physical Galaxy Tab A7 test has been run.

The separate remote-tablet workstream now has source-level certificate pin verification inside the TLS trust manager and successful CI on PR #563/#568; physical Tab A7 pairing, certificate-mismatch rejection, screenshot/hierarchy fidelity and real gesture acceptance remain unverified.

## Next integration gates

1. Add trusted evidence adapters for actual device snapshots, UI hierarchy, screenshot artifacts, HTTP checks and file digests. Each adapter must independently resolve its artifact reference and verify freshness.
2. Add typed action effect metadata (read-only, idempotent, non-idempotent) and reconcile unknown outcomes before any retry. Never blindly replay tap/type/send/delete actions.
3. Wire screenshot and UI hierarchy acquisition as one bounded observation with shared observation identity and dimensions.
4. Implement certificate pinning in the TLS trust decision, not after connection establishment.
5. Run unit tests, Android instrumentation, CI APK assembly and physical-device tests before advertising tablet control.

## Design invariant

The task orchestrator may decide task state; models may propose plans and report observations, but they cannot mark a task complete, self-certify evidence, or authorize actions. Completion is a verdict derived from trusted evidence and explicit acceptance requirements.


## 2026-12-24 Android packaging regression

The PR #567 CI run 51534587041 reached `:mobile:app:mergeDebugJavaResource` and failed because four dependencies contributed the same multi-release metadata path `META-INF/versions/9/OSGI-INF/MANIFEST.MF`: jspecify 1.0.0 and Bouncy Castle bcpkix/bcutil/bcprov 1.82. This is duplicate OSGi manifest metadata, not a runtime resource used by Friday.

The candidate now excludes only `META-INF/versions/**/OSGI-INF/MANIFEST.MF` in Android resource packaging. No dependency is removed and no application runtime behavior is changed by this exclusion. The next CI run must confirm APK assembly and instrumentation; this fix is not considered verified until that run completes.
