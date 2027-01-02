# Friday Coverage Ledger — 2027-01-02

Dedicated audit-branch record. This ledger is not a claim that every historical GitHub object or every physical-device state has been examined.

## Current repository snapshot

- Repository: `mhw77655-hue/Friday`
- Main HEAD: `e01c220d9fdc7c8dae8ea4fbb35a22d19ff8d41b`
- PR #709 merged at `ea045a5102dd1092af1c5023ec6eb224f5ef66e9`: phone OmniRoute supervised Android Node CLI.
- PR #716 merged at `eec5a7f31b7c4dd1433025cbe261bc2a5a5eab04`: companion-first delivery order, independent Builder contract, and updated llama.cpp task request.
- PR #714 open/draft: tablet OmniRoute connection settings, separate credential store and model listing; generation/provider routing and physical tablet acceptance remain incomplete.
- PR #717 and #719 closed/superseded during rebase/CI recovery.
- PR #718 merged at `e01c220d9fdc7c8dae8ea4fbb35a22d19ff8d41b`: generic GGUF memory preflight. Exact-head run `53273389124` passed all six JVM shards, source audit, debug APK and disposable Android emulator instrumentation.
- PR #720 open: exact-pinned llama.cpp b12971 native build foundation, based directly on latest main after #709/#716/#718. It does not reintroduce the obsolete Node JNI host. Exact-head CI run `53275117165` is now running; do not merge until it passes.
- PR #721 open: regression tests for the existing Builder reconciliation cadence (15 minutes with owner keep-alive, 360 minutes otherwise). Exact-head CI run `53275578164` is queued. This tests scheduling policy only, not 24/7 physical execution.
- Mainline build after PR #718 merge: run `53274859424`, in progress; the earlier #709-only mainline run `53274231339` was cancelled by a newer main push.

## Verified implementation evidence

### Phone OmniRoute — PR #709

Status: **merged; emulator-verified; physical phone acceptance not verified**.

- Exact-head CI run `53271892949`: six JVM shards passed, whole-repository source audit passed, runtime preparation passed, debug APK build passed, disposable Android emulator instrumentation passed, and verified debug APK packaging passed. Mainline signing was skipped on the PR run.
- Runtime artifact `18455237492` (363,703,429 bytes) was downloaded and inspected. It contains `libfridaynode.so` PIE launchers for ARM64 and x86_64, matching `libnode.so` and `libc++_shared.so`, and a `supervised-node-cli` manifest binding to loopback `127.0.0.1:20128`.
- ELF headers and `$ORIGIN` RUNPATH were inspected. The old `libfriday_omniroute_runtime.so` JNI host is absent from the new runtime artifact and the app build; an instrumentation assertion prevents its return.
- Debug APK artifact `18455353561` is debug-signed and cannot update an installed production-signed app in place. Do not hand it out as an update. Mainline signing/build must be checked after the merge.
- The runtime archive is still approximately 364 MB; the CLI repair did not solve the package-size problem.
- This is a minimal Friday-owned private terminal environment and supervised Node CLI, not a full Termux distribution. ACP/sidecars and other unsupported subprocess integrations are not thereby accepted.

### Plan and Builder direction — PR #716

Status: **merged**.

- Canonical `.ralph/FRIDAY_DELIVERY_PLAN.md` and APK-bundled copy were verified byte-for-byte identical before merge.
- The plan now prioritizes offline talk, memory, offline voice, persistent individuality, phone actions, opt-in initiative, then device/Builder growth.
- Phone OmniRoute and tablet OmniRoute are explicitly distinct device-local runtimes, with separate credentials, models/providers, quotas and lifecycle.
- The Builder contract is independent of Friday's local brain. The intended production path is app-owned `ObjectiveExecutionWorker` / `BuilderCloudTaskWorker`, not the disabled legacy `.github/workflows/opencode-builder.yml`.
- Source inspection shows `FridayApplication.onCreate` enqueues `ObjectiveExecutionWorker`; it schedules unique periodic work at 15 minutes when owner keep-alive is enabled, otherwise six hours, with a `CONNECTED` network constraint. PR #721 adds tests for the cadence. WorkManager is best-effort and network-constrained; this is not proof of 24/7 physical execution.
- The updated `builder-requests/model-runtime-independent-llamacpp-001.json` pins llama.cpp b12971 to commit `b9fcf77a499205b15bed35b7b2f3495571bca8cf`, records PR #717/#718 as foundation slices, and keeps the original two-family offline reply acceptance unchanged.

### Local model system

Status: **not production-fixed; source/CI foundations only**.

- Main's production `InferenceService` still selects the existing ASM backend. No real GGUF model response has been accepted in the installed app.
- The concrete blocker is explicit in `InferenceService.kt`: its `backend` field and `requireBackend()` are typed as `NanoAwareAarch64AsmBackend`, and `onCreate` constructs that concrete class. The generic `ModelBackend` interface exists but is not the production service's authority. This is the seam that must become a model-path/format-driven backend router; changing JNI alone cannot make model switching work.
- The unconnected `InAppLlamaModelBackend` is not safe to wire unchanged: it hard-codes `friday-reasoning:latest` / `friday-resident:latest` candidate ladders from `OfflineModelCatalog` (Spark/Qwen/MiniCPM/LFM) and delegates to `LocalInferenceEngine`, whose old custom JNI surface is not built. The new backend must use the owner-selected GGUF path and metadata/template negotiation.
- PR #717 previously passed six JVM shards, source audit, Android debug assembly and emulator instrumentation. That test only loaded the pinned llama.cpp JNI library and checked its source revision/system info; it did not load GGUF weights or generate tokens.
- PR #717 was rebased after #709 to avoid restoring the obsolete Node JNI target. Its new head requires fresh exact-head CI.
- PR #718 separates llama.cpp memory preflight from the ASM-specific Q8_0 row-conversion estimator. It charges the entire GGUF file as potentially resident when tensor types are unknown, gives no mmap/file-backed credit, preserves the Qwen3 estimate, and fails closed for unsupported KV-cache geometry.
- PR #718's first CI failures were diagnosed and repaired: wrong Kotlin `when` dispatch; legacy ASM row-width assumptions being applied to llama.cpp; and Qwen3's existing estimator accidentally requiring an additional metadata key. Exact-head run `53273389124` passed all six JVM shards, source audit, debug APK and emulator instrumentation; PR #718 is merged.
- Still required: production `ModelBackend` integration inside the existing isolated `:inference` service and single `ModelManager`; model-specific template validation; streaming and cancellation; transactional unload/reload; memory admission via `inspectForLlamaCpp`; model-neutral model selection; and real GGUF load/generation tests across two different architecture families.

## Connected systems and physical acceptance

- Friday Live Control / bridge health returned HTTP 404 during this continuation. The phone tunnel is unavailable; current phone telemetry, installed version, model runtime state, live Builder heartbeat and physical task execution are **not examined**.
- No physical phone installation or acceptance is claimed for PR #709, #717 or #718.
- Tablet physical pairing, tablet OmniRoute server health, tablet model listing on the actual device and tablet generation are **not examined**. PR #714 is a source-level connection/settings foundation only.
- Railway Live Control had previously been observed offline/failed; current recovery was not established in this continuation.
- Supabase health and Notion source records were part of the earlier baseline; current live state was not refreshed here.

## Inventory coverage baseline (2027-01-01; not refreshed after the two merges)

Previously enumerated:
- 2,037 repository paths.
- 51 plan/spec/vision/roadmap candidates.
- 23 GitHub Actions workflows.
- 708 branches.
- 45 open PRs, 579 closed PRs.
- 64 open issues, 12 closed issues.
- 89 releases.
- 14,829 Actions runs and 12,696 artifacts.

These are historical baseline counts, not current counts. They do not mean every item was read or examined.

## Coverage status

| Area | Found | Examined in this continuation | Not examined / remaining |
|---|---|---|---|
| Canonical plan and APK copy | Yes | Yes; exact equality verified and companion-first update merged | Other historical plan conflicts not re-audited in this continuation |
| Builder task request | Yes | Yes; pinned upstream and slices recorded | Actual task execution on phone |
| Phone OmniRoute runtime | Yes | Yes; source, artifact, ELF, emulator CI | Physical phone process/health/child-process acceptance |
| Tablet OmniRoute | Yes | Partial; PR #714 source and UI contract | Physical tablet, model inference, provider routing |
| Local inference | Yes | Partial; production path, JNI foundation, GGUF memory preflight | Real model load, generation, two-family proof, airplane-mode acceptance |
| Builder autonomy | Yes | Source path, scheduler and worker inspected | Live 24/7 phone execution, provider authorization and durable repair cycle |
| CI | Yes | Relevant exact-head runs for PRs #709/#716/#717/#718 inspected | All historical runs, every artifact, all workflows |
| Branches/PRs/issues/comments | Yes (baseline counts) | Current PRs #709/#714/#716/#717/#718 inspected | Every branch diff, every closed PR thread/comment, every issue thread |
| Releases and artifacts | Yes (baseline counts) | Relevant runtime/debug artifacts downloaded and inspected | All 12,696 historical artifacts and all releases |
| Connected systems | Yes | Live Control 404 observed | Current phone telemetry, full Railway recovery, current Notion/Supabase state |
| Historical donor repositories | Yes (prior audit) | Not revisited | Every donor file and historical commit |

## Next execution order

1. Finish mainline build run `53274231339` for PR #709 merge and obtain a production-signed, installable update if signing is configured. Do not present the debug-signed artifact as an in-place update.
2. Finish exact-head CI run `53275117165` for PR #720's llama.cpp native build foundation; do not merge without it.
3. Implement the production llama.cpp backend through the existing backend/model-manager authorities, using the now-merged `inspectForLlamaCpp` admission path. Do not stop at a native library smoke test.
4. Produce a phone-installable build and prove two materially different GGUF architecture families reply in airplane mode.
5. Resume tablet generation/provider routing only as a separate device-local OmniRoute task; do not merge it with the phone runtime or local conversational brain.
6. Prove the app-owned Builder's durable task lifecycle on a physical phone. Until the bridge is restored and a real repair cycle is observed, 24/7 remains unaccepted.

PR #523 remains untouched while its Q8_0 memory accounting undercounts.
