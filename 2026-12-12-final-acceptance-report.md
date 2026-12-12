# Friday — Final Acceptance Report (2026-12-12)

**Session:** AntiGem agent session, Friday repository (device: realme RMX3472, Android 14/API 34)
**Authority:** `.ralph/FRIDAY_DELIVERY_PLAN.md` (Objective A–G).
**Ground truth source:** live device inspection (rish, uid=2000 shell) + exported diagnostic/incident JSON.
**Privacy:** this report redacts tokens, credentials, personal data, stack traces and private diagnostics.
**Truth rule:** installed APK / bundled library / screen / bridge connection is never equated with a
functioning Friday (model loaded ≠ model generated a response).

## 1. Statuses A–G

| Status | Objective | Verdict | Key evidence |
|---|---|---|---|
| A | Install and establish the first Friday | PARTIAL | Production-signed install verified (1.0.1410 / versionCode 2410); cold launch ~1073 ms; identity/experience survive force-stop+relaunch; typed interaction path not available in-app (Live Control policy-disabled); local inference route not proven (no neural response recorded). |
| B | Voice-first presence | PARTIAL | Voice substrate BOUND; offline system TTS works (AudioTrack playback verified); STT only proven on simple synthetic loopback utterances; no real STT accuracy evidence; voice-interaction service and hotword unregistered. |
| C | Developmental individuality and relationship continuity | PARTIAL | Identity UUID preserved across force-stop+relaunch (e9fecc18-4d17-4709-a473-ecaeeff7bf1d); experiences=16; associations=508 after relaunch. |
| D | Universal perception, understanding and action | NOT ACHIEVED | No neural understanding: "Last neural model that generated a response: none recorded"; turns fall back to model-free local expression. |
| E | Liquid Symbiosis and NAE | NOT ACHIEVED | No verified evidence in this session. |
| F | Builder, capability acquisition and autonomous self-development | PARTIAL | Local GGUF model import performed (SAF, local-only); Build/Repair lanes: Shizuku live, GitHub credential present, public issue #465 opened. Live Control (cloud tunnel) intentionally left OFF. |
| G | Intrinsic immune system, continuity and real delivery | PARTIAL | Helper-leak repair performed (40 stale `:device-capability` shell-uid processes killed); incident evidence + diagnostic report exported (privacy-safe). |

## 2. Blocker table

Columns: Blocker | Cause | Evidence | Repaired? | Exact repair | Before → After | Remaining limitation | Repo engineering needed | Acceptance test

### B1 — Neural inference never produces a response though models are loaded
- Cause: for turns that route to MODEL, `cognition.integrator` (engine.process path) throws an untyped
  exception after ~6.2–7.2 s (failure_code OTHER); UPA then falls back to the model-free local
  expression; "Last neural model that generated a response" stays "none recorded".
- Evidence: incident evidence (schema friday-turn-lifecycle-v1): ROUTE_SELECTED route=MODEL,
  MODEL_REQUEST_STARTED, COGNITION_STARTED, UPA_TRANSITION experience.capture SUCCEEDED (4 ms),
  UPA_TRANSITION cognition.integrator FAILED 6261/7197 ms (failure_code OTHER), UPA_TRANSITION
  expression.local SUCCEEDED, LOCAL_FALLBACK_SELECTED (route MODEL_FREE), TURN_SETTLED SUCCEEDED.
  Model Manager "OFFLINE INFERENCE TRUTH": Reasoning: LOADED · imported:2e73e09a-…, but
  "Last neural model that generated a response: none recorded".
- Repaired? No.
- Exact repair: source task (see S2): capture the actual exception (class/message/stack) at the throw
  site in `engine.process` (CognitiveEngine.kt, process path through processInput/intent/admission/
  context assembly) and fix the root cause so a loaded local model generates a response; then record
  the neural model id in "Last neural model that generated a response".
- Before → After: route=MODEL but model never served a response (local word-salad fallback).
- Remaining limitation: no neural response ever recorded; memory/pressure constraints may still block
  inference (see B4).
- Repo engineering needed: S2 (exception capture + root cause fix).
- Acceptance test: with reasoning model loaded and no resource constraint, run one voice turn with a
  recognized input; incident evidence must show ROUTE_SELECTED route=MODEL with no
  `cognition.integrator` failure, and Model Manager must record the model as the last neural model.

### B2 — UPA failure capture loses exception details
- Cause: UPA catch maps any non-cancellation exception via `safeFailureCode` to generic codes
  (e.g. OTHER); transition evidence stores only `failure_code`, no exception class, message or stack.
- Evidence: `UPA_TRANSITION cognition.integrator FAILED ... failure_code OTHER` in incident JSON;
  failure evidence entries have null cause/stack_top.
- Repaired? No.
- Exact repair: source task (S1): record exception class, message and stack top in the transition
  evidence (without personal data).
- Before → After: failure is indistinguishable from unknown/other bugs.
- Remaining limitation: root cause of the ~6-7 s integrator failure not visible in diagnostics.
- Repo engineering needed: S1.
- Acceptance test: export incident evidence for a failing turn; it must contain exception class,
  message and stack top for the failed organ.

### B3 — Main-thread liveness watchdog failures (3500 ms)
- Cause: observed at ~00:12:43 and ~05:45:34 (during model-load window).
- Evidence: failure evidence entries: "Android main looper did not acknowledge a watchdog heartbeat
  within 3500ms."
- Repaired? No.
- Exact repair: source task (S3): find the main-thread blocking call during model load/generation
  and move it off the main thread or bound it.
- Before → After: main looper stalls during load window.
- Remaining limitation: may affect UI responsiveness during model load.
- Repo engineering needed: S3.
- Acceptance test: no main-thread liveness watchdog events during a model load and a model-backed turn.

### B4 — Memory pressure during model load kills system apps
- Cause: during model load, MemFree ~170 MB, MemAvailable ~1.86 GB; LMK killed
  com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms.
- Evidence: device logcat/dumpsys during 04:2x-04:5x window.
- Repaired? Partially (helper-leak kill freed 113 MB).
- Exact repair: source task (S4): admission policy should not start/keep a 378 MB model load under
  observed system pressure; free headroom first.
- Before → After: system apps killed during load; after helper repair, load still risky.
- Remaining limitation: 2B model (1211 MB) exceeds `recommended_model_max_bytes` 932,483,657 and
  cannot be loaded.
- Repo engineering needed: S4.
- Acceptance test: model load completes without killing system packages and without OOM kills of
  Friday processes.

### B5 — NeuralEmbeddingProvider targets a closed loopback endpoint
- Cause: `NeuralEmbeddingProvider` is configured for `http://127.0.0.1:8080` (`/embedding`
  endpoint); port 8080 has no listener (connection refused).
- Evidence: `ss -ltn` shows no 8080 listener; nc to 127.0.0.1:8080 refused.
- Repaired? No.
- Exact repair: source task (S5): provide an offline embedding fallback or document that neural
  embedding requires a local llama-server that is not provisioned.
- Before → After: embedding-dependent retrieval fails; memory retrieval degrades.
- Remaining limitation: memory relevance scoring may be degraded.
- Repo engineering needed: S5.
- Acceptance test: a turn with memory present does not throw due to embedding failure.

### B6 — Piper English US (Amy) TTS pack missing
- Cause: `VoiceService: voice synthesis failed (piper): model unavailable`.
- Evidence: logcat + Voice Studio.
- Repaired? No (offline system TTS fallback works).
- Exact repair: source task (S6): provision the Piper Amy pack (owner action) or implement an
  offline TTS engine path that does not depend on the missing pack.
- Before → After: responses spoken via offline system TTS (en-gb-x-gba-local).
- Remaining limitation: intended Friday voice not available; synthetic TTS used for loopback tests only.
- Repo engineering needed: S6.
- Acceptance test: a Friday reply is audibly delivered; with the pack present, piper path works.

### B7 — STT accuracy unproven (synthetic loopback only)
- Cause: synthetic TTS (termux-tts-speak) recognized poorly; only simple utterances recognized.
- Evidence: repeated loopback tests ("Friday, please answer. What is two plus two?" → `what you plasti…`).
- Repaired? No (test method limitation, not a device repair).
- Exact repair: none by device repair; source task: provide a reliable in-app voice input loop
  (S7) and re-test with real microphone.
- Before → After: no STT accuracy evidence.
- Remaining limitation: speech recognition accuracy unmeasured for real utterances.
- Repo engineering needed: S7.
- Acceptance test: one natural utterance recognized with expected transcript.

## 3. Repairs performed (authorized device-side, rish uid=2000)
- Killed 40 stale `:device-capability` helper processes (PPID 1, uid shell); free 113 MB (→ ~862 MB); after only one legitimate helper.
- Imported pinned Qwen3-0.6B model via Model Manager "Import any GGUF model" (SAF, local-only).
- Live Control deliberately left OFF (out of scope, opens outbound cloud tunnel).
- 2B model not loaded (exceeds recommended_model_max_bytes 932,483,657).
- Incident evidence and full diagnostic report exported (privacy-safe schema; no message bodies, prompts, transcripts, audio, memories, stack messages or credentials).

## 4. Required KB files
All required files exist under `docs/` and were updated: APPLICATION_MAP.md, SCREEN_AND_SETTINGS_CATALOG.md,
DEVICE_CAPABILITIES.md, RUNTIME_AND_PROCESS_MAP.md, INTEGRATION_CONFIGURATION.md, USER_WORKFLOWS.md,
KNOWN_FAILURES.md, UNVERIFIED_CAPABILITIES.md, DEVICE_EVIDENCE_LOG.md, plus this report in
docs/execution-reports/.

## 5. Source defects handed to engineering (summary)
S1: UPA organ failure capture loses exception class, message, stack (safeFailureCode -> generic code).
S2: engine.process throws for DIRECT_REPLY turns though a local model is loaded and route chose MODEL.
S3: Main-thread liveness watchdog failures (3500 ms) observed.
S4: Memory pressure during model load kills system apps.
S5: NeuralEmbeddingProvider targets closed 127.0.0.1:8080 /embedding.
S6: Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
S7: Synthetic loopback STT accuracy poor; in-app voice loop needed.

See KNOWN_FAILURES.md and docs for the full per-defect detail.
