# Friday — Builder / Engineering Failure: Root-Cause Report

**Prepared for:** ChatGPT (repair coordination)
**Date:** 2026-12-13
**Device under investigation:** realme RMX3472, Android 14 (API 34)
**Installed app:** `ai.friday.assistant` v1.0.1410 (versionCode 2410), embedded source revision `444ddacacd661a673d8f87e225d6072bcfb70e15`
**Local checkout:** `/data/user/0/ai.antigem/files/home/Friday`, branch `main`, HEAD `c821078ba7f1701d61b9832c3f9f1a94665524e` (only uncommitted diff: `FridaySpeechRecognizer.kt` + untracked `docs/`)

---

## 0. Verdict in one paragraph

The "Builder/Engineering failure" is **not** a single bug and **not** OmniRoute. It is three stacked defects, all confirmed from source:

1. **S2 (primary, confirmed):** `CognitiveEngine.process()` has **no top-level exception boundary**. Several stages in the turn path run unguarded; any `Exception` they throw escapes `process()`, is caught by the Unified Process Algorithm's organ loop, and is **silently converted into a local-expression fallback** — so the turn reports `TURN_SETTLED SUCCEEDED` while the neural path actually threw.
2. **S1 (confirmed, and the reason nobody can see S2):** the failure funnel is **structurally lossy**. `safeFailureCode()` reduces every exception to one of 9 enum strings by `javaClass.simpleName`; `TurnDiagnosticJournal.Event` has **no field** for exception class, message, or stack trace. The stack trace is therefore *impossible* to recover from diagnostics — this is by construction, not by chance.
3. **Builder-specific (confirmed):** the in-app Builder (`builder/FabricatorEngine`) is **dead code** — it is never instantiated in `main`, there is **no `FabricationBackend` implementation** in production source, and the capability registry only ever receives **6 Android device capabilities** (no engineering/file/code operations). AntiGem therefore *cannot* execute engineering tasks inside Friday today, independent of the cognition bug.

The observed `failure_code = OTHER` is itself a piece of evidence: it **eliminates** the model-load/IPC path as the thrower (those exceptions map to `ILLEGAL_STATE`/`REMOTE`, both recognized). The best-fitting throw site is an **unmapped** exception — most consistently `java.net.ConnectException` from the neural-embedding HTTP call to a non-existent `127.0.0.1:8080` (device fact S5). The exact class is **unverified** — and unverifiable from current diagnostics, which is precisely defect S1.

---

## 1. Truth rules used in this report

| Label | Meaning |
|---|---|
| **DEVICE-VERIFIED** | Observed from the installed APK / exported incident JSON / device dumps |
| **SOURCE-PROVEN** | Proven by reading the local checkout (line numbers cited); not yet re-run on device |
| **UNVERIFIED** | Plausible, ranked, but not provable with currently available evidence |
| **HYPOTHESIS** | Explicitly not claimed as a cause |

Honesty constraints from the repo's `AGENTS.md` are respected: source-edit, compile, unit-test, APK and device evidence are never conflated. **No fix in this report is claimed as implemented.** No stack trace is reproduced that was not captured — because none was.

---

## 2. Exact failure description (DEVICE-VERIFIED)

Turn: voice loopback, *"Tell me a short story."*

```
INPUT_ACCEPTED
ACK_STARTED
ROUTE_SELECTED              route=MODEL
MODEL_REQUEST_STARTED       route=MODEL
COGNITION_STARTED           route=MODEL
UPA_TRANSITION  experience.capture      SUCCEEDED   4 ms
UPA_TRANSITION  cognition.integrator    FAILED   7197 ms   failure_code=OTHER
UPA_TRANSITION  expression.local        SUCCEEDED
LOCAL_FALLBACK_SELECTED     route=MODEL_FREE
LOCAL_FALLBACK              route=MODEL_FREE
SPEECH_HANDOFF
TURN_SETTLED                SUCCEEDED
```

Observed consequences (DEVICE-VERIFIED):
- Reply is **local-expression word-salad**, not a neural generation.
- `"Last neural model that generated a response"` = **`none recorded`**.
- The turn is recorded as a **success** despite the neural stage failing.

Failure signature: **~6.2–7.2 s inside `cognition.integrator`, `failure_code=OTHER`, no exception class, no message, no stack.**

---

## 3. The complete execution flow, traced end-to-end (SOURCE-PROVEN)

### 3.1 Turn entry — `LatencyLayer`

| Step | File:Line |
|---|---|
| `onUserInput(text)` | `latency/LatencyLayer.kt:374` |
| slow path dispatched | `LatencyLayer.kt:403` |
| `modelAvailable()` → **true** → MODEL route | `LatencyLayer.kt:414` (false branch), `:494-497` |
| `MODEL_REQUEST_STARTED` | `LatencyLayer.kt:498-502` |
| `COGNITION_STARTED` | `LatencyLayer.kt:508-511` |
| `runBlocking { algorithm.processTurn(...) }` — **no `runCatching`** | `LatencyLayer.kt:514-525` |
| if UPA returned a local reply → settle as MODEL_FREE | `LatencyLayer.kt:530-558` |
| else `engine.process(...)` (legacy, no UPA) | `LatencyLayer.kt:559-562` |

`modelAvailable()` = `ports.hasLanguageModel(modelManager)` = `modelManager.hasSelectedLocalModel()` — `onefriday/AndroidPlatformPorts.kt:317-321`. This returned **true**, hence route `MODEL`.

### 3.2 UPA organ loop — `UnifiedProcessAlgorithm`

| Step | File:Line |
|---|---|
| `processTurn(request)` | `process/UnifiedProcessAlgorithm.kt:260` |
| organ selection (scored) | `UnifiedProcessAlgorithm.kt:271-282` |
| `experience.capture` executes → next `COGNITION_REQUIRED` | `UnifiedProcessAlgorithm.kt:120-131` |
| `cognition.integrator` selected (suitability +10.0, not resource-constrained) | `UnifiedProcessAlgorithm.kt:132-139` |
| `cognition.integrator.execute` → `cognitiveReply?.invoke(request)` | `UnifiedProcessAlgorithm.kt:142-143` |
| **`try { selected.execute(...) } catch (problem: Exception)`** | `UnifiedProcessAlgorithm.kt:289-306` |
| `safeFailureCode(problem)` | `UnifiedProcessAlgorithm.kt:216-227` |
| `evidence = {"failure_code": …}` — **only key carried** | `UnifiedProcessAlgorithm.kt:318` |
| `fallbackEventsOnFailure` → `LOCAL_EXPRESSION_REQUIRED` | `UnifiedProcessAlgorithm.kt:140-141`, queued `:333-335` |
| `expression.local` executes → `localExpression(text)` | `UnifiedProcessAlgorithm.kt:189-200` |

`cognitiveReply` is wired to the real engine (SOURCE-PROVEN):

```
onefriday/TurnPathAssembly.kt:527-536
  UnifiedProcessAlgorithm(
    cognitiveReply = { request ->
        engine.process(
            userText = request.text,
            sessionContext = request.sessionContext,
            sendBlock = request.sendBlock,
            interlocutor = request.interlocutor,
            allowModelWake = request.allowLocalModelWake
        ).responseText
    },
    ...
    localExpression = modelFreeMind::respond,      // :538  → the word-salad
    transitionObserver = { transition ->
        FridayTurnDiagnostics.record(...,
            failureCode = transition.evidence["failure_code"])   // :554  ← only failure info kept
    }
```

### 3.3 `CognitiveEngine.process()` — where the throw escapes

`cognitive/CognitiveEngine.kt:359-673`.

**Guarded regions (protected — do NOT throw out):**

| Region | Guard |
|---|---|
| `DIRECT_REPLY` generation via `sendBlock` → `bridgeSend` | `TurnPathAssembly.kt:578-597` catches `Throwable` → `FailureReport` |
| `DIRECT_REPLY` via `modelManager.sendWithContextAsync` | `ModelManager.kt:1286-1290` `catch (_: Exception)` → `MODEL_SERVER_UNREACHABLE_REPLY` |
| `CAPABILITY_CALL` / `PLAN` → `executeGoalFromTurn` | `CognitiveEngine.kt:695-735` (`catch DecompositionException :728`, `catch Exception :733`) |
| `decompose()` → `decompositionComplete` lambda | `CognitiveEngine.kt:1313-1322` `catch (t: Throwable)` → `DecompositionException(LLM_ERROR)` |

**UNGUARDED regions — an exception here escapes `process()` (SOURCE-PROVEN):**

| # | Stage | File:Line |
|---|---|---|
| U1 | `processInput(...)` (intent + working-memory retrieval) | `CognitiveEngine.kt:379`, def `:953`; `populateWorkingMemory` → `memoryStore.queryMemories` **no try/catch** `:996`, `:1056` |
| U2 | `handleMemoryDirective` | `CognitiveEngine.kt:385` |
| U3 | `threadTracker.ingestTurn` | `CognitiveEngine.kt:421` |
| U4 | `expectationEngine.observeTurn` | `CognitiveEngine.kt:426` |
| U5 | **`cognitiveAdmissionPolicy.serveTurn(...)` → `modelManager.wake(...)`** | `CognitiveEngine.kt:441-463` (lambdas `:445-456`) |
| U6 | `modelManager.noteTurnServe` | `CognitiveEngine.kt:468` |
| U7 | **`continuityGate.snapshotForTurn(...)`** (→ `blendedRetriever.retrieve` → `embeddingProvider.embed`) | `CognitiveEngine.kt:491-498` |
| U8 | `contextWindowAssembler.assembleFrom` | `CognitiveEngine.kt:508-512` |
| U9 | `identityContext.gatherForTurn` | `CognitiveEngine.kt:532` |
| U10 | **`graphStore.addFact` / `recordStoredSignals`** (Galaxy write-back) | `CognitiveEngine.kt:543-566` |
| U11 | `recordTurnTrace` | `CognitiveEngine.kt:645-661` |

There is **no `try/catch` around the body of `process()`**. Any of U1–U11 throwing propagates to `UnifiedProcessAlgorithm.kt:306`.

### 3.4 The model-wake path (U5) — SOURCE-PROVEN

```
CognitiveEngine.kt:443  cognitiveAdmissionPolicy.serveTurn(
                            wakeResident  = { modelManager.wake(RESIDENT,  ...) },   // :445-450
                            wakeReasoning = { modelManager.wake(REASONING, ...) },   // :451-456
                            isAvailable   = { wake -> modelManager.isTierAvailable(wake.servedTier) })
model/CognitiveAdmissionPolicy.kt:115-180   serveTurn body — NO try/catch around wakeResident()/wakeReasoning()
model/ModelManager.kt:570-669               wake()
model/ModelManager.kt:923-977               loadOnce()
model/ModelManager.kt:934-935               if (!gate.mayLoad(modelId)) throw TaintedAdapterRefused(modelId)
model/ModelManager.kt:946, 953-957          modelBackend.loadModel(...)  catch (e: Exception) { ...; throw e }   // RETHROWS
model/ModelManager.kt:656, 663              throw ModelAdmissionRejectedException(...)   // only if allowTierFallback=false
model/ModelManager.kt:659                   throw IllegalStateException("No lower tier available ...")
```

### 3.5 The isolated backend — what it can throw (SOURCE-PROVEN)

`model/ProcessIsolatedModelBackend.kt`:
- `loadModel` `:155-191` → `request` `:136-153` → `connect` `:83-133`
- throws **`IllegalStateException`** at `:101` (`"Friday's isolated inference process stopped."`), `:123` (`"Android refused to start Friday's inference process."`), `:201`, `:254`
- throws **`RemoteException`** at `:148-150` (`continuation.resumeWithException(error)`)

**Both of these are recognized by `safeFailureCode` → `ILLEGAL_STATE` / `REMOTE`.**

### 3.6 The embedding path — the best-fitting thrower (SOURCE-PROVEN + DEVICE-VERIFIED S5)

```
memory/NeuralEmbeddingProvider.kt:36-40   baseUrl default "http://127.0.0.1:8080", readTimeout 30 s
                                          connectTimeout 5 s (:45)
memory/NeuralEmbeddingProvider.kt:56-89   embed()
    :66  client.newCall(request).execute()   → can throw java.net.ConnectException / SocketTimeoutException
    :68  !response.isSuccessful  → throw IllegalStateException(...)      → would map to ILLEGAL_STATE
    :73/:80/:83                  → throw IllegalStateException(...)      → would map to ILLEGAL_STATE

onefriday/AndroidPlatformPorts.kt:412      NeuralEmbeddingProvider()        ← production wiring (default URL)
onefriday/TurnPathAssembly.kt:212-219      retriever = BlendedMemoryRetriever(embeddingProvider, MemoryImportanceScorer(...))
                                           signalScorer = SignalSplitScorer(embeddingProvider)
onefriday/TurnPathAssembly.kt:425,456,474  passed into ContinuityGate + CognitiveEngine

memory/BlendedMemoryRetriever.kt:110-127   retrieve()
    :116  if (allNodes.isEmpty()) return emptyList()        ← early-out, no embed when graph is empty
    :119  embeddingProvider.embed(query)                    ← NO try/catch
    :122  node.embedding ?: embeddingProvider.embed(node.object)  ← NO try/catch
memory/MemoryImportanceScorer.kt:120-121   embed(...)  ← NO try/catch
memory/SignalSplitScorer.kt:116-117        embed(...)  ← NO try/catch
```

**DEVICE-VERIFIED corroboration (S5):** there is **no loopback llama-server on `127.0.0.1:8080`**. Therefore any `embed()` call throws. Whether it throws `ConnectException` (→ `OTHER`) or `IllegalStateException` (→ `ILLEGAL_STATE`) depends on whether the socket connects; with no listener, OkHttp raises `java.net.ConnectException`, whose `simpleName` is **`"ConnectException"` — not in the recognized set → `OTHER`.**

---

## 4. Root cause — with evidence

### 4.1 ROOT CAUSE A (SOURCE-PROVEN) — `CognitiveEngine.process()` has no top-level exception boundary

`process()` (CognitiveEngine.kt:359-673) runs U1–U11 unguarded. The *generation* seam is protected (bridge + `sendWithContextAsync` + `executeGoalFromTurn`), but every stage *around* it is not. An exception in any unguarded stage escapes to the UPA organ loop.

**Evidence:** full read of `process()`; no enclosing `try`; guards exist only at `:586-597`, `:599-618`, `:695-735`.

### 4.2 ROOT CAUSE B (SOURCE-PROVEN) — the failure funnel is structurally lossy (S1)

This is *why* the exception class is unknown. Four independent, compounding losses:

1. **`safeFailureCode` maps by `javaClass.simpleName` against a closed list of 8 names** — `UnifiedProcessAlgorithm.kt:216-227`:
   ```
   IllegalStateException → ILLEGAL_STATE     IllegalArgumentException → ILLEGAL_ARGUMENT
   SecurityException     → SECURITY          IOException               → IO
   SQLiteException       → DATABASE          NullPointerException     → NULL_POINTER
   TimeoutCancellationException → TIMEOUT    RemoteException           → REMOTE
   else -> "OTHER"
   ```
   Any app-level typed exception (`ConnectException`, `TaintedAdapterRefused`, `ModelAdmissionRejectedException`, `DecompositionException`, `ModelGenerationFailure`, `RuntimeException`, `SocketTimeoutException`, `java.util.concurrent.TimeoutException`, …) collapses to **`OTHER`**.

2. **`Transition` carries no exception data** — `UnifiedProcessAlgorithm.kt:86-93`: fields are `event, organId, durationMs, success, evidence, processId`. The only evidence written on failure is `evidence = {"failure_code": ...}` (`:318`).

3. **The observer keeps only that one string** — `TurnPathAssembly.kt:554`: `failureCode = transition.evidence["failure_code"]`.

4. **The journal has no field for it** — `diagnostics/TurnDiagnosticJournal.kt:29-37`: `Event(atEpochMs, exchangeId, stage, route, outcome, elapsedMs, componentId, failureCode)`. **No `exceptionClass`, no `message`, no `stackTrace`.** And `FAILURE_CODES` (`:171-174`) is a closed 9-string set; anything outside is written as `JSON NULL` (`:83`, `:107`).

**Consequence:** the stack trace is destroyed *by design*. Recovering it from diagnostics is impossible; it must be re-derived by instrumenting the funnel (Blocker 1) or by a targeted on-device probe (§6).

### 4.3 ROOT CAUSE C (SOURCE-PROVEN) — silent local fallback reports success

`UnifiedProcessAlgorithm.kt:140-141` — `cognition.integrator.fallbackEventsOnFailure` returns `LOCAL_EXPRESSION_REQUIRED`. On failure the loop queues it (`:333-335`), `expression.local` runs `modelFreeMind::respond` (`:189-200`, wired `TurnPathAssembly.kt:538`), sets `context.replyText`, and the turn settles **`SUCCEEDED`** (`LatencyLayer.kt:550-554`).

**Result:** a thrown neural path is indistinguishable from a successful turn in every recorded signal. This is the direct cause of the word-salad reply and of `"Last neural model … none recorded"`.

### 4.4 Why `failure_code = OTHER` *eliminates* the model-load path (deductive, SOURCE-PROVEN)

Because `safeFailureCode` is a total function of `simpleName`, the observed `OTHER` constrains the exception:

| Candidate throw site | Exception it throws | `simpleName` | Result | Consistent with `OTHER`? |
|---|---|---|---|---|
| `ProcessIsolatedModelBackend` IPC/load (`:101`,`:123`,`:201`,`:254`) | `IllegalStateException` | `IllegalStateException` | `ILLEGAL_STATE` | **NO** |
| `ProcessIsolatedModelBackend.request` (`:148-150`) | `RemoteException` | `RemoteException` | `REMOTE` | **NO** |
| `ModelManager.wake` `:659` | `IllegalStateException` | `IllegalStateException` | `ILLEGAL_STATE` | **NO** |
| `NeuralEmbeddingProvider` HTTP ≥400 (`:68`,`:73`,`:80`,`:83`) | `IllegalStateException` | `IllegalStateException` | `ILLEGAL_STATE` | **NO** |
| **`NeuralEmbeddingProvider.embed` connection failure (`:66`)** | **`java.net.ConnectException` / `SocketTimeoutException`** | `ConnectException` | **`OTHER`** | **YES** |
| `ModelManager.loadOnce:935` | `TaintedAdapterRefused` | `TaintedAdapterRefused` | `OTHER` | yes (needs tainted adapter) |
| `ModelManager.wake:656/663` | `ModelAdmissionRejectedException` | `ModelAdmissionRejectedException` | `OTHER` | only when `allowTierFallback=false` (not the case here) |
| `graphStore` / trace / continuity-gate internals | any unmapped type | — | `OTHER` | yes |

**Conclusion:** the observed `OTHER` is **inconsistent with a model-load/IPC failure** and **consistent with an unmapped exception**, of which the best-evidence candidate is the embedding HTTP connection failure (S5). This is a *ranked* conclusion, not a proven one — see §12.

---

## 5. Exact errors / stack traces — what exists, what was destroyed, where

- **Captured on device:** only `failure_code = OTHER`, organ `cognition.integrator`, `durationMs = 7197`. That is the *entire* recorded failure payload.
- **Destroyed by:** `UnifiedProcessAlgorithm.kt:216-227` → `:318` → `TurnPathAssembly.kt:554` → `TurnDiagnosticJournal.kt:29-37` (`failureCode` only) → `:83` (9-code closed set).
- **Not available:** `d_logcat.txt` is **0 bytes**; `dumpsys`/`/proc` for the Friday UID are blocked from this sandbox (untrusted UID); no `rish` logcat capture was taken during a failing turn.
- **Therefore:** no verbatim stack trace exists to reproduce. Any report claiming a specific stack line for this failure would be fabrication. The correct engineering response is Blocker 1 (make the funnel lossless) plus §6 (reproduce and capture).

Candidate exception types, ranked (all UNVERIFIED as *the* cause, all SOURCE-PROVEN as *capable* of producing `OTHER`):
1. `java.net.ConnectException` — `NeuralEmbeddingProvider.kt:66` via `BlendedMemoryRetriever.kt:119/122`, `MemoryImportanceScorer.kt:120-121`, `SignalSplitScorer.kt:116-117`.
2. `java.net.SocketTimeoutException` / `java.util.concurrent.TimeoutException` — same call sites (5 s connect / 30 s read).
3. `TaintedAdapterRefused` — `ModelManager.kt:935` (requires a forgotten source memory).
4. An unmapped exception from `ContinuityGate.snapshotForTurn` (`CognitiveEngine.kt:491`) or `graphStore.addFact` (`:543-566`).

---

## 6. Reproduction steps (safe, no external infra)

**Static (already done, no device needed):**
1. Open `UnifiedProcessAlgorithm.kt:216-227` and confirm the 8-name map + `else -> "OTHER"`.
2. Open `TurnDiagnosticJournal.kt:29-37` and confirm there is no exception field.
3. Open `CognitiveEngine.kt:359-673` and confirm no top-level `try`.
4. Confirm `FabricatorEngine` has no `main` instantiation and `FabricationBackend` has no production implementation (§9).

**On-device (to capture the missing stack — recommended before any fix):**
1. Ensure no llama-server on `127.0.0.1:8080` (current state — do **not** start one; that would mask S5).
2. Ensure at least one cross-session fact exists so `BlendedMemoryRetriever.retrieve` does **not** early-return at `:116` (else the embed path is skipped and the throw site changes).
3. Speak a short DIRECT_REPLY utterance (e.g. *"Tell me a short story."*).
4. Capture logcat during the turn (`adb logcat` / `rish`), filtered on `Friday`/`AndroidRuntime`.
5. Expected: an uncaught exception inside the `cognition.integrator` window (~6–7 s), with the class visible in logcat but **absent** from the exported turn journal — this simultaneously reproduces S2 *and* proves S1.

**Unit-level (once a JVM/Gradle toolchain is available — none is present in this sandbox: `java`/`javac` absent, `ANDROID_HOME` unset):**
- Feed `UnifiedProcessAlgorithm.processTurn` an organ whose `execute` throws `java.net.ConnectException`; assert the recorded `failureCode == "OTHER"` and that `expression.local` ran (documents S1+C).
- Feed it an exception with a custom class name; assert class/message are absent from `Transition` (documents S1).

---

## 7. Affected files / classes / functions / lines

| Component | File | Symbol : Line | Role |
|---|---|---|---|
| Turn entry | `latency/LatencyLayer.kt` | `onUserInput` `:374`; MODEL route `:494-511`; `runBlocking{processTurn}` `:514-525` (no `runCatching`); MODEL_FREE settle `:530-558` | schedules the turn |
| UPA loop | `process/UnifiedProcessAlgorithm.kt` | `processTurn` `:260`; catch `:306`; `safeFailureCode` `:216-227`; evidence `:318`; `Transition` `:86-93` | **reduces the exception to `OTHER`** |
| UPA organs | `UnifiedProcessAlgorithm.kt` | `experience.capture` `:120`; `cognition.integrator` `:132-160` (fallback `:140-141`); `expression.local` `:189-200` | **silent fallback** |
| Wiring | `onefriday/TurnPathAssembly.kt` | `cognitiveReply` `:527-536`; `failureCode` keep `:554`; `localExpression` `:538`; `decompositionComplete` `:442-454`; `cognitiveAdmissionPolicy` `:455`; `capabilityFabric` `:460`; `ModelManager` (no cloud adapter) `:377-396`; `bridgeSend` try/catch `:578-597` | composition root |
| Cognition | `cognitive/CognitiveEngine.kt` | `process` `:359-673` (**no top-level try**); `serveTurn` `:441-463`; `snapshotForTurn` `:491`; graph write-back `:543-566`; `recordTurnTrace` `:645`; `executeGoalFromTurn` (guarded) `:685-736`; `decompose` `:1296-1353` | **where the throw escapes** |
| Admission | `model/CognitiveAdmissionPolicy.kt` | `serveTurn` `:115-180` (**no try around wake**) | passes wake through unguarded |
| Model lifecycle | `model/ModelManager.kt` | `wake` `:570-669`; `loadOnce` `:923-977`; `TaintedAdapterRefused` `:934-935`; `loadModel` rethrow `:946,953-957`; `sendWithContextAsync` catch-all `:1286-1290` | candidate throw sites |
| Isolated backend | `model/ProcessIsolatedModelBackend.kt` | `loadModel` `:155`; `request` `:136`; `connect` `:83-133`; throws `:101,:123,:148,:201,:254` | maps to `ILLEGAL_STATE`/`REMOTE` |
| Embedding | `memory/NeuralEmbeddingProvider.kt` | `embed` `:56-89`, `execute()` `:66`, HTTP-error throws `:68,:73,:80,:83` | **best-fit thrower** |
| Retrieval | `memory/BlendedMemoryRetriever.kt` | `retrieve` `:110-127`, `embed` `:119,:122` (no try) | unguarded embed |
| Scorers | `memory/MemoryImportanceScorer.kt` `:120-121`; `memory/SignalSplitScorer.kt` `:116-117` | unguarded embed |
| Diagnostics | `diagnostics/TurnDiagnosticJournal.kt` | `Event` `:29-37` (**failureCode only**); `FAILURE_CODES` `:171-174`; write filter `:83,:107,:138` | **S1 loss point** |
| Ports | `onefriday/AndroidPlatformPorts.kt` | `registerCapabilities` `:99-160`; `builderCloudProviders` `:314-315`; `hasLanguageModel` `:317-321`; `NeuralEmbeddingProvider()` `:412` | capability + embedding wiring |
| Builder | `builder/FabricatorEngine.kt` `:101`; `builder/FabricatorCapabilityBridge.kt`; `builder/ToolValidator.kt`; `builder/CapabilityGapDetector.kt` | **not instantiated in `main`** | dead code |

---

## 8. Log / excerpt evidence

**DEVICE-VERIFIED turn (exported incident JSON / audit):**
```
UPA_TRANSITION experience.capture  SUCCEEDED    4 ms
UPA_TRANSITION cognition.integrator FAILED   7197 ms  failure_code=OTHER
UPA_TRANSITION expression.local    SUCCEEDED
LOCAL_FALLBACK_SELECTED / LOCAL_FALLBACK  route=MODEL_FREE
TURN_SETTLED SUCCEEDED
```

**Source excerpts (SOURCE-PROVEN):**

`UnifiedProcessAlgorithm.kt:216-227`
```kotlin
private fun safeFailureCode(problem: Throwable): String =
    when (problem.javaClass.simpleName) {
        "IllegalStateException" -> "ILLEGAL_STATE"
        ...
        else -> "OTHER"
    }
```

`UnifiedProcessAlgorithm.kt:306-335` (excerpt)
```kotlin
} catch (problem: Exception) {
    ...
    val evidence = linkedMapOf("failure_code" to safeFailureCode(problem))   // :318  ← class/message/stack dropped here
    ...
    if (fallbackEvents.isNotEmpty()) fallbackEvents.asReversed().forEach(queue::addFirst)   // :333-335 ← silent fallback
}
```

`CognitiveEngine.kt:441-463` (excerpt — no guard)
```kotlin
val admissionOutcome =
    if (allowModelWake && decision == TurnDecision.DIRECT_REPLY && modelManager != null && cognitiveAdmissionPolicy != null) {
        cognitiveAdmissionPolicy.serveTurn(
            uncertainty = ...,
            wakeResident  = { modelManager.wake(RESIDENT,  task = "direct-reply-resident") },
            wakeReasoning = { modelManager.wake(REASONING, task = "direct-reply-reasoning") },
            isAvailable   = { wake -> modelManager.isTierAvailable(wake.servedTier) })
    } else null
```

`TurnDiagnosticJournal.kt:29-37`
```kotlin
data class Event(
    val atEpochMs: Long, val exchangeId: Long, val stage: Stage, val route: Route,
    val outcome: Outcome, val elapsedMs: Long?, val componentId: String?,
    val failureCode: String? = null          // ← nothing else about the failure survives
)
```

`ModelManager.kt:1286-1290` (why model errors are invisible)
```kotlin
} catch (cancelled: CancellationException) { throw cancelled
} catch (_: Exception) { MODEL_SERVER_UNREACHABLE_REPLY }   // ← swallows every model failure
```

---

## 9. Why previous fixes failed

1. **Wrong subsystem targeted (OmniRoute).** `vault/JARVIS_BUILDING_SYSTEM.md` (lines ~2879-2885, 3487-3497, 4008, 4162) states OmniRoute is an *"optional external routing accelerator, not a fundamental organ."* It is not in the turn path (`TurnPathAssembly` wires `ModelManager` with **no cloud adapter** — comment at `:395`: *"human turns cannot route to remote inference"*). Fixing/chasing it cannot affect this failure.
2. **The prior repair report only touched voice.** `Friday_repair_report.txt` covers the STT/`FridaySpeechRecognizer` fix. It does not touch cognition, the UPA funnel, or diagnostics.
3. **More `catch` blocks made it worse, not better.** `sendWithContextAsync` (`ModelManager.kt:1286-1290`) catches *all* exceptions and returns a canned `MODEL_SERVER_UNREACHABLE_REPLY`. `bridgeSend` (`TurnPathAssembly.kt:578-597`) catches `Throwable`. These were added for resilience, but they **mask** model failures instead of surfacing them — so each "fix" of this style further reduces observability while leaving S2's unguarded stages untouched.
4. **`sendWithContextAsync` swallowing contradicted the symptom.** Because it never throws, an earlier hypothesis ("the model send throws") is **eliminated**; the throw must come from an *unguarded* stage (§3.3 U1–U11). Treating the send path as the culprit therefore could not reproduce or fix the failure.
5. **Diagnostics were assumed sufficient.** Reports attempted to name the exception from `failure_code`. Since `safeFailureCode` collapses everything to 9 codes, no amount of reading the journal can recover it — the investigation was structurally blocked by S1.

---

## 10. Ranked blockers

| # | Blocker | Class | Evidence |
|---|---|---|---|
| **B1** | **`CognitiveEngine.process()` has no top-level exception boundary** (U1–U11 unguarded) → neural path throws, turn still reports success | **ROOT CAUSE** | §4.1, §3.3 (SOURCE-PROVEN) |
| **B2** | **Failure funnel is lossy**: `safeFailureCode` (8-name map) + `Transition` (no exception fields) + `Event` (failureCode only) + closed `FAILURE_CODES` → class/message/stack unrecoverable | **ROOT CAUSE** | §4.2 (SOURCE-PROVEN) |
| **B3** | **Silent fallback reports success**: `cognition.integrator.fallbackEventsOnFailure` → `expression.local` → `TURN_SETTLED SUCCEEDED` | **ROOT CAUSE** | §4.3 (SOURCE-PROVEN) |
| **B4** | **No llama-server on `127.0.0.1:8080`**, yet `NeuralEmbeddingProvider` defaults to it and every `embed()` call is unguarded | **CONTRIBUTING** (best-fit trigger for B1) | §3.6, device fact S5 |
| **B5** | **In-app Builder is dead code**: `FabricatorEngine` never instantiated in `main`; no `FabricationBackend` implementation | **ROOT CAUSE (engineering path)** | §11 |
| **B6** | **Capability registry has no engineering operations**: only 6 Android device caps registered | **ROOT CAUSE (engineering path)** | §11 |
| **B7** | **`builderCloudProviders` = `[OvhFreeAnonymousCloudProvider()]` only**; no configured engineering model pool | **CONTRIBUTING** | `AndroidPlatformPorts.kt:314-315`, `BuilderCloudProviderPolicy.kt:13-14` |
| **B8** | **No runnable test toolchain in this sandbox** (`java`/`javac` absent, `ANDROID_HOME` unset) → cannot compile/run unit tests to prove fixes here | **BLOCKER (verification)** | §6 |
| **B9** | **No live logcat/`dumpsys` access** (untrusted UID; `d_logcat.txt` = 0 bytes) → cannot capture a stack without a new capture | **BLOCKER (verification)** | §5 |
| — | *OmniRoute* | **NOT A BLOCKER** | `JARVIS_BUILDING_SYSTEM.md` (optional accelerator) |
| — | *"model not loaded"* | **ELIMINATED** as the `OTHER` source | §4.4 deduction |

---

## 11. Specific code changes per blocker + objective tests

> All changes below are **PROPOSED, NOT IMPLEMENTED.** No source has been edited in this session.

### B1 — Add a top-level exception boundary to `process()`
**Change:** wrap the body of `CognitiveEngine.process()` (`CognitiveEngine.kt:374-672`) in `try { … } catch (cancelled: CancellationException) { throw cancelled } catch (t: Throwable) { … }`, where the handler:
- records a **structured** failure (class, message, sanitized top-N stack frames, current stage name) into the turn trace and `FailureReport`,
- returns an honest `CognitiveTurnResult` (or rethrows a typed `CognitionStageException(stage, cause)`) instead of letting the turn fall through to local expression,
- clears any turn-serve booking in a `finally` (mirroring `:626`).
Optionally introduce a `stage` variable set before each of U1–U11 so the handler can name the failing stage.

**Objective test:**
- `CognitiveEngineProcessBoundaryTest`: wire a `memoryStore`/`graphStore`/`blendedRetriever` double that throws a `RuntimeException("boom")`; call `process(...)` with `allowModelWake = true`; assert (a) it does **not** propagate, (b) the returned/recorded failure contains `exceptionClass == "RuntimeException"` **and** `message == "boom"`, (c) `stage` identifies the failing stage.
- Negative control: with all doubles inert, assert the returned result is byte-for-byte identical to today's (no behaviour change on the happy path).

### B2 — Make the failure funnel lossless
**Change (three coordinated edits):**
1. `UnifiedProcessAlgorithm.safeFailureCode` (`:216-227`) — keep the enum for compatibility, but **also** carry raw diagnostics: extend `Transition` (`:86-93`) with `failureClass: String?`, `failureMessage: String?`, `failureStack: String?` (bounded, package-truncated), and populate them at `:318`.
2. `TurnPathAssembly` observer (`:545-556`) — pass the new fields through instead of only `evidence["failure_code"]`.
3. `TurnDiagnosticJournal.Event` (`:29-37`) — add `failureClass`, `failureMessage`, `failureStack` (bounded); widen `FAILURE_CODES` handling so `OTHER` is no longer a terminal dead-end.

**Objective test:**
- `UnifiedProcessAlgorithmDiagnosticsTest`: organ throws `java.net.ConnectException("refused")`; assert `failureCode == "OTHER"` **and** `failureClass == "java.net.ConnectException"` **and** `failureMessage` contains `"refused"` **and** `failureStack` non-empty.
- `TurnDiagnosticJournalTest`: record an event with the new fields, write, re-read, assert round-trip equality (proves persistence, not just in-memory).
- Regression: assert `failure_code` for the 8 known classes is unchanged (no breakage of existing consumers).

### B3 — Do not report success when the neural stage threw
**Change:** in `UnifiedProcessAlgorithm.processTurn`, when an organ fails **and** the turn settles via fallback, mark the `Result` distinctly (e.g. `success = false` or a new `degraded = true`) and have `LatencyLayer` (`:550-554`) record `TURN_SETTLED` with `Outcome.FAILED`/a `DEGRADED` outcome — **or** at minimum add an explicit `LOCAL_FALLBACK_AFTER_FAILURE` stage carrying `failureClass`. Also surface a `FailureReport` so the user-visible "success" cannot mask it.

**Objective test:**
- Organ throws → assert `Result.success == false` (or `degraded == true`) **and** the journal contains a FAILED/DEGRADED `TURN_SETTLED` **and** `LOCAL_FALLBACK` — proving the failure is no longer invisible.
- Control: no throw → assert `TURN_SETTLED SUCCEEDED` unchanged.

### B4 — Stop pointing embeddings at an absent server (and guard every `embed()`)
**Change:**
1. Make `NeuralEmbeddingProvider` **detect availability** at construction/first use (`AndroidPlatformPorts.kt:412`): if `127.0.0.1:8080` is not reachable, fall back to the pure-Kotlin reference provider rather than throwing (the KDoc at `NeuralEmbeddingProvider.kt:29-34` already anticipates this).
2. Guard every call site: `BlendedMemoryRetriever.kt:119,122`, `MemoryImportanceScorer.kt:120-121`, `SignalSplitScorer.kt:116-117` — wrap `embed()` in `runCatching` and degrade to a deterministic vector (or skip) instead of propagating.
3. Do **not** silently start a server as a "fix" — that would mask S5.

**Objective test:**
- `EmbeddingUnavailableTest`: with no server, assert `retrieve(...)` returns a value (possibly empty) and **throws nothing**; assert `process(...)` completes without exception.
- With a fake server returning HTTP 500, assert `embed()`'s `IllegalStateException` is also contained at the call site.

### B5 — Wire the in-app Builder (or delete it honestly)
**Change:** either
- (a) provide a production `FabricationBackend` and instantiate `FabricatorEngine` in `TurnPathAssembly`, connecting `FabricatorCapabilityBridge.fill` to the capability-registration path; **or**
- (b) remove/mark the `builder/` package as test-only so the repo stops implying a working Builder.

**Objective test:**
- A wiring test asserting `FabricatorEngine` is reachable from the composition root (`grep`-level invariant or a DI test), and `FabricationBackendTest` running against the production implementation (not only fakes).

### B6 — Register engineering capabilities
**Change:** extend `AndroidPlatformPorts.registerCapabilities` (`:99-160`) — or add a dedicated engineering port — to register file/workspace/code operations so `decompose()` (`CognitiveEngine.kt:1302-1309`) has real operations to plan against, instead of only device-health/probe/media/app-launch/package-inventory/AppOps.

**Objective test:**
- `CapabilityCoverageTest`: assert the registry contains at least one capability in an engineering category (e.g. `file.*`, `workspace.*`) and that `buildExecutablePlanPrompt` emits a non-empty operation list for a sample engineering goal.
- Assert `decompose("…engineering goal…")` does **not** throw `DecompositionCause.NO_CAPABILITIES`.

### B7 — Give the Builder a real (local) model pool
**Change:** `BuilderCloudProviderPolicy.configuredProviders()` currently returns only `[OvhFreeAnonymousCloudProvider()]`. Per the architecture constraint (no external infra as a workaround), the Builder pool should resolve to the **local** reasoning tier when no paid/external provider is configured, rather than leaving `builderCloudModelRouter` effectively empty.

**Objective test:** assert `builderCloudModelRouter` reports a usable provider (local) in an offline configuration.

### B8 / B9 — Verification capability (prerequisites for proving B1–B7)
- **B8:** provision a JVM + Android SDK (or CI) so `gradle test` can run; until then **no fix may be claimed as verified**.
- **B9:** capture logcat during a failing turn (§6 step 4) to obtain the actual stack — this is the single highest-value next action, because it converts §5's ranked candidates into a proven root cause.

---

## 12. Confirmed vs contributing vs unverified

**CONFIRMED (source-proven, cited lines):**
- `process()` has no top-level exception boundary; U1–U11 are unguarded (§3.3, §4.1).
- `safeFailureCode` collapses all but 8 `simpleName`s to `OTHER` (§4.2.1).
- `Transition` and `TurnDiagnosticJournal.Event` carry no exception class/message/stack (§4.2.2–4).
- `cognition.integrator` silently falls back to `expression.local` and the turn settles `SUCCEEDED` (§4.3).
- `FabricatorEngine` is not instantiated in `main`; no `FabricationBackend` in production source (§11 B5).
- Only 6 Android device capabilities are registered (§11 B6).
- `sendWithContextAsync` swallows all exceptions (`ModelManager.kt:1286-1290`).
- `ProcessIsolatedModelBackend` throws only `IllegalStateException`/`RemoteException` → maps to `ILLEGAL_STATE`/`REMOTE`, **not** `OTHER` (§4.4).
- OmniRoute is not a runtime dependency (`JARVIS_BUILDING_SYSTEM.md`).

**DEVICE-VERIFIED:**
- The turn trace in §2; `failure_code = OTHER`; 7197 ms; word-salad fallback; `none recorded` for last neural model; no loopback server on `127.0.0.1:8080`.

**UNVERIFIED (ranked, needs B9 capture):**
- The *specific* exception class thrown in this turn. Best fit: `java.net.ConnectException` from `NeuralEmbeddingProvider.embed` (S5-corroborated). Alternates: `SocketTimeoutException`, `TaintedAdapterRefused`, or an unmapped exception from `ContinuityGate.snapshotForTurn` / `graphStore.addFact`.
- Whether the 7197 ms is dominated by the embedding connect/read timeout, by model wake, or by other `process()` work.

**HYPOTHESIS (explicitly NOT claimed):**
- OmniRoute as a cause.
- "The model failed to load" as the source of `OTHER` — **eliminated** by §4.4.
- Any claim that a fix has been implemented or verified.

---

## 13. Recommended order of operations for repair

1. **B9 first:** capture logcat on a failing turn → converts §5's ranking into a proven exception class (and simultaneously proves S1 by showing the class is present in logcat but absent from the journal).
2. **B2:** make the funnel lossless (without this, every later fix is unprovable from diagnostics).
3. **B1:** add the `process()` boundary with stage attribution.
4. **B3:** stop reporting success on a degraded/fallback turn.
5. **B4:** contain the embedding calls and stop defaulting to an absent server.
6. **B5/B6/B7:** wire the actual Builder path (production backend + engineering capabilities + local model pool) — required before AntiGem can complete engineering tasks *inside* Friday.
7. **B8:** stand up a test toolchain so each of the above has an objective, runnable proof.

**Constraint honoured:** no external infrastructure, Termux, Railway, or external service is used or proposed as a workaround; every change is in-app and operates inside Friday.
