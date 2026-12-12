# Friday — Unverified Capabilities Catalog
## Knowledge Base — On-Device Evidence

**Generated:** 2026-12-12
**Installed app:** `ai.friday.assistant`, built from `444ddacac`
**Device:** realme RMX3472, Android 14 (API 34), Snapdragon SM6375, ~7.23 GiB RAM

This file lists capabilities that are **packaged or source-wired but not verified on the handset**, and capabilities that are **declared false** by the installed build. "Verified" here means either (a) proven from the APK/manifest/storage, or (b) exercised at runtime — the latter was largely impossible from this sandbox.

---

## 1. Why most runtime capabilities are unverified

The investigator shell runs as untrusted app UID `u0_a2347`. Blocked:
- `ps` for other UIDs (only 12 sandbox processes visible)
- `dumpsys` for Friday (needs `android.permission.DUMP`)
- `pm list packages` / cross-user settings (`INTERACT_ACROSS_USERS`)
- `/proc/net/*`, battery sysfs

Worked: `pm path` / `cmd package path` (specific package resolution), `unzip` of the installed APK, `/proc/meminfo` (device-wide), `/sdcard/Download` listing.

Consequence: no PSS/RSS, no service state, no microphone state, no socket list, and no UI observation of Friday.

---

## 2. Voice and speech — UNVERIFIED

| Capability | Why unverified | What would verify it |
|-----------|----------------|----------------------|
| End-to-end voice turn on device | No UI/mic/process access | Owner runs a turn on the handset |
| Platform STT with/without on-device pack | Uncommitted fix not built; pack state unknown | Build + test on device |
| Moonshine local ASR | ONNX lib packaged, but no offline model installed per APK manifest | Import a model, run STT |
| sherpa-onnx TTS/voice output | Libs packaged; TTS model presence unknown | Play a turn |
| Egyptian Arabic ASR/TTS quality | APK manifest: false | Arabic acceptance test |
| Wake-word reliability | APK manifest: not certified | Device test |
| Interruption latency / barge-in | APK manifest: not certified | Device test |
| Voice session service binding | POSIX completion unknown | Runtime bind test |

---

## 3. Model and inference — UNVERIFIED

| Capability | Why unverified | Notes |
|-----------|----------------|-------|
| A model installed and loaded | APK manifest says false | Model imported on device via Model Manager "Import any GGUF model" (Qwen3-0.6B); see dated update §10 |
| NAE admission ALLOW/DENY/DEGRADE behaviour | Not executable here | Needs imported model + live budget |
| KV-cache persistence / eviction | Not observable | Would need device profiling |
| Multi-model switching | Not observable | — |
| Q5/F16 on AArch64 asm | Libs packaged | Load test needed |
| Token-generation latency / thermals | Not measurable | Thermal zones only whole-device (~40 °C) |
| Cloud reasoning | APK manifest false | Empty provider list |

---

## 4. Integration — UNVERIFIED

| Capability | Why unverified |
|-----------|----------------|
| AntiGem bridge live connection | Sandbox runs bridge binaries but Friday↔bridge link not observable |
| AGY Hub diagnostics content | UI unreachable |
| Live Control WebSocket live | No process/socket access; state unknown |
| Live Control typed engineering ops | Needs owner grant + allowlist; unverified |
| Shizuku enrollment + per-op privilege | settings/pm blocked; enrollment unknown |
| Shizuku telemetry snapshots | Runtime not observable |
| REA / Builder execution | APK manifest: bounded declarative tools only |
| Cloud relay / PR #309 | Not device-verified |

---

## 5. Vision / camera — PACKAGED, UNVERIFIED runtime

| Capability | Evidence | Status |
|-----------|----------|--------|
| Face detection (blazeface/FSSD) | libface_detector_v2_jni.so + assets/models_bundled | PACKAGED |
| Eye-closed/contour models | .emd/.tfl assets | PACKAGED |
| Live camera UI path | Not observed | UNVERIFIED |
| `CAMERA` permission granted | Not readable | UNKNOWN |

---

## 6. Runtime / persistence / memory — UNVERIFIED

| Capability | Why unverified |
|-----------|----------------|
| Friday idle PSS/RSS | `dumpsys`/`/proc` blocked |
| Foreground-service running state | Not observable |
| "Keep Friday Alive" current flag | settings unreadable |
| Live Control current grant | settings unreadable |
| Shizuku helper processes present/stale | `ps` scoped to sandbox |
| Executor pool thread counts | Not observable |
| Memory-pressure response | Needs device trim trigger |
| Identity/continuity across restart | APK manifest: developmental acceptance false |
| Same-key update/rollback | Not device-tested |

---

## 7. Security / privacy — UNVERIFIED

| Capability | Why unverified |
|-----------|----------------|
| `WRITE_SETTINGS` actual use | Purpose undocumented; runtime unknown |
| Notification listener behaviour | Not observable |
| Accessibility window content/gestures | Not observable |
| Mic indicator visibility | Not observable |
| Secret handling in Live Control | Sandbox must not and did not read secrets |

---

## 8. Capabilities declared FALSE by the installed build (authoritative)

From `assets/capability_manifest.json`:
cloud_reasoning_provider_configured, offline_model_installed_and_loaded, physical_device_install_verified, arbitrary_android_source_rebuild, autonomous_native_apk_replacement, developmental_learning_acceptance_proven, egyptian_arabic_voice_quality_device_verified, chatgpt_mcp_task_proposal_ingress, chatgpt_mcp_task_status_query, owner_gated_external_task_intake, physical_device_task_ingress_verified, owner_approved_package_repair, longitudinal_per_package_resource_history, shizuku_helper_process_cleanup.

These are the app's own declarations, not this investigator's opinion.

---

## 9. What WOULD let a future session verify more

1. A shell context with `DUMP` / cross-user rights (or owner-run `adb`) to read `dumpsys meminfo`, `dumpsys activity services`, `pm list packages`, and settings.
2. An imported GGUF model to exercise admission/inference.
3. Owner-run voice turns to verify STT/TTS/Arabic.
4. Live Control pairing to verify the WebSocket and typed ops.
5. Shizuku enrollment to verify per-op privilege and helper reporting.

None of these were available, so none is claimed.

---

## 10. Dated session update — 2026-12-12 (model import, model tier truth, turn routing, TTS/STT)

Verified on device this session (from friday-session-facts.md). These rows reflect device evidence; see also DEVICE_CAPABILITIES.md §7 for the same facts.

### Model import and model tier truth

| Item | Value |
|---|---|
| GGUF import | `Qwen3-0.6B-Q4_K_M-reasoning.gguf` (396,704,416 bytes, sha256 `b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e`), imported via Model Manager "Import any GGUF model" (SAF, local-only) |
| Registered name | "Qwen3 0.6B Instruct Awq · qwen3"; 310 tensors; chat template FNV-1a `0x25c53352722a3ce6` (allowlisted) |
| Import id | `imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79`; stored in app-private filesDir/models/imported |
| Model tier truth (Model Manager "OFFLINE INFERENCE TRUTH") | Resident: LOADED · qwen3-0.6b; Reasoning: LOADED · imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79; Voice: not loaded; Vision: not loaded |
| "Last neural model that generated a response" | none recorded |
| Legacy provider profile | HEURISTIC |
| 2B model | 1,211 MB, already in vault, NOT loaded (exceeds `recommended_model_max_bytes` 932,483,657) |

### Turn behavior

- Turns with recognized input route to `MODEL`, but `cognition.integrator` fails after ~6.2–7.2 s (failure_code `OTHER`), then the turn falls back to a model-free local expression (word-salad replies).
- No neural response is ever recorded.

### Voice / TTS and STT

- Offline system TTS ready (en-gb-x-gba-local, quality high); AudioTrack playback verified.
- Piper Amy (English US) pack missing (VoiceService logs "voice synthesis failed (piper): model unavailable"); falls back to offline system TTS.
- Synthetic loopback STT (termux-tts-speak) accuracy poor; only simple utterances recognized; in-app voice loop needed for real STT accuracy.

### Source defects (source defect to hand to engineering)

- **S1** — UPA organ failure capture loses exception class, message, stack (only `safeFailureCode(problem)` recorded; failure evidence has no exception text/stack).
- **S2** — `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns even though a local model is loaded; every turn falls back to model-free local expression.
- **S3** — Main-thread liveness watchdog failures (3500 ms) observed ~00:12:43 and ~05:45:34.
- **S4** — Memory pressure during model load kills system apps (downloads, messaging, gms).
- **S5** — NeuralEmbeddingProvider points at http://127.0.0.1:8080; no server listens; embed calls fail.
- **S6** — Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- **S7** — Synthetic loopback STT accuracy poor; only simple utterances recognized.

---

*Every row states why it is unverified. Rows declared false come verbatim from the installed APK's manifest. No capability is upgraded to "working" without device evidence. See DEVICE_EVIDENCE_LOG.md.*
