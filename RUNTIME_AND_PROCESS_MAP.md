# Friday — Runtime and Process Map
## Knowledge Base — On-Device Evidence (with explicit limitations)

**Generated:** 2026-12-12
**Installed app:** `ai.friday.assistant`, built from git revision `444ddacac` (APK SHA-256 `12b19d64…6d2ce0`)
**Device:** realme RMX3472, Android 14 (API 34), Snapdragon SM6375

> **Critical limitation:** this sandbox runs as an untrusted app UID. `ps -A` shows only 12 sandbox processes; `dumpsys` and `/proc` for other UIDs are blocked. **The process topology below is derived from the installed manifest and the local source checkout — it is NOT a live observation of the handset.** No running process, service state, or memory figure for Friday was observable. Anything labelled RUNNING would be fabrication and is therefore never claimed here.

For the 2026-12-12 session, live device evidence (rish uid=2000 shell and exported incident JSON) is recorded separately in §6.

---

## 1. Process topology (declared / source-derived, not observed)

```mermaid
graph TD
    MAIN["main process: FridayApplication, FridayRuntimeService, ModelManager, LiveControl, CompanionCore"]
    VOICE[":voice process: VoiceService, VoiceOrganismHost, FridayMic, TTS"]
    INFERENCE[":inference process: InferenceService, ProcessIsolatedModelBackend, asm worker"]
    VA[":voiceassistant process: FridayVoiceInteractionSessionService"]
    SHIZUKU["ShizukuProvider (main) -> Shizuku daemon"]
    LC["Live Control outbound WebSocket"]

    MAIN --> VOICE
    MAIN --> INFERENCE
    MAIN --> VA
    MAIN --> SHIZUKU
    MAIN --> LC
```

| Process | Source of claim | Declared contents | Observed at runtime |
|---------|-----------------|-------------------|---------------------|
| main | manifest + local source | FridayApplication, FridayRuntimeService, ModelManager, LiveControl, CompanionCore, MainActivity, ShizukuProvider, ScreenBridge, listener/accessibility services | NOT observable |
| `:voice` | manifest | VoiceService, VoiceOrganismHost, FridayMic, SileroVad/TTS | NOT observable |
| `:inference` | manifest + APK manifest text | InferenceService, ProcessIsolatedModelBackend, NanoAwareAarch64AsmBackend | NOT observable |
| `:voiceassistant` | manifest | FridayVoiceInteractionSessionService | NOT observable |

The installed APK's own manifest confirms the inference design: *"ProcessIsolatedModelBackend in the app process, Messenger IPC to InferenceService in `:inference`, and NanoAwareAarch64AsmBackend wrapping the packaged AArch64 llm.asm."*

---

## 2. Service lifecycle as declared by the APK manifest

- **FridayRuntimeService** — foreground; `START_STICKY`; microphone FGS type + special-use FGS type; persistent notification channel.
- **InferenceService** — `:inference`; started when a model is admitted/woken.
- **FridayVoiceInteractionService / SessionService** — exported voice-interaction services.
- **Shizuku UserService** — per APK manifest: *"runs non-daemon, has an explicit destroy/unbind path, and is released when the app backgrounds with Live Control disabled."* Shizuku server issue #2603 can still leave same-name shell processes reparented to PID 1; Friday reports stale candidates + RSS but does not terminate them without owner approval.
- **LiveControlRuntime** — one device-authenticated outbound WebSocket; typed engineering operations gated by allowlist + separate owner grant.

Whether any of these are **currently running** is unknown.

---

## 3. Resource behavior (device-wide only)

Measured (whole device, includes all apps and the sandbox):
- MemTotal ~7.23 GiB; MemAvailable ~1.7 GiB; SwapTotal ~7.5 GiB; `free -m` used ~5.7 GB.
- Thermal zones sampled ~40 °C (zone10/11); ~27 °C (zone17); many zones report 2000 (uncalibrated).

Friday-specific PSS/RSS/heap: **not measurable** (`dumpsys meminfo`/`pid` require DUMP; `/proc/<other-uid>` blocked).

The APK manifest's own framing applies: model runtime selection is *"subject to private-file resolution, NAE admission, native load success, and per-turn resource re-admission,"* and no model is loaded merely because a backend exists.

---

## 4. Prior "RAM audit" proposals — NOT implemented

An earlier report (`docs/execution-reports/IDLE_RAM_AND_PROCESS_LIFECYCLE_AUDIT.md`) described five source changes as done. **They are not present in the checkout** (verified: no `FridayRuntimeController.kt`, no `shutdownExecutors`, no `reset()`/`isClientActive`, no `stopHealthChecks`/`healthChecksRunning`, no `consumerTimeoutMs`/`consumerCancelled`/`isMonitorActive`). They are **proposals only**, restated here so the record is honest:

1. Owner-controlled service stop (e.g., `disableAndJoinExternal`) — proposed.
2. Live Control HTTP client reset on grant disable — proposed.
3. Gate `ModelManager` 30 s health checks on model-loaded state — proposed.
4. Tie `ShizukuMemoryTelemetry` 60 s refresh to a consumer with self-termination — proposed.
5. Shut down `FridayApplication` executor pools on background — proposed.

None of these were written to source, built, tested, committed, or pushed by this investigation.

---

## 5. The only real source change in this session

- `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` — uncommitted, 5-line edit making `EXTRA_PREFER_OFFLINE` dynamic (`useOnDeviceRecognizer`) and falling back to `createSpeechRecognizer` when no on-device recognizer exists.
- Verified via `git diff --stat` (1 file, 5 insertions, 5 deletions) and `grep` showing the new lines.
- **Not** in the installed APK (which predates it), **not** compiled, **not** committed, **not** pushed.

---

## 6. 2026-12-12 Live device evidence (rish uid=2000 shell)

Evidence source: live handset inspection (rish uid=2000 shell) and exported incident/diagnostic JSON, recorded in `friday-session-facts.md`. Note: the sandbox cannot observe the handset; the runtime claims in this section come from that device evidence, not from the sandbox-derived topology above.

### Helper leak repair
- Killed 40 stale `:device-capability` shell-uid processes (uid=shell, PPID 1) via rish; free 113 MB (→ 862 MB).
- After: only the one legitimate helper remains; no new orphaned helpers observed after relaunch.

### Process truth
- Cold launch ~1073 ms; processes: main, `:device-capability`, `:inference`, `:voice`.
- After force-stop + relaunch via `am start -n ai.friday.assistant/.MainActivity`: main 32139, `:inference` 32290, `:voice` 32304, asm worker `[libfriday_asm_worker_fast.so]` (pid 32502, child of `:inference`).

### OOM recovery window
- `OOM_RECOVERY_WINDOW_MS = 15 min` (AndroidResourceSnapshot.kt); last LOW_MEMORY kill 04:30 -> window expired before the 05:48 turns.

### Resource gate at turn time
- At turn time: low_memory=false, available 2322 MB > threshold 452 MB; isResourceConstrained false (no recent OOM kill in the 15-min window); cognition.integrator chosen (suitability 10.0), not cognition.resource_conservative (120.0).

### Memory pressure during model load
- MemFree ~170 MB, MemAvailable ~1.86 GB; LMK killed com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms (system apps) — risk of killing Friday/inference during load.

### Main-thread liveness watchdog failures
- Failures (3500 ms) observed at ~00:12:43 and ~05:45:34 (during the model load window).

### NeuralEmbeddingProvider
- Configured for http://127.0.0.1:8080 /embedding; port 8080 closed (no listener).

### Source defect to hand to engineering (S1–S7; none is fixed)
- S1: UPA failure capture loses exception class, message, stack (UPA catch records only `safeFailureCode(problem)` -> `"OTHER"`; failure evidence has no exception text/stack).
- S2: `engine.process` (CognitiveEngine.process) throws for DIRECT_REPLY turns though a local model is loaded; exception is untyped; every turn falls back to model-free local expression.
- S3: main-thread liveness watchdog failures (3500 ms) at ~00:12:43 and ~05:45:34 (during the model load window).
- S4: memory pressure during model load kills system apps (com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms).
- S5: NeuralEmbeddingProvider points at http://127.0.0.1:8080 (/embedding) but no server listens; embed calls fail (connect refused) -> memory retrieval degrades.
- S6: Piper English US (Amy) TTS pack missing; no auto-provisioning path found.
- S7: synthetic loopback STT accuracy poor; only simple utterances recognized; in-app voice loop needed for real STT accuracy evidence.

S1–S7 are recorded as source defect to hand to engineering; none is fixed (do not claim a fix).

---

*Process topology and service behavior come from the installed manifest and local source; runtime state and memory come from whole-device `/proc/meminfo` only. No Friday-specific runtime or memory claim is made because the sandbox cannot observe it. The 2026-12-12 live device evidence recorded in §6 is an exception (rish uid=2000 shell and exported incident JSON).*
