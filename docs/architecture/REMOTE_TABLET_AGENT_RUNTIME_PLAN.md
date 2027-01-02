# Friday remote tablet agent — accuracy, capability and token-efficiency plan

**Status:** ADB transport and owner pairing are on main; PR #701 adds the typed production CapabilityFabric adapter; physical Galaxy Tab A7 acceptance remains pending.  
**Current implementation branch:** `fix/tablet-capability-fabric-20270101` (PR #701)  
**Transport baseline:** main commit `db133f600ff80a4d539409d7423698fe7d66eaae`; prior base work in PR #597.  
**Date:** 2027-01-01  
**Product boundary:** Friday remains the local identity, capability and execution authority; an external model may propose bounded tasks, while Friday enforces owner approval, typed actions and evidence. The Galaxy Tab A7 is the controlled device. No second agent identity or mandatory on-device LLM is introduced.

## 2027-01-01 owner correction — independent tablet OmniRoute instance

The owner explicitly clarified that the phone's OmniRoute and the tablet's OmniRoute are separate runtimes and each powers different workflows. This supersedes the old interpretation that tablet workflows must use the phone's OmniRoute or that no tablet-local OmniRoute gateway may exist.

- The phone's embedded OmniRoute remains phone-owned and serves phone-specific Builder/engineering/research work.
- The Galaxy Tab A7 may run its own separate OmniRoute server/runtime for tablet-specific workflows. Its Node environment, data directory, API key, provider configuration, quota and lifecycle remain on the tablet.
- This is a separate machine-side gateway, not a second Friday cognitive brain or mandatory local model on the tablet. Friday's identity, memory, conversation and local model lifecycle remain phone-owned.
- The phone must reach the tablet instance only through an owner-approved ADB TCP forward bound to 127.0.0.1 on the phone. The remote service port is configurable; 20128 is only the default candidate until verified on the physical tablet.
- Store the tablet API key under a distinct Android Keystore alias/preferences namespace. Never reuse the phone key, persist an ephemeral forwarded port, pool quotas or silently fall back to the other device's OmniRoute.
- The current AOSP ADB security limitation remains: PAKE enrolls Friday's host key on the tablet but does not cryptographically authenticate the tablet's server certificate to Friday. Use only a trusted private LAN with the tablet physically present.

**Status:** accepted architecture decision; draft PR #714 adds loopback forwarding, a separate credential store and a settings UI for the tablet-only API key/port plus authenticated /v1/models verification. It does not send a generation request or register a tablet provider/task route. Exact-head CI and physical Tab A7 acceptance remain pending; the tablet's installed OmniRoute process, actual port and authenticated inference are not physically verified.

## 0. 2027-01-01 transport decision correction — supersedes the old TLS-pin requirement

The original design below required pinning the tablet's ADB server certificate. Live source and the current owner-facing security documentation now establish a different AOSP Wireless Debugging contract. `RemoteAdbConnectionManager` uses manual/QR PAKE to enroll Friday's persistent Keystore-backed ADB **client** key on the tablet. The tablet authenticates Friday during the ADB TLS handshake. AOSP adbd does not provide Friday with cryptographic server-certificate authentication of the tablet; Friday restricts the socket to the PAKE-discovered private host and current Wireless Debugging port and rejects legacy TCP 5555. Therefore `host_identity_paired` means Friday's client key was enrolled; it does not mean the tablet server certificate is pinned or authenticated.

This is an explicit protocol limitation, not a hidden certificate bypass. Use only a trusted private LAN with the tablet physically present. Do not call the transport TLS-pinned or mutually authenticated. If cryptographic tablet-server authentication is a hard requirement, the transport is not accepted until a different verifiable server-identity mechanism is implemented. The source-of-truth explanation is `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` and the owner-facing `RemoteTabletSettingsSection.kt`.

PR #701 adds `android.remote_tablet` to the production CapabilityFabric through `AndroidPlatformPorts`, reusing the existing ADB manager and typed batch executor. That adapter exposes status, third-party package inventory and bounded action batches; it deliberately does not export screenshot bytes. Screenshot transfer remains a separate privacy-gated follow-up and is not accepted by PR #701.

## 1. Outcome and definition of done

Claude can delegate a multi-step website or Android workflow to Friday in one bounded request. Friday can securely connect to the owner's paired tablet, inspect the real UI, select controls semantically, execute a batch, verify postconditions, recover safely from ambiguous outcomes, and return a compact evidence-backed receipt. Claude receives full screenshots or verbose trees only when needed.

This is not done until all of the following are demonstrated on the actual Galaxy Tab A7:
1. The owner physically approves manual/QR PAKE pairing; Friday's persistent client key is enrolled on the tablet, and the transport rejects any host/port outside the PAKE-discovered private endpoint. The AOSP server-certificate limitation is disclosed; no tablet TLS pin is claimed.
2. Reconnect after process restart uses the already-enrolled Friday client key and saved private endpoint, without a new pairing code or silent identity rotation.
3. A bounded, redacted UI hierarchy can be captured and correlated to an observation; screenshot bytes are not exported by PR #701 and require a separate privacy/consent design.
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
   +-- PAKE-enrolled Friday host identity + private endpoint gate (tablet server identity unverified)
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
AOSP Wireless Debugging ADB TLS (PAKE client-key authentication; trusted private LAN) -> Galaxy Tab A7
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

- No ADB session until owner-approved PAKE pairing has enrolled Friday's persistent client key on the tablet and the destination is restricted to the PAKE-discovered private host/current Wireless Debugging port.
- AOSP adbd authenticates Friday's client certificate but the host accepts the adbd server certificate without verifying it. This does not provide cryptographic tablet-server identity authentication. Do not claim a pinned tablet certificate or mutual TLS.
- Reconnect requires Friday's enrolled host identity and the saved private endpoint; unexpected host/port and legacy TCP 5555 are rejected. Pairing/reconnect remain owner-controlled.
- If the threat model requires server authentication, fail the release gate and replace the transport; never conceal this limitation with a post-handshake hash or trust-all claim.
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
| RT-10 | Tablet server-certificate pin inside Kadb handshake | Superseded / not provided by current AOSP ADB host protocol | Main commit `db133f600ff80a4d539409d7423698fe7d66eaae` documents that adbd server identity is not authenticated by the ADB host; do not claim a pin |
| RT-11 | Owner-approved manual/QR PAKE enrollment of Friday's persistent client key | Implemented in source; physical acceptance pending | `RemoteAdbConnectionManager`; test actual Tab A7 pairing and reconnect |
| RT-12 | Real ADB UIAutomator dump + parser integration | Not implemented | Requires PAKE-enrolled Friday host identity, private endpoint restriction and fixed command adapter; tablet server certificate remains unauthenticated |
| RT-13 | Screenshot capture + correlated observation | Not implemented | Consent, transport, size and redaction policy |
| RT-14 | Typed tap/type/swipe/back adapters | Not implemented | Fixed primitives; no model-supplied shell |
| RT-15 | Website DOM adapter | Not implemented | Only authorized browser surface; no cookie extraction |
| RT-16 | AndroidWorld-derived tests | Not implemented | Reproducible subset + real Tab A7 acceptance |
| RT-17 | Token/latency/battery telemetry | Not implemented | Baseline then before/after comparison |
| RT-18 | Installable CI artifact + versionCode | Not verified | CI and physical-device acceptance required |

## 7. Execution order

1. Preserve the documented AOSP PAKE/client-key model and private endpoint restriction; do not advertise server-certificate pinning. If server authentication is mandatory, stop and replace the transport.
2. Run PR #701 CI and verify production CapabilityFabric registration plus the typed adapter's unit/instrumentation coverage.
3. Physically test manual/QR PAKE pairing and reconnect on the actual Tab A7 over a trusted LAN; validate host/port rejection and owner-approved revocation.
4. Verify the bounded UI hierarchy, unique/stale target rejection, action receipts and postconditions. Screenshot export remains deferred until explicit privacy controls exist.
4. Implement typed action adapter and batch coordinator integration; verify each mutation.
5. Add reconciliation and durable task receipts.
6. Add browser DOM adapter only where supported and permitted.
7. Benchmark token/context/latency/task success, then optimize deltas and prefetch.
8. Run CI APK assembly and instrumentation, then physical Galaxy Tab A7 tests.
9. Update this plan and objective ledger after each measured gate. No merge or release based on compilation alone.

## 8. Explicit non-goals

- No second Friday cognitive brain or mandatory local model on the tablet. A separate optional tablet-local OmniRoute gateway is now allowed for tablet-specific workflows under the 2027-01-01 owner correction above.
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

The perception/runtime work is integrated on main with owner-approved PAKE enrollment of Friday's client key and a private-endpoint restriction; it does not pin the tablet's server certificate. The existing production path remains `RemoteAdbClaudeOperations` → `RemoteAdbRuntime` → `RemoteAdbConnectionManager` → `RemoteAdbBatchExecutor` → `RemoteAdbKadbTransport`. PR #701 adds the separate `RemoteTabletCapability` adapter to the production CapabilityFabric through `AndroidPlatformPorts`. The real transport executor retains fresh SHA-256 hierarchy preconditions, postcondition checks, password protections, stop-on-first-failure and bounded action vocabulary.

The Claude response now projects the locally retained bounded hierarchy to actionable/scrollable controls only (`ui_tree_mode=actionable_compact`) instead of serializing every node and every nullable field. Password nodes are excluded. The output reports source-node and omitted-control counts so truncation is explicit. A JVM test compares full-hierarchy JSON against compact output on a 60-node fixture; this is a fixture-level payload test, not a measured provider-token benchmark. Physical Tab A7 latency and token savings remain unmeasured.


## 2027-01-01 live-source reconciliation

- Main transport correction: commit `db133f600ff80a4d539409d7423698fe7d66eaae`; owner-facing protocol explanation: `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md`.
- The current security model is PAKE-enrolled Friday client-key authentication plus private host/current-port restriction. Tablet server-certificate pinning is not implemented and is not claimed.
- PR #701 head `55416db9e4a2aae67ac3e689a4eb620f77de1cbf` adds `android.remote_tablet` with status, bounded third-party package inventory and typed batch execution. The latest CI run for code head `dc5e7d44660dd03322adb242831aada7337b12dd` is still in progress at the time of this update; the later PR commits in this branch are documentation-only.
- Physical Tab A7 pairing, reconnect, per-app approval, action receipts, latency and recovery remain NOT VERIFIED. The Live Control bridge is currently unreachable, so no fresh phone/tablet telemetry is available.
- Screenshot bytes are intentionally not exported by the PR #701 capability. Do not mark screenshot transfer as accepted.
