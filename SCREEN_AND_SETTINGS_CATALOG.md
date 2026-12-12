# Friday Android Application — Screen and Settings Catalog
## Knowledge Base — Installed Application Evidence

**Generated:** 2026-12-12  
**Installed app:** `ai.friday.assistant`, base APK built from git revision `444ddacac` (SHA-256 `12b19d64…6d2ce0`); versionName `1.0.510` per Issue #184 is not re-extracted from the APK here  
**Source:** Source code inspection; AndroidManifest.xml; delivery plan chronology

---

## 1. SCREEN CATALOG

### 1.1 Home Screen (MainActivity)

**Purpose:** Primary control surface and embodiment; entry point for all interaction.

**How to reach:** Tap Friday launcher icon; or speak "Friday" if voice wake word enabled.

**Visible controls and behavior:**

| Control | Type | Behavior | Permissions |
|---------|------|----------|-------------|
| Embodiment FAB / area | Touch | Taps into embodiment state; long-press opens embodiment details | None typically |
| "Talk" FAB/button | Floating | Starts voice session; microphone permission check | `RECORD_AUDIO` |
| "Presence" entry | Text/tap | Opens Presence screen; individual state and memory | None |
| "Model" entry | Text/tap | Opens Model selection/vault screen | None |
| "More" entry | Text/tap | Opens More sheet with secondary actions | None |
| "Diagnostics" entry | Text/tap | Opens diagnostics screen | None |
| "Settings" entry | Text/tap | Opens Settings screen | None |

**Dependencies:** `MainActivity`; `FridayApplication`; `ScreenBridge` binding status.

**What works:** Launch, embodiment display, navigation to sub-screens.  
**What fails:** None source-identified; physical device testing needed.  
**Untested:** Full voice session initiation from cold start.

### 1.2 Talk Screen (Voice Session Initiation)

**Purpose:** Initiate and manage voice turn; microphone capture → STT → TTS playback.

**How to reach:** From Home screen, tap "Talk" FAB/button.

**Visible controls and behavior:**

| Control | Type | Behavior | Permissions |
|---------|------|----------|-------------|
| Microphone VAD indicator | Visual | Shows voice activity detection state | None |
| "Stop" button | Button | Ends current utterance; clears speaking state | None |
| Session duration timer | Display | Bounded local speech turns (default 30s per delivery plan) | None |
| "Cancel" link | Link | Cancels in-progress turn | None |

**Navigation:**  
User taps "Talk" → Microphone permission dialog → If granted, VAD activates → Speak → STT processes → Transcript appears → TTS plays Friday's response → Return to idle.

**Permissions:** `RECORD_AUDIO` (runtime); must be granted before `FridayMic.start()`.

**Dependencies:** `FridayVoiceInteractionService` (`:assistant` process); `FridayMic`; `BodyCoordinator.turnPipeline`; `FridayEngine`; `VoiceOutputPath`; `VoiceService` (`:voice` process).

**What works:** (Source-identified) Microphone capture starts; VAD detects speech; STT via Moonshine v2 or platform recognizer; TTS synthesis via Sherpa-onnx Kokoro; audio output via AudioTrack.

**What fails:** (Source-derived) `EXTRA_PREFER_OFFLINE` hardcoded `true` when no on-device recognizer pack; an uncommitted local edit makes it dynamic (not in the installed APK). Voice session fails if microphone permission denied; TTS fails if no installed voice model.

**Untested:** Full turn lifecycle on physical device with Egyptian Arabic; interruption/barge-in; cancellation and recovery.

### 1.3 Model Screen

**Purpose:** Model admission, selection, vault management, and import.

**How to reach:** Settings → Model (or Home → Model entry).

**Visible controls and behavior:**

| Control | Type | Behavior | Permissions |
|---------|------|----------|-------------|
| Model list | Scrollable | Shows installed/models-available; each entry has "Download" / "Set as resident" | None |
| "Import model" | Button | Opens file selector for GGUF bundle | `INTERNET` for archive download |
| "Set as resident" | Toggle | Designates selected model as `friday-resident:latest` | None |
| "Vault management" | Sub-screen | Lists imported models; uninstall; verify | None |
| "Model details" | Disclosure | Shows RAM budget, CPU load, thermal status | None |

**Navigation:**  
Settings → Model → Select model → "Set as resident" → Confirmation → Model loaded in `:inference` process → Available in BodyCoordinator.

**Permissions:** `INTERNET` for archive download; `RECORD_AUDIO` not required.

**Dependencies:** `ModelManager`; `ModelBundleVault`; `ResourceGovernor.admit()`; `ShizukuMemoryTelemetry`; `FileFabricationArtifactStore` (for model bundles).

**What works:** (Per delivery log) Model import and vault persistence; resident model loading; tier-based admission.

**What fails:** (Issue #421) Real resident neural model provisioning; model admission failure → `ModelAdmissionRejectedException`.

**Untested:** Full model import workflow on device without on-device language pack; multi-model switching.

### 1.4 Settings Screen

**Purpose:** Application-wide configuration; permission and capability governance.

**How to reach:** From Home screen "Settings" entry; or system Android Settings → Apps → Friday → Permissions.

**Sub-screens (navigable from top-level Settings):**

| Sub-screen | Purpose | Key controls |
|-----------|---------|-------------|
| **General** | App version, review, logs | Version display; diagnostic data export |
| **Live Control** | External connection enable/disable | "Keep Live Control grant" on/off; server URL enrollment; pair/revoke |
| **Live Control** | "Enable" toggle | Starts/stops Live Control socket; owner grant |
| **Live Control** | Server URL field | Pairing code entry; revocation |
| **Persistence / Keep Friday Alive** | Runtime persistence enable/disable | Switch: on/off; when off, service stops if no external connection |
| **Voice** | Voice provider selection | Kokoro / Piper / Sherpa-arabic; reference voice management |
| **Model** | Model admission and selection | See Model Screen above |
| **Diagnostics** | System health, memory, process diagnostics | Shizuku telemetry; PSS readings; process diagnostics |
| **Update** | APK update management | WorkManager periodic checks; manual check; update history |
| **One Friday** | Internal state; entry parity; reflection | Graph store; memory consolidation; development state |
| **More** | Secondary settings | Any remaining configuration options |

**Permissions:** Varies by sub-screen; `RECORD_AUDIO` for voice settings; `INTERNET` for Live Control; `ACCESS_NETWORK_STATE` for all network-dependent settings.

**Dependencies:** `FridayRuntimeController`; `FridayLiveControlRuntime`; `ModelManager`; `ShizukuMemoryTelemetry`; `FridayApplication` shared prefs.

**What works:** (Per delivery log) Settings navigation; Live Control enable/disable toggle; Persistence on/off; Model selection.

**What fails:** (source-derived) Persistence service may not fully release when disabled if Live Control is enabled; Live Control client has no reset path. Fixes are **proposed, not implemented**.

**Untested:** Full permission revocation flow; Live Control server URL change; re-pairing after revocation.

### 1.5 Environment Screen

**Purpose:** Profile/custom profile management; liquid environment configuration.

**How to reach:** Settings → Environment.

**Visible controls and behavior:**

| Control | Type | Behavior | Permissions |
|---------|------|----------|-------------|
| Profile selector | Dropdown | Select active environment profile | None |
| "Activate custom profile" | Button | Applies user-defined profile; may restart inference process | None |
| Profile editor | Form | Edit profile parameters (temperature, sampling, etc.) | None |
| "Refresh model catalog" | Button | Re-scans available models; re-admits if needed | None |

**Navigation:** Settings → Environment → Select/profile editor → Apply → Return.

**Dependencies:** `LiquidEnvironmentManager`; `ModelManager`; `CognitiveEngine`.

**What works:** Profile selection and application.  
**What fails:** (Issue #403) Whole Android app repair may be needed if profile corruption occurs.  
**Untested:** Custom profile parameter tuning; interaction with resident model.

### 1.6 Voice Studio

**Purpose:** Reference voice synthesis; upload and manage Friday's reference voice.

**How to reach:** Settings → Voice → Voice Studio (or Settings → More → Voice Studio).

**Visible controls and behavior:**

| Control | Type | Behavior | Permissions |
|---------|------|----------|-------------|
| "Upload reference audio" | Button | Select WAV file; validates RIFF/WAVE header; stores reference | `READ_EXTERNAL_STORAGE` or file picker |
| "Play reference preview" | Button | Plays short snippet of reference voice | None |
| "Clear reference" | Button | Removes stored reference voice; resets to default | None |
| Reference status | Display | Shows whether reference is set; duration; sample rate | None |

**Navigation:** Settings → Voice Studio → Upload → Select WAV → Validate → Stored.

**Permissions:** `READ_EXTERNAL_STORAGE` or scoped storage access for WAV file selection; `INTERNET` not required after file is selected.

**Dependencies:** `ReferenceAudioLoader`; `SherpaTtsVoiceProvider` (pocket mode); `Pcm16WavReader`; `Pcm16WavWriter`; `FridayLiveControlRuntime` (not directly).

**What works:** (Source-identified) WAV validation; reference storage; playback preview.  
**What fails:** (Bug identified) Existing isolated voice playback path parsed RIFF/WAV little-endian numeric fields using big-endian reads, rejecting standard PCM16 output (delivery plan §813).  
**Untested:** Full reference voice synthesis workflow on device; zero-shot voice cloning.

### 1.7 More Sheet

**Purpose:** Secondary actions and developer/tool access.

**How to reach:** From Home screen "More" entry.

**Visible controls and behavior:** (Source-identified)

| Control | Type | Behavior |
|---------|------|----------|
| "Agent task channel" | Link | Open AntiGem agent task channel |
| "Bridge diagnostics" | Link | Open AGY Hub diagnostics |
| "Model free skill resolution" | Link | Open model-free skill resolution screen |
| "Self-repair loop" | Link | Open self-repair loop diagnostics |
| "Memory diagnostics" | Link | Open memory graph diagnostics |

**Dependencies:** AntiGem bridge; `ScreenBridge`; `ShizukuMemoryTelemetry`.

**What works:** Navigation to sub-screens.  
**What fails:** None source-identified.  
**Untested:** Full agent task channel functionality.

---

## 2. SETTINGS CATALOG

### 2.1 Persistence / Keep Friday Alive

**Path:** Settings → Persistence (or top-level Settings switch).

**Toggle:** `FridayRuntimeController.isEnabled(context)` — shared prefs `KEY_ENABLED`.

**Behavior when ON:**
- `FridayRuntimeService` started as `START_STICKY`; foreground notification "Persistent Friday runtime active"
- `shouldKeepServiceAlive()` returns `true`; service stays running
- `FridayRuntimeController.startCore()` can be called to restart service
- Boot receiver restarts service if flag is on (delivery plan §403)

**Behavior when OFF:**
- `FridayRuntimeController.disable(context)` sets flag false
- If no external Live Control connection: `stopIfNoPersistentOwner()` → `context.stopService()` → service stops
- If Live Control external connection is enabled: `startCore()` called but without sticky service; microphone-free core only
- Shizuku/ScreenBridge release conditional on live control state (delivery plan §125)

**Owner impact:** When off, persistent runtime resources released; but Live Control may keep a microphone-free core running.

**Dependencies:** `FridayRuntimeService`; `FridayRuntimeController`; `FridayLiveControlRuntime`; `ShizukuMemoryTelemetry`; `ScreenBridge`.

**Evidence:** Delivery log §803-§815 identifies this as critical path; first voice repair identified in that session.

### 2.2 Live Control

**Path:** Settings → Live Control.

**Toggle:** `FridayLiveControlRuntime.isEnabled(context)` — shared store state.

**Behavior when ON:**
- `FridayLiveControlRuntime.start(context)` initiated
- OKHttpClient created (line 70-76); ping interval 20s
- `FridayLiveControlClient` cached (line 78-83); socket connection active
- `isRunning()` returns true
- Visible in Notification shade (foreground service notification)

**Behavior when OFF:**
- `FridayLiveControlRuntime.setEnabled(context, false)` 
- `client?.stop()` called; socket closed
- `store.setStatus(DISABLED)` or `NOT_STARTED`
- `isRunning()` returns false
- Foreground notification updated

**Owner impact:** When disabled, external connection host closed; but persistent runtime may remain on (depending on Keep Friday Alive setting).

**Dependencies:** `OkHttpClient`; `AndroidFridayLiveControlHost`; `FridayLiveControlStore`; `FridayRuntimeService` (starts from here).

**Evidence:** Delivery log references PR #309 replacement for disconnected relay; 15-minute client expiry issue.

### 2.3 Voice

**Path:** Settings → Voice.

**Controls:**

| Control | Type | Behavior |
|---------|------|----------|
| "Voice provider" | Dropdown | Kokoro (English), Sherpa Arabic (Nabra), Piper (VITS), Pocket (reference voice) |
| "Reference voice" | Upload | Voice Studio; WAV validation; zero-shot cloning |
| "Speech rate" | Slider | 0.5x → 2.0x; 1.0 = normal |
| "Pitch" | Slider | 0.5 → 2.0 multiplier |
| "Offline preference" | Toggle | (Bug in checkout: hardcoded `true`; uncommitted local edit makes it dynamic) |
| "Egyptian Arabic" | Toggle | Prioritizes Arabic ASR/TTS when enabled |

**Dependencies:** `VoiceProviderSelector`; `SherpaTtsVoiceProvider`; `FridaySpeechRecognizer`; `FridayMic`; `VoiceOutputPath`.

**What works:** Provider selection; speech rate/pitch; reference voice upload (with WAV bug fix).

**What fails:** (Bug in checkout) `EXTRA_PREFER_OFFLINE` hardcoded `true`; uncommitted local edit makes it dynamic, not in installed APK.

**Untested:** Egyptian Arabic quality; code-switching; multilingual turns.

### 2.4 Model

**Path:** Settings → Model.

**See Section 1.3 for full catalog.**

**Key toggles:**

| Control | Type | Behavior |
|---------|------|----------|
| "Set as resident" | Toggle | Designates `friday-resident:latest`; loads in `:inference` process |
| "Download model" | Button | Download GGUF archive from selected provider |
| "Admission status" | Display | `ALLOW`/`DENY`/`DEGRADE_TO` from `ResourceGovernor.admit()` |

**Dependencies:** `ModelManager`; `ResourceGovernor`; `ShizukuMemoryTelemetry`; `ModelBundleVault`.

**What works:** (Per delivery log) Model admission; vault persistence; tier-based degradation.

**What fails:** (Issue #421) Real resident neural model provisioning; model admission rejected.

**Untested:** Full import workflow; multi-model switching; ECO admission.

### 2.4 Diagnostics

**Path:** Settings → Diagnostics.

**Sections (source-identified):**

| Section | Purpose | Evidence |
|---------|---------|----------|
| **Phone memory diagnosis** | Shizuku-augmented PSS, PSI, OOM kills | `PhoneMemoryPressureAnalyzer`; `ShizukuMemoryTelemetry.current()` |
| **Process exit diagnostics** | Process death capture and retention | `ProcessExitDiagnostics`; `CrashJournal.pruneHistory()` |
| **Memory graph** | Knowledge graph store status | `FridayEngine.graphStore`; `memoryConsolidationLoop` status |
| **Friday turn diagnostics** | Voice turn lifecycle events | `FridayTurnDiagnostics`; event stream |
| **Phone action diagnostics** | User action recording | `PhoneActionDiagnostics` |
| **Inference service health** | Model backend health snapshot | `ModelManager.health()`; `ProviderHealth` |

**Dependencies:** `ActivityManager`; `PowerManager`; `ShizukuMemoryTelemetry`; `ModelManager`; `FridayEngine`.

**What works:** (Source-identified) Shizuku telemetry reads; process exit capture; memory graph status.

**What fails:** Memory-pressure triggers and safe release are not validated on device (and no fix is implemented).

**Untested:** Full diagnostic report export; memory pressure simulation.

### 2.5 Update

**Path:** Settings → Update.

**Controls:**

| Control | Type | Behavior |
|---------|------|----------|
| "Check for update" | Button | `WorkManager` initial work enqueue (`FridayUpdateWorker.UNIQUE_INITIAL_WORK`) |
| "Update history" | List | Shows past update attempts and results |
| "Never check again" | Checkbox | Preferences `schedulerPreferences` `initial_check_enqueued` flag |

**Behavior:** 
- On first launch: initial check enqueued; never shown again.
- Subsequent: periodic work (`FridayUpdateWorker`; 24h interval; unmetered constraint).
- Manual check: enqueues initial work regardless of state.

**Dependencies:** `WorkManager`; `FridayUpdateWorker`; shared prefs `friday_update_scheduler`.

**What works:** (Per delivery log) Update checking; periodic scheduling.

**What fails:** (Delivery log §793) Emulator acceptance job still booting/running when log entry written.

**Untested:** Actual APK update flow; downgrade handling.

### 2.6 One Friday

**Path:** Settings → One Friday.

**Purpose:** Internal state; entry parity; reflection; developmental state.

**Visible fields (source-identified):**

| Field | Type | Description |
|------|------|-------------|
| "Graph store" | Status | `FridayEngine.graphStore != null`; consolidation loop status |
| "Memory consolidation" | Status | Loop active; experience → persistent change |
| "Developmental state" | Text | Current self-model reflection |
| "Identity continuity" | Boolean | Restart-persistent offline evaluation |
| "Model free mind" | Status | Character reflection gate status |

**Dependencies:** `FridayEngine`; `FridayIndividual`; `CognitiveEngine`; `MemoryConsolidationLoop`.

**What works:** (Per delivery log) State reflection; continuity checks.

**What fails:** (Issue #421) Real resident neural model provisioning affects continuity.

**Untested:** Full developmental change evaluation; longitudinal behavior.

---

## 3. PERMISSION REQUEST FLOWS

### 3.1 Microphone Permission Flow

```
User taps "Talk" → 
  FridayVoiceInteractionService → 
    checks RECORD_AUDIO permission → 
      if granted: FridayMic.start() → VAD activates → STT begins →
      if denied: system shows rationale; user must grant in Settings → Settings → Apps → Friday → Permissions → RECORD_AUDIO
```

### 3.2 Full Permission Revocation Flow

```
Settings → Apps → Friday → Permissions → 
  Toggle off REcord_AUDIO → 
    Voice session fails gracefully; fallback to legacy path →
    Microphone capture stops; STT returns no result →
    TTS may fall back to last working voice →
    Permission can be re-granted at any time
```

---

## 4. WHAT IS SOURCE-WIRED (NOT device-verified)

- Home screen launch and navigation
- Model admission and vault persistence
- Shizuku binder binding and operations (when enrolled)
- Live Control enable/disable and socket management
- Persistence on/off switching
- Voice provider selection
- WorkManager update scheduling
- Diagnostics screens display
- One Friday state reflection

## 5. WHAT FAILS (Source-Identified; not device-confirmed)

- `EXTRA_PREFER_OFFLINE` hardcoded `true` — an **uncommitted** local edit makes it dynamic; not in the installed APK
- Voice playback WAV little-endian/big-endian — historically fixed in `add503a53`; current file is little-endian
- `FridayRuntimeService` sticky persistence without owner control (source-derived; fix **proposed**, not implemented)
- `FridayLiveControlRuntime` HTTP client indefinite persistence (source-derived; fix **proposed**)
- `ShizukuMemoryTelemetry` 60s refresh loop unbounded (source-derived; fix **proposed**)
- `ModelManager` health checks 30s loop not gated by model state (source-derived; fix **proposed**)
- WAV parsing big-endian vs little-endian — historical (delivery plan §813)

## 5. UNVERIFIED / UNKNOWN (Requires Physical Device)

- Full voice turn lifecycle end-to-end
- Model admission and loading state
- Live Control external connection behavior
- Shizuku Binder privilege probing results
- Backup and recovery drills
- Same-key update and rollback verification
- Physical-device acceptance tests
- Memory pressure simulation and response

---

## 6. Device session evidence (2026-12-12) — screen map, Model Manager, System, Individual, Live Control, Download

Evidence: live device inspection and exported diagnostic/incident JSON (2026-12-12 session). Only verified facts are recorded; source defects are listed under "Source defects to hand to engineering".

### 6.1 Screen map (device evidence)

**Top-level screens:** Home, Presence, Individual, More.

**More row contents:**

- Objectives
- Task Inbox
- Alerts
- Environment
- Memory
- Voice Studio
- TOOLS & SYSTEM (Model Manager, Capabilities)
- System
- Settings

### 6.2 Model Manager — "OFFLINE INFERENCE TRUTH" card

**Path:** Model Manager.

**Card (as shown):**

- Resident: LOADED · qwen3-0.6b
- Reasoning: LOADED · imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79
- Voice: not loaded
- Vision: not loaded
- "Last neural model that generated a response: none recorded"
- Legacy provider profile: HEURISTIC

**Loaded models:** Resident `qwen3-0.6b` and imported `qwen3-0.6B` (import id `imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79`, 310 tensors) are loaded.

**Not loaded:** the 2B model in the vault (exceeds recommended max bytes 932,483,657).

### 6.3 System screen (FRIDAY DEVICE INTELLIGENCE & RECOVERY)

**Path:** System screen.

**Visible controls and behavior:**

| Control | Behavior |
|---------|----------|
| Device inventory | "Scan every app on this phone" |
| "Export one-time incident evidence" | Schema `friday-turn-lifecycle-v1`; exports only timestamps, turn IDs and fixed processing stages/routes; no turn text, prompts, speech transcripts, audio, memories, stack messages or credentials; nothing uploaded |
| "Export full diagnostic report" | Exports full diagnostic report |
| "Run full system diagnosis" | Runs full system diagnosis |
| "Run Friday architecture and autonomy diagnosis" | Runs Friday architecture and autonomy diagnosis |

### 6.4 Individual screen

**Path:** Individual screen.

| Field | Value |
|---|---|
| PERSISTENT IDENTITY UUID | e9fecc18-4d17-4709-a473-ecaeeff7bf1d |
| EXPERIENCES | 16 |
| ASSOCIATIONS | 508 |

**Notes:** observed after force-stop/relaunch continuity (pre-force-stop report showed experiences=16, associations=460; post-relaunch Individual showed associations=508, with later turns adding associations).

**RECENT EXPERIENCES:** list displayed on the Individual screen.

### 6.5 Live Control status

**Path:** Live Control status (Settings or status surface).

**Status:** engine READY; 21 records; pairing present; MODEL IMPORT IDLE 0 MB.

**Live Control itself:** OFF (not enabled); enabling it was not done (it opens an outbound cloud tunnel).

### 6.6 Download screen

**Files:**

- Friday-Knowledge-Base
- qwen-download.log
- Qwen3-0.6B-Q4_K_M-reasoning.gguf (397 MB)

**Exported:** JSON reports.

**Model note:** the pinned model `Qwen3-0.6B-Q4_K_M-reasoning.gguf` (397 MB) is present in the Download listing; imported via Model Manager "Import any GGUF model" (SAF, local-only).

**Incident evidence edit screen:** file named `friday-incident-evidence.json` (or a new filename); uses the privacy-safe schema (`friday-turn-lifecycle-v1`: only timestamps, turn IDs and fixed processing stages/routes; no turn text, prompts, speech transcripts, audio, memories, stack messages or credentials; nothing uploaded).

### 6.7 Source defects to hand to engineering (S1–S7)

Source defect to hand to engineering (S1–S7; not fixed, do not claim fixed):

- S1: UPA catch records only `safeFailureCode(problem)` → "OTHER"; no exception class, message or stack captured.
- S2: `engine.process` (`CognitiveEngine.process`) throws for DIRECT_REPLY turns even though a local model is loaded and route chose MODEL; exception is untyped; every turn falls back to model-free local expression.
- S3: Main-thread liveness watchdog failures (3500 ms) observed (~00:12:43 and ~05:45:34, during the model load window).
- S4: Memory pressure during model load kills system apps (downloads, messaging, gms).
- S5: `NeuralEmbeddingProvider` points at `http://127.0.0.1:8080` (llama-server `/embedding`) but no server listens; embed calls fail (connection refused) → memory retrieval degrades.
- S6: Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- S7: Synthetic loopback STT accuracy poor; only simple utterances recognized; in-app voice loop needed for real STT accuracy evidence.

---

*Catalog generated from AndroidManifest.xml inspection, delivery plan chronology (§259-§272), and source code review on 2026-12-12. No device-side `adb` evidence available in this execution environment. All "fails" and "works" categories derived from source code analysis and delivery plan evidence.*