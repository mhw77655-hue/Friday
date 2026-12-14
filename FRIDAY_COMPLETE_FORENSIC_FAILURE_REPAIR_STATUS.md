# Friday forensic failure audit — repair disposition and verification ledger

Date: 2026-12-14  
Repository: `mhw77655-hue/Friday`  
Repair branch: `repair/forensic-audit-f01-f14`  
Audit baseline on main: `0c18a8ad477c2d7a91a6feef100f85d5057032a6`  
Latest inspected repair-branch head: `ba4113bddc77ea172fb4bedfa7065e4b15f9af31`

This ledger records the disposition of every F01–F19 item from
`FRIDAY_COMPLETE_FORENSIC_FAILURE_AUDIT.md/.json`. A source correction,
a passing CI run, and physical-device acceptance are separate claims.

## Summary

- Corrected in the repair branch: F02–F05, F08–F10, F13, F15, F18.
- Corrected by removing an unavailable advertised capability: F14.
- Existing owner-controlled behavior makes the audit finding invalid or intentionally unsupported: F06, F07, F11, F12.
- Branch-baseline issue resolved by starting the repair branch from the then-current main: F19.
- Requires merge and exact-main verification: F01.
- Source mitigations exist, but physical-device acceptance remains outstanding: F16 and F17.

## Finding register

| ID | Disposition | Evidence / rationale |
|---|---|---|
| F01 | **Branch fixed; main verification pending** | The repair branch passed workflow run [49182511404](https://github.com/mhw77655-hue/Friday/actions/runs/49182511404) at head `65785d19a2f85931c3a126805b87e3fc1ad53d02`: all six JVM shards, aggregate evidence, disposable Android phone-twin instrumented tests, debug APK and candidate packaging succeeded. The branch is not merged, so the historical main failure is not yet closed on main. A new exact-head workflow is required after the latest voice corrections. |
| F02 | **Corrected** | Streaming prompt now builds memory context using Kotlin interpolation and sends the resulting content. `ModelManagerTest.streaming conversation injects actual retrieved memory content` asserts the actual memory text is present. |
| F03 | **Corrected** | `sendWithContextAsync` preserves cancellation and converts genuine generation exceptions into a bounded failure reply plus a failure-surface report. It no longer silently returns a generic success-shaped result. Regression coverage is in `ModelManagerTest`. |
| F04 | **Corrected** | Failure reply is written before terminal failure status/callback publication. Tests observe the reply at the instant the failure status becomes visible. |
| F05 | **Corrected with privacy protection** | UPA transition evidence retains exception class, a redacted message-presence marker, and bounded source stack locations; it does not persist raw exception messages that may contain user data. `UnifiedProcessAlgorithmTest` verifies class, redaction, stack and failure route. |
| F06 | **Audit recommendation rejected; current behavior intentional** | Friday's speech input uses `createOnDeviceSpeechRecognizer`, checks on-device recognition availability, and explicitly reports that network recognition is disabled. The audit's proposed dynamic cloud-STT switch conflicts with the binding product requirement that ordinary human-side Friday remains network-independent. Do not add a cloud STT preference or cloud fallback. |
| F07 | **Not a production leak; finding's lifecycle assumption is incorrect** | The three executors are lazily created by the main-process `Application` and are process-scoped, not owned by `FridayRuntimeService`. Stopping the foreground service does not terminate the application process; shutting these executors at service stop would break later app/background submissions. Android reclaims process threads when it terminates the process. A production `Application.onTerminate` hook is not a reliable device lifecycle mechanism. Do not tie app-process executors to service stop. |
| F08 | **Corrected** | Model health checks have a retained cancellable job, idempotent start, explicit stop, cancellation propagation and warning evidence for transient exceptions rather than fabricating a measured unhealthy result. |
| F09 | **Unsafe endpoint removed; fallback made explicit** | The nonexistent `127.0.0.1:8080/embedding` llama-server call was removed. The provider now fails fast as unavailable and retrieval uses the explicitly identified lexical fallback. This closes the connection defect, but does not claim learned semantic embeddings are shipped. |
| F10 | **Corrected** | Previously empty catch blocks in telemetry parsing and TTS player cleanup now log the exception with source context. |
| F11 | **Intentionally unsupported; fail-closed adapter retained** | A separately provisioned cloud VM is not an approved Friday dependency. The compatibility adapter is deprecated, not wired into the live engine, and fails closed so candidate promotion cannot pretend stress verification occurred. Candidate verification must use Friday-owned/app-managed execution or repository CI. Do not implement a new external VM service against the owner's architecture. |
| F12 | **Already has an owner-controlled stop path** | `FridayRuntimeService.ACTION_STOP` stops owned microphone capture, removes foreground state, calls `stopSelf`, and returns `START_NOT_STICKY`. `FridayRuntimeController.disable/stopIfNoPersistentOwner` stops the service when no owner-enabled keep-alive or Live Control grant remains. `START_STICKY` applies only to the enabled persistent-runtime path. |
| F13 | **Corrected** | Live Control detaches the cached client before stopping it; server revocation resets the client and then publishes the terminal revoked state. Instrumented regression coverage verifies no stale cached transport remains after revocation. |
| F14 | **Corrected by removing the unsupported default advertisement** | Piper Amy had no in-app provisioning path and was not bundled, yet it was the default provider and shown as the preferred voice. The repair removes Piper from the shipped provider registry and available voice manifest, migrates the stale `piper` preference to `system`, and updates Voice Studio to state that Android's installed offline TTS is the active default. A regression test asserts the English default is `system` and the shipped manifest contains no Piper provider. This does not claim Piper is installed. |
| F15 | **Source-level failure containment corrected; device reproduction still useful** | UPA now captures bounded failure evidence and returns an explicit neural-cognition failure for a failed selected neural route; it does not disguise that exception as a successful local-expression reply. `UnifiedProcessAlgorithmTest.neural cognition failure is explicit and never degrades into local expression` exercises the failure path. The original handset exception still needs reproduction against a physical device to identify whether the same exception occurs there. |
| F16 | **Diagnostic evidence improved; physical-device acceptance pending** | The watchdog now records the main thread's state and bounded stack-frame locations when a heartbeat timeout occurs. The instrumented test asserts the blocked UI stack is present in the report. The reported ~3500 ms event has not been re-probed on the owner's physical handset; do not call the watchdog behavior fully accepted until that test is run. |
| F17 | **Admission safeguards strengthened; physical-device acceptance pending** | Model admission now includes a conservative Android reserve, runtime overhead, total-memory/low-memory-threshold scaling and OOM/PSI pressure denial. Regression tests cover reserve calculation, headroom and recent OOM kills. This is not proof that the owner's phone can load a particular model without killing other system apps; physical-device telemetry and a controlled load test remain required. |
| F18 | **Source-level identity safeguard corrected** | `lastNeuralModelId` is updated only after a successful generation from a pinned, available model handle using `modelBackend.resolvedModelId`; heuristic fallback does not set neural identity. Tests assert unsuccessful finishes and typed admission failures never record a neural model identity. |
| F19 | **Repair baseline synchronized** | The repair PR base is main `0c18a8ad477c2d7a91a6feef100f85d5057032a6`, the current main inspected for this repair. The earlier stale local checkout finding does not describe the repair branch's baseline. |

## Owner-architecture corrections to the original audit

Two proposed fixes in the original audit must not be applied:

1. F06's dynamic cloud-STT preference conflicts with the requirement that ordinary human-side Friday remains available without network access. Keep platform on-device recognition only.
2. F11's suggestion to implement the Cloud VM executor conflicts with the requirement that Friday's Builder/runtime not depend on an external VM service. Keep the adapter retired and fail-closed.

F07 also must not be "fixed" by shutting down application-wide executors when the foreground service stops. These are different lifecycle owners.

## Remaining acceptance gates

1. Wait for and inspect a successful build workflow attached to the exact latest repair-branch head `ba4113bddc77ea172fb4bedfa7065e4b15f9af31` (or a newer head if more repairs are committed).
2. Merge only after the exact-head checks and PR review are green; then verify a fresh CI run on the resulting main commit to close F01.
3. Re-probe F16 and F17 on the owner's physical handset with captured diagnostics and controlled model-load evidence.
4. Confirm the shipped APK uses Android offline TTS as the default and has no Piper entry in the provider registry or Voice Studio UI.

A successful branch build is not a release, physical-device acceptance, or proof that all of Friday is complete.
