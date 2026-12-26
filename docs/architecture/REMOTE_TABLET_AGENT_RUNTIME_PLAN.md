# Friday remote tablet agent — accuracy, capability and token-efficiency plan

**Status:** implementation integrated in PR #597; physical Galaxy Tab A7 acceptance remains pending  
**Implementation branch:** `integrate/galaxy-tab-secure-control-mainline-2026-12-26` (PR #597)  
**Parent:** PR #564 (`feat/remote-tablet-adb-20261223`)  
**Date:** 2026-12-24  
**Product boundary:** Claude is the reasoning authority; Friday is the secure, deterministic execution and perception layer; the Galaxy Tab A7 is the controlled device. No second agent identity or mandatory on-device LLM is introduced.

## 1. Outcome and definition of done

Claude can delegate a multi-step website or Android workflow to Friday in one bounded request. Friday can securely connect to the owner's paired tablet, inspect the real UI, select controls semantically, execute a batch, verify postconditions, recover safely from ambiguous outcomes, and return a compact evidence-backed receipt. Claude receives full screenshots or verbose trees only when needed.

This is not done until all of the following are demonstrated on the actual Galaxy Tab A7:
1. TLS certificate pinning occurs inside the TLS trust decision, before ADB authentication or commands.
2. Pairing enrolls the tablet's TLS identity only after the owner confirms it; reconnect never silently learns a new pin.
3. A real UI hierarchy and screenshot can be captured, bounded, correlated to one observation ID, and redacted before export.
4. Claude can submit a typed multi-step batch; Friday executes it sequentially and stops at the first failure.
5. Semantic selectors resolve uniquely against a fresh observation; ambiguous, stale, disabled, password and out-of-bounds targets fail closed.
6. Mutating actions force a fresh observation and independently verified postcondition.
7. Unknown outcomes of non-idempotent actions are reconciled, never blindly replayed.
8. Compact/delta UI context measurably reduces transmitted characters/tokens without reducing task success.
9. Website workflow uses DOM/accessible semantics where legitimately available, with screenshot fallback for canvas/custom UI; it does not bypass login, site protections or access policy.
10. AndroidWorld-inspired reproducible tasks and real-device journeys report success, false-success, wrong-target, recovery, latency, token, memory and battery metrics.
11. CI builds an installable APK with recorded versionCode and source revision; physical device acceptance is separately recorded.

## 2. Research and donor-project review

Research was performed against public GitHub repositories on 2026-12-24. Friday adopts general design ideas independently; do not copy code unless the exact license and dependency obligations are approved.

| Project | Useful ideas | Limitations / license decision |
|---|---|---|
| [pluginslab/android-agent-bridge](https://github.com/pluginslab/android-agent-bridge) | On-device AccessibilityService, batch scripts, predicate waits, traces, WebView DOM and console inspection | MIT. Its LAN HTTP/SSE bearer-token deployment is not Friday's transport design. Screenshots need user MediaProjection consent. WebView browser state is not Chrome's existing session. Study batch semantics; do not import a second device server. |
| [khimaros/mimic](https://github.com/khimaros/mimic) | On-device actionable-tree filtering, compact TSV/JSON, exact selectors, client-scoped tokens, revocation and permission gates | GPL-3.0; no code copy without a deliberate licensing decision. It runs a tablet-side service, which conflicts with Friday's no-helper-app requirement for this tablet. Independently implement the compact representation and least-privilege controls on the Friday host. |
| [NeoAgentman/mobile-use-mcp](https://github.com/NeoAgentman/mobile-use-mcp) | ADB + UIAutomator, compact/paginated hierarchy, screenshot fallback, explicit disconnected/ambiguous states, snapshot IDs | Apache-2.0 with NOTICE; Python host stack, no LLM. Useful protocol/test reference, not a runtime dependency. |
| [kelvincushman/adb-agent-bridge](https://github.com/kelvincushman/adb-agent-bridge) | Semantic selectors first, set-of-marks/grid visual fallback, prefetch UI dump, batch typing via IME, latency measurement | Apache-2.0. Optional ADBKeyboard and optional uiautomator-server instrumentation create target-device changes and trust assumptions; don't make them mandatory. Benchmark plain ADB first. |
| [holocode-ai/android-action-mcp](https://github.com/holocode-ai/android-action-mcp) | Broad typed ADB tool surface, structured snapshot/screenshot and MCP patterns | License and dependency chain not confirmed in this review; do not copy or depend on it until audited. |
| [The-Wordlab/Android-UI-Analyser](https://github.com/The-Wordlab/Android-UI-Analyser) | Stable semantic IDs, accessibility/DOM first, OCR fallback, action + verification | MIT per repository listing. Study stable selector/verification contract; don't import its cross-platform stack. |
| [microsoft/OmniParser](https://github.com/microsoft/OmniParser) | Visual UI grounding for inaccessible/custom-rendered surfaces | Repository and model/component licensing must be checked separately; visual stack is heavy and should be optional, not the default path. |
| [google-research/android_world](https://github.com/google-research/android_world) | Reproducible Android task benchmark, randomized app states and measured task success | Research benchmark harness, not a production runtime. Port a small deterministic acceptance subset and supplement with physical Tab A7 tests. |
| [mobile-parser](https://pypi.org/project/mobile-parser/) | Screenshot-based detection fallback | Documented first-use downloads total multiple gigabytes; rejected for Friday's size/on-device/zero-budget constraints. |

### Evidence-based design decisions

- Semantic UI hierarchy is the default. Screenshots are fallback and visual verification, not the default input for every tap.
- Never use a fuzzy first-match selector. Exact selector must resolve to exactly one enabled non-password node.
- Node IDs are scoped to one observation only. A mutation invalidates them.
- Return only actionable controls by default; provide query/pagination and full-tree inspection only on request.
- Cache compact rows by semantic identity and send deltas, but refresh after every state-changing action. Never reuse a stale coordinate because a diff looked small.
- Batch actions locally. Claude reasons about intent and recovery, not every tap.
- Use explicit per-step and global deadlines. Stop on first failure. Do not blindly retry mutations.
- Browser DOM inspection is permitted only for browser surfaces Friday is authorized to inspect; no cookie extraction/injection, credential scraping, protection bypass, or silent session transfer.
- Keep the existing Friday task inbox, capsule compiler, approval boundary, task assessor and planner. Extend them; do not create a parallel brain or executor.

## 3. Architecture

```
Claude (goal, constraints, acceptance criteria)
   |
   | one bounded typed task / batch
   v
Friday task broker + approval policy
   |
   +-- Task capsule compiler (minimum relevant context)
   +-- Device/session identity + pinning gate
   +-- Observation adapter
   |      +-- UIAutomator XML parser
   |      +-- password/private-node redaction
   |      +-- compact actionable view + deltas
   |      +-- screenshot fallback
   +-- Semantic target resolver (unique + fresh observation)
   +-- Bounded batch executor
   |      +-- typed fixed actions only
   |      +-- preconditions / deadlines
   |      +-- observe after mutation
   |      +-- postcondition verifier
   |      +-- stop/reconcile, no blind replay
   +-- Evidence-backed task assessor + durable inbox receipt
   |
   v
Pinned ADB TLS transport -> Galaxy Tab A7
```

### Observation contract

Every observation carries a unique ID, elapsed capture time, display dimensions, bounded nodes and optional screenshot artifact reference. Each node preserves resource ID, class, text, content description, bounds, click/edit/password/enabled flags. Password text and description are removed before any serialization. Out-of-bounds or malformed nodes are discarded or cause the observation to fail. A target derived from an observation must carry that observation ID.

### Compact context contract

Default Claude context contains: device/app identity, observation ID and age, actionable controls only, compact labels/resource IDs/bounds and explicit truncation. Full hierarchy and image payloads are opt-in. Stable resource ID is preferred for delta identity; otherwise use class + exact label + bounds. Delta cache is invalidated on navigation, app switch, orientation/size change, transport reconnect, parser error or unknown action outcome.

### Batch contract

Maximum 32 steps inherited from `RemoteTabletActionPolicy`. Each action has a typed allowlisted kind; no raw shell or arbitrary code. The batch is sequential and globally time-bounded. Each step yields command result and independently verified postcondition evidence. Stop on first failed precondition, action, deadline or postcondition. Mutations force a fresh observation. Unknown outcome for non-idempotent actions means reconcile, never retry. Sensitive actions require owner approval outside the model-generated batch.

### Website workflow contract

Use DOM/accessibility semantics where the controlled browser exposes them through a supported interface. Otherwise use Android UI hierarchy; screenshot/OCR/visual grounding is fallback. Chrome's existing browser session is not assumed inspectable from a WebView. Do not export cookies, credentials, private browser storage, or bypass site protections. The site and account's automation rules remain authoritative.

## 4. Token and latency budget strategy

Record before/after on the same tasks; don't claim savings from architecture alone.

- `ui_tree_full_chars`, `ui_compact_chars`, `ui_delta_chars`
- `screenshot_bytes`, `screenshots_per_task`
- `claude_round_trips_per_task`
- provider-reported input/output tokens when available (never estimate and label as measured)
- `ui_dump_ms`, `action_ms`, `task_duration_ms`
- `task_success`, `false_success`, `wrong_target`, `recovery_success`
- peak memory, battery delta, thermal state, data transferred

Optimization order: actionable filtering -> compact serialization -> query/pagination -> semantic selectors -> batch execution -> predicate waits -> observation delta -> overlap/prefetch only if concurrency semantics are proven. Screenshot compression and visual parsing come later because image payloads and local model weights can dominate cost.

## 5. Security and privacy invariants

- No ADB session until TLS pin is verified in the trust manager.
- Current `com.flyfishxu:kadb:1.3.0` source was found to use an all-accepting trust manager. I also fetched the upstream Kadb `main` source on 2026-12-24: its `SslUtils.createSslContext` still calls `getAllAcceptingTrustManager()`, whose `checkServerTrusted` is a no-op. Maven Central lists newer 2.1.x releases, but version upgrade alone is not evidence of pinning support. Existing `Kadb.create()` must not be used for production connections unchanged. A post-handshake hash check is not pinning.
- Pairing fingerprint must identify the tablet TLS peer, not Friday's own ADB host certificate. Existing `RemoteAndroidDeviceClient.pair()` currently returns Friday host fingerprint; this is not the required peer pin.
- No silent trust-on-first-use. Owner must confirm tablet identity during pairing; changed/missing pin fails closed and requires re-pair.
- Preserve SPAKE2 pairing and ADB auth. Do not downgrade or bypass.
- Never expose arbitrary shell, service strings, unrestricted package launches, arbitrary file paths or general code execution.
- Redact password nodes, private notifications, clipboard and sensitive app data by default.
- No target-side Friday agent/helper APK required for the baseline design.
- All network/device actions require explicit user initiation and respect Android permissions and remote app/site policies.

## 6. Implementation ledger

| ID | Work item | State | Evidence / next gate |
|---|---|---|---|
| RT-01 | Donor-project research and license triage | Done | This document; links and license caveats above |
| RT-02 | Bounded action vocabulary | Existing in parent PR | `RemoteTabletActionPolicy`; policy only |
| RT-03 | Unique semantic selector and stale-target rejection | Existing in parent PR | `RemoteTabletPerceptionPolicy`; policy only |
| RT-04 | Secure bounded UI hierarchy parser | Implemented in this branch | `RemoteUiHierarchyParser.kt`; JVM tests pending CI |
| RT-05 | Password redaction before serialization | Implemented in parser | Parser tests pending CI |
| RT-06 | Compact actionable controls | Implemented in this branch | `RemoteUiCompactView`; JVM tests pending CI |
| RT-07 | Observation delta cache | Implemented in this branch | `RemoteUiDeltaCache`; invalidation integration pending |
| RT-08 | Sequential batch coordinator | Implemented as transport-independent seam | `RemoteTabletBatchExecutor.kt`; no live transport adapter yet |
| RT-09 | Independent postcondition receipts | Coordinator contract implemented | Trusted evidence adapter still required |
| RT-10 | TLS peer pin inside Kadb handshake | Blocked | Upstream dependency has trust-all manager; replace/patch and test |
| RT-11 | Pairing UI and owner-confirmed tablet peer pin | Not implemented | Must not mistake host certificate fingerprint for peer fingerprint |
| RT-12 | Real ADB UIAutomator dump + parser integration | Not implemented | Requires pinned transport and fixed command adapter |
| RT-13 | Screenshot capture + correlated observation | Not implemented | Consent, transport, size and redaction policy |
| RT-14 | Typed tap/type/swipe/back adapters | Not implemented | Fixed primitives; no model-supplied shell |
| RT-15 | Website DOM adapter | Not implemented | Only authorized browser surface; no cookie extraction |
| RT-16 | AndroidWorld-derived tests | Not implemented | Reproducible subset + real Tab A7 acceptance |
| RT-17 | Token/latency/battery telemetry | Not implemented | Baseline then before/after comparison |
| RT-18 | Installable CI artifact + versionCode | Not verified | CI and physical-device acceptance required |

## 7. Execution order

1. Keep the parent PR's trust-all finding as a hard blocker; inspect Kadb source/API and implement an actual pin-aware TLS trust manager or select a reviewed transport.
2. Verify the parser and compact view with JVM tests and fuzz/adversarial XML cases.
3. Implement the observation adapter over pinned transport using only fixed ADB services; correlate hierarchy and screenshot IDs.
4. Implement typed action adapter and batch coordinator integration; verify each mutation.
5. Add reconciliation and durable task receipts.
6. Add browser DOM adapter only where supported and permitted.
7. Benchmark token/context/latency/task success, then optimize deltas and prefetch.
8. Run CI APK assembly and instrumentation, then physical Galaxy Tab A7 tests.
9. Update this plan and objective ledger after each measured gate. No merge or release based on compilation alone.

## 8. Explicit non-goals

- No second LLM or mandatory model on the tablet.
- No paid APIs, paid SDKs or cloud dependencies.
- No GPL code copied into Friday without an explicit licensing decision.
- No multi-agent orchestration that increases token use without measured benefit.
- No blind coordinate automation when semantic controls are available.
- No false claim that a model's "success" response proves a UI state changed.
- No claim of physical-device support until the actual Tab A7 is tested.


## 2026-12-24 CI failure and repair record

- Run [51537019378](https://github.com/mhw77655-hue/Friday/actions/runs/51537019378) failed; all six JVM shards and the APK/instrumentation build were blocked by the same Kotlin compile error.
- Exact compiler diagnostic: `RemoteTabletBatchExecutor.kt:56:42 Unresolved reference 'MAX_BATCH_DURATION_MS'`.
- Root cause confirmed by source inspection: the guard referenced `MAX_BATCH_DURATION_MS`, while the companion object declares `MAX_BATCH_DEADLINE_MS`. This was an identifier typo, not a TLS or Android runtime failure.
- Fixed in commit `eaea28c1a1463ceccb92876dfd9af957dfc28406` by using the declared constant. A fresh workflow run is required; the failed run remains failed and is not re-labelled.
- The earlier PR body statement that validation was pending is superseded by this recorded failure and repair. Physical-device validation remains not performed.


## 2026-12-24 follow-on hardening: compact output hard cap

- The first complete CI run for commit `5f62bbd` passed all six JVM shards, whole-repository source audit, embedded runtime preparation, debug APK assembly, disposable Android instrumentation and test APK packaging: [run 51547073085](https://github.com/mhw77655-hue/Friday/actions/runs/51547073085).
- A further code review found that the compact renderer bounded normal rows but appended the full `TRUNCATED\\n` marker even when fewer characters remained. This violated the advertised hard output budget for long observation IDs.
- Added regression test first in commit `52b25ab`; corrected the renderer in `1488f74` to append only the portion of the marker that fits the remaining budget.
- The regression's fresh CI must pass against the final code commit `1488f74` before this fix is considered verified.
- The current upstream `rhythmcache/adb-kt` source was fetched at commit `394dea235b4bfb2ebbfba5a821bbe4f6cd59e460`. Despite its transport KDoc claiming pinning, `TlsPacketTransport.connect` currently leaves `notifyServerCertificate` empty and explicitly accepts the self-signed server certificate. Do not integrate this source unchanged. It also exposes broad shell and raw service APIs; Friday would need a narrow allowlisted adapter even after the TLS trust decision is fixed.
- AOSP's Wireless Debugging architecture confirms the plaintext A_STLS upgrade followed by TLS and distinguishes the pairing service from the TLS connect service. Keep protocol framing faithful to AOSP; never substitute legacy plaintext TCP/5555.


## 2026-12-24 follow-on hardening: owner-approved app launches

- Review found a policy mismatch: the product contract said package launches must be owner-approved, but OPEN_APP validation checked only package-name syntax.
- Added a regression test first (commit `cdbb18d`) proving an otherwise well-formed but unapproved package was accepted by the old validator.
- Fixed in `e67e850`: `RemoteTabletActionPolicy.validate` now requires exact membership in an explicit owner-approved package set; default is empty (fail closed).
- `RemoteTabletBatchExecutor` snapshots the configured set at construction (`85d8b3f`) so a caller mutating its original collection cannot silently change the approval boundary.
- Added executor-level tests (`7365dbb`) for approved launch and default denial.
- The existing `OPEN_APP` happy-path test now explicitly supplies the owner allowlist.
- CI must validate the latest combined commits; no runtime UI for managing the owner allowlist exists yet, and no tablet launch has been executed.


## 2026-12-24 follow-on hardening: complete deadline and resize invalidation coverage

- Added a third deadline regression for a verifier that stalls after execution; commit `118736a` requires the batch to fail as deadline-exceeded, unverified and outcome-unknown. This complements existing blocked-action and blocked-observation tests.
- Review found the delta cache did not itself invalidate when display dimensions changed. Its documented caller contract required invalidation on rotation/resize, but the cache could report `unchanged=true` if a caller forgot.
- Added the resize regression first in `3973ea5`, corrected its parser reference in `ba7e90c`, and implemented automatic display-size invalidation in `d173f9f`. First observations and dimension changes now force a full actionable delta; explicit invalidate also clears the remembered display size.
- Latest source/test candidate is `d173f9f`. Its fresh CI run is not yet confirmed; do not mark this hardening verified until the final candidate's JVM, APK and instrumentation jobs pass.


## Production integration update — 2026-12-24

The perception/runtime branch is now stacked on the pinned Kadb transport branch. The integration merge commit includes both owner-only pairing/TLS pinning and the tablet perception/action policy. The existing production Live Control path remains `RemoteAdbClaudeOperations` → `RemoteAdbRuntime` → `RemoteAdbConnectionManager` → `RemoteAdbBatchExecutor` → `RemoteAdbKadbTransport`; the newer transport-independent `RemoteTabletBatchExecutor` remains a policy/test abstraction and is not the production executor. The real transport executor retains fresh SHA-256 hierarchy preconditions, postcondition checks, password protections, stop-on-first-failure and bounded action vocabulary.

The Claude response now projects the locally retained bounded hierarchy to actionable/scrollable controls only (`ui_tree_mode=actionable_compact`) instead of serializing every node and every nullable field. Password nodes are excluded. The output reports source-node and omitted-control counts so truncation is explicit. A JVM test compares full-hierarchy JSON against compact output on a 60-node fixture; this is a fixture-level payload test, not a measured provider-token benchmark. Physical Tab A7 latency and token savings remain unmeasured.
