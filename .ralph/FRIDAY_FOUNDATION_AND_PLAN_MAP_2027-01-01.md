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
- `ExpectationStateEngine` is in fact production-constructed in TurnPathAssembly with `JsonFileExpectationStore` at app-private `cognition/expectation_state.json`, passed into CognitiveEngine, and `observeTurn()` is called for the current registered interlocutor. Its successor prediction is persisted/settled and recorded in TurnTrace (`likelyNext`, baseline confidence, reflexEligible). The current code evidence shows prediction/telemetry integration, but not yet a demonstrated causal effect on action routing or response behavior, nor held-out calibration/ablation. Correct status: wired prediction mechanism; behavior-changing predictive cognition not yet accepted.
- The model-execution-fabric specification and source are not yet sufficient to claim full adaptive workload compilation, multi-runtime portfolio, asset acquisition, or model-independent continuation. These require separate contracts and measurements.

### High-priority source-verification questions

1. Trace the complete user input entry point through `FridayEngine`, `UnifiedProcessAlgorithm`, `CognitiveEngine`, `ModelManager`, the isolated inference service and the response/voice output. Establish whether every normal turn takes the neural path, and what exact conditions can return heuristic output.
2. Trace graph-store persistence, embedding model selection, retrieval injection in every turn, episodic/semantic separation, explicit correction precedence, consolidation schedule and restart recovery.
3. Inspect manifest/service declaration, process name, foreground/service lifecycle, model asset resolver, admission/reserve calculations, exact Qwen asset acceptance and runtime memory telemetry.
4. Trace registered production capabilities from `AndroidPlatformPorts.registerCapabilities` through CapabilityFabric into actual invocations from plans/turns.
5. Trace voice input/output as one complete accepted turn; do not infer voice success from service/library presence.
6. Inspect the full objective plan sync/import and Worker scheduling/recovery graph; ensure WorkManager and the ledger do not become a duplicate authority.


## 15. Connected-source and full repository reconciliation — 2027-01-01

### Authority records read and reconciled

- `.ralph/VISION.md` — owner vision, 223 lines; read. Latest owner corrections distinguish the same continuing Friday from replaceable models/tools, require human-side network independence, preserve non-human visual identity, prohibit a separate desktop shell, and define the Unified Process Algorithm as a shared adaptive execution mechanism, not a fixed cognitive pipeline.
- `.ralph/OWNER_WORDS.md` — 334 lines; read. Curated source excerpts with provenance, explicitly subordinate to latest authenticated owner instruction. Latest recorded sections include Friday-owned OmniRoute (Dec 13), Claude as first-class client (Dec 21), and human-world/machine-world definition and collaboration split (Dec 23).
- `AGENTS.md` — 49 lines; read. Repository execution index subordinate to owner vision/plan.
- `governance/repository_truth.json` — 96 lines; read. Explicitly registers VISION, OWNER_WORDS and FRIDAY_DELIVERY_PLAN as authority; says other files are non-authoritative by default; forbids inferring capability from source/test/manifest and requires production-composition/device evidence; prescribes isolated candidate-first self-modification.
- `.ralph/FRIDAY_BUILD_PLAN.md` — 17 lines; read. Superseded pointer; not a second plan.
- `.ralph/CONTINUOUS_COMPLETION_DIRECTIVE.md` — 39 lines; retrieved and headings reviewed; full semantic review still pending.
- `docs/FRIDAY_VISION_CONTRACT.md` — 118 lines; read.
- `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md` — 297 lines; retrieved and structurally reviewed; full semantic review pending.
- `docs/FRIDAY_SELF_GOVERNANCE_AND_REPOSITORY_TRUTH.md` — 98 lines; retrieved and structurally reviewed.
- `docs/FRIDAY_SENTINEL_CONTINUOUS_RELIABILITY_AUDIT.md` — 121 lines; retrieved and structurally reviewed.
- `docs/FRIDAY_ANDROID_CAPABILITY_TRUTH_AUDIT.md` — 180 lines; retrieved and structurally reviewed.
- `docs/FRIDAY_ANDROID_SCREEN_ACCEPTANCE_MATRIX.md` — 60 lines; retrieved and structurally reviewed.
- `docs/PHYSICAL_DEVICE_ACCEPTANCE_AND_SLEEP_WORKFLOW.md` — 98 lines; retrieved and structurally reviewed.

### Reconciliation proposals reviewed

PR #605 (draft, open) contains:
- `docs/audit/2026-12-27-PLAN_SOURCE_INVENTORY.md` — 98 candidate paths, with explicit warning that listing does not equal semantic examination.
- `docs/audit/2026-12-27-RECONCILED_PROGRAMME.md` — a proposed 10-track programme including a VisionQuest Council objective.
- `docs/audit/2026-12-27-DECISION_REGISTER.md` — retains owner decisions and rejects multiple unsupported assistant assumptions.
- `docs/audit/2026-12-27-RECONCILIATION_COVERAGE.md` — explicitly partial coverage, with many not-examined categories.

PR #583 (draft, open) is a substantial earlier partial audit. It records a 2026-12-25 physical snapshot and extensive historical evidence. Its phone data (1.0.1590 / 2590 / HEURISTIC, no neural model, Builder blocked, tablet not physically accepted) is historical relative to the current date; it must not be repeated as current phone telemetry. Its structural findings remain useful leads. It explicitly said it had not reviewed all closed PRs, all historical issue threads, all artifacts, complete source/test reachability, or physical tablet acceptance.

PR #646 (open) updates the canonical plan with 2026-12-28 merged work and live phone evidence. It is a source/CI reconciliation candidate, not physical acceptance. The current main plan still needs a new post-2026-12-31 checkpoint after the source/CI/connection audit is complete.

### Owner requirements and decisions preserved

The canonical product is one continuously developing digital individual; the human-world and machine-world aspects are inseparable. Human-side identity, memory, ordinary interaction and continuity remain network-independent. Models, algorithms, providers, tools, code, external AIs and devices are replaceable resources. The protected floor covers owner authority, privacy, permissions, secrets, signing, provenance, continuity, recovery and rollback.

The Dec 28 owner clarification requires learning across the whole system, not a fixed gateway: observe outcomes, understand only with evidence, consolidate useful experience into existing memory/lesson stores, propose small improvements, challenge them against immutable regression and held-out tasks, adopt or reject with rollback, and transfer only where generalization is demonstrated. Implementation must extend ExperienceRecord, memory consolidation/provenance, #616, REA, TurnTrace, ModelManager/OmniRoute and the objective ledger; no parallel cognitive core, learning database, trace recorder, scheduler or provider router.

PR #605 proposes adding VisionQuest Council as an explicit objective. The decision register correctly distinguishes this as a proposal/current-task addition requiring actual supported participants, durable attributed deliberation and zero-cost provider access. PR #595 task-mailbox/cooperation and PR #596 manual consumer-chat relay are not a functioning multi-provider council. The Council must not assume private consumer sessions can be summoned, read or scraped. Friday remains the gateway to shared approved Obsidian content; no Notion or other hosted knowledge hub becomes a second source of truth.

The proposed business track is a Friday capability, not a separate product. Research, client ledger, website artifacts, preview, proposal/quotation, owner-approved publishing and consent-bound follow-up/payment-status tracking must not claim messages, publishing, charges or cash unless an actual provider result proves delivery/payment.

### Current GitHub reality (fresh query)

- Main SHA: `db133f600ff80a4d539409d7423698fe7d66eaae`.
- Latest main commit: `fix(adb): align wireless pairing with AOSP host authentication`.
- Repository size: 233,344 KB; no repository license declared in GitHub metadata.
- Recursive tree: 2,037 entries, not truncated.
- Plan/spec/roadmap candidate filter: 51 paths (including mirrors and historical vault material); 23 GitHub Actions workflow definitions.
- Branches: 708 names, cursor pagination exhausted.
- Pull requests: 45 open, 579 closed (GitHub search total counts). The earlier first-page listing of 100 closed PRs was not the complete closed set.
- Issues: 64 open, 12 closed (GitHub search total counts).
- Releases: 89; newest published release remains `friday-v1.0.1178` from 2026-12-07. It must not be described as containing current main.
- Actions runs: 14,829 total; latest 100 page sampled. Artifacts: 12,696 total; latest 100 metadata page sampled. Artifact ZIP contents were not exhaustively downloaded/read.
- Latest mainline build run `53004501454` and signed-release run `53006936830` succeeded for current SHA (from current Actions history). The signed candidate artifact is not proof of publication or physical installation.
- Main includes PR #698 AOSP Wireless Debugging host-auth correction, PR #699 OmniRoute boot resume, PR #700 on-demand OmniRoute startup. These are merged source changes; physical phone/tablet behavior remains unverified.

### Current connected services

- Friday Android bridge and inspection snapshot tools: both fail with `NOT_FOUND` because the tunnel client has not been seen for 300 seconds. No fresh installed version/source, model runtime, voice state or device state can be asserted.
- Friday Live Control v2 tools: fail with HTTP 404 from Railway. This matches Railway's own current environment status, which reports service `friday-live-control-v2` offline and no active deployments. Railway configuration still points to GitHub main, domain `friday-inspection-production.up.railway.app`, port 8080, with a 500 MB `friday-inspection-state` volume. Latest deployment is FAILED (2026-11-28). A separate 500 MB `friday-omniroute-data` volume is unattached; do not delete without checking retention/owner intent.
- Railway account exposes one project, `Friday Live Inspection`; no active deployment. This is a failed transport dependency, not evidence that local phone→tablet ADB itself is broken.
- Supabase exposes project `friday-auth` (ACTIVE_HEALTHY, eu-central-1) and unrelated `venture-autopilot`. The Friday project has an Auth user and identity; no Edge Functions were listed. Its auth role is tied to the Live Control MCP gateway configuration. The source/service migration history and current database schema must be checked before any change; do not infer an active endpoint from database health.
- Notion contains one relevant page: `Friday — Complete Engineering Conversation Log and Oracle-First Architecture`, 1,768 lines / 186,952 characters, fully retrieved. Its evidence convention distinguishes session-verified, previously reported, proposal and open question. It contains strong oracle-first requirements: immutable falsifiable probes, known-bad and known-good references, independent judge outside proposer write scope, capability gaps converted to objectives, stable three-tool describe/invoke/observe contract, deterministic observe→act→verify Android operator, screen graph, A/B candidate slots and bounded procedures. Its last update is 2026-12-06; it is historical decision context, not current status. Notion search for JARVIS returned no results; no additional JARVIS pages are evidenced.
- Personal Gmail and Calendar connectors are available but were not searched: no evidence indicates they are project source-of-truth systems, and reading unrelated private mail/calendar would be unnecessary.
- Figma, Descript, vidIQ and other available connectors are installed but no Friday project design/media resource was discovered in this pass; not examined. Their availability alone does not make them project dependencies.

### Important active issue/PR contradictions

- #617 is the integrated release umbrella; it explicitly requires the next coherent signed/installable update and separates source, production wiring, CI, emulator, signed, installed, physical and longitudinal acceptance.
- #616 is the recursive engineering learning programme. It explicitly requires extension of the existing ObjectiveExecutionWorker, REA, candidate sandbox and ledger, not a parallel Builder/queue/scheduler/memory authority.
- #668 and #669 remain open P0s: voice/model failures do not yet fully reach the durable REA/repair path, and REA target dispatch remains too narrow for arbitrary APK/voice/model/browser targets.
- #687 remains open but its QR pairing foundation was merged in #688. Its remaining scope includes physical QR acceptance and differential APK update acceptance; do not treat the issue title as evidence QR UI is still absent.
- #611 records a stale installed phone that predates tablet command routing. Current main source now contains the handler, but the installed phone cannot be checked because the tunnel is down; keep device acceptance not examined.
- #609 records a 2026-12-27 resource-admission snapshot and asks for independent review; it is not a current physical RAM sample.
- #421 is older neural-model provisioning/activation history; its source diagnosis is useful, but its device versions and memory figures are stale. Current model path must be checked against latest main and phone when connection returns.
- #270 remains the physical voice-turn acceptance contract, especially Egyptian Arabic and code-switching. It correctly separates service readiness from a complete utterance→cognition→audible reply.
- #385 is the whole-app truth contract: source/package/wired/available/running/healthy/tested/completed are separate states.
- #695 is a Live Control failure family for a previous ADB pairing candidate; its logs/artifacts were not retained in that issue and require exact Actions run inspection if the failure affects current code.

### Tablet pairing chronology correction

- PR #688 merged AOSP QR payload generation, short-lived secret, mDNS discovery and the QR UI while retaining manual six-digit pairing. This does not prove physical QR pairing.
- PR #694 later attempted exact DER pinning of the long-lived ADB connect endpoint and corrected separation of PAKE pairing and transport identity.
- PR #698 is the newest mainline correction: AOSP ADB host authentication is asymmetric in the expected way. Friday presents its persistent PAKE-enrolled client identity; adbd accepts the host certificate. Friday restricts the TLS socket to the PAKE-discovered private host and current Wireless Debugging port, and must not require a separate adbd server-certificate pin. Explicit owner and per-app approval remain.
- Therefore, the current security contract is not "pin the tablet's server cert"; it is owner-approved PAKE enrollment of Friday's persistent host identity plus private-host/current-port restriction and correct AOSP host authentication. Physical Tab A7 QR/manual pairing, reconnect and action receipts remain unverified.

### Reading/inspection limitations (still explicit)

- All 51 current plan/spec/roadmap candidate paths have been inventoried; a subset have had full semantic reads, while others have only been fetched/headings-reviewed. Historical JARVIS/Companion Core corpus has substantial prior full reads, but not every historical file has been reviewed in this pass.
- All 708 branch names were enumerated, but branch tips/diffs and all 708 branch histories were not semantically reviewed.
- All PR counts were enumerated, but all 579 closed PR diffs/reviews/comments were not individually read. Relevant open/current and high-impact PRs were sampled in detail.
- All issue counts were enumerated, but all historical issue comments/timelines were not exhaustively reviewed. Relevant open objectives and current blockers were read.
- All 23 workflow definitions were enumerated, but all definitions, every recent run/job/log/duration and all 12,696 artifact contents were not individually inspected.
- Source inventory, all package/test assertions, dependency licenses/SBOM, and all external repositories/services have not been exhaustively reviewed.
- Current physical phone/tablet runtime is not examined because the bridge is disconnected and Live Control endpoint is offline.


## 16. Model and OmniRoute boundary — decisive production wiring finding

Additional exact mainline files were traced:

- `model/InferenceService.kt` SHA `fa3c43cbc59ac7a96a1e8ef81c2562acb1c89ec6`.
- `model/storage/ResidentModelBootstrapWorker.kt` SHA `ad72ba6d8fd2572b0900c91fb003bee9645153a5`.
- `onefriday/AndroidPlatformPorts.kt` SHA `1c2e4a878f9d49f15b7f87eaf64b1b51e06c030e`.
- `cloud/CloudModelRouter.kt` SHA `d60b35cade029a009d6d39fb5b2c532fff23f93f`.
- `cloud/OmniRouteCloudProvider.kt` SHA `bb623ae5b7bbc64fd604bb24039e246a186cbe34`.
- `cloud/BuilderCloudProviderPolicy.kt` SHA `5d8474c19143db960eab9871765c96bcf597e661`.
- `cloud/CloudRouterModelProvider.kt` SHA `c2e979789872f13152042dd2b22fb52228ad6570`.
- `bootstrap/plan/BuilderCloudTaskWorker.kt` SHA `21d0bd1b831c30bd248765b9ceaca5e64f9a1612`.
- `bootstrap/plan/ObjectiveCloudDecompositionWorker.kt` SHA `cc33ad7c534938b8e932f33d351fad80f95c04df`.
- `AndroidManifest.xml` SHA fetched with the manifest; it declares distinct `:inference`, `:voice`, `:omniroute`, `:assistant` and primary processes/services.

### Three separate inference/execution roles — do not conflate them

1. **Human-Friday conversation brain:** `TurnPathAssembly` constructs the single `ModelManager` over `ProcessIsolatedModelBackend`; Android manifest places `InferenceService` in `:inference`, and `InferenceService.onCreate()` constructs the pinned `NanoAwareAarch64AsmBackend` for the AArch64 worker. The local selected model, its actual resident state and generation are the acceptance targets. `ModelManager.switchProvider()` explicitly refuses legacy CLOUD/REMOTE_FRIDAY conversation switching and says network inference is outside the human runtime. `AndroidPlatformPorts.hasLanguageModel()` checks whether a selected local model exists; the legacy activeProvider may remain HEURISTIC/NONE and is not the local-model authority.
2. **Machine-side external reasoning:** `AndroidPlatformPorts.cloudProviders()` creates the Friday-owned `OmniRouteCloudProvider` using the embedded runtime. `TurnPathAssembly` creates a `CloudModelRouter` for this pool but explicitly keeps it outside the human conversation `ModelManager`. It is intended for machine-side engineering/research, not a substitute identity/brain. It is pinned to `auto/subscription`, uses the local loopback endpoint, Keystore-protected key, and forbids paid/API fallback. A real successful request is still unverified.
3. **Builder pool:** `AndroidPlatformPorts.builderCloudProviders()` uses `BuilderCloudProviderPolicy`, which composes the ChatGPT plan provider only when direct plan scope and explicit background-use consent are both true, plus the no-additional-payment OmniRoute subscription provider. `BuilderCloudTaskWorker` enforces PUBLIC task projections, digest-bound one-shot approvals, durable checkpoints and no automatic replay of ambiguous requests. `ObjectiveCloudDecompositionWorker` verifies repository visibility before sending public objective projections. This is a machine-side work resource, not local source-build execution and not proof a full Builder mission has completed.

### Model bootstrap limitation

`ResidentModelBootstrapWorker` is explicit: it never downloads weights. It waits for FridayEngine readiness, a host report for the exact APK source revision, packaged native inference, an already owner-confirmed and SHA-verified installed Qwen resident asset, compatible GGUF inspection, verified native ASMBIN conversion, complete working-set estimate and live NAE admission. If no verified Qwen asset is installed, it records `WAITING_FOR_LOCAL_MODEL`; if resources fail admission it waits/retries. This is safer than pretending a model exists, but it means the brain cannot become neural until the model is actually provisioned and admitted.

### Consequence for the integrated plan

The user's present Termux/OmniRoute use can serve as an external engineering/research resource to help develop Friday's local brain, but it must not be mistaken for the finished human-side brain. The correct route is: use the authorized subscription-backed OmniRoute resource to investigate/build/test the local brain path; independently finish model asset admission and on-device local neural inference; then prove the local conversation works offline without Termux, OmniRoute, Railway or provider availability. Keep the existing process-isolated local inference authority and one identity/continuity trunk. Do not route ordinary human turns through the cloud model pool just to make the app appear intelligent.

### Remaining exact-path checks

- Confirm whether `OmniRouteRuntimeService.ensureStarted` is invoked on real app paths, and inspect latest runtime state only from a live phone connection.
- Trace `ObjectiveExecutionWorker` and `ObjectiveBuilderCandidateExecutor` into candidate sandbox/REA/independent verifier; cloud decomposition alone is not source synthesis or a completed Builder cycle.
- Trace voice input and output to this same local `CognitiveEngine` and validate one uninterrupted real turn.
- Verify actual installed model asset ID, SHA, load, generated response, resource telemetry and unload/recovery on the owner's phone.


## 17. Voice and tablet production-path status

### Voice source trace

- `body/BodyCoordinator.kt` SHA `49974b2dc56072b3863629edb07e2b3519e03695` (1,439 lines).
- `voice/VoiceOrganismHost.kt` SHA `3d496a31762c14744fcd426d38e893c0fa93de8e` (504 lines).
- `voice/FridaySpeechRecognizer.kt` SHA `6dbfad8cd0ce77fe024ef5a0c871f1ef213333de` (402 lines).
- `voice/VoiceService.kt` SHA `841a623756d5729d344919924903010d54511cf9` (524 lines).
- `voice/IVoiceService.kt` SHA `b02e8e6abef832de1d21fff56ebd5bad787cf6fd` (269 lines).
- `voice/VoiceModelManager.kt` SHA `239d15e4a05f261d09bae270e9bc6de781fe1ad5` (200 lines).
- `voice/VoiceTurnLifecycle.kt` SHA `9dd8e344a7afb1cb8dc6e620c75f7c4544d35e49` (197 lines).

Source facts:
- Android manifest isolates voice service in `:voice`; VoiceOrganismHost in the app process binds, supervises, detects binder/process death, rebinds and records recovery.
- BodyCoordinator constructs selectable recognition using a hybrid local Moonshine/Sherpa path and Android's on-device SpeechRecognizer fallback. The platform adapter explicitly requires Android 12+ and offline/on-device recognition; network recognition is disabled. Partial hypotheses are ephemeral UI feedback; only final result is submitted into Friday's one turn path.
- VoiceService exposes offline Sherpa-ONNX Moonshine V2 Arabic/English recognition via a bounded WAV input, plus synthesis and system-TTS fallback where allowed. Voice synthesis is only accepted when a valid nonempty WAV is returned; failures are surfaced.
- BodyCoordinator observes the single Friday turn pipeline and associates cognition/reply delivery with TTS lifecycle; it does not start a second model request.
- VoiceTurnLifecycle stores bounded content-free stages (recognizer, accepted turn, cognition, reply, TTS, cancel/fail) and no transcript/audio payload in the lifecycle recorder.

Not proved:
- Actual RMX3472 complete microphone→Arabic/Egyptian Arabic+English recognition→same local cognition→audible TTS turn.
- Real Egyptian dialect accuracy, code-switching, barge-in/interruption while speaking, screen-off/Doze, long-duration and thermal behavior.
- A green emulator voice test or valid WAV artifact is not physical voice acceptance. Issue #270's full-turn contract remains open.

### Tablet settings source correction

The current main `RemoteTabletSettingsSection.kt` explicitly includes a **Pair with QR code** action, temporary QR payload (2-minute expiry), owner physical-presence approval, mDNS discovery and `pairAndConnectQr`; manual six-digit pairing remains below. It also includes Disconnect and Forget saved ADB pairing. This corrects older PR/issues that describe QR pairing as missing. QR UI is present in current main; actual Galaxy Tab A7 QR pairing remains not physically verified.

The settings page is intentionally the local owner-only enrollment/permission surface. It is not the entire command console. Typed tablet operations are exposed through the authorized `FridayEngineeringCommandBridge` operation IDs `remote_tablet_status`, `remote_tablet_packages`, and `remote_tablet_batch`, dispatched to the same local `RemoteAdbRuntime`. This is a distinct command ingress and transport surface; do not add more settings buttons merely to duplicate it.

### Latest main CI evidence — exact run/job inspection

Main build run `53004501454` for `db133f600ff80a4d539409d7423698fe7d66eaae` completed SUCCESS on 2026-12-31 (about 16m16s). Its 15 jobs included:
- all six deterministic JVM test shards — success;
- whole-repository source inventory and Kotlin vision audit — success;
- disposable Android phone-twin instrumentation — success;
- pinned AArch64 offline inference worker build — success;
- debug APK, Android Lint and focused regressions for model identity, Builder queue, voice lifecycle, memory embedding outage and cognition/continuity — success;
- aggregate JVM evidence and verified debug test APK packaging — success.
- mutation-test mutant-kill job and disposable release build with a disposable CI key were explicitly skipped. This is not an adversarial-complete campaign and debug artifact is not a production-signed update.

Signed-release run `53006936830` completed SUCCESS (about 9m34s) for the same source. Permanent signing secrets were present; production APK built; APK signature and metadata verified; source freshness passed; an optional BSDIFF delta was generated; the signed APK was preserved as an Actions artifact. **Release publication was explicitly skipped** by policy, and no physical installation is proven.

This is stronger than a simple green build: the exact run did execute JVM and disposable emulator/instrumentation tests. It remains CI/emulator evidence only. No physical phone or tablet state was captured in this run; the device-evidence upload step was skipped.


## 18. Other connected GitHub repositories — donor/dependency classification

Fresh repository inventory for owner `mhw77655-hue` returned eight repositories:

| Repository | Size / files inspected | Relationship to Friday |
|---|---:|---|
| `Friday` (public) | 233,344 KB; 2,037 tree paths | Sole canonical product/source of truth. |
| `JARVIS` (private) | 52 tree paths, 33 files | Separate early Android/Python scaffold. Not Friday's current codebase or runtime. |
| `Tva-system` (private) | 415 tree paths, 384 files: 329 Python, 16 JSON, 6 HTML, 5 shell, etc. | Separate autonomous digital-product/commerce automation project on Termux/proot; no Friday dependency. Possible algorithm donor only after evidence/test/portability review. |
| `jarvis-search` (private) | 3 files | SearXNG JSON endpoint explicitly for TVA JARVIS research; not Friday's search dependency. |
| `Nexus` (public) | 1 README | No implementation beyond title; no dependency. |
| `venture-autopilot` (private) | 36 paths, 24 files | Explicitly separate project; its README says Friday source/raw material must not be placed there. No Friday dependency. |
| `radd` (private) | 0 files | Empty repository; not examined beyond metadata. |
| `leads` (private) | 0 files | Empty repository; not examined beyond metadata. |

### JARVIS repository — current reality, not old roadmap claims

- Its July 25 Phase 0 report records that the expected `wipe_and_setup.sh` did not exist; it accidentally committed a malformed filename containing a shell command fragment.
- The current `core/jarvis_core.py` is a minimal rule-based classifier/echo through a decision gate and execution layer; its own help says nothing else is wired.
- The decision gate auto-approves Tier 1 and blocks Tier 2 pending a human confirmation path that the report says is not wired.
- The Android `JarvisEngine.kt` explicitly disables KWS/Vosk/TTS after repeated native mutex crashes. `JarvisMic` only captures microphone amplitude; the old Vosk/TTS bridges are not a functioning voice pipeline.
- The repository's manifest/tier policy and immutable approval boundary are useful design donors, but Friday already has a richer production policy/typed command/candidate-sandbox system. Do not transplant the old scaffold or treat it as a working second brain.

### TVA JARVIS / Tva-system — algorithm donor review

- `TVA_MASTER.md` (June 16, 2026) describes a different goal: autonomously find problems, create digital products and publish/sell them, with a pipeline→PROBE→NEXUS architecture, SQLite and multiple external API keys. `AGENTS.md` describes Samsung Tab A7 + Termux/proot Ubuntu and a seven-organ commerce pipeline. This is not Friday's identity/cognitive roadmap and conflicts with Friday's zero-cost/no-vendor-account/on-device constraints.
- The repository's own `data/audit_report.md` classifies 13 modules WRONG, 15 DEAD, 5 UNCLEAR and 124 CORRECT by its own structural audit. That is not a test result or proof the 124 modules work. Only one obvious Python test file was found in the 384-file tree.
- Selected modules were read: `belief_system.py` reduces beliefs to a few hard-coded booleans; `uncertainty_quantifier.py` derives confidence from cycle count and a hand-built success-rate heuristic; `contradiction_resolver.py` does not resolve conflicting beliefs and only returns “manual review needed”; `causal_graph.py` buckets market scores/prices and stores win/loss counts in a hard-coded Termux path; `meta_learner.py` gates learning on simple satisfaction/confidence thresholds. These are not mature cognitive algorithms and should not be copied as Friday's reasoning/learning engine.
- `jarvis_brain/brain.py` calls Cerebras' hosted API directly with key rotation, regex-parsed tool tags and follow-up LLM calls. It does not satisfy Friday's local-first, typed capability, provider-neutral and no-paid-API requirements.
- `core/doctor.py` claims to auto-heal dunder corruption but its replacement pairs are identical strings (no repair); it expects `CEREBRAS_API_KEY` while the brain reads `CEREBRAS_KEY1..6`; it has broad exception swallowing and can create its own DB. `core/jarvis.py` has a preflight reference in the shown run-cycle code that is not locally defined. Treat these as failure examples, not reusable implementation.
- A tracked `.env` file exists in this private repository (size 334 bytes). It was deliberately NOT opened. `data/full_dump.txt` (1.3 MB), `data/jarvis.log`, `server.log`, and `jarvis-search/settings.yml` were also not opened because they may contain secrets, private records or operational data. Their presence is a separate repository hygiene/security review item; no credential contents are reproduced.
- Useful donor ideas are limited to: event provenance, explicit action approval, small task contracts, outcome-based strategy evaluation, and the human/machine separation in the identity narrative. Friday's existing code and tests must beat any donor before adaptation.

### Venture Autopilot and its Supabase project

- `venture-autopilot/README.md` explicitly states it is a separate operating system and that Friday is separate. It reports deterministic task runner only, not a complete autonomous agent.
- `STATE.md` has an effective 2026-12-02 owner authorization hold, synthetic-only data rule, and prohibits Gmail/Notion/prospect activity for that project. Its historical outreach figures are repository-reported and not independently verified. This project was not acted on; Gmail/Notion were not accessed for it.
- Its Supabase project is `venture-autopilot` (`hehfqqkzdfbfztjqnzad`), distinct from Friday's `friday-auth` project. Do not confuse the two Supabase projects or use the Venture database as Friday's knowledge store.
- The private repository's own security and authorization hold is preserved. No Friday source, raw material, or project data should be moved there.

### Connected services that are not Friday dependencies

- `jarvis-search` is explicitly described as a private SearXNG JSON API for TVA JARVIS only, with no rate limiter and a single trusted caller. Friday's own search/capability architecture must not depend on it without a new owner-approved design.
- `Nexus`, `radd`, and `leads` contain no demonstrated Friday implementation.
- The connected `venture-autopilot` Supabase project is separate. The Friday Live Control service's `friday-auth` Supabase project is the only evidenced Supabase integration associated with Friday, and it currently has no Edge Functions listed.

## 19. Historical forensic reports reconciled against current main

The 2026-12-12 and 2026-12-13 forensic reports are valuable evidence of real earlier failures, but they were written against old source revisions and must not be presented as current defects without rechecking.

### Defects confirmed fixed or materially improved in current main

- **Memory context interpolation:** the old ModelManager.sendWithContextAsync emitted literal ${it.content}; current main at blob b94903347479300e184a7fbb110778bc0add3be8, line 1481, interpolates each memory item correctly. Regression should remain.
- **UPA failure evidence:** old UPA only stored coarse failure codes. Current main at df5eec504c0a86ead75934f501e9aeb85f1f2dd6 stores a bounded exception class, a redacted non-empty-message marker ([REDACTED]), and up to four sanitized stack frames; it records degraded state and sets result.success false after fallback. The journal persists class and stack, intentionally not raw exception messages. This is a privacy-aware improvement over the old audit's request to store raw messages.
- **Neural embedding server:** old code expected a nonexistent loopback llama-server at 127.0.0.1:8080. Current NeuralEmbeddingProvider explicitly fails fast rather than silently calling that obsolete endpoint; the production retriever uses the shared model/embedding seam. Do not re-add a background server to mask the issue.
- **Builder:** the old audit correctly found a dead in-app FabricatorEngine and no production FabricationBackend on its inspected SHA. Current main has a different production path: ObjectiveExecutionWorker + ObjectiveBuilderCandidateExecutor + public-repository GitHub candidate publication + exact-commit CI/sandbox/second-pass review. It remains gated and is not an on-device arbitrary source builder.
- **OmniRoute:** old reports said no embedded OmniRoute runtime/provider existed. That is stale: current main contains a separate :omniroute runtime and OmniRouteCloudProvider for machine-side engineering/research, while the human conversation ModelManager remains local-only.
- **Voice:** current main has a supervised :voice process, offline Moonshine V2 Arabic/English ASR, system on-device recognition fallback and bounded lifecycle evidence. Physical voice acceptance is still open.

### Remaining/partial concerns from the old forensic reports

- CognitiveEngine.processInternal still has no local top-level catch around all internal stages; the shared UPA catches organ failures and records class/stack/degraded state. This is a deliberate outer process boundary, but it must be stress-tested for partial side effects, cancellation and whether all callers enter through UPA. Do not simply add another catch that masks failures.
- UPA's model-free fallback path in LatencyLayer distinguishes processResult.success and records FAILED when a cognition organ failed. A separate branch for no available model can still record a successfully delivered model-free response. Reports must distinguish "turn delivered" from "neural model generated".
- The current journal redacts exception message content rather than persisting raw text. Keep that privacy decision; diagnostics need a stable error class/code and safe stack, not arbitrary exception payloads.
- The historical FRIDAY_1_0_1475_PHYSICAL_ACCEPTANCE_2026-12-15.md records Qwen3 0.6B installed but denied by the then-current memory governor, with no neural response. The 2026-12-27 #609 sample later recorded no model loaded and more severe resource headroom/thermal pressure. Neither is today's device state; the bridge is currently unavailable.
- FRIDAY_1421_FULL_AUDIT.md, FRIDAY_COMPLETE_APPLICATION_FORENSIC_TEST_AND_FAILURE_REPORT.md, FRIDAY_COMPLETE_FORENSIC_FAILURE_AUDIT.md, FRIDAY_BUILDER_FAILURE_ROOT_CAUSE_REPORT.md, IDLE_RAM_AND_PROCESS_LIFECYCLE_AUDIT.md, and the Dec 12 End-of-Year report are dated snapshots. They are not a live acceptance ledger. The idle RAM report explicitly retracts an earlier false claim that source fixes were implemented; preserve its correction.
- The old Dec 12 report's 1.0.1410 / 1.0.1421 installed versions and the Dec 15 1.0.1475 record are historical. The Dec 27 runbook's 1.0.1590 snapshot is the latest dated device evidence located, but it is now stale and cannot be used as current installed identity.

### Qwen / memory-safe resident model candidate

- Issue #501 remains open and defines the seven-stage brain ledger; only Stage 1 (first real neural response) is active. Its source and device evidence distinguish calculated KV allocations from measured RAM.
- Issue #609 remains open. Its Dec 27 snapshot reports Qwen3 0.6B and Qwen3.5 2B both denied by resource admission, with no loaded model and no retry because the measured gate still blocks. This is not a current phone sample.
- PR #542 is a large draft candidate, 49 commits ahead / 13 behind current main at the time of its PR body, not merge-ready. Its aim is verified streaming conversion of Qwen3 Q8_0 to native .asmbin and proof-backed mapped-weight accounting. The PR's own owner comments record two independent converter parity defects (ASMBIN header EOS/BOS order and Q8_0 row layout) and later a separate production wiring gap: the resident bootstrap still passed the source GGUF directly to the backend and did not convert/select the verified .asmbin. The PR must remain draft until current-main rebase, real-model oracle parity, app-private install-time conversion, verified artifact selection, production loader consumption, unchanged OS reserve/worker allowance, and physical ARM64 first-token/sustained-memory acceptance are proven.
- PR #523 remains explicitly prohibited from merging while Q8_0 memory accounting undercounts. Do not use #542 as a reason to weaken that restriction.
- The local brain outcome brief's seven-stage order remains: first real neural response → Cortex → memory → nervous-system routing → sleep consolidation → measurable learning → honest per-turn telemetry. Do not claim later stages complete because their modules exist.

### Integrated issue priorities from current open issues

- #617 is the current integrated release umbrella, subordinate to the canonical plan. It records the owner's latest requested capability set: individual/continuity, tablet, AI collaboration, engineering/REA/Builder, learning, business, adaptive compute and release integrity.
- #616 is the recursive engineering learning programme and forbids a parallel Builder, queue, scheduler or memory authority.
- #668 and #669 are P0 production integration gaps: voice/model failures are not yet fully connected to the durable repair loop, and REA target dispatch is too narrow.
- #687 remains open but its QR UI foundation merged in #688. Physical QR/manual pairing and differential update acceptance remain.
- #270 remains the real complete voice turn contract, including Egyptian Arabic and code-switching.
- #501/#609 are the local neural model resource path; do not weaken memory reserve.
- #695's recorded failure family concerns an earlier ADB candidate. The current local tablet path is source-integrated, but the public relay is offline.

### VisionQuest / multi-party council authority status

PR #605 and issue #617 propose/record a VisionQuest or AI-council capability involving Friday/Jarvis/Ultron/Caren and external providers. The capability should be represented in the integrated programme because issue #617 describes it as an owner-requested outcome. However:
- The current canonical delivery plan and .ralph/OWNER_WORDS.md do not yet register it as a separate canonical objective.
- The Notion engineering log predates this proposal (last updated Dec 6) and does not corroborate it.
- PR #605's own audit proposal is still draft/open; its decision register is not owner policy by itself.
- Provider access, plan entitlements, privacy, quotas and supported API routes are unverified. A local deterministic council protocol can be built, but real participant responses must be attributed and authenticated; mocks/personas do not count.
- Keep it as a subordinate candidate workstream under the existing shared collaboration/capability architecture until the owner explicitly accepts a separate objective. Do not reorder the local brain, voice, tablet or signed-install acceptance around a speculative provider council.


## 20. Claude/GitHub and external-model conflict reconciliation

### Claude GitHub integration

- PR #556 is CLOSED without merge and explicitly superseded. It was 93 commits behind / 209 ahead and dirty; its monolithic business/Claude changes must not be merged.
- Current main contains the newer Claude GitHub implementation in ClaudeGitHubOperations.kt (SHA 5ffb9d88c46f7cc27c62cc1967d7d1566154eb91) and GitHubDevelopmentRepositoryClient.kt (SHA ce1f65c5fa783f1c6c0cd92278643e1804628199), with paginated tree/inventory, bounded 120-line file reads and 12 KiB response budget, commits/diffs, issues/PRs, workflow runs/jobs/logs, candidate branches/PRs, comments, and owner-approval merge requests.
- The old #556 generic REST authorization defect has materially been fixed in current main: generic REST is restricted to GET/POST, normalized unencoded paths, bounded primitive query fields, and a short explicit mutation allowlist (issue create/comment, PR comment, workflow dispatch/rerun/cancel behind separate workflow grant). PUT/PATCH/DELETE, git refs, releases, PR merge and arbitrary content writes are rejected. Tests explicitly reject these routes and verify separate read/write/workflow grants.
- Typed operations remain separate: candidate creation uses a Friday-owned candidate branch; PR close is restricted to PRs recorded as Claude-created; merge only creates a pending owner approval request pinned to the expected head SHA; it does not merge directly.
- This is source/test evidence only. The external Friday MCP/Live Control endpoint is currently offline (Railway environment is offline and connected tools return 404/NOT_FOUND). No live Claude login, actual OAuth/DCR, phone-to-cloud tool round-trip, or installed app acceptance is currently verified. The old Claude integration objective's live endpoint acceptance is not met.
- The current GitHub credential is encrypted in the Android app according to source design; account-level write permissions and all 28 operation parity should be proven by a real scoped token test once the endpoint is restored. A configured credential or code path is not effective permission evidence.

### Embedded OmniRoute vs local-only proposal

- Open PR #561 proposes removing the embedded OmniRoute runtime, Node/JNI, subscription provider pools and external model routing, and forcing all cloud provider pools empty. It is an unmerged draft and explicitly blocks Builder until a verified local model is available.
- That proposal conflicts with later owner direction recorded on 2026-12-31 to use OmniRoute via Termux now and investigate Friday-owned embedded OmniRoute so it can help repair the local brain. Mainline PRs #699/#700 subsequently integrated embedded runtime boot-resume and on-demand start. Current main therefore includes the embedded runtime and subscription-routed machine-side provider.
- Disposition: #561 must not be merged as-is. Its legitimate constraints remain: no paid API/hidden billing, no external provider replacing Friday's identity, no private source sent to an external provider without authorization, no local model masquerading as Builder, and no claim that external reasoning is the offline human brain. Its runtime-removal proposal is superseded by later owner direction and merged mainline work.
- The actual product contract is three distinct paths: local/offline human conversation brain; optional embedded OmniRoute subscription-backed machine-side research/engineering; and the Builder's authorized no-additional-payment provider pool. Their health and permissions must be reported separately.

### Council and supervisor proposals

- PRs #595/#596 establish a Friday-first multi-agent/Obsidian gateway protocol. They are open documentation proposals, not a deployed provider-neutral council. External agents must have separate identities/scopes; consumer-app history is not accessible; no scraping or hidden UI automation.
- Issue #617 records an owner-requested collaboration/council outcome, but the canonical plan has not yet been reconciled to it. Treat this as an accepted outcome requirement under the integrated release umbrella, with real provider connectivity subject to zero-cost entitlement and explicit privacy/consent checks.
- PR #581 adds a bounded, durable supervisor consultation record to the existing ObjectiveExecutionLedgerStore and Worker, pinned to the exact failed candidate SHA. It does not summon a new turn in a consumer ChatGPT/Claude app: the supervisor must poll the MCP request while Friday is online. It is stacked on the old Claude PR #556, exact-head CI and live phone round-trip were not complete, and it must be ported/rebased against current main rather than merged blindly.
- The right plan is to implement the provider-neutral task/evidence/agent identity protocol inside the existing task ledger and MCP command bridge, but only where current live transport and account entitlement are verified. Do not create a second queue or pretend the consumer app can be automatically invoked.


## 21. Current REA, voice-failure and self-repair integration — verified against main

- ReaInvestigationCoordinator.kt SHA 0cc44cc4f571bde2a2db6b9c33c1d2dce80f5097 currently supports exactly two workflow target families: Android APK batch and the reviewed Neomas website. It persists investigations as child tasks in ObjectiveExecutionLedgerStore, records run IDs/head SHA, downloads bounded summaries/evidence packets and assimilates Neomas mechanisms as unverified hypotheses. This is a sound shared-ledger pattern, but issue #669 is accurate: there is no open-ended typed target adapter registry for repository revisions, installed APK/split APKs, voice, model/runtime, browser research and external dependencies.
- FridayEngine currently constructs UniversalResearchEngine with FileMechanismsStore at app-private path friday-research/mechanisms-v1.json. The old issue #668 claim that the production engine still uses InMemoryMechanismsStore is stale and must be corrected; current persistence is file-backed.
- VoiceService still constructs VoiceFailureController with callbacks that only Log.w the report. The typed failure controller exists, but its output does not reach FridayEngine's FailureSurface/ObjectiveExecutionLedgerStore. The voice process therefore remains disconnected from the main failure/REA repair path; issue #668 is still valid for this subproblem.
- Voice provider initialization failures and model admission failures are also logged locally. They do not yet all cross the IPC boundary as durable structured failures. Do not assume VoiceOrganismHost supervision alone transports failure reports.
- SelfRepairLoop.kt exists and has rollback/verification logic, but FridayEngine does not instantiate it in the production composition. The live source path for repair remains ObjectiveExecutionWorker + ObjectiveBuilderCandidateExecutor; REA is a separate workflow dispatcher. This is not yet the complete detect→investigate→candidate→independent sandbox→repair→verify loop promised by the architecture.
- Current ObjectiveExecutionWorker polls candidate CI, dispatches isolated sandbox verification, validates exact expected/checked-out candidate SHA and REA provenance, and requests second-pass review. This is stronger than the old dead-code Builder, but the candidate's independent REA provenance and exact CI/test profile must be checked per task; the workflow must not be treated as a generic verifier for every target type.
- The correct next integration slice is: typed, versioned REA target descriptor/adapters → shared ledger child task → bounded evidence packet → FailureSurface linkage for voice/model faults → Builder candidate task → exact-SHA CI + isolated sandbox + independent review → owner-gated promotion. No parallel queue, failure store or self-repair authority.


## 22. Exact signed APK and upstream REA artifact inspection — 2026-12-31

The signed-release artifact from run 53006936830 was downloaded and inspected locally. Its metadata and actual APK were cross-checked:

- Source SHA: db133f600ff80a4d539409d7423698fe7d66eaae.
- Application ID: ai.friday.assistant.
- Version name: 1.0.3261.
- VersionCode: 4261.
- APK SHA-256: cf085520be6318f8b03ddb3fc4979f1617346e2094ced359e2b247e62cb2ab88.
- APK compressed size: 225,256,203 bytes (about 214.8 MiB).
- APK expanded entries: 338,393,444 bytes (about 322.7 MiB).
- Signing certificate SHA-256: fd84811f911585d8152dc2bfff700d8fce36d5a07df392be89f91d5646a6d1b8.
- Same-signature in-place update; delta from base versionCode 4258 is 5,061,385 bytes.
- This artifact is signed and retained, not published or physically installed.

### APK size attribution (measured from ZIP central directory)

| Component | Compressed APK contribution | Expanded contribution |
|---|---:|---:|
| Embedded OmniRoute standalone runtime ZIP | 160.44 MB | 160.44 MB |
| Android Node libnode.so | 33.86 MB | 94.83 MB |
| DEX | 15.10 MB | 41.86 MB |
| ONNX Runtime | 9.48 MB | 25.92 MB |
| Sherpa voice native libraries | 3.83 MB | 9.37 MB |
| Resources | 1.18 MB | 1.99 MB |
| Other native libraries | 0.82 MB | 2.55 MB |
| Friday plan assets | 0.28 MB | 0.84 MB |
| Other entries | 0.21 MB | 0.60 MB |

The OmniRoute archive plus libnode contribute about 194.3 MB of the 225.2 MB APK (roughly 86%). The archive expands to 508.6 MB and contains 13,385 files. The manifest pins OmniRoute release/v3.8.56 at commit 1644dcc888f310047d4938f003ea535579475485, Node Android SDK v24.22.1-0, wreq-js 3.2.0 and js-tiktoken 1.0.21; it extracts into Friday's private noBackupFilesDir and binds only to 127.0.0.1:20128.

The packaging script already prunes some upstream desktop/native payloads, docs, source maps, ONNX/Transformers packages, and build-host binaries. However the remaining runtime still contains 13,385 files / 508.6 MB expanded, including Next standalone server/UI chunks, a broad node_modules tree, Playwright, jsdom, TypeScript, sql.js, tokenizers, Monaco-related assets and other feature modules. Their necessity must be established by route/dependency reachability and integration tests, not by filename alone.

**High-leverage size option:** keep Friday's local brain, voice, tablet and identity core installable independently; move the machine-side OmniRoute runtime bundle to a pinned, SHA-verified, resumable optional first-use component hosted as a free public GitHub release asset. Initially keep libnode in the APK if dynamic native loading from app-private storage is not yet proven. This could reduce the base APK by approximately 160 MB compressed while preserving the optional capability. A further split of libnode could reduce it more, but requires a separate tested Android native-library loading design. No size reduction is claimed until measured on a rebuilt APK and physical device.

### Actual upstream REA run

- REA run 53008357317 completed SUCCESS on 2026-12-31 against the exact signed release run 53006936830 and the same main SHA.
- The real upstream rea-agents package v7.2.0 and pinned JADX headless MCP 0.8.0 were used. The workflow inspected the signed Friday APK plus pinned Shizuku 13.6.0, Termux 0.118.3 arm64 and Termux:Boot 0.8.1 APKs.
- It produced 21 class inspections, 45 method inspections, 5 reference inspections and an uploaded 702,212-byte evidence artifact (SHA-256 d314b3e599e1ca33e1b25e44213a76343b7b315fbaa8812a2774d9a1d597b8ec).
- JADX was configured and available; REA doctor reported environment_healthy=false because optional Ghidra, IDA and Hopper providers were not configured. This did not block the selected JADX APK analysis.
- The artifact's own limitations are explicit: static APK analysis only; no attached handset/ADB; no Shizuku server, Termux background, process death or force-stop experiment; no cross-app private data access. Therefore this is strong exact-artifact source/decompilation evidence, not runtime or device acceptance.
- The REA summary records five missing requested class/method targets, including the older diagnostics.FridayInspectionRelayClient/Store names. These are not by themselves proof the current livecontrol implementation is absent; compare them with the current livecontrol package before classifying dead code.

### Candidate sandbox and SelfRepairLoop distinction

- The shipped APK's CloudVmSandboxExecutor.stressTest was inspected by REA. Its exact decompiled body returns a failed StressResult with reason "cloud VM sandbox is not implemented" and "failing closed". This confirms the old issue #175 report for that class.
- This does not mean the current ObjectiveExecutionWorker's separate GitHub-hosted candidate-sandbox workflow is a stub. That production worker dispatches .github/workflows/candidate-sandbox.yml against an exact candidate SHA, downloads and validates the machine-readable result, checks optional REA provenance, then records the result in the shared ledger.
- The hosted candidate sandbox currently has two fixed profiles: android-debug runs lintDebug + assembleDebug; android-instrumented additionally runs a disposable emulator instrumentation suite only when original failed CI evidence specifically identifies an instrumentation/emulator lane. JVM/build/lint/unknown failures select android-debug. The sandbox does not rerun JVM tests; those are covered by the original PR CI pipeline.
- The standalone SelfRepairLoop class is present in the APK but is not constructed by FridayEngine; it is not the active Builder repair path. The live candidate path is ObjectiveExecutionWorker + ObjectiveBuilderCandidateExecutor + GitHub CI + candidate-sandbox workflow + second-pass external model review + owner-controlled promotion. The CloudVmSandboxExecutor stub must not be used as evidence that this separate hosted workflow is broken, but the unused SelfRepairLoop must not be advertised as production self-repair either.


## 23. Immune system, Sentinel and capability-growth acceptance

### What is already production-wired

- FridayEngine constructs FailureSurface before fallible subsystem bootstrap, a bounded persistent FailureStore, RecoveryController, ImmuneSystem and SelfDiagnosis.
- ImmuneSystem observes the canonical FailureSurface and recovery events. RecoveryController is the single bounded retry/circuit-breaker authority. Current production registration is narrow: MODEL send/generate/generate_timeout probes with health verification.
- CrashJournal installs an uncaught exception handler that writes a crash record and terminates the failed process.
- This is a real production integration, not a dead module. It is materially better than the old issue #169 status.

### What is not yet the intrinsic independent immune core required by issue #169

- ImmuneSystem, FailureSurface, FailureStore and RecoveryController are constructed inside FridayEngine's primary app process and share the same Engine scope and app-private storage. They cannot continue executing after the Friday Core process is dead.
- The manifest has separate :inference, :voice and :omniroute processes, but no separate hardened immune/recovery process with its own storage, lifecycle and independently executable bootstrap. The other processes are not recovery anchors.
- RecoveryController only has verified model retry specs registered at current composition; it is not yet a general repair/update/reinstall authority.
- The live Builder/REA path requires the app process, repository authorization and provider resources. It is not yet independent of a failed main process or the offline Railway MCP relay.
- CrashJournal persists process-exit evidence but does not itself launch a separate repair worker after package force-stop/disable/removal. Android force-stop semantics remain an explicit boundary; no source can promise silent self-restart after force-stop.
- The issue #169 design's strongest viable direction remains: one Friday product with a minimal independent immune core/recovery anchor, separate durable state and privilege-scoped Shizuku/ADB integration; optional external host only if needed and owner-authorized. It must not become a second assistant or share the main core's failure domain.

### Sentinel truth

- tools/friday-builder/sentinel_inventory.py is a conservative static inventory. It parses manifest permissions/components and lexical references to preferences, databases, workers, app-private files and network hosts. Its output explicitly sets runtime_verified=false and documents limitations for wrappers, reflection, JNI, generated code and dynamic paths.
- Its five tests verify static extraction and failure on missing source/manifest. They do not verify live runtime reachability, datastore completeness, service lifecycle, capability execution, or test postconditions.
- The current main build's source inventory and Kotlin vision audit are not equivalent to issue #168's subsystem-by-subsystem production inventory and continuity test. The next Sentinel slice should combine static discovery with production composition traces and runtime receipts, not inflate lexical counts into coverage claims.

### Issue #73 — private virtual phone twin

- Current candidate sandbox can run a disposable x86_64 Android 35 emulator and capture test/log artifacts. It is not a privacy-approved clone of the owner's actual phone state.
- The current state is a synthetic baseline; no owner-phone state capsule exporter/transport was found in the production source. Do not copy private app data, keystore, contacts, messages, notifications or memory into CI.
- Acceptance must report exact simulated vs unsupported OEM, Shizuku, ADB, background, force-stop and install behaviors. Physical phone acceptance remains separate.

### Issue #74 — evidence of real learning

- The current turn assembly uses persistent individual identity, experience and memory mechanisms. It can preserve an explicit fact across restart in tests, but issue #74 requires stronger causal proof: record experience, produce a durable learning update, replay on held-out context, disable/ablate the learning mechanism, and show that the behavioral difference disappears.
- Do not call memory storage or prompt retrieval "understanding" or developmental learning. Use one bounded experiment through the actual production composition; preserve provenance, correction precedence and reversal.

### Issue #77/#78 — runtime capability acquisition and Android capability inventory

- AndroidPlatformPorts registers real capabilities into the shared CapabilityFabric, including media and tablet operations. Current capability aliases and core registry are compiled into the APK; the full signed/provenanced runtime-acquired capability package contract and independent rollback are not yet accepted.
- Manifest permissions, declared services, Shizuku API presence and capability class existence do not prove the owner's special-access grants or device execution. The physical device inventory is not fresh because the phone bridge is offline.
- Build the capability inventory from the actual manifest, source, registry, runtime grants and postcondition tests. Preserve contextual permission prompts and owner revoke controls. Do not request all permissions at first launch or load arbitrary DEX/JAR/native code.


## 24. Owner outcome issues connected into the canonical objectives

The older open issues are not separate roadmaps. They define acceptance details under the seven canonical objectives:

- **#72 self-healing and signed delivery:** crash/ANR/native/process detection, privacy-filtered durable incident, exact-source root cause, regression-first candidate, full CI/emulator, protected stable signing, phone-side provenance verification, post-install health and rollback. Current Builder remains owner-gated; no autonomous end-to-end repair/install episode has been demonstrated.
- **#73 private virtual phone twin:** disposable emulator with synthetic/sanitized state capsule, lifecycle/offline/crash/update scenarios, no access to the real phone; actual phone state export remains unimplemented. Current emulator workflow is useful but not a physical clone.
- **#74 real individual change:** causal evidence from experience to durable state to changed later held-out behavior, with ablation/no-learning control and reversal. No broad learning claim until this passes.
- **#77 runtime capability acquisition:** signed/provenanced capability packages and declarative workflows, permission/resource contracts, rollback without APK replacement where host primitives exist. Current compiled capability registry is a foundation, not general dynamic acquisition.
- **#78 Android capability surface:** inventory actual permissions, special access, Shizuku, system APIs, local services and external tools; contextual grant/revoke; no blanket permissions or arbitrary remote code.
- **#168 Sentinel:** production capability/store inventory, composition-root reachability, test-quality/negative controls, continuity and fault injection; static inventory alone is not runtime proof.
- **#169 intrinsic immune system:** independent execution/storage/recovery path that can act while Friday Core is dead; one product, no second assistant; Shizuku/ADB first-class and Termux optional/external only if independently justified.
- **#175 Builder/REA repair:** current source integration is substantial, but one real failed candidate must complete REA → bounded repair → new candidate → exact-SHA independent verification. CloudVmSandboxExecutor remains a fail-closed stub; the actual live Builder uses the separate GitHub Actions sandbox.
- **#186 ChatGPT ↔ Friday collaboration:** shared task/evidence state, ChatGPT→Friday MCP and Friday→external worker, not agent chat or ChatGPT replacing Friday. Current connected MCP endpoint is offline.
- **#188 live phone inspection:** read-only, authenticated, explicit, fresh, privacy-minimized inspection. The tool currently cannot connect; do not claim live state.
- **#189 local-memory/task-scoped cloud bridge:** local memory remains authoritative; provider receives minimal context projection and task contract; no local LLM prerequisite for machine-side cloud work. This is compatible with a later offline local brain.
- **#190 update without reinstall:** stable kernel plus signed, content-addressed, rollbackable declarative/workflow/capability evolution packages; no arbitrary remote DEX/JAR/native loading. Native capability/manifest changes still require host APK update.
- **#191 Anthropic Claude worker:** historical provider proposal, not the current selected route. It assumes Anthropic API access/credits and is not free by default. Later owner direction and current source favor the existing OmniRoute subscription-only machine-side provider. Keep provider-neutral task contracts, but do not add a paid Anthropic API dependency without explicit owner approval and verified entitlement.
- **#192 Continuity-First Task Fabric:** future research, not a Phase 0–2 blocker. Reuse the existing objective/task/evidence ledger and local memory; provider-specific context projections, leases, checkpoints and provenance must not create a second scheduler or memory authority.
- **#203 individual continuity in parallel:** identity, experience, memory, initiative and learning can progress concurrently with REA assimilation and memory presentation, but converge on the same identity/experience/provenance substrate.
- **#204 owner-triggered diagnosis:** local bounded privacy-safe stage events, user-triggered preview/approval of one-time diagnostic export, correlation ID and evidence-based repair. No live surveillance or default upload.
- **#208/#217 Shizuku and Canta-class app management:** current main has verified Shizuku UID/binder, read-only diagnostics, Doze whitelist, launch and package inventory. It does not yet have the complete per-user uninstall/restore/disable/enable capability surface. Implement typed preflight, explicit exact-package/user/action approval, action receipts, fresh package-manager readback, rollback and measured before/after resource impact. Never infer resource use from APK size or package presence.
- **#217 Canta-class app management:** is a concrete implementation track under #208, not a new independent objective. Package deletion is destructive and always needs explicit owner approval bound to package, user/profile and operation.

### Shizuku production boundary

The current docs/source prove typed Shizuku operations: identity, diagnostics, screen summary, Friday-only Doze whitelist, launch, installed package listing, fixed system Binder reachability and direct IPackageManager metadata query. They do not prove Canta-class uninstall/restore. The Shizuku acceptance runner exists and checks shell/root UID, package Binder, local inventory, Doze add/remove/restore and harmless Settings launch. This is source and emulator-test evidence; actual owner handset acceptance remains unavailable because the phone bridge is disconnected.

### Current plan ordering implied by these issues

- First restore the live installed app and truthful interaction/voice on the owner's phone, while preserving the canonical identity and data.
- In parallel, complete local brain Stage 1 without weakening NAE memory accounting; use the external subscription-backed OmniRoute path for engineering work, not as a replacement identity.
- Prove one live REA-assisted candidate repair using the current Builder and isolated GitHub Actions sandbox.
- Restore live read-only phone inspection/MCP transport and verify real device evidence.
- Complete tablet QR/manual pairing and typed action postconditions physically.
- Close voice failure → FailureSurface → REA/ledger linkage and expand REA target adapters.
- Extend Shizuku from read-only inventory to owner-approved, reversible device management, then Canta-class package operations.
- Prove the individual learning ablation and update continuity; then expand runtime capability acquisition and the task fabric.
- Build an independent immune recovery anchor and update-without-reinstall evolution layer only after its failure-domain/security contracts are proven.

This ordering respects the canonical delivery objectives while preserving the owner requirement that continuity, REA assimilation and memory work can proceed in parallel where dependencies allow.


## 25. GitHub Actions workflow review — all 23 current definitions

All 23 current .github/workflows/*.yml definitions were fetched and reviewed. The main patterns are:

- **build.yml:** primary CI; JVM shards, static audits, Android build/lint, emulator/instrumentation, source and package evidence. The workflow_dispatch test option defaults false, but the exact 2026-12-31 main run 53004501454 did execute all six JVM shards and the disposable Android test lane.
- **release.yml:** exact-CI-SHA signed candidate build after successful main CI; requires five permanent signing secrets, verifies APK signature/metadata, plan/brief parity and source freshness; publication defaults false. Current main's signed artifact was preserved, not published.
- **candidate-sandbox.yml:** reusable exact-SHA GitHub-hosted disposable runner with fixed android-debug and android-instrumented profiles; no production signing secrets. Separate contract workflows independently verify build-only, instrumented and exact-candidate REA evidence.
- **rea-investigation.yml / rea-neomas-investigation.yml:** actual upstream pinned REA Android and website investigations. Static APK analysis is not device runtime proof.
- **agent-repair-loop.yml:** creates deduplicated quiet failure-family issues from failed/timed-out/startup-failed workflows and reconciles missed failures every six hours. It does not query owner presence or auto-merge/release.
- **workflow-lint.yml / failure-family-tests.yml / rea-runner-contract.yml / rea-assimilation-contract.yml / formal.yml:** enforce workflow syntax, deterministic failure-family helpers, REA runner compatibility, assimilation packet contracts and Lean 4 formal build. Formal workflow sets test=false and lint=false; it proves compilation/axiom audit, not theorem test execution or runtime correctness.
- **friday-live-control-v2.yml:** service-side test/build/deploy workflow, but the actual Railway environment is currently offline.
- **opencode-builder.yml:** intentionally hard-disabled under zero-cost policy; GitHub Actions is not an AI inference endpoint.
- **device-report.yml:** accepts owner-authored bounded device report envelopes and archives the sanitized JSON as a short-lived artifact. It is public GitHub; do not upload private device state or raw personal data.
- **analyze-device-logs.yml:** only activates on log.zip changes or manual dispatch, applies bounded archive parsing and redaction. log.zip is not in current main, so it currently has no input archive.
- **extract-1463-forensic-report.yml:** one-time historical report extractor; its source ZIP is absent from current main.
- **inspect-uploaded-screenshots.yml:** references four old screenshot ZIP archives that issue #76 removed from main. The workflow is stale; manual dispatch will fail because inputs are absent.
- **friday-identity-migration.yml:** dormant one-time migration workflow with contents:write/actions:write and direct push to main. Its trigger file .friday-identity-migration.trigger and script scripts/perform_friday_identity_migration.py are both absent from current main. It cannot currently complete, but its broad write path is an unnecessary latent risk; remove or hard-disable it after confirming no migration is pending.
- **extract-arabic-textbook.yml:** currently triggers on every push to main and runs heavy OCR across 100+ pages. PR #580 correctly adds path filters but remains open. This unrelated workflow wastes free Actions minutes on Friday changes; merge a narrow exact-head verified filter or disable once the exam artifact is no longer needed.
- **apply-owner-patch.yml:** fixed typed patch input, path/size/secret constraints and isolated candidate branch; it opens a PR and does not push the patch directly to main.
- **candidate-sandbox contract workflows:** explicit evidence contracts test that build-only profile skips instrumentation and unit reruns, instrumented profile requires KVM/emulator/JUnit, and REA assimilation remains non-executable until review.

### Workflow-level risks and cleanup candidates

1. Remove/disable the stale identity-migration workflow with direct main write permission and absent trigger/script.
2. Retire the stale screenshot/1463 forensic extractors whose source archives were removed.
3. Path-filter or disable the unrelated textbook OCR workflow to protect zero-cost CI capacity.
4. Keep the formal contract workflow's claim bounded to Lean build/axiom audit; if proofs are relied on as release gates, add explicit theorem/test targets rather than treating build success as test success.
5. Preserve the candidate-sandbox distinction: build/lint profile does not run unit tests; main CI owns unit tests, and instrumented profile is separate.
6. Review third-party action pins and licenses across all workflows; the current review enumerated actions but did not perform a complete supply-chain/SBOM audit.


## 26. Critical integration gap: tablet is not a local conversational capability

A fresh full read of AndroidPlatformPorts.kt (SHA 1c2e4a878f9d49f15b7f87eaf64b1b51e06c030e) shows its production registerCapabilities() registers device health, system probe, media, app launch, package inventory and AppOps audit. It does **not** register RemoteTabletOperations, RemoteAdbBatchExecutor or a remote-tablet capability in the CapabilityFabric.

The current tablet path is:
- Local owner settings → RemoteAdbRuntime → RemoteAdbConnectionManager → RemoteAdbBatchExecutor.
- External authorized command bridge → FridayEngineeringCommandBridge → RemoteTabletOperations → the same RemoteAdbRuntime.

There is no demonstrated path from the normal Friday text/voice turn through CognitiveEngine/CapabilityFabric to those tablet operations. Since the external Live Control relay is offline, the only production-facing route currently evidenced is unavailable. Therefore:
- Pairing UI present ≠ Friday can control the tablet from her own conversation.
- Command bridge source present ≠ an active reachable MCP client can issue commands.
- The local executor source being integrated ≠ tablet actions are a callable Friday capability.

**Required repair:** add a RemoteTabletCapability adapter to the existing CapabilityFabric using the same RemoteAdbRuntime and RemoteAdbBatchExecutor. Preserve the existing typed action schema, owner-approved app scopes, fresh observation, password protections, postconditions and receipts. Do not create a second ADB manager or executor. Then invoke it through the real cognitive decision/permission path and physically verify the Galaxy Tab A7. The cloud/MCP bridge can remain a separate client of the same contract when reachable; it must not be the only way Friday herself can act.

This is a high-leverage integration repair and should precede UI polish or adding more tablet settings.



## 27. Cognitive turn-path corrections from exact source tracing

Two details were checked after the historical plan comparison:

- **Local embeddings are wired, not absent.** AndroidPlatformStores initially exposes an UnavailableEmbeddingProvider as a safe placeholder and reports a warning/lexical fallback. TurnPathAssembly then replaces that provider with ActiveModelPointEmbeddingProvider { modelManager }. This uses hidden point embeddings from the already-loaded local model; it does not load a second model. If no compatible model is warm, lexical retrieval remains the fallback. This matches the one-model-authority/resource plan.
- **The activeProvider HEURISTIC field is not by itself proof that the human turn is heuristic.** CognitiveEngine is constructed with the same ModelManager and its per-turn admission policy wakes a local RESIDENT or ON_DEMAND_REASONING model, then sends through the local backend. ModelManager.generate() is the legacy active-provider path; the real CognitiveEngine turn uses wake/sendWithContextAsync and the pinned local handle. The acceptance test must inspect the actual served model/tier and generated response, not infer behavior from the legacy activeProvider field.
- **Predictive state is constructed and called per real turn.** It is not a wholly unwired class. However its current output is primarily recorded in TurnTrace; no verified evidence yet shows its prediction changes routing or behavior. The next step is a held-out calibration/ablation study and a tightly bounded, reversible behavior influence only if it improves outcomes.
- **CapabilityFabric is passed directly into CognitiveEngine**, and verified capability outcomes are written to the individual's existing learning model and capability evidence ledger. This is the correct integration seam. Tablet is the notable missing AndroidPlatformPorts registration identified in section 26; do not infer all capabilities are wired merely because the fabric is live.


## 28. Memory lifecycle and OmniRoute startup checks

- FridayEngine constructs and starts MemoryConsolidationLoop with AndroidConsolidationCursorStore. It scans only new user statements across real session IDs and promotes explicit statements or patterns repeated across two or more distinct sessions into the existing profile/galaxy memory substrate. Failures are sent to the shared RecoveryController. This is a real lightweight background promotion loop, not an unimplemented placeholder.
- This loop is not the brain brief's full sleep-consolidation stage. It does not establish that neural episodic/semantic consolidation, replay, forgetting, provenance conflict resolution and model-assisted learning run only while charging and idle. Keep those as a distinct later acceptance gate; do not disable the existing lightweight loop without a measured reason.
- TurnPathAssembly wires the existing active-model point-embedding provider to ModelManager after the local model manager is constructed. It uses the resident model's hidden point states and falls back to lexical retrieval if no compatible model is warm. No second embedding model is loaded.
- AndroidPlatformPorts.cloudProviders() constructs OmniRouteCloudProvider with runtimeReady = OmniRouteRuntimeService.ensureStarted(context). This means the embedded runtime is started on the first authorized machine-side request; it is not started by the human turn path. The provider pins auto/subscription, rejects credential-like prompt content and refuses paid/API fallback. Runtime startup wiring exists; an actual successful provider request and quota telemetry remain unverified.
- PR #699 reboot recovery and PR #700 on-demand startup are merged. Do not infer that the runtime is configured, authenticated or ready merely from the merged service code.



## 29. Reconciled execution plan created

The source reading and cross-workstream reconciliation have produced the proposed ordered plan:

- [FRIDAY_RECONCILED_EXECUTION_PLAN_2027-01-01.md](./FRIDAY_RECONCILED_EXECUTION_PLAN_2027-01-01.md)

It preserves the canonical seven objectives, brain brief sequence, current production authorities, and all unresolved acceptance gates. It is an audit-branch proposal only; main and the packaged canonical plan were not changed. Its scope/coverage section explicitly distinguishes fully reviewed current authorities from excerpt-reviewed PR/issue metadata and unexamined historical material.



## 30. Voice failure-path correction from IPC source trace

The earlier shorthand "voice failures are log-only" was too broad and is corrected:

- FridayEngine constructs VoiceOrganismHost in the main process with onFailure = { report -> failureSurface.report(report) }.
- VoiceOrganismHost reports generic synthesis failure, fallback, recognition failure, bind/death/restart and degraded health events to that callback. This is a real production failure path across the :voice Binder boundary.
- VoiceService constructs VoiceFailureController { report -> Log.w(TAG, report.message) } and VoiceModelManager(onFailure = { report -> Log.w(TAG, report.message) }). Those richer provider/model-specific FailureReport objects are currently discarded in the voice process; the host independently emits generic reports based on Binder results.
- Therefore the true gap is loss of provider/model-specific failure taxonomy and duplicate classification, not total absence of failure reporting. The next repair should transport bounded structured classifications through the existing VoiceOrganismHost/IVoiceService contract, deduplicate against the host's generic reports, and preserve the privacy rule that audio/transcript content is not sent to the failure system.


## 31. Voice turn lifecycle trace is not yet demonstrated as production-wired

The current voice path has several useful, separate evidence surfaces: FridayMic/VoiceListenTrace for capture diagnostics, VoiceOrganismHost for cross-process ASR/TTS and generic failures, CognitiveEngine/TurnTraceStore for cognition, and VoiceOutputPath for spoken output/fallback. VoiceTurnLifecycleRecorder is a bounded in-memory utility, but no production call site was found in the inspected FridayEngine, VoiceService, VoiceOrganismHost, FridayMic or VoiceOutputPath entry files. Therefore it is not accepted as a single end-to-end turn recorder. The next integration should establish one main-process content-free lifecycle with a stable turn ID propagated across capture→VAD→ASR→CognitiveEngine→TTS→interruption/completion. Reconcile the existing traces rather than adding another recorder or persisting audio/transcript content.


## 32. Tablet capability integration now has a draft implementation

Draft PR #701 (https://github.com/mhw77655-hue/Friday/pull/701) adds RemoteTabletCapability and registers it from AndroidPlatformPorts into the production CapabilityFabric. It reuses the existing RemoteAdbRuntime/RemoteAdbConnectionManager/RemoteAdbBatchExecutor, strict step parser, approved app scopes and fresh UI postconditions. All six JVM test shards and aggregate JVM evidence passed on the current PR head; Android instrumentation, Android Lint/debug APK and full source-audit workflow were still running at this update. This is source/CI evidence only. The physical Tab A7 is not connected, and no tap/type/swipe/scroll action has been accepted on the real tablet. Keep the PR draft until full checks and independent review pass; physical acceptance remains a separate gate.


---

## 2027-01-02 continuation: companion-first ordering and verified implementation delta

The owner-approved companion-first delivery order is now canonical in main (PR #716, merge commit `eec5a7f31b7c4dd1433025cbe261bc2a5a5eab04`). It places offline conversation, durable memory, offline voice and persistent individuality ahead of phone actions, initiative and later device/Builder expansion. The model is a replaceable resource; identity and memory remain outside its weights.

Phone OmniRoute now has a separate merged implementation (PR #709, merge commit `ea045a5102dd1092af1c5023ec6eb224f5ef66e9`). It uses a Friday-owned Android terminal prefix, a supervised Node CLI linked to Android-native `libnode.so`, loopback-only binding, process-group supervision and no duplicate JNI Node host. The exact runtime artifact and disposable emulator test were verified. Physical phone acceptance remains outstanding because the Live Control bridge returned HTTP 404.

The local model migration is now split into independently testable foundations:
- PR #718 is merged at `e01c220d9fdc7c8dae8ea4fbb35a22d19ff8d41b`: conservative generic GGUF memory preflight, separate from the ASM Q8_0 conversion path. It preserves Qwen3 accounting, charges the whole GGUF file as potentially resident, refuses unknown KV-cache geometry, and passed all six JVM shards, source audit, debug APK and emulator instrumentation.
- PR #717 and #719 were superseded during rebase/merge-conflict recovery. PR #720 now carries the exact-pinned llama.cpp b12971 native build foundation directly on latest main. It does not load GGUF weights or generate tokens; exact-head CI run `53275117165` is running. Do not wire the existing unconnected `InAppLlamaModelBackend` unchanged: it hard-codes Qwen/Spark/MiniCPM/LFM candidate ladders and delegates to the old unbuilt custom JNI surface. The production backend must use the owner-selected GGUF path and its own metadata/template negotiation. A second concrete blocker is in `InferenceService.kt`: its `backend` field and `requireBackend()` are typed to `NanoAwareAarch64AsmBackend`, despite the generic `ModelBackend` contract already existing. The production service must move to a model-path/format-driven backend authority; adding a JNI library alone cannot enable model switching.

The app-owned Builder is the intended executor, not the disabled legacy OpenCode GitHub Actions workflow. `FridayApplication.onCreate` enqueues `ObjectiveExecutionWorker`, which schedules unique WorkManager reconciliation every 15 minutes with owner keep-alive enabled, otherwise every six hours, and requires a connected network. PR #721 adds regression tests for that cadence. WorkManager remains best-effort; no real 24/7 phone repair cycle has been observed.

See `FRIDAY_COVERAGE_LEDGER_2027-01-02.md` for current evidence, exact CI run IDs, artifacts, known gaps and the next execution order. PR #523 remains untouched while its Q8_0 accounting undercounts.
