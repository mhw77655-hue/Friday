# FRIDAY — COMPLETE APPLICATION FORENSIC TEST AND FAILURE REPORT

**Mission:** inspect and test the entire Friday application, subsystem by subsystem, and identify every remaining defect, broken integration, incomplete implementation, architectural inconsistency, regression and incorrect runtime behaviour.

**Audit basis (this session):** the local checkout at `/data/user/0/ai.antigem/files/home/Friday` (branch `main`, HEAD `c821078ba7f1701d61b9832c3f9f1a94665524e`), read-only source inspection. The working tree additionally contains one uncommitted modification (`mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt`) and untracked `docs/*` audit material. `origin/main` is at `5c28214c0621d26e44c421c8ce6036db7909a39e`; the local checkout is 49 commits behind (see FRD-19).

**Method:** (a) full source inventory and read-only trace of every production Kotlin file under `mobile/app/src/main/java/ai/friday/assistant/`, the manifest, the Gradle files and the JVM test sources; (b) cross-check of each claim against the cited source lines; (c) reuse of previously exported device/CI evidence only as corroboration, each re-verified where possible.

**Honesty rules:** no source code was changed, no device probe (no `su`/`adb`/`rish`) was run, no test was executed locally (no JVM/Android SDK in this session). Runtime/device-only observations are labelled accordingly.

---

## 0. Audit basis and constraints

- Source root: `/data/user/0/ai.antigem/files/home/Friday`
- Local HEAD: `c821078ba7f1701d61b9832c3f9f1a94665524e`
- `origin/main`: `5c28214c0621d26e44c421c8ce6036db7909a39e` (local is 49 commits behind)
- Working-tree-only change: `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` (dynamic on-device recognizer selection + dynamic `EXTRA_PREFER_OFFLINE`)
- Untracked (not part of either revision): `FRIDAY_COMPLETE_FORENSIC_FAILURE_AUDIT.{md,json}`, `docs/APPLICATION_MAP.md`, `docs/DEVICE_*`, `docs/INTEGRATION_CONFIGURATION.md`, `docs/KNOWN_FAILURES.md`, `docs/RUNTIME_AND_PROCESS_MAP.md`, `docs/SCREEN_AND_SETTINGS_CATALOG.md`, `docs/UNVERIFIED_CAPABILITIES.md`, `docs/USER_WORKFLOWS.md`, `docs/device-evidence/`, `docs/execution-reports/`
- No Java/Android SDK/Gradle in this session; no local build or unit-test run possible.
- No device access tools were used (per instructions, device access only on explicit request).

## 0.1 Coverage ledger

| # | Area (task item) | Status | Findings |
|---|---|---|---|
| 1 | Application architecture and startup | DEFECT FOUND | FRD-07 (executor pools never shut down), FRD-19 (repo behind origin/main) |
| 2 | Friday Builder and autonomous execution | DEFECT FOUND | FRD-14 (cloud VM sandbox stub), dead-code Builder (`builder/FabricatorEngine` never instantiated; no `FabricatorBackend` in production source) |
| 3 | OmniRoute embedded runtime and provider routing | TESTED (static) | No `OmniRoute` component found in production source (only legacy `vault/` and prior audit prose); routing is done by `CloudModelRouter`/`ModelManager`/`LatencyLayer` |
| 4 | Provider authentication, subscriptions and inference | DEFECT FOUND | FRD-18a (heuristic adapter masquerades as a successful neural generation via the `generate()` path) |
| 5 | AntiGem integration and report handoff | TESTED (static) | AntiGemHandoff is explicit user-mediated; AntiGemBridgeClient is loopback-only read-only client (port 1236) |
| 6 | Model catalogue, downloads, verification and private model storage | TESTED (static) | FRD-17 (AArch64AsmModelBackend error messages contain literal `${...}` text due to escaped interpolation) |
| 7 | Resident neural inference and resource governance | DEFECT FOUND | FRD-17, FRD-08 (health loop uncancellable / masks errors) |
| 8 | Conversation, context management and memory | DEFECT FOUND | FRD-02 (memory context lost on streaming path), FRD-03 (generation exceptions swallowed) |
| 9 | Semantic search and embeddings | DEFECT FOUND | FRD-09 (NeuralEmbeddingProvider targets nonexistent llama-server at 127.0.0.1:8080) |
| 10 | Voice input, speech recognition, voice output and lifecycle | DEFECT FOUND | FRD-06 (main: `EXTRA_PREFER_OFFLINE=true` hardcoded), FRD-18b (Piper Amy advertised but not installable), FRD-11 (TTS player stop/release errors swallowed) |
| 11 | Live Control and device communication | DEFECT FOUND | FRD-16 (Live Control client singleton never reset after stop) |
| 12 | Permissions, networking, background services and lifecycle recovery | TESTED (static) | Runtime service stop path exists (`FridayRuntimeService.stopIfNoPersistentOwner` -> `stopService`, invoked from `FridayRuntimeController.disable`); crash restart via START_STICKY retained by design. Executor pools (FRD-07) are listed under area 1. |
| 13 | Task execution, tools, skills and integrations | DEFECT FOUND | dead-code Builder (see #2) |
| 14 | Error handling, logging, diagnostics and fallback behaviour | DEFECT FOUND | FRD-05 (UPA failure evidence lossy), FRD-10 (malformed telemetry lines dropped), FRD-12 (malformed persisted failure lines dropped), FRD-13 (empty catches in VoiceOrganismHost) |
| 15 | Persistence, database integrity and recovery | TESTED (static) | FRD-12 (malformed persisted failure lines silently dropped in FailureStore.loadRecent) |
| 16 | Security, privacy and resource limits | TESTED (static) | No confirmed source defect found in this pass |
| 17 | UI, settings and user-facing status accuracy | DEFECT FOUND | FRD-18b (Piper Amy advertised while unusable), FRD-04 (status/lastReply publish order makes status/reply inconsistent) |
| 18 | Build configuration, dependencies and release integrity | DEFECT FOUND | FRD-01 (red CI run + head commit without any CI run), FRD-19 (local behind origin/main) |

## 0.2 Prior-report corroboration (not assumed)

The previously exported reports (`FRIDAY_1421_FULL_AUDIT*`, `FRIDAY_COMPLETE_FORENSIC_FAILURE_AUDIT*`, `friday-session-facts.md`, `FRIDAY_BUILDER_FAILURE_ROOT_CAUSE_REPORT.md`) were used only as leads. Every lead was re-checked against the current source in this session; each item is re-classified above rather than inherited blindly.

---

## 1. Confirmed defects (class A — code defects)

### FRD-01 — CRITICAL | CI: red run on a non-head commit and no run for the main head
- **Class:** confirmed (CI evidence, corroborated)
- **Severity:** critical
- **Subsystem:** build configuration / CI (`.github/workflows/build.yml`, push trigger on `main`)
- **Location:** `.github/workflows/build.yml:3-5` (push → main); local HEAD `c821078ba7f1701d61b9832c3f9f1a94665524e`
- **Component/function:** CI pipeline
- **Failure:** The newest main build (run `49135650262`, head `87aa15e53e2b8a95e01172f1b6c3fb6505d4c44b`) failed: JVM unit tests (shard 2) FAILED, "Aggregate JVM test evidence" FAILED, "Enforce full verification before mainline signing" FAILED. The failing test is `ai.friday.assistant.model.ModelManagerTest > unknown worker stop reason never counts as successful neural generation`, a `org.junit.ComparisonFailure`: expected `My offline model runtime is unavailable or a supported resident model is not installed. I am still here; import a GGUF supported by Friday's bundled offline inference runtime and I can retry.` but was empty. The other lanes (source inventory, OmniRoute runtime prep, shards 0/1/3/4/5, debug-apk, phone twin, report-failure) passed.
- **Reproduction:** Inspect CI run list for main (no `gh` in this session; evidence from the exported artifact `/data/user/0/ai.antigem/files/usr/tmp/ci-artifacts/TEST-ai.friday.assistant.model.ModelManagerTest.xml`, which contains the ComparisonFailure message quoted above).
- **Expected:** Every main commit has a green run on its exact head; the red run must be reproduced and fixed at the exact failing revision.
- **Actual:** Red CI on a non-head commit; the current main head commit ("Add files via upload") has no CI run at all, so the authoritative revision is unverified.
- **Root cause:** The red test asserts that an unsuccessful stream finish reason must publish only the bounded failure reply (`MODEL_SERVER_UNREACHABLE_REPLY`) and never record a successful neural model identity. In the current source the publish order/paths do not satisfy that invariant (see FRD-04 and FRD-03), and the head commit has no CI run because the push trigger/workflow does not cover it (workflow contract gap).
- **Other components affected:** Aggregate JVM test evidence, release signing gate, all downstream mainline gates.
- **Evidence:** `/data/user/0/ai.antigem/files/usr/tmp/ci-artifacts/TEST-ai.friday.assistant.model.ModelManagerTest.xml`; `.github/workflows/build.yml:3-5`.
- **Repair:** Fix the ModelManager failure publication order/paths (FRD-03/FRD-04), re-run the exact failing revision, and ensure the push-triggered build workflow runs for every main commit (verify the head commit has a run).
- **Regression tests:** ModelManagerTest `unknown worker stop reason never counts as successful neural generation`; test asserting `lastReply == MODEL_SERVER_UNREACHABLE_REPLY` and `lastNeuralModelId == null` for an unsuccessful finish reason; CI contract test that every main head commit has a run.

### FRD-02 — Memory context is lost on the production streaming path (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** conversation / context management / memory (model streaming path)
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1265`
- **Component/function:** `ModelManager.sendWithContextAsync`
- **Failure:** `memoryItems.map { "- \${it.content}" }` — the backslash before `$` escapes the interpolation in Kotlin, so the emitted prompt text is the literal `- ${it.content}` instead of the memory item's content. Retrieved memory is therefore never injected into the model prompt on the production streaming path.
- **Reproduction:** Source trace: `CognitiveEngine.process` (DIRECT_REPLY and CAPABILITY_CALL branches) and `TurnPathAssembly` call `modelManager.sendWithContextAsync(fullContextMessage, memoryItems, ...)` with non-empty `memoryItems`; the prompt sent to the backend contains the literal `- ${it.content}` line instead of the memory content. The sibling `sendWithContext` (line 1300) uses the correct `- ${it.content}`.
- **Expected:** The memory items must be appended as real context lines (`- <content>`).
- **Actual:** Prompt contains the literal placeholder text; memory retrieval silently lost on the production path.
- **Root cause:** Kotlin escaping error: `\${` inside a string template emits a literal `$`.
- **Other components affected:** conversation model path, memory injection, any caller of `sendWithContextAsync` with memory items (CognitiveEngine.kt:594, 614; TurnPathAssembly.kt:448 passes `emptyList()`).
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1265`; comparison with line 1300 (`"- ${it.content}"`).
- **Repair:** Remove the backslash: `memoryItems.map { "- ${it.content}" }`.
- **Regression tests:** unit test that `sendWithContextAsync` with non-empty `memoryItems` produces a prompt containing each item's content (e.g. assert the model received `Memory item A` text).

### FRD-03 — `sendWithContextAsync` swallows generation exceptions (HIGH)
- **Class:** confirmed code defect (A)
- **Severity:** high
- **Subsystem:** resident neural inference / model streaming path
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1287-1288`
- **Component/function:** `ModelManager.sendWithContextAsync`
- **Failure:** `catch (_: Exception) { MODEL_SERVER_UNREACHABLE_REPLY }` swallows every non-cancellation exception escaping `generateBackendContent`, in particular `ModelGenerationFailure` (e.g. `UNSUCCESSFUL_FINISH_REASON`, `GenerationEvent.Failed`) and `IllegalStateException` from stream sequence checks/tool-call handling. The failure is converted into the generic unavailability reply; no `onFailed` listener call, no failure record, no exception propagation, and `_lastReply`/status are not updated to reflect the typed failure.
- **Reproduction:** Force the pinned backend to throw `ModelGenerationFailure(code = "UNSUCCESSFUL_FINISH_REASON", ...)` from a stream `Completed` event (the same condition the red CI test exercises) and call `sendWithContextAsync` with a pinned handle: the caller receives `MODEL_SERVER_UNREACHABLE_REPLY` as if the model were absent; diagnostics show no failure.
- **Expected:** Typed generation failures must be rethrown or reported through the failure surface/listener (with the bounded reply only as the user-facing fallback for genuine unavailability).
- **Actual:** All exceptions collapse into the same generic reply; the failure is invisible to listeners/diagnostics.
- **Root cause:** Broad `catch (_: Exception)` with a constant return value in the streaming conversation path.
- **Other components affected:** conversation model path (CognitiveEngine.kt:594, 614; TurnPathAssembly.kt:448), diagnostics/failure surface.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1274-1291`; sibling `attemptSend` handles `ModelGenerationFailure` explicitly (lines 1216-1226).
- **Repair:** Catch `ModelGenerationFailure` and `IllegalStateException`/stream-contract violations separately and rethrow/report them; keep `CancellationException` rethrow.
- **Regression tests:** unit test with a streaming backend that emits a `Completed` with an unknown finish reason, then assert the caller observes a typed failure (listener `onFailed`) rather than the generic unavailability reply; test for stream sequence gap / unhandled tool call.

### FRD-04 — Status is published before the failure reply; reply/status values disagree (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** model status/lastReply publication ordering
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1205-1209` and `1221-1225`
- **Component/function:** `ModelManager.attemptSend`
- **Failure:** In the "brain unreachable" branch the status (`... brain unreachable after N attempts`) is set at line 1205, `onFailed` is notified (1206-1208) and only then `_lastReply` is set (1209). In the `ModelGenerationFailure` branch, `_status.value = "$providerLabel inference rejected (${failure.code})"` is set at line 1221 before `_lastReply` is set at line 1225. An observer that reads status first sees a failure status while `lastReply` is still empty; and for a typed generation failure the listener receives `failure.message` while `_lastReply` is set to the generic `MODEL_SERVER_UNREACHABLE_REPLY`, so status/reply are inconsistent.
- **Reproduction:** The red CI test (`unknown worker stop reason never counts as successful neural generation`) asserts `lastReply == MODEL_SERVER_UNREACHABLE_REPLY` and reads status via `manager.status.first { it.contains("UNSUCCESSFUL_FINISH_REASON") }`; the observed lastReply was empty (ComparisonFailure in the CI artifact).
- **Expected:** The bounded failure reply must be published to `_lastReply` before the failure status is published, and status/reply must agree (a typed generation failure must not present the generic unavailability reply as its last reply).
- **Actual:** Status is published before the reply; the two surfaces disagree on failure content.
- **Root cause:** Publish order in `attemptSend`'s failure branches (status → notify → lastReply) and the generic reply overwriting the typed failure message.
- **Other components affected:** model status surface, UI "last reply" display, diagnostics.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1205-1209`, `1221-1225`; red-test failure message in `/data/user/0/ai.antigem/files/usr/tmp/ci-artifacts/TEST-ai.friday.assistant.model.ModelManagerTest.xml`.
- **Repair:** Set `_lastReply` (the bounded reply) before setting the failure status/notify; for a typed `ModelGenerationFailure`, keep the failure message consistent with the published reply contract asserted by the test.
- **Regression tests:** the red ModelManagerTest plus ordering test asserting `lastReply` is visible when the failure status is observed.

### FRD-05 — UPA failure evidence is lossy (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** process / turn lifecycle (UnifiedProcessAlgorithm)
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/process/UnifiedProcessAlgorithm.kt:216-227` and `:318`
- **Component/function:** `safeFailureCode` / organ failure evidence
- **Failure:** every organ failure is reduced to a coarse code via `problem.javaClass.simpleName` mapping (ILLEGAL_STATE, ILLEGAL_ARGUMENT, SECURITY, IO, DATABASE, NULL_POINTER, TIMEOUT, REMOTE, else OTHER). The transition evidence carries only `failure_code`; the exception class, message and stack are discarded, so the cause of an organ failure cannot be recovered from diagnostics.
- **Reproduction:** Any organ `execute` that throws (e.g. `java.net.ConnectException`, `IllegalStateException`, `SQLiteException`) records `{"failure_code": "OTHER"}` (or a coarse code) with no exception detail.
- **Expected:** Preserve the exception class, message and a bounded stack in the transition evidence; keep the short code as a separate field.
- **Actual:** Only the coarse code survives.
- **Root cause:** `safeFailureCode(problem)` discards the `Throwable` detail; evidence built from `safeFailureCode` only.
- **Other components affected:** turn diagnostics journal (`FridayTurnDiagnostics`), post-mortem tooling, failure triage.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/process/UnifiedProcessAlgorithm.kt:216-227`, `:318`; call site `try { selected.execute(...) } catch (problem: Exception)` (lines ~289-306).
- **Repair:** Capture `problem.javaClass.simpleName`, `problem.message`, and a bounded stack trace into the evidence map (e.g. `failure_code`, `failure_exception_class`, `failure_message`, `failure_stack`); keep `failure_code` for compatibility.
- **Regression tests:** unit test that a throwing organ produces evidence containing the exception class/message/stack; integration test over a turn journal.

### FRD-06 — Main (committed) forces offline-only STT (`EXTRA_PREFER_OFFLINE=true`)
- **Class:** confirmed code defect (A) — on `main`; the working tree has an uncommitted fix
- **Severity:** medium
- **Subsystem:** voice input / speech recognition
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt:165` (working tree now reads `useOnDeviceRecognizer`)
- **Component/function:** `PlatformSpeechRecognizerPort` intent construction
- **Failure:** The recognizer intent always sets `EXTRA_PREFER_OFFLINE=true`, so the cloud (Google) recognizer can never be selected even when the owner enables cloud STT. (The working tree contains an uncommitted modification replacing the hardcoded `true` with `useOnDeviceRecognizer`, which is derived from on-device availability; that fix is not part of `main`.)
- **Reproduction:** `git show HEAD:.../FridaySpeechRecognizer.kt` line 165: `putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)`.
- **Expected:** `EXTRA_PREFER_OFFLINE` must follow the configured recognizer mode (offline by default, cloud available when enabled).
- **Actual:** Cloud STT unreachable on the committed main.
- **Root cause:** Hardcoded literal.
- **Other components affected:** voice input path, turn routing (STT source cloud vs local), tests.
- **Evidence:** `git show HEAD:mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt | sed -n '160,170p'`.
- **Repair:** Apply the working-tree dynamic selection (or an equivalent explicit preference read) on main.
- **Regression tests:** test that the recognizer intent's `EXTRA_PREFER_OFFLINE` equals the configured preference; test that on-device recognizer is used only when available.

### FRD-07 — Executor pools in FridayApplication are never shut down (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** application architecture / startup
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt:23-34`
- **Component/function:** `startupExecutor`, `maintenanceExecutor`, `shizukuExecutor`
- **Failure:** The application creates three executors (`Executors.newSingleThreadExecutor` / `newFixedThreadPool(2)`) and never shuts them down; after a process restart they are abandoned, leaking threads and preventing clean shutdown of long-lived maintenance loops.
- **Reproduction:** `grep -n "shutdown" mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt` returns nothing; the three fields are `private val ... by lazy { Executors.new... }` with no `shutdown()`/`shutdownNow()` call anywhere in the file.
- **Expected:** Provide an owner-controlled shutdown path and shut down all three pools.
- **Actual:** No shutdown path exists.
- **Root cause:** Executors created without lifecycle wiring.
- **Other components affected:** process lifecycle, thread leaks, maintenance tasks.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt:23-34`; usages at lines 67, 73, 95, 125, 135.
- **Repair:** Hold the executors, add a shutdown hook/owner action, and shut them down on owner stop.
- **Regression tests:** test that Application shutdown (or a test hook) stops all executor threads; leak test asserting no non-daemon threads after stop.

### FRD-08 — ModelManager.startHealthChecks is an uncancellable infinite loop that masks health errors (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** model diagnostics / health
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1341-1358`
- **Component/function:** `ModelManager.startHealthChecks`
- **Failure:** `while (true) { delay(intervalMs); try { health() } catch (e: Exception) { _providerHealth.value = ProviderHealth(isHealthy=false, latencyMs=-1, modelLoaded=false, currentModel=null, error=e.message) } }`. The loop never terminates and cannot be cancelled (launched on the model scope with no job handle); any `health()` exception is converted into a permanent DOWN state with `latencyMs = -1`, overwriting a healthy provider and masking transient errors.
- **Reproduction:** Call `startHealthChecks()`; the coroutine runs forever; inject a transient exception in `health()` and observe `_providerHealth` flip to unhealthy.
- **Expected:** Health checks should be cancellable (scope/job), bounded by model/runtime state, and transient errors must not overwrite a healthy provider with an unmeasured down state.
- **Actual:** Unbounded loop, uncancellable, masks errors.
- **Root cause:** `while (true)` + catch that fabricates a DOWN `ProviderHealth`.
- **Other components affected:** model health surface used by UI/diagnostics.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1341-1358`; `health()` at line 402.
- **Repair:** Use a cancellable job (e.g. `scope.launch { while (!job.isCancelled) { delay; ... } }` or a `Flow`/supervisor), and on exception preserve the last known health (or mark unknown) instead of forcing DOWN.
- **Regression tests:** test that startHealthChecks can be cancelled; test that a transient health() exception does not overwrite a healthy ProviderHealth.

### FRD-09 — NeuralEmbeddingProvider targets a nonexistent llama-server (HIGH)
- **Class:** confirmed code defect (A)
- **Severity:** high
- **Subsystem:** semantic search / embeddings / memory retrieval
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/memory/NeuralEmbeddingProvider.kt:38`
- **Component/function:** `NeuralEmbeddingProvider` (default `baseUrl`)
- **Failure:** The production embedding provider posts to `http://127.0.0.1:8080` (`baseUrl = "http://127.0.0.1:8080"`, line 38) and claims to use a llama.cpp `/embedding` endpoint; no llama-server listens in the shipped app, so `embed()` fails (connection refused/timeout) and memory retrieval that requires neural embeddings silently degrades.
- **Reproduction:** Source trace: the only local model HTTP endpoint in the repo is documented as an opt-in Ollama/live-llama diagnostic (see build.gradle.kts `verifyLiveOllama` notes); no production code starts a llama-server. `NeuralEmbeddingProvider.embed` does an HTTP POST to that base URL.
- **Expected:** Either wire the real native embedding runtime (ProcessIsolatedModelBackend / InferenceService path) or make the fallback explicit and labeled.
- **Actual:** embed() fails; silent degradation of semantic search/memory retrieval.
- **Root cause:** Production embedding provider assumed a llama-server loopback that is not part of the shipped runtime.
- **Other components affected:** memory retrieval (BlendedMemoryRetriever), semantic search, turn context.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/memory/NeuralEmbeddingProvider.kt:38`; KDoc at lines 1-30 describes the llama-server `/embedding` endpoint.
- **Repair:** Integrate a real on-device embedding path or gate the provider behind an explicit availability check and surface the gap in diagnostics (do not silently degrade).
- **Regression tests:** unit test asserting embed() fails gracefully (labeled fallback) when no server is present, and an integration test with a real/local llama-server when available.

### FRD-10 — Malformed telemetry lines are silently dropped (LOW)
- **Class:** confirmed code defect (A)
- **Severity:** low
- **Subsystem:** error handling / logging / telemetry
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/Telemetry.kt:53`
- **Component/function:** `Telemetry.summarize`
- **Failure:** `file.forEachLine { ... try { JSONObject(line) ... } catch (e: Exception) { } }` — a malformed telemetry line is silently swallowed; the summary does not report it.
- **Reproduction:** Append a garbage line to the telemetry file and call `summarize()`; the line is skipped without any log or count.
- **Expected:** Log malformed lines (or count/report them) so telemetry corruption is visible.
- **Actual:** Silently dropped.
- **Root cause:** Empty catch in the parse loop.
- **Other components affected:** diagnostics/telemetry surface.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/Telemetry.kt:47-56`.
- **Repair:** Log the malformed line (Log.w) or expose a malformed-line count.
- **Regression tests:** unit test with a file containing a valid and an invalid line; assert the invalid line is reported.

### FRD-11 — TtsBridge.stopSpeaking swallows MediaPlayer stop/release errors (LOW)
- **Class:** confirmed code defect (A)
- **Severity:** low
- **Subsystem:** voice output / TTS lifecycle
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/TtsBridge.kt:100`
- **Component/function:** `TtsBridge.stopSpeaking`
- **Failure:** `catch (e: Exception) { }` around `player.stop()` / `player.release()` swallows player lifecycle errors; a failing stop/release is invisible.
- **Reproduction:** Source trace: `stopSpeaking()` releases `activeCloudPlayer` and `activeAckPlayer` inside try/catch that discards the exception.
- **Expected:** Record the error on the failure/telemetry surface.
- **Actual:** Swallowed.
- **Root cause:** Empty catch.
- **Other components affected:** TTS lifecycle, diagnostics.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/TtsBridge.kt:96-103`.
- **Repair:** Log or report the exception (FailureReport/telemetry).
- **Regression tests:** unit test with a fake player whose release throws; assert the error is surfaced.

### FRD-12 — FailureStore.loadRecent silently drops malformed persisted failure lines (LOW)
- **Class:** confirmed code defect (A)
- **Severity:** low
- **Subsystem:** persistence / database integrity / failure records
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/failure/FailureStore.kt:194-196`
- **Component/function:** `FailureStore.loadRecent`
- **Failure:** `.mapNotNull { line -> try { fromJson(JSONObject(line)) } catch (_: Exception) { null } }` — a malformed persisted failure line is silently discarded (mapped to null), so corruption in the failure store is invisible.
- **Reproduction:** Persist a garbage line (or corrupt one) in the failures store file and call `loadRecent()`; the line is skipped without any log/report.
- **Expected:** Log/report the malformed line (or fail loudly), keeping the valid lines.
- **Actual:** Silently dropped.
- **Root cause:** Empty catch inside `mapNotNull`.
- **Other components affected:** failure record recovery.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/failure/FailureStore.kt:190-200`.
- **Repair:** Log the malformed line and continue (best-effort), or surface a corruption count.
- **Regression tests:** unit test with a store file containing one valid and one invalid JSON line; assert the valid line loads and the invalid one is reported.

### FRD-13 — VoiceOrganismHost.cleanupBinding swallows binding cleanup exceptions (LOW)
- **Class:** confirmed code defect (A)
- **Severity:** low
- **Subsystem:** voice lifecycle
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/voice/VoiceOrganismHost.kt:357-364`
- **Component/function:** `VoiceOrganismHost.cleanupBinding`
- **Failure:** `try { binder?.unlinkToDeath(...) } catch (_: Exception) {}` and `try { if (bound) context.unbindService(connection) } catch (_: Exception) {}` — exceptions while unlinking/unbinding the voice service connection are discarded; a stuck/unbound state can persist silently.
- **Reproduction:** Source trace of `cleanupBinding()`.
- **Expected:** Report the failure (log/FailureReport) so binding cleanup problems are visible.
- **Actual:** Swallowed.
- **Root cause:** Empty catches.
- **Other components affected:** voice service lifecycle.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/voice/VoiceOrganismHost.kt:355-365`.
- **Repair:** Log or report the exception.
- **Regression tests:** unit test with a binder/unbinder stub that throws; assert surfaced.

### FRD-14 — Cloud VM stress-test backend is a failing stub (LOW)
- **Class:** confirmed code defect (A)
- **Severity:** low
- **Subsystem:** builder / autonomous execution (sandbox)
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/sandbox/CloudVmSandboxExecutor.kt:11` (TODO) and `:36-52`
- **Component/function:** `CloudVmSandboxExecutor.stressTest`
- **Failure:** The only implementation returns `passed = false` with `actual = "cloud VM sandbox is not implemented"`, `log = ["cloud VM sandbox unavailable; failing closed"]`; the class header says it is an explicit stub, not wired into the default path.
- **Reproduction:** Call the sandbox stress-test path for a candidate patch; it always fails with "not implemented".
- **Expected:** Either implement the cloud VM execution path or explicitly retire the interface (and remove the advertisement of the capability).
- **Actual:** Dead stub that fails closed.
- **Root cause:** No cloud VM provisioning/execution implementation exists.
- **Other components affected:** builder/self-repair candidate stress path.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/sandbox/CloudVmSandboxExecutor.kt:1-52`.
- **Repair:** Implement or retire with an explicit capability-gap report.
- **Regression tests:** contract test asserting the stub is not advertised as available; once implemented, tests for the VM run.

### FRD-16 — Live Control client singleton is never reset after stop (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** Live Control / device communication
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayLiveControlRuntime.kt:78-83` and `:107-111`
- **Component/function:** `FridayLiveControlRuntime.client(context)` / `stop(context)`
- **Failure:** `private fun client(context: Context): FridayLiveControlClient = client ?: synchronized(this) { client ?: FridayLiveControlClient(...).also { client = it } }`; `stop()` only calls `client?.stop()` and never clears the cached `client`. A later `start()` reuses the same (stopped) client instance, so reconnection does not create a fresh client/socket.
- **Reproduction:** `stop(context)` then `start(context)`; `client` field still holds the old instance; the new start calls `start()` on the stopped client (socket dead) instead of constructing a new client.
- **Expected:** `stop()` should null the cached client (or provide a reset) so the next start creates a fresh client.
- **Actual:** Cached stopped client is reused.
- **Root cause:** The singleton cache is never invalidated on stop.
- **Other components affected:** Live Control reconnect, engineering command bridge.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayLiveControlRuntime.kt:67-83`, `:107-111`.
- **Repair:** In `stop()`, set the cached `client` to null (inside the synchronized block) after stopping.
- **Regression tests:** unit test that stop() then start() creates a new client instance (fresh socket), and that isRunning reflects the new client.

### FRD-17 — AArch64AsmModelBackend error/warning messages contain literal `${...}` text (LOW)
- **Class:** confirmed code defect (A)
- **Severity:** low
- **Subsystem:** resident neural inference (native worker)
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/model/asm/Aarch64AsmModelBackend.kt:252`, `:313`, `:332`, `:339`, `:342`
- **Component/function:** AArch64AsmModelBackend messages
- **Failure:** In Kotlin, `\${` inside a string literal escapes the dollar, so the message contains the literal text `${handle.id}` / `${done.generatedTokens}` / `${done.stopReason}` / `${error.code}` / `${error.message}` / `${frame.type}` instead of the interpolated values.
- **Reproduction:** Source grep for `\\\$` in the file shows 5 occurrences; e.g. line 252 throws `IllegalStateException("Model handle \${handle.id} is not loaded.")` which prints `Model handle ${handle.id} is not loaded.`
- **Expected:** Interpolated values in diagnostics/error messages.
- **Actual:** Literal `${...}` text in error messages (misleading diagnostics).
- **Root cause:** Same Kotlin escaping mistake as FRD-02, in five additional sites.
- **Other components affected:** native worker diagnostics, failure triage.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/model/asm/Aarch64AsmModelBackend.kt:252,313,332,339,342`.
- **Repair:** Remove the backslashes.
- **Regression tests:** unit tests asserting the thrown message contains the actual handle id / token count / stop reason / error code / frame type.

### FRD-18a — The heuristic adapter masquerades as a successful neural generation (MEDIUM)
- **Class:** confirmed code defect (A)
- **Severity:** medium
- **Subsystem:** provider routing / model status (model-backed vs heuristic)
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1192-1199` (success branch of `attemptSend`) and `HeuristicAdapter.kt:28-45`
- **Component/function:** `ModelManager.attemptSend` (pinnedHandle == null path) / `HeuristicAdapter.generate`
- **Failure:** When no pinned model handle exists, `attemptSend` calls `generate(...)` which delegates to `_activeProvider` (the `HeuristicAdapter` when no neural model is configured). The heuristic result has `finishReason = FinishReason.STOP` and non-blank content, so the branch at lines 1189-1199 sets `_status = "ok (offline)"`, notifies `onCompleted` with the heuristic reply and sets `_lastReply` to the heuristic text, while `_lastNeuralModelId` stays null. A keyword/deterministic "generation" is therefore published as a successful model-backed generation.
- **Reproduction:** With no local model loaded, call `manager.send(...)` (no pinned handle); the heuristic adapter returns a keyword response; status becomes "ok (offline)", `onCompleted` fires, `_lastReply` is set, but no neural model identity is recorded.
- **Expected:** Never report the heuristic provider as a neural generation (plan rule); heuristic replies must be labeled as the local heuristic fallback.
- **Actual:** The heuristic reply is indistinguishable from a neural generation in status/lastReply/onCompleted.
- **Root cause:** The success path in `attemptSend` does not check whether the result came from a real model handle (pinnedHandle == null ⇒ active provider is the heuristic placeholder).
- **Other components affected:** turn routing (MODEL route must not be chosen when only the heuristic is active), UI "last neural model", diagnostics.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:1192-1199`; `mobile/app/src/main/java/ai/friday/assistant/model/adapters/HeuristicAdapter.kt:28-45`; `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt:323-327` (`generate` uses `_activeProvider`).
- **Repair:** In the success branch, require a pinned/real model handle before recording "ok"/`onCompleted` as a neural generation; route heuristic replies through the explicit heuristic/local-expression path.
- **Regression tests:** test with no model loaded that `send()` does not emit `onCompleted` as a neural generation and does not set `_lastReply` to the heuristic text; the existing red-test name `NONE maps to the local heuristic fallback` documents the intended contract.

### FRD-18b — Piper English US (Amy · Low) is advertised as an available voice model (LOW)
- **Class:** confirmed code defect (A) / misleading UI claim
- **Severity:** low
- **Subsystem:** voice output / voice model catalogue
- **Location:** `mobile/app/src/main/java/ai/friday/assistant/voice/VoiceModelManifest.kt:40-43`; `mobile/app/src/main/java/ai/friday/assistant/ui/screens/VoiceStudioScreen.kt:129-136`
- **Component/function:** `VoiceModelManifest.piperEnglishAmyLow`, `VoiceStudioScreen` voice presentation
- **Failure:** The manifest registers `piperEnglishAmyLow` with displayName "Piper English US (Amy · Low)" and a downloadUrl, but the manifest KDoc states the runtime never downloads voice weights and models load only when already present. The Voice Studio screen then says "Configured provider: Piper VITS / English US (Amy · Low)" as the default presentation and "Piper is used only when its model files are already installed. Otherwise Friday uses an installed offline Android voice." The advertised Piper option is therefore unusable (no pack installed, no auto-provisioning).
- **Reproduction:** Source trace: `VoiceModelManifest.kt:40-43` + KDoc lines 1-12; `VoiceStudioScreen.kt:129-136`.
- **Expected:** Either bundle/provision the model or stop advertising it as an available option.
- **Actual:** Advertisement of an uninstallable voice.
- **Root cause:** Voice catalogue lists a model with no provisioning path.
- **Other components affected:** voice selection UI, TTS provider selection.
- **Evidence:** `mobile/app/src/main/java/ai/friday/assistant/voice/VoiceModelManifest.kt:1-12`, `:40-53`; `mobile/app/src/main/java/ai/friday/assistant/ui/screens/VoiceStudioScreen.kt:129-136`.
- **Repair:** Remove the Piper entry from the advertised list, or add an explicit install path.
- **Regression tests:** UI/catalogue test asserting every advertised voice model has an installed file or an explicit install action.

### FRD-19 — MEDIUM | Repo: local checkout is 49 commits behind origin/main
- **Class:** confirmed (git state)
- **Severity:** medium
- **Subsystem:** repository / build integrity
- **Location:** local HEAD `c821078ba7f1701d61b9832c3f9f1a94665524e`; origin/main `5c28214c0621d26e44c421c8ce6036db7909a39e`
- **Component/function:** git
- **Failure:** The working tree is 49 commits behind `origin/main`; the only uncommitted change is `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` (dynamic recognizer selection + dynamic `EXTRA_PREFER_OFFLINE`), plus untracked `docs/*` audit material.
- **Reproduction:** `git rev-parse HEAD origin/main; git status --porcelain`
- **Expected:** All future work targets origin/main; fixes must be applied on the authoritative revision.
- **Actual:** Local checkout behind origin/main; the FRD-06 fix exists only as an uncommitted working-tree change, so the installed APK (per prior evidence 1.0.1421) does not contain it.
- **Root cause:** Local checkout not fast-forwarded; changes made locally instead of on main.
- **Other components affected:** all source fixes; CI evidence.
- **Evidence:** `git rev-parse HEAD origin/main`, `git status --porcelain`
- **Repair:** Fast-forward/reset to origin/main and re-apply the intended fixes on main.
- **Regression tests:** repository contract test (local checkout == origin/main head).

---

## 2. Confirmed integration failures

| ID | Integration | Finding | Evidence |
|---|---|---|---|
| I-01 | Model streaming path ← memory retrieval | FRD-02: retrieved memory is not injected into the model prompt on the production path (callers: CognitiveEngine.kt:594,614; TurnPathAssembly.kt:448) | ModelManager.kt:1265 |
| I-02 | Neural generation failure ← diagnostics | FRD-03: typed generation failures are swallowed by `sendWithContextAsync`'s broad catch, so no listener/failure record | ModelManager.kt:1287-1288 |
| I-03 | UPA organ failure ← diagnostics | FRD-05: organ failure evidence collapses to a coarse code; exception detail lost | UnifiedProcessAlgorithm.kt:216-227, 318 |
| I-04 | Live Control stop ← reconnect | FRD-16: `stop()` does not clear the cached client, so the next `start()` reuses a dead client | FridayLiveControlRuntime.kt:78-83, 107-111 |
| I-05 | Heuristic fallback ← model status | FRD-18a: heuristic replies are published through the neural success path (`ok (offline)`, `onCompleted`) | ModelManager.kt:1192-1199, HeuristicAdapter.kt:28-45 |
| I-06 | Voice STT mode | FRD-06 (main): cloud STT unreachable because `EXTRA_PREFER_OFFLINE=true` is hardcoded | FridaySpeechRecognizer.kt:165 (main) |
| I-07 | Memory retrieval ← embeddings | FRD-09: `NeuralEmbeddingProvider` posts to a nonexistent llama-server, so embed() fails | NeuralEmbeddingProvider.kt:38 |
| I-08 | Builder capability | dead-code Builder: `builder/FabricatorEngine` never instantiated in main; no `FabricatorBackend` in production source | builder/FabricatorEngine.kt:101; grep for FabricatorBackend (no hits) |

---

## 3. Runtime/device-only failures (from previously exported device evidence; not re-probed in this session)

These are device observations from the previously exported evidence (`friday-session-facts.md`, `FRIDAY_1421_FULL_AUDIT*`, `docs/device-evidence/*`). They are corroborated by source where noted; each is re-classified rather than inherited.

| ID | Observation | Source corroboration | Disposition |
|---|---|---|---|
| D-01 | No llama-server listener on 127.0.0.1:8080 (connection refused) | FRD-09 (NeuralEmbeddingProvider targets that URL) | confirmed source defect (FRD-09); device fact corroborates |
| D-02 | During model load, MemFree ~170 MB; LMK killed system apps (downloads, messaging, gms) | suspected missing model-load memory admission preflight | unverified (device-only) — tracked as suspicion F-17 |
| D-03 | Main-thread liveness watchdog reported 3500 ms stalls (~00:12:43, ~05:45:34) | MainThreadLivenessMonitor exists (FridayEngine.kt:304) | unverified (device-only) — suspicion F-16 |
| D-04 | A turn routed MODEL (neural) collapsed to the local-expression fallback; "Last neural model that generated a response" stayed "none recorded" | suspected untyped exception escape in CognitiveEngine DIRECT_REPLY/model-call seam | unverified (device-only) — suspicion F-15 |
| D-05 | Piper English US (Amy) TTS pack missing on the device | FRD-18b (advertisement without provisioning) | confirmed source defect (FRD-18b) + device fact |
| D-06 | Synthetic STT loopback accuracy poor; only simple utterances recognized | prior S7 | unverified (device-only) |
| D-07 | Live Control OFF (owner decision); no outbound cloud tunnel initiated | prior session fact | not a defect (owner decision) |

## 4. Unverified suspicions

| ID | Claim | Basis | Disposition |
|---|---|---|---|
| U-01 | `CognitiveEngine.process` has no top-level exception boundary around the DIRECT_REPLY model-call seam (`sendBlock`/`modelCall`/`modelManager.sendWithContextAsync` at CognitiveEngine.kt:586-620), so an exception can escape `process()` and be silently converted into a local-expression fallback by the UPA organ loop. | source trace (no try/catch around lines 586-620) + device evidence D-04 | unverified (source location not pinned by the red tests) |
| U-02 | The ~3500 ms main-thread stalls are product defects or slow legitimate work (MainThreadLivenessMonitor policy). | device evidence only | unverified |
| U-03 | Model-load memory admission preflight is missing; loading a large GGUF under low free RAM destabilizes the device. | device evidence only | unverified |
| U-04 | `OmniRoute` embedded runtime exists somewhere (the task lists it; no `OmniRoute` identifier exists in production source, only in `vault/` legacy docs and the prior audit prose). | source search | unverified (not found in current source) |
| U-05 | The red ModelManagerTest failure is a test race rather than the FRD-04 publish-order defect. | CI artifact shows the lastReply assertion failed with an empty value | refuted by source: `attemptSend` failure branches set status before `_lastReply` (FRD-04) and the test asserts the intended invariant; disposition: FRD-04 (ordering defect) |
| U-06 | Whether the local checkout's uncommitted `FridaySpeechRecognizer.kt` change is complete/ correct (dynamic recognizer choice) | not compiled (no JVM/Android SDK) | unverified (source-inspected only) |

## 5. Root-cause relationships and dependency chains

Root causes (shared where noted):

1. **Kotlin escaping error (`\${`)** — affects FRD-02 (ModelManager.kt:1265) and FRD-17 (Aarch64AsmModelBackend.kt:252,313,332,339,342). Both are the same class of bug: a backslash inserted before `$` in a Kotlin string template. Dependency chain: prompt construction (sendWithContextAsync) → model receives wrong prompt → memory context lost; worker diagnostics → misleading error text.
2. **Broad catch with constant return** — FRD-03 (ModelManager.kt:1287-1288) and, in part, FRD-04 (status/lastReply ordering in attemptSend). Chain: backend throws ModelGenerationFailure/IllegalStateException → sendWithContextAsync returns generic unavailability reply; attemptSend publishes status before reply and disagrees on reply content.
3. **Lossy failure funnel** — FRD-05 (safeFailureCode) combined with the UPA organ loop's catch-and-fallback: organ exception → coarse `failure_code` only → fallback organ runs → turn settles SUCCEEDED. Chain: exception → safeFailureCode → evidence map → fallback event → TURN_SETTLED SUCCEEDED. This also explains why device traces showed `failure_code=OTHER` with no exception detail.
4. **Hardcoded configuration values** — FRD-06 (EXTRA_PREFER_OFFLINE=true) and FRD-18b (Piper Amy advertised without provisioning); plus FRD-09 (hardcoded http://127.0.0.1:8080) and the Live Control client singleton (FRD-16).
5. **Missing lifecycle wiring** — FRD-07 (executor pools never shut down), FRD-16 (client cache not reset), FRD-08 (uncancellable health loop). The runtime service stop path exists (`FridayRuntimeService.stopIfNoPersistentOwner` -> `stopService`, invoked from `FridayRuntimeController.disable`).
6. **Silent degradation** — FRD-09 (embedding provider unreachable), FRD-10/FRD-12/FRD-13 (silent catches), FRD-14 (stub fails closed), FRD-18a (heuristic masquerading as neural).

Dependency chain example (memory → turn):
`NeuralEmbeddingProvider.embed()` fails (FRD-09) → `BlendedMemoryRetriever` returns no/fallback items → `memoryItems` non-empty? no → FRD-02 (escaped template) not triggered; when items exist (e.g. from non-neural sources), the prompt still contains the literal `${it.content}` (FRD-02) → model never sees the memory.

Dependency chain example (neural turn):
`modelAvailable()` true (local model pinned) → route MODEL → `CognitiveEngine` DIRECT_REPLY/CAPABILITY_CALL → `modelManager.sendWithContextAsync(...)` → (a) FRD-02 loses memory, (b) FRD-03 swallows typed failures, (c) FRD-04 mis-publishes status/reply → turn may settle with the generic unavailability reply or with no neural model identity recorded.

## 6. Regression tests required

For every confirmed defect, the repair must be covered by at least one regression test:

| Defect | Required regression test |
|---|---|
| FRD-01 | CI contract test: every main head commit has a run; ModelManagerTest `unknown worker stop reason...` passes at the exact failing revision. |
| FRD-02 | Unit test: `sendWithContextAsync` with memory items → prompt contains each item content (no literal `${it.content}`). |
| FRD-03 | Unit test: streaming backend throwing `ModelGenerationFailure`/`IllegalStateException` (sequence gap, unhandled tool call) → caller/listener observes typed failure, not the generic unavailability reply. |
| FRD-04 | Ordering test: after an unsuccessful finish reason, `lastReply` is `MODEL_SERVER_UNREACHABLE_REPLY` and is visible when the failure status is observed; status/reply agree. |
| FRD-05 | Unit test: throwing organ → transition evidence contains exception class/message/stack (bounded) plus `failure_code`. |
| FRD-06 | Test: recognizer intent `EXTRA_PREFER_OFFLINE` equals the configured preference; on-device recognizer used only when available. |
| FRD-07 | Test: Application shutdown stops all executor pools (no leaked threads). |
| FRD-08 | Test: `startHealthChecks` is cancellable; transient `health()` exception does not overwrite a healthy ProviderHealth. |
| FRD-09 | Test: `NeuralEmbeddingProvider.embed` fails gracefully (labeled fallback) with no server; works with a local llama-server when available. |
| FRD-10 | Test: telemetry file with a malformed line → line reported. |
| FRD-11 | Test: player whose stop/release throws → error surfaced. |
| FRD-12 | Test: failure store file with one valid and one invalid line → valid loads, invalid reported. |
| FRD-13 | Test: binder/unbinder throwing → error surfaced. |
| FRD-14 | Contract test: cloud VM sandbox is not advertised as available; when implemented, tests for the VM run. |
| FRD-16 | Test: stop() then start() creates a fresh client (new socket), `isRunning` reflects it. |
| FRD-17 | Unit tests: thrown messages contain actual handle id / token count / stop reason / error code / frame type. |
| FRD-18a | Test: with no model loaded, `send()` does not emit a neural `onCompleted` or set `_lastReply` from the heuristic reply. |
| FRD-18b | Catalogue/UI test: every advertised voice model has an installed file or an explicit install action. |
| FRD-19 | Repository contract test: local checkout equals origin/main head; no uncommitted source modifications. |

## 7. Prioritised repair order

1. **FRD-01 / FRD-04 / FRD-03** — fix the red ModelManagerTest invariant (publish order, typed failure propagation) and re-run CI on the exact head. (unblocks the mainline)
2. **FRD-02 / FRD-17** — remove the `\${` escaping errors (prompt memory injection + worker diagnostics).
3. **FRD-05** — preserve exception class/message/stack in UPA transition evidence.
4. **FRD-06 / FRD-18b** — make STT recognizer preference dynamic; remove or provision the Piper Amy advertisement.
5. **FRD-07 / FRD-16 / FRD-08** — lifecycle wiring: executor shutdown, Live Control client reset, cancellable health loop. (The runtime service stop path already exists via `stopIfNoPersistentOwner`.)
6. **FRD-09** — integrate a real on-device embedding path or surface the gap explicitly.
7. **FRD-10 / FRD-11 / FRD-12 / FRD-13** — surface silent catches.
8. **FRD-14 / dead-code Builder** — implement or retire the cloud VM sandbox and the dead FabricatorEngine.
9. **FRD-18a** — stop publishing heuristic replies as neural generations.
10. Device verification of the neural turn path (model load, embedding, STT/TTS) after the code fixes.

## 8. Components that actually work (source-inspected as functional)

- Android application startup (`FridayApplication`), manifest service/receiver declarations, MainActivity.
- `UnifiedProcessAlgorithm` organ registration and event processing (organs execute; fallback organs on failure).
- `ModelManager` request/wake/admission with tier fallback, handle pinning/booking (`noteTurnServe`, `pinBookedHandle`, `clearTurnServe`), auto-sweep hooks, `requestChat`/`sendWithContext` (sync path with correct memory interpolation).
- `HeuristicAdapter` deterministic keyword responses (used as the offline fallback by design).
- `AntiGemHandoff.open/sendTask` (explicit user-mediated handoff only).
- `AntiGemBridgeClient` loopback-only read-only client (port 1236) with the documented AntiGem standalone release.
- `LiveControl` store/host with HTTPS origin validation (`validateServerUrl`).
- `ModelManager.sendWithContext` (synchronous path) — memory context is correctly interpolated there (line 1300).
- Turn diagnostics journal initialization (`FridayTurnDiagnostics.initialize`).
- CrashJournal installation in every process.
- `FridayRuntimeService` stop path (`stopIfNoPersistentOwner` -> `stopService`, invoked from `FridayRuntimeController.disable`); crash restart via START_STICKY retained by design.
- `ModelManager.attemptSend` success path (status "ok (offline)", onCompleted, lastReply) for genuine pinned model generations.

## 9. Verdict

Friday is **not clean**. The current source contains multiple confirmed code defects (FRD-01 through FRD-18b above, excluding FRD-15, which was reclassified: the runtime service does have an owner-controlled stop path via `stopIfNoPersistentOwner`), several of which break the production conversation path (memory injection, failure propagation, status/reply consistency, STT mode, embedding availability, heuristic mislabeling). Runtime/device-only behaviour could not be re-probed in this session (no device access used); the remaining suspicions (U-01..U-03, D-02/D-03/D-04/D-06) must be resolved with device evidence.
