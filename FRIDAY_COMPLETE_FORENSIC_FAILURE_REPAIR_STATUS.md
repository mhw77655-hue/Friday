# Friday forensic failure audit — repair disposition and verification ledger

Date: 2026-12-14  
Repository: `mhw77655-hue/Friday`  
Original audit baseline: `0c18a8ad477c2d7a91a6feef100f85d5057032a6`  
Integrated repair commit: `ebb07b2cca4f6205040c3df74f294737e266d7c9`  
Exact-head PR verification: [run 49197377213](https://github.com/mhw77655-hue/Friday/actions/runs/49197377213)  
Post-merge main verification: [run 49202450410](https://github.com/mhw77655-hue/Friday/actions/runs/49202450410)

This ledger separates source repair, CI evidence, physical-device acceptance and still-unimplemented capability. A green build is not proof of handset behavior or product completion.

## Current result

- PR #476 was merged to `main` as `ebb07b2cca4f6205040c3df74f294737e266d7c9`.
- Exact-head PR run 49197377213 completed successfully: 2,530 JVM tests, zero failures/errors/skips; disposable Android phone-twin instrumentation 121 tests, 1 skipped, zero failures; debug APK build and candidate packaging passed; embedded OmniRoute Android runtime artifact was built and uploaded.
- At the time this ledger was updated, post-merge main run 49202450410 had started and was still in progress. F01 is not closed until that exact main run completes successfully.
- The canonical delivery plan and APK-bundled copy have matching blob SHA `1df6cf73aea8273196a4586a3053e381ccd8df8d`.
- Physical Friday Live Inspection is currently unreachable: the bridge reported that the tunnel-client had not been seen for 300 seconds. This is unavailable device evidence, not a pass or a failure result.
- No public/signed release is claimed.

## Finding register

| ID | Disposition | Evidence / remaining boundary |
|---|---|---|
| F01 | **Repair merged; post-merge main verification pending** | The original mainline run 49135650262 failed a JVM test and correctly blocked signing. The repaired exact PR head passed run 49197377213 and is now merged. Run 49202450410 must pass on the resulting main SHA before F01 is closed. |
| F02 | **Corrected** | Streaming prompt memory interpolation is real Kotlin interpolation; regression coverage asserts retrieved memory content reaches the backend prompt. |
| F03 | **Corrected** | Generation exceptions/cancellation are no longer converted silently into generic success-shaped replies. Terminal failure is surfaced with bounded, privacy-safe evidence and a bounded failure response. |
| F04 | **Corrected** | Failure reply publication precedes terminal failure status/callback publication. Regression tests observe the reply when failure status becomes visible. Successful status/reply ordering is separately tested for attribution. |
| F05 | **Corrected with privacy protection** | UPA transitions preserve safe exception identity and bounded source stack coordinates. Raw exception message contents are not persisted; tests verify redaction and route attribution. |
| F06 | **Original proposed cloud fallback rejected by owner architecture** | Ordinary human-side Friday must remain network-independent. Speech input must not silently switch to network recognition. Keep on-device recognition only and report missing on-device resources honestly. |
| F07 | **Not a production leak; lifecycle assumption rejected** | The executors are application-process scoped, not owned by the foreground runtime service. Stopping that service must not terminate executors needed by other app/background work. Android reclaims process threads when the process exits. |
| F08 | **Corrected** | Model health checks have idempotent start, a retained cancellable job, owner-controlled stop and cancellation propagation. |
| F09 | **Dead endpoint removed; semantic capability still absent** | The nonexistent `127.0.0.1:8080/embedding` call is removed. The provider now returns explicit unavailability and retrieval uses a named lexical fallback. Friday does **not** yet ship learned semantic embeddings; implement a Friday-owned, network-independent embedding backend before claiming that capability. |
| F10 | **Corrected** | Telemetry parsing and TTS teardown exceptions now produce diagnostic evidence instead of disappearing in empty catches. |
| F11 | **External VM dependency retired; adapter fail-closed** | Friday must not depend on a separately provisioned cloud VM. The deprecated compatibility adapter is not wired into the live execution path and cannot report successful sandbox verification. |
| F12 | **Existing owner-controlled stop path verified in source** | `FridayRuntimeService.ACTION_STOP` stops owned microphone capture, removes foreground state, calls `stopSelf` and returns `START_NOT_STICKY`; controller stop logic respects persistent owner grants. |
| F13 | **Corrected** | Live Control detaches and stops cached transport on stop/revocation before publishing terminal revoked state. Regression coverage checks that no stale cached client remains. |
| F14 | **Unsupported default advertisement removed** | Unprovisionable Piper is absent from the shipped provider registry/manifest and Voice Studio catalogue. Legacy preference migrates to system TTS; Arabic remains mapped to a provisionable offline provider. Actual availability still depends on installed offline voice data. |
| F15 | **Corrected as an explicitly degraded outcome** | Synchronous UPA cognition failure may use the explicit local-expression fallback, but returns `success=false`, `degraded=true`, safe failure evidence and a failed settlement. Asynchronous ModelManager failure sentinels are not delivered as generated model output; terminal failure routes the pending turn through the local fallback and records the failed/degraded model-free settlement. JVM regression coverage exercises both paths. Physical reproduction remains unavailable. |
| F16 | **Diagnostic source mitigation verified; handset acceptance pending** | Watchdog evidence includes main-thread state and bounded stack locations; instrumented coverage exercises a blocked UI path. The reported physical-device stall has not been re-probed on the owner's handset. |
| F17 | **Admission safeguards and regression coverage added; handset acceptance pending** | Model admission accounts for Android/runtime reserve, memory headroom, low-memory threshold and OOM/PSI pressure. Tests cover reserve/headroom and OOM signals. A controlled load test on the owner's physical phone is still required. |
| F18 | **Corrected at source level** | Neural identity is recorded only after successful generation from the pinned available backend handle, using the backend-resolved model ID. Heuristic fallback does not claim neural identity. |
| F19 | **Resolved by merge** | The repair was based on main `0c18a8ad477c2d7a91a6feef100f85d5057032a6`; merge commit `ebb07b2cca4f6205040c3df74f294737e266d7c9` is now main. |

## Additional whole-repository scan — not the original F01–F19 register

The exact-head CI produced a static scan over 627 production Kotlin files and syntax-checked 41 Python files plus 8 shell scripts. The Kotlin anti-drift scanner reported 328 candidate deviations and 602 observations, with zero model calls and no patch. Its candidate categories include named wires, flat thresholds, fixed classifications and meaning arbiters. These are **heuristic candidates**, not 328 confirmed runtime defects. They require manual interpretation against `.ralph/VISION.md` Sections 4, 12 and 13. Do not mass-delete legitimate platform, safety, protocol or lifecycle state types merely to drive the scanner count to zero. The separate whole-app call trace reported zero failure locations because no failure log was supplied; it is a navigation aid, not proof that no failures exist.

## Remaining acceptance gates

1. Inspect the final result of post-merge main run 49202450410 and repair any newly exposed failure on main.
2. Restore the enrolled phone's Live Control/Inspection connection; re-probe F16/F17 and capture physical-device evidence.
3. Implement and verify a Friday-owned, network-independent semantic embedding backend before claiming semantic embedding support.
4. Manually triage the 328 anti-drift candidates; keep confirmed defects distinct from heuristic observations.
5. Preserve the exact plan parity and keep the signed candidate private. No public release is authorized by this ledger.

A successful PR run is not physical-device acceptance, semantic embedding delivery, a signed release or proof that all of Friday is complete.
