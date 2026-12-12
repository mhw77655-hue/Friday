# Friday Android Application — Knowledge Base
## Application Map

**Package:** `ai.friday.assistant`  
**Application ID:** `ai.friday.assistant`  
**Installed build provenance:** base APK built from git revision `444ddacac`; APK SHA-256 `12b19d64…6d2ce0`; size 55,120,602 bytes. Verified from the device: versionName `1.0.1410`, versionCode `2410`, targetSdk `36`, appId `10276`. Embedded source revision `444ddacac`; repo HEAD `c821078ba`. Only uncommitted repo diff: `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` (pre-existing). Staged ZIPs 2286-2382 are older (version < 1.0.1410) -> not installed.  
**Deployment:** Installed on the handset (verified via `pm path`); signed with production signing scheme (v2/v3 block present; APK's manifest declares `permanent_production_signing_configured=true`)  
**Local source checkout:** `mobile/app/` at `c821078ba` — this is **newer** than the installed build (`444ddacac`). Source references below come from this checkout and are not proof of what the handset runs.

---

## 1. COMPONENT OVERVIEW

### 1.1 Declared Components (AndroidManifest.xml)

| Component Type | Component Name | Process | Export | Description |
|---------------|---------------|---------|--------|-------------|
| **activity** | `MainActivity` | (main) | `true` | Launcher activity; main UI entry point; handles SEND intents |
| **activity** | `FridayPackageInstallStatusActivity` | (main) | `false` | Package install status; excluded from recents; translucent theme |
| **service** | `FridayRuntimeService` | (main) | `false` | Sticky foreground service; persistence runtime; microphone capture; notification channel |
| **service** | `VoiceService` | `:voice` | `false` | Voice process service; microphone capture and processing |
| **service** | `InferenceService` | `:inference` | `false` | Native GGUF inference process; model weights and token generation |
| **service** | `FridayVoiceInteractionService` | `:assistant` | `true` (exported) | Voice interaction service; BIND_VOICE_INTERACTION; voice UI pipeline |
| **service** | `FridayVoiceInteractionSessionService` | `:voiceassistant` | `true` (exported) | Voice interaction session service; BIND_VOICE_INTERACTION |
| **service** | `FridayAccessibilityService` | (main) | `true` (exported) | Accessibility service; BIND_ACCESSIBILITY_SERVICE; phone control |
| **service** | `FridayNotificationListener` | (main) | `true` (exported) | Notification listener service; BIND_NOTIFICATION_LISTENER_SERVICE |
| **receiver** | `FridayRuntimeBootReceiver` | (main) | `false` | Boot completed and package replaced receiver |
| **service** | `SystemForegroundService` | (main) | merged | WorkManager data sync foreground service |
| **provider** | `ShizukuProvider` | (main) | `true` (exported) | Shizuku Binder provider; `${appId}.shizuku` authorities |

### 1.2 Process Model

| Process Name | PID Namespace | Key Components | Observed Behavior |
|-------------|--------------|----------------|------------------|
| **main (assistant)** | `uid 10161` (approx) | FridayApplication, FridayRuntimeService, ModelManager, LiveControl, CompanionCore, MainActivity, voice interaction session | Primary UI process; owns identity, memory, conversation state; renders UI; hosts Shizuku binder |
| **:voice** | Separate UID | VoiceService, VoiceOrganismHost, FridayMic, VAD, TTS synthesis (Kokoro/Sherpa) | Isolated process for voice-native models; crash-prone native work; microphone capture; audio output via AudioTrack |
| **:inference** | Separate UID | InferenceService, ProcessIsolatedModelBackend, GGUF model weights, native inference (AArch64 asm) | Isolated process for model inference; native libload; KV cache; model admission |

### 1.3 Permissions Declared in Manifest

| Permission | Purpose | Evidence |
|-----------|---------|----------|
| `RECORD_AUDIO` | Microphone capture for voice input | Required for `FridayRuntimeService` microphone start; `FridayVoiceInteractionService` |
| `FOREGROUND_SERVICE` | Foreground service base | Required for `FridayRuntimeService` |
| `FOREGROUND_SERVICE_MICROPHONE` | Microphone foreground service type | Android 11+; tied to `FridayRuntimeService` |
| `FOREGROUND_SERVICE_DATA_SYNC` | Data sync foreground type | WorkManager `SystemForegroundService` |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Special use foreground type | `FridayRuntimeService` `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`; persistent runtime + inspection connections |
| `CAMERA` | Camera/vision access | Declared in manifest; installed APK **also ships** face/vision model assets (blazeface, FSSD, eye-closed) and `libface_detector_v2_jni.so`; runtime camera UI path unconfirmed |
| `POST_NOTIFICATIONS` | Notification posting | Required for foreground service notification |
| `WRITE_SETTINGS` | Write system settings | Unusual; purpose needs documentation |
| `ACCESS_NETWORK_STATE` | Network state detection | Required for model admission and Live Control |
| `INTERNET` | Internet access | Required for Live Control cloud relay, model import |
| `RECEIVE_BOOT_COMPLETED` | Boot start | FridayRuntimeBootReceiver |
| `WRITE_SETTINGS` | System settings write | Unusual; purpose needs documentation |

### 1.2.2 Query Resolution

| Query Type | Resolved Component |
|-----------|-------------------|
| `android.speech.RecognitionService` | `FridayVoiceInteractionService` (exported) |
| `moe.shizuku.privileged.api` | `ShizukuProvider` (exported) |
| `ai.antigem` | Shizuku bridge/agent integration |

---

## 2. NAVIGATION MAP

### 2.1 Launcher Entry

- **Component:** `MainActivity` (`android.intent.action.MAIN`, `android.intent.category.LAUNCHER`)
- **Entry point:** Tap Friday icon in app drawer or home screen widget
- **Initial screen:** `MainActivity` — home/embodiment surface

### 2.2 Main Navigation Destinations

From source inspection and delivery plan screen references:

| Screen | Purpose | Navigation From |
|--------|---------|----------------|
| **HomeScreen** | Main control surface; embodiment; quick actions | `MainActivity` launch |
| **Talk/Presence** | Voice interaction initiation; turn lifecycle | Home screen "Talk" FAB/button |
| **Model Manager** | Model admission, selection, vault management | Home screen "Model" or "Settings → Models" |
| **Body Coordinator** | Cognitive state; context building; turn pipeline | Settings or voice session |
| **Settings** | Application-wide configuration | Top-profile menu or system settings |
| **More** | Secondary actions; developer tools | Home screen "More" entry |
| **Voice Studio** | Reference voice synthesis; voice profile management | Settings → Voice Studio |
| **Environment** | Profile/custom profile management | Settings → Environment |
| **Home embodiment** | Physical/digital embodiment state | Home screen long-press or embodiment FAB |
| **Presence** | Living individual state; identity and memory | Home screen "Presence" entry |
| **Model Screen** | Model selection and import | Settings → Model |
| **Live Control** | External connection management | Settings → Live Control |
| **Diagnostics** | System health, memory, process diagnostics | Settings → Diagnostics |
| **Update** | APK update management | Settings → Update |
| **One Friday** | Internal state; entry parity; reflection | Settings → One Friday |

### 2.2.1 Voice Flow

```
Home → Talk → Microphone permission check → FridayVoiceInteractionService 
→ FridayMic.start() → VAD → ASR (Moonshine ONNX or platform STT) 
→ BodyCoordinator.turnPipeline → FridayEngine → TTS (Sherpa/Kokoro) 
→ VoiceOutputPath → AudioTrack → Friday voice playback
```

### 2.2.2 Model Flow

```
Settings → Model → Vault import → ModelManager.admit() → ModelBackend.init() 
→ :inference process loads GGUF → ModelManager.isTierLoaded() → BodyCoordinator 
→ CognitiveEngine → turn pipeline
```

### 2.2.3 Repair/Builder Flow

```
Settings → Builder → Fabricator → ObjectiveExecutionWorker 
→ REA investigation → candidate repair → new candidate promotion
```

---

## 3. PERMISSIONS MAP

| Permission | Required For | Granted At | Revocation Impact |
|-----------|-------------|------------|-------------------|
| `RECORD_AUDIO` | `FridayRuntimeService`, `FridayVoiceInteractionService` | First voice session start; Settings → Apps → Permissions | Voice input ceases; STT fails; app degrades gracefully |
| `FOREGROUND_SERVICE` | `FridayRuntimeService` | At install/first launch | Service cannot start; persistence disabled |
| `FOREGROUND_SERVICE_MICROPHONE` | `FridayRuntimeService` | Android 11+; tied to runtime enablement | Same as FOREGROUND_SERVICE |
| `FOREGROUND_SERVICE_DATA_SYNC` | WorkManager `SystemForegroundService` | WorkManager periodics | Cloud updates delayed; not critical |
| `FOREGROUND_SERVICE_SPECIAL_USE` | `FridayRuntimeService` | Owner-enabled "Keep Friday Alive" | Persistence runtime disabled; service stops |
| `CAMERA` | Declared; vision assets packaged | Face detector + blazeface/FSSD/eye models shipped in APK | Runtime camera UI unconfirmed; assets present (not "unused") |
| `POST_NOTIFICATIONS` | Foreground service notification | Android 13+ | Notification blocked; service still runs |
| `ACCESS_NETWORK_STATE` | Model admission, Live Control | At startup | No network-aware features fail closed |
| `INTERNET` | Live Control, model import | At startup | Cloud features disabled |
| `RECEIVE_BOOT_COMPLETED` | `FridayRuntimeBootReceiver` | At install | Persistence not restored after reboot unless owner re-enables |
| `WRITE_SETTINGS` | Unknown | Unknown | Potential system config modification |

---

## 4. PERSISTENCE AND IDENTITY

### 3.1 Identity Anchors

- **Signed release identity:** Permanent signing identity; monotonically increasing version codes; verified signed release manifests (delivery plan §3.3)
- **Installed-client boundary:** Model vault and imported model selection persisted through `ModelSelectionStore` and `ModelBundleVault` (delivery plan §3.3)
- **Experience continuity:** Experience → persistent internal change → changed later cognition/behaviour (delivery plan §2.1)

### 3.2 State Persistence Locations

| Data Type | Storage Location | Notes |
|-----------|-----------------|-------|
| Runtime preference (keep-alive) | `shared_prefs/friday_runtime.xml` | `FridayRuntimeController.PREFS` |
| Live Control grant | `shared_prefs/FridayLiveControlStore` | `FridayLiveControlStore` |
| Model vault root | `filesDir/models/imported/` or `modelSelectionStore.importedModelVaultRoot()` | Per `ModelManager.modelFiles()` |
| Turn diagnostics | `filesDir/turn_diagnostics.jsonl` | `FridayTurnDiagnostics` |
| Crash journal | `filesDir/crash_journal` | `CrashJournal` |
| Shizuku telemetry | `filesDir/diagnostics/shizuku-memory-snapshot.json` | `ShizukuMemoryTelemetry` |
| Update scheduler | `shared_prefs/friday_update_scheduler.xml` | `WorkManager` enqueue preferences |
| Voice profile | `shared_prefs/voice_profile_store.xml` | `VoiceProfileStore` |

---

## 4. INTEGRATION POINTS

### 4.1 AntiGem and Agent Bridge

- **Bridge:** AntiGem agent coding workspace integration (commit `444ddacac` "feat(android): integrate AntiGem local coding workspace")
- **Hub ports:** Locked standalone bridge and hub ports (commit `cb0d50b85` "test(antigem): lock standalone bridge and hub ports")
- **Purpose:** Local coding workspace integration; not a generic GitHub Actions runner

### 4.2 Shizuku Integration

- **Provider:** `rikka.shizuku.ShizukuProvider`; authorities `${applicationId}.shizuku`
- **Privileges:** Binder operations probed per operation (delivery plan §112-113)
- **Binding:** `ScreenBridge` → `ShizukuBridge` → Binder death monitoring + rebind (delivery plan §112)
- **Status check:** `Shizuku.pingBinder()`; verified status before capability operations

### 4.3 Voice Integration

- **Voice interaction service:** `android.service.voice.VoiceInteractionService`; exported; requires `android.voice_interaction` meta-data
- **Session service:** `FridayVoiceInteractionSessionService`; `:voiceassistant` process
- **Accessibility service:** `FridayAccessibilityService`; `canRetrieveWindowContent="true"`; `canPerformGestures="true"`
- **Notification listener:** `FridayNotificationListener`; `BIND_NOTIFICATION_LISTENER_SERVICE`
- **TTS:** Sherpa-onnx Kokoro; Pocket TTS with reference voice WAV; `VoiceOutputPath` → `AudioTrack`
- **ASR:** Moonshine v2 GGUF local models; Platform `SpeechRecognizer` fallback; `FridaySpeechRecognizer`

### 4.4 Model Runtime

- **Inference process:** `:inference`; ProcessIsolatedModelBackend; GGUF model weights
- **Model admission:** `ResourceGovernor.admit()`; `ModelManager.wake()`; per-tier budgets (RAM, CPU, thermal, battery)
- **Health checks:** 30s periodic loop in the local checkout is **not** gated by model state; a gating fix is proposed but not implemented
- **KV caches and working sets:** Managed per-model; paged/resident based on NAE policy

### 4.4 Live Control

- **Transport:** HTTP over WebSocket; OKHttpClient with 20s ping interval
- **Host:** `AndroidFridayLiveControlHost`; persistent socket; owner-granted
- **Store:** `FridayLiveControlStore`; enabled/enrollment/status
- **Sessions:** Device enrollment; pairing code exchange; revocation
- **Foreground dependency:** Started from `FridayRuntimeService`; tied to `isExternalConnectionEnabled()`

### 4.5 Builder / Fabricator

- **FabricatorEngine:** Stage/verify/promote pattern; content-addressed artifacts
- **FileFabricationArtifactStore:** CAS promotion; pointer file; history; quality scores
- **No backends implemented:** Only `WASM_COMPONENT` backend in tests; REA integration mandatory per delivery plan §334

### 4.6 WorkManager

- **Periodic work:** `FridayUpdateWorker`; 24h interval; unmetered network constraint
- **Unique work:** `FridayUpdateWorker.UNIQUE_PERIODIC_WORK`; `KEEP` policy
- **Initial work:** `FridayUpdateWorker.UNIQUE_INITIAL_WORK`; one-shot on first launch

---

## 5. WHAT IS SOURCE-WIRED (NOT device-verified)

These paths exist in the local checkout / are declared in the manifest. **None was observed running on the handset.**

- Main activity and navigation screens exist
- Voice interaction services declared (quality unverified)
- Model import/vault code paths exist (no model installed per APK manifest)
- Shizuku binding code exists (enrollment unknown)
- WorkManager update worker exists
- Notification listener / accessibility service declared
- FRIDAY_DELIVERY_PLAN.md bundled in APK (660,081 bytes)

## 6. WHAT FAILS / DEFECTS (source-derived; not device-confirmed)

- `EXTRA_PREFER_OFFLINE` hardcoded `true` in the checkout; an **uncommitted** local edit makes it dynamic — not in the installed APK
- `FridayRuntimeService` `START_STICKY` with no owner-controlled stop (source-derived; fix proposed)
- `FridayLiveControlRuntime` HTTP client persists (source-derived; fix proposed)
- `ShizukuMemoryTelemetry` 60s refresh loop unbounded (source-derived; fix proposed)
- `ModelManager` health checks 30s loop not gated by model state (source-derived; fix proposed)
- `ModelAdmissionRejectedException` on denied admission (delivery log §803)

## 7. UNTESTED / UNKNOWN

- Full end-to-end voice turn lifecycle on physical device
- Model admission and loading state on target device
- Live Control external connection behavior
- Shizuku Binder privilege probing results
- Backup and recovery drills
- Same-key update and rollback verification
- Physical-device acceptance tests

---

## 8. 2026-12-12 Verified environment (device evidence)

Verified environment (from `friday-session-facts.md` / device inspection):
- Installed app: versionName `1.0.1410`, versionCode `2410`, targetSdk `36`, appId `10276`.
- base.apk 55,120,602 bytes; sha256 `12b19d64…6d2ce0`; embedded source revision `444ddacac`; repo HEAD `c821078ba`.
- Only uncommitted repo diff: `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` (pre-existing).
- Staged ZIPs 2286-2382 are older (version < 1.0.1410) -> not installed.

Runtime/process facts from this session (helper leak repair, process truth, OOM recovery window, resource gate at turn time, memory pressure during model load, main-thread liveness watchdog failures, NeuralEmbeddingProvider) are recorded in `docs/RUNTIME_AND_PROCESS_MAP.md` §6.

### Source defect to hand to engineering (S1–S7; none is fixed)
- S1: UPA failure capture loses exception class, message, stack (UPA catch records only `safeFailureCode(problem)` -> `"OTHER"`; failure evidence has no exception text/stack).
- S2: `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns though a local model is loaded; exception is untyped; every turn falls back to model-free local expression.
- S3: main-thread liveness watchdog failures (3500 ms) at ~00:12:43 and ~05:45:34 (during the model load window).
- S4: memory pressure during model load kills system apps (com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms).
- S5: NeuralEmbeddingProvider points at http://127.0.0.1:8080 (/embedding) but no server listens; embed calls fail (connect refused) -> memory retrieval degrades.
- S6: Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- S7: synthetic loopback STT accuracy poor; only simple utterances recognized; in-app voice loop needed for real STT accuracy evidence.

S1–S7 are recorded as source defect to hand to engineering; none is fixed (do not claim a fix).

*Map generated from AndroidManifest.xml inspection, delivery plan evidence, source code review, and 2026-12-12 device evidence (rish uid=2000 shell and exported incident JSON) on 2026-12-12. No device-side `adb` evidence available in this execution environment.*