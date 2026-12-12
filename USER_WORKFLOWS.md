# Friday — User Workflows Catalog
## Knowledge Base — On-Device Evidence

**Generated:** 2026-12-12
**Installed app:** `ai.friday.assistant` (built from `444ddacac`)
**Device:** realme RMX3472, Android 14
**Method:** navigation and controls are reconstructed from the local source/screen code; runtime outcomes are marked UNVERIFIED where the sandbox cannot exercise the handset. No workflow below is asserted to have "worked" on-device unless it is a device-level fact (install, APK contents). Do not read these as test results.

Format per the mission: User action → Friday screen/action → permission checks → runtime behaviour → result → failure states.

---

## 1. Voice turn lifecycle

### 1.1 Initiate a voice session
1. User taps the Friday launcher icon → `MainActivity` (main process). *(UI observed: no — sandbox cannot see screen.)*
2. User taps "Talk" → voice interaction path; checks `RECORD_AUDIO`.
3. If granted → microphone capture + VAD; if denied → graceful failure with rationale.
4. Speech → STT (Moonshine ONNX if model present, else platform `SpeechRecognizer`).
5. Transcript → turn pipeline → TTS (sherpa-onnx) → AudioTrack playback.
6. Session ends → microphone release → return to idle.

- **Packaged support:** ONNX + sherpa-onnx libs present; voice services declared.
- **Unknown:** whether Moonshine model is installed (APK manifest says no offline model installed), actual STT/TTS quality, permission state.
- **Failure states (source-derived):** permission denied; no on-device recognizer pack (the uncommitted `FridaySpeechRecognizer` fix targets this); TTS model absent → silent output.
- **Device-verified:** none of steps 1–6 were exercised.

### 1.2 End a voice session
- Stop button → release microphone; clear speaking state; return to idle.
- Cancel → abort in-progress turn.
- Home → process backgrounds; behaviour depends on persistence settings (unknown).
- Force-stop → all services stop; durable state should persist (unverified).

### 1.3 Known voice defect (from local checkout history)
- `EXTRA_PREFER_OFFLINE` was hardcoded `true`, forcing offline-only recognition and failing without an on-device pack. An **uncommitted** local edit makes it dynamic. Not in the installed APK. See KNOWN_FAILURES.md.

---

## 2. Model import and admission

1. Settings → Model → "Import model" → file picker for a GGUF bundle.
2. Import validates the bundle; stores under Friday's private vault.
3. "Set as resident" designates the model; admission via resource governor (NAE).
4. Admission returns ALLOW / DENY / DEGRADE_TO based on RAM/CPU/thermal/battery budgets.
5. On ALLOW, `:inference` loads the model (native asm worker) and serves turns.

- **Device truth:** installed APK manifest says `offline_model_installed_and_loaded = false`; no GGUF model pack is bundled (only vision models). So today the app has **no installed model** to load.
- **Failure states:** insufficient RAM; incompatible GGUF architecture/tensor types; SHA-256/registry mismatch; thermal budget.
- **Device-verified:** none.

---

## 3. Persistence ("Keep Friday Alive")

1. Settings → Persistence toggle ON → runtime flag stored.
2. Service runs as sticky foreground service with a persistent notification.
3. Toggle OFF → stop path; if Live Control is enabled, a microphone-free core may remain.
4. Boot receiver may restart the service if the flag was ON.

- **Current flag state:** UNKNOWN (settings unreadable).
- **Device-verified:** none.

---

## 4. Live Control

1. Settings → Live Control → Enable.
2. Enter server URL + pairing code; device enrolls.
3. One authenticated outbound WebSocket; read-only snapshots are allowlisted/privacy-minimised.
4. Typed engineering operations require an on-device allowlist match + a separate owner engineering grant.
5. Disable → socket closed; store state updated.

- **Device truth:** the APK manifest describes this as the production remote path; it does **not** prove a live connection or snapshot freshness.
- **Current state:** UNKNOWN.
- **Device-verified:** none.

---

## 5. Shizuku-enabled operations

1. Owner enrolls the Shizuku daemon separately.
2. `ShizukuProvider` binding; `ScreenBridge` monitors binder death and rebinds.
3. Whole-device CPU/process sampling, installed-package inventory, AppOps audit become available (declared true).
4. Same-name stale shell helpers may persist (Shizuku issue #2603); Friday reports them, does not kill without approval.

- **Current enrollment:** UNKNOWN.
- **Device-verified:** none (the probing shell itself had no DUMP/cross-user rights).

---

## 6. Vision / camera (corrected)

- The installed APK **does** ship face-detection and eye/contour model assets and a native face detector.
- Whether a user-facing camera/vision workflow exists and works on-device is UNVERIFIED.
- Earlier "camera unused" statements are withdrawn: assets are present; runtime path unconfirmed.

---

## 7. Updates and maintenance

1. First launch enqueues a one-time update check.
2. Periodic WorkManager job (24 h, unmetered) checks for updates.
3. Manual "Check for update" enqueues a check.
4. Owner-staged `friday-signed-release-*.zip` files exist in `/sdcard/Download` (builds 1286–1382), newer than the installed build.

- **Device-verified:** staging zips exist; installed build provenance = `444ddacac`.
- **Unknown:** whether/when an update was applied, same-key continuity, rollback.

---

## 8. Restart and continuity

1. Force-stop → all services stop.
2. Relaunch → application re-initialises; identity/memory should restore from durable storage.
3. Expected: same Friday identity; experience recalled; tasks checkpointed.
4. **Truth:** the APK manifest declares `developmental_learning_acceptance_proven = false` and says local memory components existing does not prove the full experience→change→generalised-behaviour requirement. Continuity across restart is UNVERIFIED.

---

## 9. Failure / recovery workflows

- **Mic revoked:** voice session fails gracefully; re-grant in system settings.
- **Persistence disabled:** service should stop if no Live Control; state may differ if Live Control enabled (unverified).
- **Memory pressure:** Android trim callbacks; claimed safe release not device-verified.
- **Model absent:** conversation falls back (cloud not configured → likely degraded/offline path, unverified).

---

## 10. Honesty notes

- No step above was observed executing on the handset; the sandbox cannot see UI, services, or Friday's processes.
- The only device-level facts used are: install provenance, APK contents, bundled capability manifest, and storage staging.
- The single real source change in this session (dynamic `EXTRA_PREFER_OFFLINE`) is uncommitted and absent from the installed APK.

---

## 11. 2026-12-12 session device evidence (appended)

### 11.1 Voice-first interaction path
- Interaction is manual tap-to-listen; hotword unknown.
- `voice_interaction_service` and assistant settings are unregistered/empty.

### 11.2 Turn workflow evidence
Example turn (voice loopback "Tell me a short story.", 05:55:39-05:55:47):
INPUT_ACCEPTED -> ACK_STARTED -> ROUTE_SELECTED route=MODEL -> MODEL_REQUEST_STARTED -> COGNITION_STARTED -> UPA_TRANSITION experience.capture SUCCEEDED (4 ms) -> UPA_TRANSITION cognition.integrator FAILED (7197 ms, failure_code OTHER) -> UPA_TRANSITION expression.local SUCCEEDED -> LOCAL_FALLBACK_SELECTED / LOCAL_FALLBACK (route MODEL_FREE) -> SPEECH_HANDOFF -> TURN_SETTLED SUCCEEDED.
- Route selection: route=MODEL chosen when a model is available, even though the model never produced a response.
- THINKING -> RESPONDING ~7.575 s after THINKING (6.2-7.2 s for the failed integrator attempts).
- Replies delivered were local-expression word-salad, NOT neural.
- "Last neural model that generated a response": none recorded.
- STT during loopback used voice loopback; synthetic TTS (termux-tts-speak) was used for loopback tests only.
- Cognition integrator failure: ~6.2-7.2 s, failure_code OTHER (source defect to hand to engineering).
- TTS delivery: offline system TTS; Piper pack missing (voice synthesis failed (piper): model unavailable; falls back to offline system TTS).
- Outcome learning: experiences/associations grow across turns.

### 11.3 Model import workflow
- Pinned GGUF (Qwen3 0.6B Q4_K_M reasoning, 396,704,416 bytes) downloaded to /sdcard/Download.
- Import via Model Manager "Import any GGUF model" (SAF, local-only).
- Import record id: `imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79`.
- Registered as "Qwen3 0.6B Instruct Awq · qwen3"; 310 tensors; chat template FNV-1a 0x25c53352722a3ce3 (allowlisted); stored under app-private filesDir/models/imported.

### 11.4 Maintenance workflows
- Helper-leak kill: 40 stale `:device-capability` processes (PPID 1, uid shell) killed; 113 MB freed; only the one legitimate helper remains; no new orphaned helpers after relaunch.
- Force-stop + relaunch continuity: identity UUID `e9fecc18-4d17-4709-a473-ecaeeff7bf1d` preserved; experiences 16; associations 508 (post-relaunch Individual; an earlier report recorded 460, later turns added associations).
- Export incident evidence: privacy-safe exports (schema `friday-turn-lifecycle-v1`; message_bodies_included/prompts_included/transcripts_included/audio_included/personal_memory_included/exception_messages_included/credentials_included = false).
- Full diagnostic report exported.

### 11.5 Source defects to hand to engineering (S1-S7)
- S1: UPA catch records only `safeFailureCode(problem)` -> "OTHER"; failure evidence has no exception class/message/stack.
- S2: `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns even though a local model is loaded and route chose MODEL; exception is untyped; every turn falls back to model-free local expression; "Last neural model that generated a response" stays none.
- S3: Main-thread liveness watchdog failures (3500 ms) observed ~00:12:43 and ~05:45:34 (during model load window).
- S4: memory pressure during model load kills system apps (com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms).
- S5: NeuralEmbeddingProvider points at http://127.0.0.1:8080 (llama-server /embedding) but no server listens; embed calls fail (connect refused) -> memory retrieval degrades.
- S6: Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- S7: Synthetic loopback STT accuracy poor; only simple utterances recognized; in-app voice loop needed for real STT accuracy evidence.

---

*Workflows reconstructed from local source/screen code and the installed APK's capability manifest. Runtime outcomes are explicitly unverified. See DEVICE_EVIDENCE_LOG.md.*
