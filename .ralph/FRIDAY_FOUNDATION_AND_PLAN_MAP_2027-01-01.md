# Friday foundation and plan integration map — 2027-01-01

**Purpose:** establish one evidence-led foundation connecting Friday's plans, specifications, historical decisions and implementation work. This is an audit/reconciliation artifact, not a competing roadmap and not a product implementation claim.

## 1. Authority and conflict resolution

1. The owner's latest authenticated direction and owner-authored source record govern intent.
2. `.ralph/FRIDAY_DELIVERY_PLAN.md` is the sole active delivery roadmap (main blob SHA `d2a776801e96811100d18510cefb36a7c671b5a7`; 5,820 lines; plan revision 2026-12-28). Supporting specifications define contracts and acceptance, not competing roadmaps.
3. The brain workstream's owner-approved outcome brief `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` (main blob SHA `da1fea2d9c506e4cd3c44e3067e508360ed2a110`) controls its implementation order unless a later owner instruction explicitly changes it.
4. Live source, exact revision CI, signed artifacts and physical-device evidence establish implementation truth. Plans and milestone reports are requirements/history, not proof.
5. Historical JARVIS/JARVIS-like documents are donor research only. Extract mechanisms and constraints; do not import obsolete architecture, dependencies, model inventories, credentials, Termux assumptions or duplicate authorities.
6. Preserve known safety restriction: PR #523 is not to be merged while Q8_0 memory accounting under-counts.

## 2. Product outcome distilled from the controlling plan

Friday is one continuing digital individual with a human-world side (identity, relationship, continuity, understanding, memory, learning, judgment, initiative and development) and a machine-world side (replaceable models, algorithms, compute, storage, software, tools, networks, sensors, devices and external systems). These are not separate entities. Her identity must survive changes to models, runtimes, providers, devices and connectivity.

The protected trunk is identity/continuity, owner authority, privacy, security, provenance, permission boundaries, signing/update trust, isolation, durable checkpoints, recovery and rollback. Ordinary cognitive/perceptual/social/learning/action/development mechanisms remain replaceable and composable.

Success is demonstrated by experience causing durable internal change that measurably changes later behaviour—not merely transcripts, stored facts or prompt replay. Human-side identity, memory, everyday interaction and continuity must remain network-independent. Network services expand machine-side capabilities, not Friday's existence.

## 3. Unified objective structure

The controlling plan's seven delivery objectives are connected, not independent products:

- **A — Install and establish the first Friday:** persistent install identity, secure update/recovery, local interaction and truthful phone control surface.
- **B — Voice-first presence:** usable input/output, confidence/locale, interruption and a complete turn; voice is a path into and out of the same Friday.
- **C — Developmental individuality and relationship continuity:** identity, relationship, experience, memory, reflection and measurable longitudinal change.
- **D — Universal perception, understanding and action:** turn user intent and available evidence into bounded, authorized, observed action across supported modalities/devices.
- **E — Liquid Symbiosis and NAE:** discover, compose, admit and release replaceable computational resources under measured resource/security constraints.
- **F — Builder, capability acquisition and autonomous self-development:** investigate gaps, construct isolated candidates, test, independently verify, promote/reject and roll back.
- **G — Intrinsic immune system, continuity and real delivery:** detect failures, preserve state, recover independently, verify postconditions and deliver signed, installable updates.

Milestones 0–8 are chronological maturity gates, not permission to postpone continuous security, evidence, resource governance, learning and recovery. The plan explicitly rejects a fixed module map as Friday's identity; this objective map is for delivery accountability only.

## 4. Cross-workstream dependency graph

```text
Owner intent + protected authority
              |
              v
      Understanding / evidence
              |
              v
  Shared task + objective authority
              |
       +------+-------------------------+
       |                                |
       v                                v
Identity / continuity              Capability discovery
Memory / relationship              Model + algorithm assets
Learning / reflection              Resource + permission admission
       |                                |
       +---------------+----------------+
                       v
             Planning / orchestration
                       |
                       v
             Typed capability execution
                       |
                       v
             Observation + postconditions
                       |
                       v
        Evidence, failure classification, recovery
                       |
                       v
       Durable experience + verified learning
                       |
                       v
             Later changed behaviour
```

This is a conceptual dependency map, not a claim that the production app currently implements every stage. The production route must be traced from the actual entry point and the shared authorities must be reused rather than duplicated.

## 5. Controlling brain workstream: fixed sequence

The 2026-12-18 owner-approved brief sets this order:
1. First real neural response using pinned Qwen3 0.6B resident model, isolated `:inference` worker and verified AArch64 runtime; exact source/output hashes, byte lengths, memory accounting and physical RMX3472 measurements. HEURISTIC is emergency fallback only and must never be presented as neural output.
2. Cortex: every normal turn through neural inference, streaming/cancellation/multi-turn context, then voice-input → brain → spoken-output integration. Voice is frozen during this phase except a proven blocker.
3. Working, episodic and semantic memory with similarity/recency/importance retrieval and local embeddings; relevant memory injected on every turn; explicit corrections highest-priority evidence.
4. Nervous-system routing among reflex, memory-only, neural, neural-plus-retrieval and tool execution, reusing existing GlobalNervousSystem and UnifiedProcessAlgorithm as directed by the brief; wake only needed capabilities and release idle resources.
5. Sleep consolidation only while charging and idle, with provenance.
6. Measurable learning; LoRA only after stages 1–5 are stable and gated.
7. Honest per-turn provider/model/runtime/resource telemetry.

The latest owner instruction in the conversation history (2026-12-31) says there is currently no local model in use and OmniRoute is being used through Termux. Treat this as current owner-reported operating context, not proof of a Friday production inference path. Do not silently replace the brief's fixed neural acceptance with Termux/OmniRoute; reconcile the intended embedded Friday path with the owner's present external usage through source and device evidence.

## 6. Tablet control integration

The tablet is an authorized physical peripheral; Friday phone is trusted ADB host, authorization/policy point and typed action executor. ChatGPT/Claude/Friday voice are clients of a shared typed tool surface, not separate executors. Live Control is transport only.

The current specifications require pairing and persistent host identity, fresh UI observation, typed bounded sequential batches, semantic selectors against fresh observations, fail-closed ambiguity/stale targets, postcondition verification, reconciliation of unknown non-idempotent outcomes, compact/delta perception, interruption and physical-device metrics. Manual/QR pairing and actual Galaxy Tab A7 acceptance are separate evidence gates.

The Live Control Bridge V2 specification explicitly records Railway production as offline after trial expiry. The zero-cost local phone→tablet Wireless Debugging/RemoteAdbBatchExecutor path remains viable without Railway; cloud clients cannot directly reach a phone behind NAT without a reachable relay. Do not conflate the unavailable public MCP relay with the local ADB connection.

## 7. Adaptive model execution fabric

FMEF is an intended Friday-owned fabric above replaceable inference runtimes, with workload compilation and asset/runtime orchestration. Existing source baseline documented in the specification includes InAppLlamaModelBackend, LocalInferenceEngine, GGUF resolution and NAE admission; ModelManager's provider abstraction and cloud mapping are not yet the full adaptive fabric. Gaps include verified acquisition/qualification, measured multi-runtime portfolio, unified cache, model-independent task/state transfer, compositional workload compiler and full per-asset lifecycle truth.

Do not replace the currently working backend until an alternative passes the same contracts and benchmarks. Model output never grants action authorization.

## 8. REA, Builder and self-development

REA investigates and emits evidence-only packets; Friday reasons about capability gaps; Builder constructs in isolated exact-SHA workspaces with regression-first tests; independent verification tests contract/security/resource/restart/held-out cases; Friday assimilates only verified mechanisms into durable state. All investigations are child objectives in the existing ObjectiveExecutionLedgerStore. No parallel REA queue, scheduler or memory authority.

The in-app engineering-agent document is an implementation contract, not a claim that a full Codex app-server/Builder runtime is shipped. Arbitrary Android source rebuild and autonomous APK replacement are explicitly not claimed. Phone is not a generic CI runner; broad builds/tests belong on reproducible workers.

## 9. Intrinsic immune/recovery and delivery

Failure handling must classify source defects versus provider outage, missing permission, resource pressure, corrupt state, hostile input and host limits. Contain, preserve unaffected work, isolate candidate repair, independently verify, promote under authority or rollback. Restart alone is not health.

A green CI run is source/revision evidence, not physical acceptance. A signed artifact is not installation. A downloaded APK or dispatched install is not a completed update. Record exact source SHA, workflow, artifact digest, versionCode, signer, install identity and post-update health. Physical phone and tablet acceptance remain distinct.

## 10. Evidence status at foundation start

Repository metadata was freshly queried: repository `mhw77655-hue/Friday`, default branch `main`, public, not archived; connected account has admin/push permission.

The canonical delivery plan was fetched in six contiguous ranges covering lines 1–5,820. Its opening authority/product/objective/dependency sections and latest 2026-12-29 checkpoint were examined. Supporting specs fetched from main:
- `docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md` — 21,634 characters.
- `docs/architecture/UNIVERSAL_CHAT_VOICE_TABLET_CONTROL.md` — 11,548 characters.
- `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` — 6,589 characters.
- `docs/FRIDAY_ADAPTIVE_MODEL_EXECUTION_FABRIC.md` — 76,813 characters.
- `docs/FRIDAY_IN_APP_ENGINEERING_AGENT.md` — 10,418 characters.
- Brain outcome brief fetched; full detailed section-by-section reconciliation remains in progress.

Important limitation: the current mainline plan includes dated historical status entries. Its latest checkpoint supersedes stale earlier status. Do not lift a December 3–15 claim as current without checking mainline and current runs.

## 11. Not yet examined in this foundation pass

- Every section of all supporting specifications in full semantic detail (some files were fetched, not fully analysed).
- Current source wiring for ObjectiveExecutionLedgerStore, UnifiedProcessAlgorithm, CapabilityFabric, RemoteAdbBatchExecutor, embedded OmniRoute and brain runtime.
- Current open/closed PR discussions and review threads relevant to each objective.
- Every Library record and all historical audit documents; historical donor reading remains incomplete.
- Fresh physical phone/tablet runtime state and installed build. The prior Live Control connector session was reported terminated; do not infer current device status.
- Exact latest main commit and current signed artifact/install identity have to be re-queried before any release action.

## 12. Next audit sequence

1. Read the full canonical plan by section, including all owner corrections and final checkpoint; map each requirement to one objective and one acceptance gate.
2. Read all controlling supporting specs and resolve their authority/version conflicts against the plan.
3. Inventory plans, objectives, ledgers and milestone reports in Library and repository; deduplicate by canonical identity/hash and classify active, supporting, historical, superseded or contradictory.
4. Trace each critical contract into production entry points and shared authorities; tests count only when production constructs/reaches the tested code.
5. Reconcile current PRs/issues/CI/artifacts and physical acceptance; update this map with evidence and explicit not-examined entries.
6. Only after the dependency map is source-verified, rank implementation blockers and begin the highest-leverage repair on a non-main branch. Preserve PR #523 restriction.


## 13. First production-source trace — 2027-01-01

Exact mainline source paths and blob SHAs were fetched:

| Component | Source evidence | Finding |
|---|---|---|
| Android composition root | `mobile/app/src/main/java/ai/friday/assistant/FridayEngine.kt` — `c3d058a40016cd5eb90b39c0564c540a1eba26cf` | Production constructs exactly one `TurnPathAssembly` through `AndroidPlatformPorts`; NAE starts observing the host before assembly. This is a real production composition root, not merely a test fixture. |
| Turn assembly | `.../onefriday/TurnPathAssembly.kt` — `e46280141b8f054cb55819d7d097234c8bb94500` | Builds memory retrieval, identity/relationship, a `CapabilityFabric` registered through platform ports, and one `UnifiedProcessAlgorithm` with `CognitiveEngine.process` as the cognitive reply. Returns the shared components to FridayEngine. |
| Process fabric | `.../process/UnifiedProcessAlgorithm.kt` — `df5eec504c0a86ead75934f501e9aeb85f1f2dd6` | Has bounded event/organ transitions and production callbacks for experience capture, cognitive reply, local expression, outcome learning, resource snapshot and workload metrics. This is the current production process fabric, not the separate historical JARVIS nervous-system concept. |
| Capability fabric | `.../cognitive/capability/CapabilityFabric.kt` — `4d5fad30de8576ee44daa788fc9539312bdae1ee` | Wraps the canonical CapabilityRegistry, resolver and invoker, and shares the immune dependency graph. In TurnPathAssembly, capabilities are registered through `ports.registerCapabilities(capabilityFabric)`. |
| Objective ledger | `.../bootstrap/plan/ObjectiveExecutionLedgerStore.kt` — `f91d9b1217642db47c7ae76ecb3dab84b243dd30` | Persists canonical plan snapshot and execution ledger under app-private `friday-development/plan`; reconciles plan hashes and protects damaged history; includes durable REA child objectives and interrupted-task recovery. |
| Objective worker | `.../bootstrap/plan/ObjectiveExecutionWorker.kt` — `cee9ddbfb25cec3e898247ec3e79334ab18fd7a2` | Production WorkManager worker imports/reconciles canonical plan, recovers interrupted tasks, publishes owner approvals, prioritizes Objective F children, and delegates public projection to the cloud Builder only when authorized resources exist. This is not equivalent to a fully local Builder. |
| Tablet executor | `.../remoteadb/RemoteAdbBatchExecutor.kt` — `070e5f015b3316d12a7b2d5ff3989a5021d9c7fe` | Implements bounded sequential typed actions; validates batch size and app scope; observes fresh UI; enforces focused editable non-password input and postcondition checks. |
| Tablet connection | `.../remoteadb/RemoteAdbConnectionManager.kt` — `305003f3c6baf1306012f291bd41a3675e2d61dd` | After owner-approved pairing, establishes KADB transport, checks ADB handshake and screen size, marks identity paired, and constructs the batch executor. |
| Tablet command ingress | `.../livecontrol/FridayEngineeringCommandBridge.kt` — `7fd680b9c9499fc49e03c70fc438a2b8e6da7599` | Explicitly imports `RemoteTabletOperations`; allowlists status/packages/batch and dispatches them to the same local `RemoteAdbRuntime`. It also reads the ObjectiveExecutionLedgerStore. This is the source-level bridge from authorized remote command envelopes to the phone-owned tablet executor. |
| Tablet settings | `.../ui/screens/RemoteTabletSettingsSection.kt` — `aa2c2d14e29e40aae7d691d39fa9a5c777ab3040` | UI uses the same `RemoteAdbRuntime` singleton; pairing/authorization remain local owner actions. |

### Source-level conclusions (not physical acceptance)

- The production source does contain the main integrated authorities the plans require: `TurnPathAssembly`, `UnifiedProcessAlgorithm`, `CapabilityFabric`, `ObjectiveExecutionLedgerStore`, and the Remote ADB command path. This corrects the simplistic claim that these systems are merely isolated modules.
- There are still distinct domains: cognitive turn/process, capability invocation, durable engineering objectives, and tablet I/O. The current integration seams are explicit, but this pass has not proven every capability is invoked from the conversational turn or that all objective/learning outcomes feed one durable developmental memory.
- The tablet source path is connected end-to-end at code level: local pairing UI → `RemoteAdbConnectionManager` → `RemoteAdbBatchExecutor`; authorized command ingress → `FridayEngineeringCommandBridge` → `RemoteTabletOperations` → same runtime. Physical Tab A7 tap/type/swipe/scroll and recovery remain unverified.
- The current public/live cloud relay remains separately unavailable per the Bridge V2 spec. A source-implemented command ingress does not prove a live remote MCP endpoint can reach the sleeping/NATed phone.
- The source trace has not yet inspected the complete model backend/inference path, all registered production capabilities, the objective plan importer/sync worker, the exact Friday UI-to-UPA entry route, or the complete command-bridge authentication/permission gates. Those remain open audit items.


## 14. Second production-source trace — brain, memory and organism

Fresh mainline source files fetched:

- `model/ModelManager.kt` SHA `b94903347479300e184a7fbb110778bc0add3be8` (1,623 lines).
- `model/ProcessIsolatedModelBackend.kt` SHA `9ce80c7373f3c3dbfdb55b238cf23a3d576cf66f` (400 lines).
- `model/InAppLlamaModelBackend.kt` SHA `1d7b8fc8a7c56561265c1d3268eaa96f5726800a` (239 lines).
- `model/adapters/LocalInferenceEngine.kt` SHA `f808f52e26fc24ca01d85127e951720586b0d702` (541 lines).
- `memory/BlendedMemoryRetriever.kt` SHA `985280ab33cd3f1809a74438c55a030e27bd48cd` (524 lines).
- `cognitive/memory/MemoryConsolidator.kt` SHA `5478c1d1831bb88cfa992b99c7ba577e7a2932bb` (514 lines).
- `nervous/GlobalNervousSystem.kt` SHA `530a83c984e2d562b6512c6542754dbdd9a3528e` (83 lines).
- `prediction/ExpectationStateEngine.kt` SHA `083553ca6daf30fabff1799b2703b9251b1d5273` (212 lines).
- `prediction/JsonFileExpectationStore.kt` SHA `3af335cc6f7a9278ad017053bd9a7504d1284bbc` (117 lines).

### What the source proves so far

- `ModelManager` explicitly documents itself as the single load/unload authority for the offline human-runtime model lifecycle. It has a HEURISTIC adapter and a NONE mapping, but its code comments explicitly distinguish heuristic fallback from a loaded neural model. The production turn assembly records a neural model ID only when status starts with `ok (offline)`; do not equate a heuristic response with neural inference.
- The isolated `:inference` backend implements streaming, embeddings and runtime diagnostics through a Messenger-bound service. The in-process llama backend also exists, but the current canonical plan says the production Android path uses `ProcessIsolatedModelBackend`; verify exact runtime configuration and worker manifest/service before making device claims.
- The canonical turn assembly creates the graph-backed memory retriever and shared embedding provider. The retriever supports blended semantic/lexical/graph retrieval; MemoryConsolidator evaluates experience candidates, conflict and promotion, and persistence. Existence of these mechanisms does not yet prove every turn is retrieving/injecting memory or that experience changes future behaviour.
- `GlobalNervousSystem` and the genome/micro-system coordinator exist as source, but the current controlling checkpoint explicitly says they are not the active production router. The live production process fabric is `UnifiedProcessAlgorithm` together with `CapabilityFabric`, shared memory/continuity and the failure/immune path. Do not wire a second router beside it.
- `ExpectationStateEngine` and `JsonFileExpectationStore` exist, but the 2026-12-29 controlling checkpoint explicitly identifies their production turn/process integration and held-out calibration as the next organism-development slice. This remains an identified integration gap, not an accepted predictive capability.
- The model-execution-fabric specification and source are not yet sufficient to claim full adaptive workload compilation, multi-runtime portfolio, asset acquisition, or model-independent continuation. These require separate contracts and measurements.

### High-priority source-verification questions

1. Trace the complete user input entry point through `FridayEngine`, `UnifiedProcessAlgorithm`, `CognitiveEngine`, `ModelManager`, the isolated inference service and the response/voice output. Establish whether every normal turn takes the neural path, and what exact conditions can return heuristic output.
2. Trace graph-store persistence, embedding model selection, retrieval injection in every turn, episodic/semantic separation, explicit correction precedence, consolidation schedule and restart recovery.
3. Inspect manifest/service declaration, process name, foreground/service lifecycle, model asset resolver, admission/reserve calculations, exact Qwen asset acceptance and runtime memory telemetry.
4. Trace registered production capabilities from `AndroidPlatformPorts.registerCapabilities` through CapabilityFabric into actual invocations from plans/turns.
5. Trace voice input/output as one complete accepted turn; do not infer voice success from service/library presence.
6. Inspect the full objective plan sync/import and Worker scheduling/recovery graph; ensure WorkManager and the ledger do not become a duplicate authority.
