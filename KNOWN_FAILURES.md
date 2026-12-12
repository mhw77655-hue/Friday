# Friday — Known Failures Catalog
## Knowledge Base — On-Device Evidence

**Generated:** 2026-12-12
**Installed app:** `ai.friday.assistant`, built from `444ddacac`, APK SHA-256 `12b19d64…6d2ce0`
**Device:** realme RMX3472, Android 14

Status vocabulary: **DEVICE-VERIFIED** (proven from the APK/manifest/storage) · **SOURCE-DERIVED** (a defect visible in the local checkout) · **PROPOSED** (a fix idea, NOT implemented) · **UNVERIFIED** (needs a runtime probe).

> Correction notice: an earlier RAM-audit report claimed five source files were modified "this session". They were not. Verified absence: no `FridayRuntimeController.kt`, no `shutdownExecutors`, no `reset()`/`isClientActive`, no `stopHealthChecks`/`healthChecksRunning`, no `consumerTimeoutMs`/`consumerCancelled`/`isMonitorActive`. Those items are PROPOSED, never implemented.

---

## 1. Device-verified facts that are "failures" of the delivery goal

| Fact | Evidence | Implication |
|------|----------|-------------|
| Installed build is from `444ddacac`, older than local main `c821078ba` | APK `version-control-info.textproto` | The handset does not run current main |
| No offline model installed/loaded | APK manifest `offline_model_installed_and_loaded=false`; no GGUF in assets | Core local-assistant path has no model |
| Cloud reasoning not configured | APK manifest `cloud_reasoning_provider_configured=false`; empty provider list | No cloud fallback wired |
| Physical-device install flag false | APK manifest | App's own stage-1 conservative flag |
| Egyptian Arabic voice quality not device-verified | APK manifest false | Target-language voice unproven |
| Developmental learning acceptance not proven | APK manifest false | "Becoming an individual" loop unproven |
| Self-rebuild bounded to declarative tools | APK manifest limitation | Builder cannot rewrite/sign/replace APK |
| Shizuku helper cleanup not implemented | APK manifest false | Stale helpers only reported |
| Longitudinal per-package resource history absent | APK manifest false | No RAM trend history |
| Remote task intake retired | APK manifest limitation | Only typed Live Control ops remain |

---

## 2. Source-derived defects (visible in local checkout; not device-confirmed)

| Defect | Location | Status |
|--------|----------|--------|
| `EXTRA_PREFER_OFFLINE` hardcoded `true` (forces offline-only STT) | `voice/FridaySpeechRecognizer.kt` | Has an **uncommitted** local fix; not in installed APK |
| Runtime service sticky (`START_STICKY`) with no owner-controlled stop | `runtime/FridayRuntimeService.kt` | SOURCE-DERIVED; fix PROPOSED |
| Live Control HTTP client persists (lazy, no reset path) | `livecontrol/FridayLiveControlRuntime.kt` | SOURCE-DERIVED; fix PROPOSED |
| `ShizukuMemoryTelemetry` 60 s refresh loop is unbounded | `model/ShizukuMemoryTelemetry.kt` | SOURCE-DERIVED; fix PROPOSED |
| `ModelManager` 30 s health-check loop not gated by model state | `model/ModelManager.kt` | SOURCE-DERIVED; fix PROPOSED |
| Executor pools never shut down | `FridayApplication.kt` | SOURCE-DERIVED; fix PROPOSED |
| WAV big-endian vs little-endian parsing (historical) | `voice/Pcm16WavReader.kt` | Fixed in `add503a53` per history; current file is little-endian |
| Voice speaking-state job comparison (historical) | `voice/VoiceOutputPath.kt` | Fixed in `add503a53` per history |

These are real code shapes in the checkout, but none was executed, built, or observed on device.

---

## 3. Defects confirmed by the APK's own manifest (authoritative)

The installed APK declares these as **not** achieved (see DEVICE_EVIDENCE_LOG.md §6):
- cloud reasoning provider
- offline model installed and loaded
- physical-device install verified (flag)
- arbitrary Android source rebuild
- autonomous native APK replacement
- developmental learning acceptance
- Egyptian Arabic voice quality on device
- ChatGPT MCP task proposal ingress / status query
- owner-gated external task intake
- physical-device task ingress
- owner-approved package repair
- longitudinal per-package resource history
- Shizuku helper-process cleanup

---

## 4. Proposed fixes (NOT implemented)

| Proposal | Target | State |
|----------|--------|-------|
| Dynamic `EXTRA_PREFER_OFFLINE` | `FridaySpeechRecognizer.kt` | Written locally, **uncommitted**, not built/tested |
| Owner-controlled service stop (`disableAndJoinExternal`) | runtime | NOT written |
| Live Control client `reset()` on grant disable | livecontrol | NOT written |
| Gate health checks on model-loaded state | ModelManager | NOT written |
| Consumer-tied telemetry with self-termination | ShizukuMemoryTelemetry | NOT written |
| Executor `shutdownExecutors()` on background | FridayApplication | NOT written |

No commit, build, test, or push was performed for any proposal.

---

## 5. Limitations of this catalog

- No runtime probe of Friday succeeded, so no "this fails on the handset" claim is made beyond the APK manifest's own declarations.
- Memory/RAM failures are **not** quantified (cannot read Friday's PSS/RSS).
- Severity here reflects impact on the owner's goal, not a measured incident.

---

## 6. Dated session evidence (2026-12-12) and source defects S1–S7

### 6.1 Dated device-verified evidence

- Helper repair: 40 stale `:device-capability` shell-uid (uid=shell, PPID 1) processes killed via rish; free 113 MB (→ 862 MB); after only one legitimate helper.
- Version truth: installed 1.0.1410 / versionCode 2410; staged ZIPs 2286–2382 are older downgrades; base.apk sha256 `12b19d64...6d2ce0`; embedded source revision `444ddac...`; repo HEAD `c821078...`; only uncommitted diff: `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` (pre-existing).
- Model import: Qwen3-0.6B-Q4_K_M-reasoning.gguf (396,704,416 bytes, sha256 `b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e`) imported via Model Manager "Import any GGUF model"; registered "Qwen3 0.6B Instruct Awq · qwen3", 310 tensors, chat template FNV-1a `0x25c53352722a3ce6`; import id `imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79`; stored in app-private filesDir/models/imported.
- Turn routing (friday-incident-turn3.json pattern): ROUTE_SELECTED route=MODEL, MODEL_REQUEST_STARTED, COGNITION_STARTED, UPA_TRANSITION experience.capture SUCCEEDED (4 ms), UPA_TRANSITION cognition.integrator FAILED (~6.2–7.2 s, failure_code OTHER), UPA_TRANSITION expression.local SUCCEEDED, LOCAL_FALLBACK_SELECTED / LOCAL_FALLBACK (route MODEL_FREE), TURN_SETTLED SUCCEEDED; reply was local-expression word-salad; "Last neural model that generated a response: none recorded".
- Resource gate: at turn time low_memory=false, available 2322 MB > threshold 452 MB; no recent OOM kill in 15-min window (last kill 04:30, OOM_RECOVERY_WINDOW_MS=15 min) -> isResourceConstrained false -> cognition.integrator chosen (not cognition.resource_conservative); the ~6–7 s failure is inside engine.process, not resource gating.
- Watchdog failures (3500 ms) at ~00:12:43 and ~05:45:34; memory pressure during model load (MemFree ~170 MB, MemAvailable ~1.86 GB) killed system apps (downloads, messaging, gms).
- Continuity: am force-stop + relaunch via `am start -n ai.friday.assistant/.MainActivity`; identity UUID `e9fecc18-4d17-4709-a473-ecaeeff7bf1d` preserved; experiences 16; associations 508 after relaunch (an earlier report recorded 460; later turns added associations).
- 127.0.0.1:8080 closed (no llama-server /embedding listener); NeuralEmbeddingProvider configured for http://127.0.0.1:8080 /embedding.

### 6.2 Source defects S1–S7 (source defect to hand to engineering)

| ID | Defect | Pointer | Status |
|----|--------|---------|--------|
| S1 | UPA organ failure capture loses exception class, message, stack (safeFailureCode -> "OTHER") | UPA catch -> `safeFailureCode(problem)` | source defect to hand to engineering |
| S2 | `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns though a local model is loaded and route chose MODEL; exception is untyped; all turns fall back to local expression; "Last neural model that generated a response: none recorded" | `engine.process` (CognitiveEngine.process) | source defect to hand to engineering |
| S3 | Main-thread liveness watchdog failures (3500 ms) at ~00:12:43 and ~05:45:34 | main-thread liveness watchdog | source defect to hand to engineering |
| S4 | Memory pressure during model load kills system apps (downloads, messaging, gms) | LMK during model load | source defect to hand to engineering |
| S5 | NeuralEmbeddingProvider points at http://127.0.0.1:8080 /embedding but no server listens | NeuralEmbeddingProvider | source defect to hand to engineering |
| S6 | Piper English US (Amy) TTS pack missing; no auto-provisioning path found | VoiceService | source defect to hand to engineering |
| S7 | Synthetic loopback STT accuracy poor; only simple utterances recognized | synthetic loopback STT | source defect to hand to engineering |

No fix is claimed for any of these; none has been implemented, built, or committed.

---

*All rows carry an evidence class. Nothing is asserted as fixed, built, committed, or pushed unless the APK itself proves it. See DEVICE_EVIDENCE_LOG.md for raw evidence.*
