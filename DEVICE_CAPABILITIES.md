# Friday — Device Capabilities Catalog
## Knowledge Base — On-Device Evidence

**Generated:** 2026-12-12
**Investigator role:** on-device knowledge investigator (not repository engineer)
**Installed app:** `ai.friday.assistant`, base APK 55,120,602 bytes, SHA-256 `12b19d64…6d2ce0`, built from git revision `444ddacac`
**Device:** realme RMX3472, Android 14 (API 34), Qualcomm SM6375, 8 cores, ~7.23 GiB RAM
**Primary evidence:** the installed APK's own `assets/capability_manifest.json` (§6 of DEVICE_EVIDENCE_LOG.md), plus `unzip -l` of native libs/assets. Source-name references are from the local checkout and are labelled as such — they are not proof of what runs.

Legend: **PACKAGED** = present in the installed APK · **SOURCE-WIRED** = a path exists in the local checkout · **DECLARED** = claimed in the APK's manifest · **RUNNING** = observed at runtime (NOT obtainable from this sandbox) · **DEVICE-VERIFIED** = exercised on the handset (NOT performed here).

---

## 1. Capability status matrix (installed build's own declaration + APK contents)

| Capability | APK manifest says | APK contents confirm | Device-verified |
|-----------|-------------------|----------------------|-----------------|
| Android application identity | true | base.apk installed | yes (installed) |
| Process-isolated inference path | true | `:inference` service in manifest; asm worker libs | no |
| In-app GGUF inference backend | true | libfriday_asm_worker*.so | no |
| Resource-aware model admission | true | — | no |
| Packaged source-symbol index | true | assets/friday | no |
| Application self-study | true | — | no |
| Permanent production signing configured | true | v2/v3 signing block (no JAR sig files) | partially (APK installs) |
| Whole-device CPU/process sampling | true | — | no |
| Whole-device installed-package inventory | true | — | probing shell could not use it |
| Whole-device AppOps audit | true | — | no |
| Shizuku kernel telemetry cross-process | true | ShizukuProvider in manifest | no |
| Shizuku helper-process inventory | true | — | no |
| Cloud reasoning provider configured | **false** | CloudModelRouter empty provider list | n/a |
| Offline model installed and loaded | **false** | no model pack in assets/models_bundled (only vision) | n/a |
| Physical-device install "verified" flag | **false** | (APK is installed; flag is stage-1 stale) | contradictory |
| Arbitrary Android source rebuild | false | — | n/a |
| Autonomous native APK replacement | false | — | n/a |
| Developmental learning acceptance proven | false | — | n/a |
| Egyptian Arabic voice quality device-verified | false | — | n/a |
| ChatGPT MCP task proposal ingress | false | retired per manifest | n/a |
| ChatGPT MCP task status query | false | retired per manifest | n/a |
| Owner-gated external task intake | false | retired per manifest | n/a |
| Physical-device task ingress verified | false | — | n/a |
| Owner-approved package repair | false | — | n/a |
| Longitudinal per-package resource history | false | — | n/a |
| Shizuku helper-process cleanup | false | reports only, no termination | n/a |

---

## 2. Voice and speech

| Capability | Evidence | Status |
|-----------|----------|--------|
| Platform SpeechRecognizer port | `FridaySpeechRecognizer` (local checkout) | SOURCE-WIRED |
| On-device vs system recognizer selection | local checkout has dynamic `useOnDeviceRecognizer` edit (uncommitted) | SOURCE-WIRED, uncommitted |
| Moonshine local ASR | `libonnxruntime.so` 25.8 MB packaged | PACKAGED |
| sherpa-onnx TTS/ASR | libsherpa-onnx-{c,cxx,jni}.so packaged | PACKAGED |
| Voice interaction service | `FridayVoiceInteractionService` exported; voice-interaction-service XML | PACKAGED / DECLARED |
| Voice session service | `FridayVoiceInteractionSessionService` in `:voiceassistant` | PACKAGED |
| Microphone lifecycle on device | APK manifest explicitly does **not** certify it | UNVERIFIED |
| Egyptian Arabic quality | APK manifest: false | UNVERIFIED |
| Wake-word reliability | APK manifest: not certified | UNVERIFIED |
| End-to-end interruption latency | APK manifest: not certified | UNVERIFIED |

Note: the one real source change in this session is an uncommitted edit to `FridaySpeechRecognizer.kt` making `EXTRA_PREFER_OFFLINE` dynamic. It is **not** part of the installed APK (which is older, from `444ddacac`) and is **not** committed or pushed.

---

## 3. Model runtime and inference

| Capability | Evidence | Status |
|-----------|----------|--------|
| Process-isolated inference (`:inference`) | APK manifest true; InferenceService | DECLARED/PACKAGED |
| AArch64 asm worker | libfriday_asm_worker.so + _fast.so | PACKAGED |
| GGUF import into private vault | APK manifest limitation text | SOURCE-WIRED |
| Resource-governed admission (NAE) | APK manifest true | DECLARED |
| Ollama backend | present in repo for legacy/test only per manifest | NOT production |
| llama.cpp adapter | optional adapter; not proof of server | NOT production |
| Cloud reasoning | empty provider list per manifest | NOT configured |
| A model installed and loaded | APK manifest: false | NOT installed (model imported on device 2026-12-12; see dated update §7) |

---

## 4. Vision and camera (corrected)

| Capability | Evidence | Status |
|-----------|----------|--------|
| Face detection | libface_detector_v2_jni.so (8.5 MB) + assets/models_bundled/blazeface.tfl, fssd_*.tflite, fssd_anchors* | PACKAGED |
| Eye-closed / contour models | BCLjoy/BCLlefteyeclosed/BCLrighteyeclosed .emd, contours.tfl, LMprec_600.emd | PACKAGED |
| Image processing | libimage_processing_util_jni.so | PACKAGED |
| `CAMERA` permission | declared in AndroidManifest | DECLARED |
| Live camera UI path exercised | not observed (sandbox cannot see UI) | UNVERIFIED |

**Correction:** earlier catalogs stated "camera unused / no code path". The APK plainly ships face/vision model assets and a native face detector. The truthful status is **packaged, device-verification unknown** — not "absent".

---

## 5. Persistence, services, Shizuku, Live Control

| Capability | Evidence | Status |
|-----------|----------|--------|
| Foreground runtime service | FridayRuntimeService; manifest types | PACKAGED |
| Microphone FGS type | FOREGROUND_SERVICE_TYPE_MICROPHONE | DECLARED |
| Special-use FGS type | FOREGROUND_SERVICE_SPECIAL_USE | DECLARED |
| Boot restart receiver | FridayRuntimeBootReceiver | PACKAGED |
| "Keep Friday Alive" toggle | source path; runtime state unknown | SOURCE-WIRED, state UNKNOWN |
| Live Control outbound WebSocket | APK manifest limitation text | DECLARED |
| Live Control typed engineering ops | allowlisted + separate owner grant per manifest | DECLARED |
| Shizuku provider (`${appId}.shizuku`) | manifest | PACKAGED |
| Shizuku UserService non-daemon + destroy path | APK manifest limitation text | DECLARED |
| Shizuku stale-helper reporting (no auto-kill) | APK manifest limitation text | DECLARED |
| Notification listener | FridayNotificationListener | PACKAGED |
| Accessibility service | FridayAccessibilityService (window content + gestures) | PACKAGED |
| WorkManager update worker | FridayUpdateWorker (24h) | SOURCE-WIRED |

Runtime state (enabled/disabled) for every row above is **unknown** because the sandbox cannot read Friday's settings or processes.

---

## 6. What cannot be claimed from this device evidence

- Any PSS/RSS/heap number for Friday (`ps`, `dumpsys`, `/proc` for other UIDs blocked).
- Whether any Friday service is currently running or any notification is shown.
- Battery drain or thermal behavior attributable to Friday (only whole-device thermal zones, ~40 °C sampled on zones 10/11).
- That the uncommitted voice edit, or any proposed RAM change, is in the installed app.

---

## 7. Dated session update — 2026-12-12 (model import, model tier truth, turn routing, TTS/STT)

### Model import (Model Manager "Import any GGUF model")

| Item | Value |
|---|---|
| Model file | `Qwen3-0.6B-Q4_K_M-reasoning.gguf` (396,704,416 bytes, sha256 `b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e`) |
| Import method | Model Manager "Import any GGUF model" (SAF, local-only) |
| Registered name | "Qwen3 0.6B Instruct Awq · qwen3" |
| Tensors | 310 |
| Chat template | FNV-1a `0x25c53352722a3ce6` (allowlisted) |
| Import id | `imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79` |
| Storage | app-private filesDir/models/imported |

### Model tier truth (Model Manager "OFFLINE INFERENCE TRUTH")

| Tier | State |
|---|---|
| Resident | LOADED · qwen3-0.6b |
| Reasoning | LOADED · imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79 |
| Voice | not loaded |
| Vision | not loaded |
| "Last neural model that generated a response" | none recorded |
| Legacy provider profile | HEURISTIC |

The 2B model (1,211 MB) is already in the vault and is **NOT** loaded (exceeds `recommended_model_max_bytes` 932,483,657).

### Turn behavior

- Turns with recognized input route to `MODEL`, but `cognition.integrator` fails after ~6.2–7.2 s (failure_code `OTHER`), then the turn falls back to a model-free local expression (word-salad replies).
- No neural response is ever recorded; "Last neural model that generated a response" stays "none recorded".

### Voice / TTS and STT

- Offline system TTS is ready (en-gb-x-gba-local, quality high); AudioTrack playback verified.
- Piper Amy (English US) pack is missing: VoiceService logged "voice synthesis failed (piper): model unavailable"; falls back to offline system TTS.
- Synthetic loopback STT (termux-tts-speak) accuracy is poor; only simple utterances recognized; an in-app voice loop is needed for real STT accuracy.

### Source defects (source defect to hand to engineering)

- **S1** — UPA organ failure capture loses exception class, message, stack (only `safeFailureCode(problem)` recorded; failure evidence has no exception text/stack).
- **S2** — `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns even though a local model is loaded; every turn falls back to model-free local expression.
- **S3** — Main-thread liveness watchdog failures (3500 ms) observed ~00:12:43 and ~05:45:34.
- **S4** — Memory pressure during model load kills system apps (downloads, messaging, gms).
- **S5** — NeuralEmbeddingProvider points at http://127.0.0.1:8080; no server listens; embed calls fail.
- **S6** — Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- **S7** — Synthetic loopback STT accuracy poor; only simple utterances recognized.

---

*All capability rows are grounded in the installed APK (`unzip`/`pm path`/`sha256sum`) or the APK's own manifest. No memory or runtime claim is made that the sandbox could not measure. See DEVICE_EVIDENCE_LOG.md for raw commands and outputs.*
