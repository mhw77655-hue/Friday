# FRIDAY COMPLETE FORENSIC FAILURE AUDIT

**Mission:** Identify every actual failure, defect, broken connection, incomplete implementation and execution blocker in Project Friday.

**Repository:** https://github.com/mhw77655-hue/Friday
**Audit revision (authority):** `origin/main` @ `5c28214c0621d26e44c421c8ce6036db7909a39e`
**Local checkout (not authority, behind main):** `c821078ba7f1701d61b9832c3f9f1a94665524e5` (working tree also has one uncommitted change in `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt`)

Read-only audit. No source code, merge, publish or configuration change was performed. The audit root used for source inspection is `/data/user/0/ai.antigem/files/usr/tmp/friday-audit-main` (read-only extraction of `origin/main`).

## 1. Audit scope and method

Scope: all production Kotlin under `mobile/app/src/main/java/ai/friday/assistant/`, the manifest, build files, `.github/workflows`, `scripts/`, `tools/friday-builder/`, `services/`, `runtime/` and the JVM test sources under `mobile/app/src/test/`. Evidence additionally used: GitHub CI runs/logs/artifacts (via `gh`), the previously produced dated reports in the repository root (`FRIDAY_1421_FULL_AUDIT.md`, `KNOWN_FAILURES.md`, `docs/DEVICE_EVIDENCE_LOG.md`, `docs/execution-reports/*`) as corroboration only; they are not treated as authority.

Method: (a) source inspection with exact path/line citation; (b) CI evidence collection (run list, failed-job logs, JUnit XML artifacts); (c) cross-check of prior device evidence against source. Limitations: parallel deep-audit subagents could not be launched in this environment (usage limit reached), so the seventeen-area deep trace was covered by targeted source inspection; no local JVM/Android SDK exists here, so no local test run was performed; physical-device behavior was taken only from the prior dated evidence, not re-probed.

## 2. Executive summary

- The current main is red on CI: run 49135650262 (head 87aa15e53e2b8a95e01172f1b6c3fb6505d4c44b) failed in JVM unit tests (shard 2) (a ModelManagerTest comparison failure), in Aggregate JVM test evidence, and in Enforce full verification before mainline signing; the other lanes passed. The main head 5c28214c0 (Add files via upload, only adds a report markdown) has no CI run at all, so the authoritative revision is unverified.
- Several source-level defects are confirmed by code: memory context is not injected on the production streaming conversation path; sendWithContextAsync swallows generation exceptions; UPA failure evidence loses exception class/message/stack; failure status and lastReply are published in an unsafe order (the red test asserts exactly that ordering); EXTRA_PREFER_OFFLINE is hardcoded true; executor pools in FridayApplication are never shut down; ModelManager.startHealthChecks is an uncancellable infinite loop that swallows health errors; NeuralEmbeddingProvider points at a nonexistent 127.0.0.1:8080 server; empty catch blocks swallow telemetry/player errors; the cloud VM stress executor is integrated out and left as a documented stub; the runtime service is START_STICKY with no owner-controlled stop; the Live Control client singleton is never reset.
- Prior device evidence (corroborated by source) shows the installed APK predates current main and lacks the offline model, cloud reasoning provider, physical-device install flag, and several advertised features; the fixes for the stale inspection inventory, CPU provenance fields and the v3 models.load_model command contract are present in current main but not in the installed APK.
- The end-to-end human turn path is broken at several handoffs (memory context lost, model failure invisible, UPA failure evidence lossy), which matches the observed symptom of all turns falling back to local expression with no recorded neural model. Several areas (voice pipeline internals, watchdog, model-load OOM, CognitiveEngine DIRECT_REPLY exception behavior) are only device-evidenced and marked SUSPECTED in this audit.

## 3. Failure register


### F01 - CRITICAL | CI run 49135650262 (head 87aa15e53e2b8a95e01172f1b6c3fb6505d4c44b)

- Severity: CRITICAL
- Location: `CI run 49135650262 (head 87aa15e53e2b8a95e01172f1b6c3fb6505d4c44b)`
- Class/function: CI
- Status: confirmed
- Current behavior: JVM unit tests (shard 2) FAILED; Aggregate JVM test evidence FAILED; Enforce full verification before mainline signing FAILED; other lanes (source inventory, OmniRoute runtime prep, shards 0/1/3/4/5, debug-apk, phone twin, report-failure) succeeded.
- Expected behavior: All required CI lanes green at the exact main head, and the head commit must have a run.
- Evidence: gh run view 49135650262; artifact /data/user/0/ai.antigem/files/usr/tmp/ci-artifacts/TEST-ai.friday.assistant.model.ModelManagerTest.xml

### F02 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1266

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1266`
- Class/function: ModelManager.sendWithContextAsync
- Status: confirmed
- Current behavior: The map lambda returns the literal text `- ${it.content}` for every memory item; the prompt sent to the model contains the literal placeholder instead of each item's content, so retrieved memory context is silently lost on the streaming conversation path.
- Expected behavior: The memory items must be appended as real context lines. Remove the backslash in `memoryItems.map { "- \${it.content}" }`; the sibling sendWithContext path (line 1301) already does this correctly.
- Evidence: ModelManager.kt:1266: memoryItems.map { "- \${it.content}" }

### F03 - HIGH | mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1286-1290

- Severity: HIGH
- Location: `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1286-1290`
- Class/function: ModelManager.sendWithContextAsync
- Status: confirmed
- Current behavior: Any ModelGenerationFailure (e.g. UNSUCCESSFUL_FINISH_REASON), IllegalStateException from stream sequence checks, or backend error is caught and replaced by the generic bounded reply. No status update, no listener onFailed, no failure record, no exception propagation, so the failure is invisible to diagnostics.
- Expected behavior: ModelGenerationFailure (and other generation failures) must be rethrown or reported through the failure surface/listener, with the bounded reply only as the user-facing fallback.
- Evidence: ModelManager.kt:1288: } catch (_: Exception) { MODEL_SERVER_UNREACHABLE_REPLY }

### F04 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1222-1226

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1222-1226`
- Class/function: ModelManager.attemptSend
- Status: confirmed
- Current behavior: When a stream ends with a non-successful finish reason, status is set to offline inference rejected (UNSUCCESSFUL_FINISH_REASON) at line 1222 and _lastReply is set at line 1226. An observer that reads status first can see the rejected status while lastReply is still empty.
- Expected behavior: The bounded failure reply must be published to _lastReply before the rejection status is published, or the status must not claim a failure until the reply is visible.
- Evidence: ModelManager.kt:1222 sets status from failure.code; line 1226 sets _lastReply; no ordering guarantee

### F05 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/process/UnifiedProcessAlgorithm.kt:216-227

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/process/UnifiedProcessAlgorithm.kt:216-227`
- Class/function: UnifiedProcessAlgorithm.safeFailureCode
- Status: confirmed
- Current behavior: Every organ failure is reduced to a coarse code (ILLEGAL_STATE, ILLEGAL_ARGUMENT, SECURITY, IO, DATABASE, NULL_POINTER, TIMEOUT, REMOTE, OTHER). The exception actual class name, message and stack are lost; transition evidence contains only the coarse code, so post-mortem of an organ failure cannot identify the cause.
- Expected behavior: Preserve the exception class, message and a bounded stack in the transition evidence; keep safeFailureCode only as a short code field.
- Evidence: safeFailureCode(problem) at line 318; when(problem.javaClass.simpleName) ... else -> OTHER

### F06 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt:165

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt:165`
- Class/function: FridaySpeechRecognizer
- Status: confirmed
- Current behavior: Google SpeechRecognizer is always asked for an offline recognizer, so cloud STT can never be selected even when the owner enables it.
- Expected behavior: Read the preference from the existing preference mechanism (the local working tree already contains an uncommitted dynamic fix in this file; it is not part of main).
- Evidence: putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)

### F07 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt:23-34

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt:23-34`
- Class/function: FridayApplication
- Status: confirmed
- Current behavior: The app creates three executors and never shuts them down; after a process restart they are abandoned, leaking threads and preventing clean shutdown of long-lived maintenance loops.
- Expected behavior: Provide an owner-controlled shutdown path and shut down all three pools.
- Evidence: startupExecutor (line 23), maintenanceExecutor (line 28, fixed pool of 2), shizukuExecutor (line 33); no shutdownExecutors anywhere in the file

### F08 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1342-1362

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1342-1362`
- Class/function: ModelManager.startHealthChecks
- Status: confirmed
- Current behavior: The loop never terminates and cannot be cancelled by the model state; a thrown health() is converted into a permanent down health with latency -1, masking transient errors; the loop is not gated on model loaded state (known from prior report).
- Expected behavior: Health checks should be cancellable, bounded by model/runtime state, and transient errors must not overwrite a healthy provider with an unmeasured down state.
- Evidence: while (true) { delay(intervalMs); try { health() } catch (e: Exception) { _providerHealth.value = ProviderHealth(isHealthy=false, latencyMs=-1, ...) } }

### F09 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/memory/NeuralEmbeddingProvider.kt:38

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/memory/NeuralEmbeddingProvider.kt:38`
- Class/function: NeuralEmbeddingProvider
- Status: confirmed
- Current behavior: The production embedding provider posts to http://127.0.0.1:8080/embedding; no llama-server listens in the shipped app, so embed() fails (connect timeout) and memory retrieval that requires neural embeddings silently degrades.
- Expected behavior: Either wire the real native embedding runtime (ProcessIsolatedModelBackend / InferenceService path) or make the fallback explicit and labeled.
- Evidence: private val baseUrl: String = http://127.0.0.1:8080

### F10 - LOW | mobile/app/src/main/java/ai/friday/assistant/Telemetry.kt:53

- Severity: LOW
- Location: `mobile/app/src/main/java/ai/friday/assistant/Telemetry.kt:53`
- Class/function: Telemetry.appendLogSummary
- Status: confirmed
- Current behavior: Malformed telemetry lines are silently dropped; TtsBridge.kt:100 catch (e: Exception) {} silently drops player stop/release errors.
- Expected behavior: Log malformed lines and player errors to the failure/telemetry surface.
- Evidence: } catch (e: Exception) { } in Telemetry.kt:53 and TtsBridge.kt:100 catch (e: Exception) {}

### F11 - LOW | mobile/app/src/main/java/ai/friday/assistant/sandbox/CloudVmSandboxExecutor.kt:11

- Severity: LOW
- Location: `mobile/app/src/main/java/ai/friday/assistant/sandbox/CloudVmSandboxExecutor.kt:11`
- Class/function: CloudVmSandboxExecutor
- Status: confirmed
- Current behavior: The cloud VM stress-test backend is a documented stub; not wired into the default path.
- Expected behavior: Either implement the cloud VM execution path or explicitly retire the interface.
- Evidence: TODO: What this needs to become real: ... NOT instantiated in the live FridayEngine

### F12 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/runtime/FridayRuntimeService.kt:157

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/runtime/FridayRuntimeService.kt:157`
- Class/function: FridayRuntimeService
- Status: confirmed
- Current behavior: The core runtime service restarts itself after process death and has no owner-controlled stop command.
- Expected behavior: Provide an owner-controlled stop (Shizuku/ADB first-class per AGENTS.md) while keeping restart behavior for crash recovery.
- Evidence: return START_STICKY

### F13 - MEDIUM | mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayLiveControlRuntime.kt:24-29

- Severity: MEDIUM
- Location: `mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayLiveControlRuntime.kt:24-29`
- Class/function: FridayLiveControlRuntime.client
- Status: confirmed
- Current behavior: The OkHttpClient-backed FridayLiveControlClient is cached forever; stopping the connection does not clear the cached client, so a later start reuses a dead client with no reset path.
- Expected behavior: stop() should null the cached client (or provide reset()) so the next start creates a fresh client.
- Evidence: private fun client(context) = client ?: synchronized(this) { client ?: FridayLiveControlClient(...).also { client = it } }; stop() only calls client?.stop()

### F14 - LOW | mobile/app/src/main/java/ai/friday/assistant/voice/VoiceModelManifest.kt:39-43; ui/screens/VoiceStudioScreen.kt:135,181

- Severity: LOW
- Location: `mobile/app/src/main/java/ai/friday/assistant/voice/VoiceModelManifest.kt:39-43; ui/screens/VoiceStudioScreen.kt:135,181`
- Class/function: VoiceModelManager/VoiceService
- Status: confirmed
- Current behavior: The UI advertises a Piper English US (Amy) TTS voice as a configured option, but the installed APK has no such model and no auto-provisioning path was found.
- Expected behavior: Either bundle the model assets or stop advertising it as available.
- Evidence: displayName = Piper English US (Amy · Low)

### F15 - SUSPECTED | mobile/app/src/main/java/ai/friday/assistant/cognitive/CognitiveEngine.kt:process (processInput..modelCall invocation)

- Severity: SUSPECTED
- Location: `mobile/app/src/main/java/ai/friday/assistant/cognitive/CognitiveEngine.kt:process (processInput..modelCall invocation)`
- Class/function: CognitiveEngine.process
- Status: suspected (device evidence; source location not pinned in this audit)
- Current behavior: Device trace (prior report, docs/KNOWN_FAILURES.md section 6.1, S2) shows turns routed to the neural route then collapsing to the local expression fallback with no recorded neural model identity.
- Expected behavior: A turn whose route selected a neural model must produce a neural response or an explicit typed failure; it must not silently degrade to the local expression organ without record.
- Evidence: device evidence: turn trace shows LOCAL_FALLBACK_SELECTED / LOCAL_FALLBACK (route MODEL_FREE) and last neural model not recorded

### F16 - SUSPECTED | mobile/app/src/main/java/ai/friday/assistant/failure/MainThreadLivenessMonitor.kt

- Severity: SUSPECTED
- Location: `mobile/app/src/main/java/ai/friday/assistant/failure/MainThreadLivenessMonitor.kt`
- Class/function: MainThreadLivenessMonitor
- Status: suspected (device evidence only)
- Current behavior: Watchdog reports 3500 ms main-thread stalls; whether these are product defects or slow legitimate work is not established by source.
- Expected behavior: Liveness policy should distinguish bounded work from a real stall.
- Evidence: device evidence: watchdog failures at ~00:12:43 and ~05:45:34; prior report S3

### F17 - SUSPECTED | model load path (ModelManager.loadOnce / NanoAwareAarch64AsmBackend)

- Severity: SUSPECTED
- Location: `model load path (ModelManager.loadOnce / NanoAwareAarch64AsmBackend)`
- Class/function: model load
- Status: suspected (device evidence; source preflight not confirmed)
- Current behavior: The observed kills are outside the app process (downloads, messaging, gms), consistent with the OS reclaiming under memory pressure during a large model load.
- Expected behavior: The admission policy should prevent loading large models when free RAM is low; currently the load proceeds and destabilizes the whole device.
- Evidence: device evidence: MemFree ~170 MB during model load; system apps killed; prior report S4

### F18 - LOW | model routing (CloudModelRouter / ModelManager active provider)

- Severity: LOW
- Location: `model routing (CloudModelRouter / ModelManager active provider)`
- Class/function: ModelManager
- Status: suspected (needs source trace)
- Current behavior: When no neural model is available, the active provider is the heuristic; lastNeuralModelId must remain null (the red test asserts this) but status/reply paths can label the turn as model-backed.
- Expected behavior: Never report the heuristic provider as a neural generation (plan rule).
- Evidence: test name 'NONE maps to the local heuristic fallback'; comment in ModelManager.attemptSend: This manager serves only the offline human runtime

### F19 - MEDIUM | git: local HEAD c821078ba vs origin/main 5c28214c0

- Severity: MEDIUM
- Location: `git: local HEAD c821078ba vs origin/main 5c28214c0`
- Class/function: repository
- Status: confirmed
- Current behavior: The working tree is 13 commits behind main; findings from the working tree (uncommitted FridaySpeechRecognizer change) are not part of main.
- Expected behavior: All future work targets origin/main.
- Evidence: git rev-parse origin/main; git log

## 4. Exact source locations

- F01 - CI run 49135650262 (head 87aa15e53e2b8a95e01172f1b6c3fb6505d4c44b)
- F02 - mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1266
- F03 - mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1286-1290
- F04 - mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1222-1226
- F05 - mobile/app/src/main/java/ai/friday/assistant/process/UnifiedProcessAlgorithm.kt:216-227
- F06 - mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt:165
- F07 - mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt:23-34
- F08 - mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1342-1362
- F09 - mobile/app/src/main/java/ai/friday/assistant/memory/NeuralEmbeddingProvider.kt:38
- F10 - mobile/app/src/main/java/ai/friday/assistant/Telemetry.kt:53
- F11 - mobile/app/src/main/java/ai/friday/assistant/sandbox/CloudVmSandboxExecutor.kt:11
- F12 - mobile/app/src/main/java/ai/friday/assistant/runtime/FridayRuntimeService.kt:157
- F13 - mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayLiveControlRuntime.kt:24-29
- F14 - mobile/app/src/main/java/ai/friday/assistant/voice/VoiceModelManifest.kt:39-43; ui/screens/VoiceStudioScreen.kt:135,181
- F15 - mobile/app/src/main/java/ai/friday/assistant/cognitive/CognitiveEngine.kt:process (processInput..modelCall invocation)
- F16 - mobile/app/src/main/java/ai/friday/assistant/failure/MainThreadLivenessMonitor.kt
- F17 - model load path (ModelManager.loadOnce / NanoAwareAarch64AsmBackend)
- F18 - model routing (CloudModelRouter / ModelManager active provider)
- F19 - git: local HEAD c821078ba vs origin/main 5c28214c0

## 5. End-to-end execution trace

Component/function trace for one human turn (voice/input -> understanding -> shared cognitive state -> memory/experience -> response/action -> outcome feedback):

| Stage | Function / component | Owner | Condition required | Condition actually satisfied | On failure |
|---|---|---|---|---|---|
| Input | FridaySpeechRecognizer (RecognitionService / HybridVoiceSpeechRecognizerPort) | voice subsystem | recognizer available | Partially: EXTRA_PREFER_OFFLINE hardcoded true (F06) | offline-only STT forced |
| Intent / turn | CognitiveEngine.process -> processInput, classifyIntent, intentToDecision | cognitive | input understood | unverified (F15 suspected) | pronoun short-circuit |
| Memory directive | handleMemoryDirective | cognitive | directive text | wired | - |
| Model wake/admission | CognitiveAdmissionPolicy.serveTurn -> ModelManager.wake | model | uncertainty profile, tier available | admission path exists; imported model activation not proven (prior evidence) | falls back |
| Model send | ModelManager.send (pinned handle) / sendWithContextAsync | model | pinned handle, streaming backend | streaming path exists; unknown finish reason treated as failure (F04 red test) | generic reply, memory context lost (F02), exceptions swallowed (F03) |
| Memory retrieval | BlendedMemoryRetriever with NeuralEmbeddingProvider (default http://127.0.0.1:8080) | memory | embedding provider reachable | NOT satisfied in shipped app (F09) | silent degradation / fallback |
| UPA organ routing | UnifiedProcessAlgorithm.processTurn | process | organ accepts event | organs run; organ failure evidence lossy (F05) | coarse failure_code only |
| Response | reply text -> TTS (VoiceService, Sherpa/Piper/System) | voice | TTS engine | Piper Amy advertised but not installed (F14) | TTS fallback |
| Outcome | UPA transition observer, workload outcome recorder, turn trace | process/trace | observers notified | runCatching wrappers swallow observer errors | no evidence of observer failure |

Broken handoffs found along the trace: (1) retrieved memory is not injected into the model prompt (F02); (2) a neural generation failure produces no failure signal (F03) and the status/reply pair is inconsistent (F04); (3) organ failure evidence is lossy (F05); (4) the human side has no reachable neural embedding/model runtime (F09, prior device evidence).

## 6. Broken dependency and integration map

| Dependency | Status | Broken point | Downstream affected |
|---|---|---|---|---|
| Android SpeechRecognizer (cloud + offline) | wired, but EXTRA_PREFER_OFFLINE=true forced (F06) | voice input | voice pipeline, STT accuracy (prior: synthetic loopback STT poor) |
| llama-server at 127.0.0.1:8080 (Ollama/llama.cpp adapters, NeuralEmbeddingProvider) | no server in production (F09) | model, memory, embedding | conversation model path, memory retrieval |
| AntiGem bridge (127.0.0.1:1236) | client default port 1236; client singleton never reset (F13) | AntiGem handoff | engineering bridge |
| Live Control client (OkHttpClient singleton) | client cached, stop does not reset (F13) | Live Control | reconnect after stop |
| Runtime service (START_STICKY) | no owner stop (F12) | runtime lifecycle | crash recovery vs intentional stop conflated |
| Executor pools (FridayApplication) | never shut down (F07) | process lifecycle | thread leak |
| ModelManager health loop | uncancellable, swallows errors (F08) | model diagnostics | health status |
| UPA transition observer / workload outcome recorder | wrapped in runCatching (UnifiedProcessAlgorithm.kt ~340) | process evidence | observer failures invisible |
| Memory retrieval provider selection | embedding provider default unreachable (F09) | memory | retrieval quality/fallback labeling |

## 7. Missing implementation register

- Cloud VM stress-test executor (stub, documented TODO) - sandbox/CloudVmSandboxExecutor.kt:11.
- Owner-controlled stop for the START_STICKY runtime service (F12).
- Live Control client reset path (F13).
- Cancellation of ModelManager.startHealthChecks loop (F08).
- Real embedding runtime integration for NeuralEmbeddingProvider (F09).
- Memory context injection fix on sendWithContextAsync (F02).
- Piper English US (Amy) model provisioning or removal of the advertisement (F14).
- Empty catch blocks that swallow: Telemetry.kt:53, TtsBridge.kt:100.
- Executor shutdown in FridayApplication (F07).
- CognitiveEngine DIRECT_REPLY untyped-exception handling (F15, suspected).
- Main-thread liveness watchdog policy (F16, suspected).
- Model-load memory admission preflight (F17, suspected).

## 8. Test and CI findings

- Workflow build (push to main), run 49135650262, head 87aa15e53e2b8a95e01172f1b6c3fb6505d4c44b: job JVM unit tests (shard 2) FAILED; failing test: ModelManagerTest > unknown worker stop reason never counts as successful neural generation - org.junit.ComparisonFailure at ModelManagerTest.kt:226: expected My offline model runtime is unavailable or a supported resident model is not installed... (MODEL_SERVER_UNREACHABLE_REPLY) but was empty. Jobs Aggregate JVM test evidence and Enforce full verification before mainline signing also failed; other jobs succeeded.
- Evidence artifact: /data/user/0/ai.antigem/files/usr/tmp/ci-artifacts/TEST-ai.friday.assistant.model.ModelManagerTest.xml (ComparisonFailure message quoted in section 3/F04).
- main head 5c28214c0 has no CI run (verified via gh run list --commit 5c28214c0): the head commit (Add files via upload, adds only FRIDAY_BUILDER_FAILURE_ROOT_CAUSE_REPORT.md) is unverified by CI.
- Earlier main runs (e.g. run 49128839715 head 5e91cacdf) were green; the red run is the newest main build.
- Local environment: no Java/Android SDK; local test execution was not possible.

## 9. Confirmed versus suspected problems

Confirmed (source/CI evidence): F01, F02, F03, F04, F05, F06, F07, F08, F09, F10, F11, F12, F13, F14, F19.
Suspected (device/prior evidence; source location not pinned in this audit): F15 (CognitiveEngine DIRECT_REPLY untyped exception), F16 (main-thread liveness watchdog ~3500 ms), F17 (memory pressure during model load kills system apps), F18 (heuristic reported as neural).
Prior-evidence items now fixed in main (but not in the installed APK): stale inspection inventory projection (imported GGUFs now counted in FridayInspectionSnapshotProvider.kt:40-49), CPU provenance/cpuLoadStatus fields (AndroidResourceSnapshot), v3 command contract for models.load_model with provider_type=LOCAL_GGUF (FridayEngineeringCommandBridge.kt:1017-1045).

## 10. Root cause analysis

- The red test and the status/lastReply ordering defect share one root cause: ModelManager.attemptSend publishes the failure status (line 1222) before the bounded failure reply (_lastReply, line 1226), and sendWithContextAsync additionally swallows typed generation failures (F03). The test asserts the intended invariant: an unsuccessful finish reason must publish only the bounded failure reply and must never record a successful neural model identity.
- The memory context loss is a Kotlin escaping bug: backslash-dollar interpolation inside an interpolated string literal emits the literal text ${it.content}; the sibling path is correct, so the streaming path alone is broken.
- UPA failure-code collapse is a design choice that threw away diagnostic detail; combined with runCatching around transition observers, organ failure evidence is lossy end to end.
- Hardcoded EXTRA_PREFER_OFFLINE=true, never-shut-down executor pools, uncancellable health loop and the never-reset Live Control client are lifecycle/diagnostic defects: each is an instance of the broader pattern configuration or state established but never consumed/closed, per the missing-implementation register.
- Missing runtime pieces (no llama-server, no GGUF, no cloud provider credential) are deployment/availability gaps, not source bugs; they are recorded in the capability manifest of the installed APK and must be resolved without making the human side network-dependent.

## 11. Dependency-ordered repair sequence

1. Fix the red test / publish order in ModelManager.attemptSend (F04) and make sendWithContextAsync propagate typed failures (F03); add regression tests for unknown finish reasons and for memory injection (F02).
2. Fix the Kotlin escape in ModelManager.sendWithContextAsync memory context (F02).
3. Preserve exception class/message/stack in UPA transition evidence (F05).
4. Make EXTRA_PREFER_OFFLINE dynamic (F06).
5. Add executor shutdown and the runtime service owner stop (F07, F12); reset the Live Control client (F13).
6. Make ModelManager.startHealthChecks cancellable and non-masking (F08).
7. Integrate or explicitly disable NeuralEmbeddingProvider (F09) and add the Piper model or remove its advertisement (F14).
8. Replace the silent catches (F10) and decide on the cloud VM stub (F11).
9. Device-verify the offline model acquisition/activation path (v3 command contract) and the human turn path offline; treat remaining suspected items (F15-F17, F18) with discriminating experiments.

## 12. Objective acceptance criteria

- F01: exact-head CI run exists and is green on main (or the head is explicitly excluded with a recorded reason).
- F02: a model turn with retrieved memory sends the memory items as context (test asserts prompt content).
- F03: a neural generation failure publishes a typed failure to the listener and the failure surface; lastReply is the bounded failure reply only for genuine unavailability.
- F04: after an unsuccessful finish reason, status and lastReply are consistent; the red test passes deterministically.
- F05: transition evidence contains exception class, message and bounded stack; failure_code remains a short code.
- F06: EXTRA_PREFER_OFFLINE follows the setting (offline default on, cloud available when enabled).
- F07/F12: executor pools and the runtime service can be stopped by an owner-controlled action; no leaked threads after stop.
- F08: health loop is cancellable and does not overwrite healthy state with an unmeasured down state.
- F09: memory retrieval works without a nonexistent llama-server, either via a real native embedding path or a labeled fallback.
- F13: stop() clears the cached Live Control client so the next start reconnects fresh.
- F15-F18: discriminating device/source experiments; no claim of resolution without evidence.

## 13. Remaining uncertainties and inaccessible runtime evidence

- No local JVM/Android SDK: no local test run; test results are from CI only.
- Physical-device probes (memory pressure during model load, watchdog timings, handset model status) were not re-run in this audit; they rely on the prior dated evidence in the repository.
- The direct source location of the CognitiveEngine DIRECT_REPLY untyped exception (F15) and the main-thread watchdog policy (F16) were not pinned in this audit; they are marked SUSPECTED.
- Whether the red ModelManagerTest failure is a test race or an implementation ordering defect (F04) is the leading open question; the code shows the status is set before the reply, which is inconsistent with the test's expectation.
- Full 17-area deep trace (voice internals, task scheduler details, Builder cloud execution, OmniRoute runtime, capability registry wiring) could not be exhaustively delegated in this environment; targeted inspection found the items listed above plus the corroboration items in section 9.