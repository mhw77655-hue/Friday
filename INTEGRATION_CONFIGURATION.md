# Friday — Integration Configuration Catalog
## Knowledge Base — On-Device Evidence

**Generated:** 2026-12-12
**Installed app:** `ai.friday.assistant`, built from `444ddacac` (AntiGem integration commit)
**Device:** realme RMX3472, Android 14
**Evidence classes:** DEVICE-VERIFIED (APK/manifest/storage) vs SOURCE-WIRED (local checkout) vs UNVERIFIED (needs a runtime probe the sandbox cannot do). No secrets are reproduced — only presence/absence of configuration.

---

## 1. AntiGem and agent bridge

| Item | Evidence | Status |
|------|----------|--------|
| AntiGem local coding workspace integrated | installed APK git revision = `444ddacac` "feat(android): integrate AntiGem local coding workspace" | DEVICE-VERIFIED (build provenance) |
| Bridge/hub port locking | local checkout commits `cb0d50b85`, `82b7f15ba` (port 1236) | SOURCE-WIRED |
| AGY Hub / IDE Bridge | sandbox host runs `agy_ide_br`, `agy`, `codex` processes | DEVICE-VERIFIED (sandbox side) |
| AntiGem bridge client ↔ Friday | `integration/antigem/*` in local checkout | SOURCE-WIRED, runtime UNVERIFIED |
| Agent task channel from More Sheet | local source | SOURCE-WIRED, runtime UNVERIFIED |

The installed app was literally built on the AntiGem integration commit — that is the strongest device-side fact about AntiGem. Whether the bridge is connected *right now* is not observable.

---

## 2. Shizuku

| Item | Evidence | Status |
|------|----------|--------|
| `ShizukuProvider` exported, `${applicationId}.shizuku` | manifest | PACKAGED |
| Privileged API `rikka.shizuku.privileged.api` | manifest queries | PACKAGED |
| Kernel telemetry cross-process | APK manifest capability = true | DECLARED |
| Helper-process inventory | APK manifest capability = true | DECLARED |
| Helper-process cleanup | APK manifest capability = **false** (report-only) | DECLARED |
| UserService non-daemon + destroy/unbind, released on background when Live Control disabled | APK manifest limitation text | DECLARED |
| Stale same-name shell processes possible | Shizuku server issue #2603 (cited by APK manifest) | DECLARED |
| Owner enrollment current state | not readable (settings/pm blocked) | UNKNOWN |

---

## 3. Live Control

| Item | Evidence | Status |
|------|----------|--------|
| Transport | one device-authenticated outbound WebSocket (APK manifest) | DECLARED |
| Read-only inspection snapshots | allowlisted + privacy-minimised (APK manifest) | DECLARED |
| Typed engineering ops | operation allowlist + separate owner engineering grant (APK manifest) | DECLARED |
| `client.isRunning` / grant state | source path in local checkout | SOURCE-WIRED |
| Current enabled/connected state | not readable | UNKNOWN |
| 15-minute expiry / PR #309 replacement | prior delivery narrative, not device-verified | UNVERIFIED |

The APK manifest explicitly says connection authentication does **not** prove snapshot freshness or runtime availability.

---

## 4. Model providers

| Provider | Evidence | Status |
|----------|----------|--------|
| In-app GGUF (process-isolated) | capability true + asm worker libs | PACKAGED/DECLARED |
| AArch64 asm backend | libfriday_asm_worker*.so | PACKAGED |
| ONNX runtime | libonnxruntime.so 25.8 MB | PACKAGED |
| sherpa-onnx | libsherpa-onnx-*.so | PACKAGED |
| Ollama backend | legacy/test only per APK manifest | NOT production |
| llama.cpp adapter | optional; presence ≠ running server per manifest | NOT production |
| Cloud reasoning | empty provider list per APK manifest | NOT configured |
| Model installed/loaded | APK manifest: offline_model_installed_and_loaded = **false** | NOT installed |

---

## 5. Device build staging (storage evidence)

`/sdcard/Download` contains owner-staged signed releases:
- `friday-signed-release-1286.zip` … `-1382.zip` (~53.8 MB each, Dec 11)
- `Friday_AntiGem_Integration___1_.txt`, `(1).txt`
- `Friday-End-of-Year-Delivery-Report.md` (earlier export)

These build numbers (1286–1382) are newer than the installed APK build provenance, implying newer builds exist on-device but the installed one is from `444ddacac`.

---

## 6. Workflow integrations (source-wired)

| Integration | Local source | Runtime |
|-------------|--------------|---------|
| WorkManager update check (24 h) | `FridayUpdateWorker` | UNVERIFIED |
| First-launch check | UNIQUE_INITIAL_WORK | UNVERIFIED |
| Diagnostics / Shizuku telemetry | `ShizukuMemoryTelemetry`, `PhoneMemoryPressureAnalyzer` | UNVERIFIED |
| One Friday / continuity | `FridayIndividual`, `MemoryConsolidationLoop` | UNVERIFIED |
| Environment profiles | `LiquidEnvironmentManager` | UNVERIFIED |
| Bootstrap | `BootstrapManager` | UNVERIFIED |

---

## 7. Configuration truth summary

- Cloud reasoning: **not configured** (device-verified via manifest).
- Offline model: **not installed** (device-verified via manifest).
- Physical-device install flag: **false** in the app's own manifest even though the APK is installed — i.e., the app's stage-1 flag is stale/conservative, and the manifest's `evidence_semantics` warns it is source-level only.
- No secret values were read or reproduced. Package metadata and settings were blocked; only `pm path` (package resolution) worked.

---

## 8. 2026-12-12 session device evidence

### 8.1 Shizuku (2026-12-12)
- Shizuku: running, granted (rish uid=2000 shell).
- GitHub credential: present (value redacted).
- Public issue: https://github.com/mhw77655-hue/Friday/issues/465 (contains Shizuku UID 2000 + credential presence only).

### 8.2 Live Control (2026-12-12)
- Live Control: OFF (engine READY, 21 records, pairing present, MODEL IMPORT IDLE 0 MB).
- Enabling it was NOT done (it opens an outbound cloud tunnel).

### 8.3 Permissions (2026-12-12)
| Item | Evidence | Status |
|------|----------|--------|
| Battery-optimization whitelisted; standby bucket 5 | device settings | DEVICE-VERIFIED |
| CAMERA / RECORD_AUDIO / POST_NOTIFICATIONS | granted | DEVICE-VERIFIED |
| WRITE_SETTINGS | false | DEVICE-VERIFIED |
| REQUEST_INSTALL_PACKAGES | false | DEVICE-VERIFIED |
| voice_interaction_service | empty | DEVICE-VERIFIED |
| assistant settings | empty | DEVICE-VERIFIED |
| Accessibility | not present / not enabled | DEVICE-VERIFIED |
| Notification listener | not registered | DEVICE-VERIFIED |
| Notifications access (runtime permission) | not granted | DEVICE-VERIFIED |

### 8.4 Network (2026-12-12)
- wifi on; no llama-server listener on 127.0.0.1:8080 (port closed).

### 8.5 External reasoning (OpenAI external reasoning) (2026-12-12)
- External reasoning: not connected.

### 8.6 Source defects to hand to engineering (2026-12-12)
- S1: UPA catch records only `safeFailureCode(problem)` -> "OTHER"; failure evidence has no exception class/message/stack.
- S2: `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns even though a local model is loaded and route chose MODEL; exception is untyped; every turn falls back to model-free local expression; "Last neural model that generated a response" stays none.
- S3: Main-thread liveness watchdog failures (3500 ms) observed ~00:12:43 and ~05:45:34 (during model load window).
- S4: memory pressure during model load kills system apps (com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms).
- S5: NeuralEmbeddingProvider points at http://127.0.0.1:8080 (llama-server /embedding) but no server listens; embed calls fail (connect refused) -> memory retrieval degrades.
- S6: Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- S7: Synthetic loopback STT accuracy poor; only simple utterances recognized; in-app voice loop needed for real STT accuracy evidence.

---

*Integrations are described by evidence class. Nothing here asserts that a connection is live, that a model is loaded, or that any repository change was made. See DEVICE_EVIDENCE_LOG.md for raw commands.*
