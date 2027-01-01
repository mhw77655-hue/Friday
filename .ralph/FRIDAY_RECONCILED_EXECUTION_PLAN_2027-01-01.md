# Friday reconciled execution plan — 2027-01-01

**Status:** proposed integrated execution order on an audit branch. This is a consolidation of existing owner intent and current source evidence, not a replacement product vision or a new architecture. The sole authoritative delivery plan remains `.ralph/FRIDAY_DELIVERY_PLAN.md` on main until this proposal is reconciled into it.

**Canonical source:** main `db133f600ff80a4d539409d7423698fe7d66eaae`.
**Foundation and evidence map:** [FRIDAY_FOUNDATION_AND_PLAN_MAP_2027-01-01.md](./FRIDAY_FOUNDATION_AND_PLAN_MAP_2027-01-01.md).
**Known restriction:** PR #523 must not be merged while Q8_0 memory accounting under-counts.
**Non-negotiable:** no second brain, scheduler, memory authority, capability registry, ADB executor, or Builder queue. Extend the real production composition.

---

## 1. The product and the completion test

Friday is one continuing digital individual. Her identity, memory, relationship, learning, judgment, initiative and continuity belong to her—not to a particular LLM, provider, process, runtime, phone or network connection. Models, algorithms, tools, external AIs, devices and cloud runtimes are replaceable resources.

The human side must remain useful without network access. External models and services can extend machine-side engineering/research and capability acquisition, but must not become Friday's identity or silently replace the local human conversation brain.

Friday is complete only when a real owner interaction can be understood, answered and acted on through the production app; experience is durably retained and measurably changes later held-out behavior; supported actions are permissioned and independently verified; failures are contained/recovered; and an exact signed build can be installed, verified and rolled back. Source code, tests, a green CI run, a signed APK or a connected settings screen alone are not completion.

## 2. Authority and architecture rules

1. Owner's latest authenticated instruction and `.ralph/VISION.md` govern intent.
2. `.ralph/FRIDAY_DELIVERY_PLAN.md` is the single active roadmap. The seven objectives A–G are delivery accountability, not a fixed cognitive architecture.
3. `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` governs the order of the local-brain stages.
4. Current main source and exact revision CI establish implementation truth; physical acceptance establishes device truth.
5. Notion's Dec 6 engineering log and historical JARVIS/TVA material are research/decision evidence, not live product authorities.
6. Reuse the current production trunk: FridayEngine → TurnPathAssembly → CognitiveEngine/UnifiedProcessAlgorithm → ModelManager, memory/identity/continuity, CapabilityFabric, FailureSurface and ObjectiveExecutionLedgerStore.
7. GlobalNervousSystem is not a second production router. The active turn/process authority is UPA + CognitiveEngine + CapabilityFabric. Only integrate a facade if it delegates to that authority without duplicate routing.
8. OmniRoute is an optional subscription-backed machine-side engineering/research resource. The local process-isolated model remains the human conversation brain. Do not route ordinary turns to cloud inference or present HEURISTIC output as neural.
9. The tablet must become a normal Friday capability by registering an adapter into the existing CapabilityFabric, using the existing RemoteAdbRuntime/RemoteAdbBatchExecutor. The external command bridge is a second client, not the only way Friday can act.
10. Every candidate is isolated, exact-SHA-bound, regression-tested, independently verified and reversible. Owner approval remains mandatory for privileged, destructive, identity/signing, irreversible data and publication actions.

## 3. Current verified baseline

| Area | Current evidence | Honest status |
|---|---|---|
| Main source | SHA `db133f600ff80a4d539409d7423698fe7d66eaae` | Current source baseline |
| CI | Run `53004501454`; six JVM shards and disposable Android instrumentation passed | CI/emulator verified, not phone |
| Signed APK | Run `53006936830`; version `1.0.3261`, versionCode `4261`, SHA-256 `cf085520be6318f8b03ddb3fc4979f1617346e2094ced359e2b247e62cb2ab88` | Signed candidate, not installed/published |
| APK size | 225,256,203 bytes (~214.8 MiB) | Large; runtime bundle + libnode are ~86% of compressed APK |
| REA | Run `53008357317`, pinned REA 7.2.0 + JADX on exact signed APK | Static artifact inspection only |
| Local brain | Process-isolated AArch64 backend and model admission exist; resident worker requires an already verified local Qwen asset | First real neural response not physically proven |
| OmniRoute | Embedded runtime/provider exists and is kept separate from human ModelManager | Successful in-app provider request not verified |
| Memory | Graph/lexical retrieval, active-model point embeddings, consolidation and continuity mechanisms are wired | Durable longitudinal behavior/ablation not accepted |
| Voice | Supervised `:voice` process, offline Arabic/English ASR and TTS exist; VoiceOrganismHost reports generic synthesis/recognition/fallback/process-death failures to main FailureSurface | Complete physical Egyptian Arabic turn not accepted; provider/model-specific VoiceFailureController and VoiceModelManager reports still terminate in Log.w inside :voice |
| Tablet | QR/manual pairing UI and typed ADB executor exist; command bridge uses same runtime | Not registered as local conversational capability; physical actions not accepted |
| REA/Builder | Durable objective worker, candidate executor, GitHub PR/CI/sandbox and second-pass review exist | One complete real repair cycle not accepted; target adapters narrow |
| Immune/recovery | FailureSurface, RecoveryController, ImmuneSystem, CrashJournal exist in main app process | No independent immune process/recovery anchor |
| External bridge | Railway service offline; Friday MCP tools return 404/NOT_FOUND | Remote ChatGPT/Claude access blocked; local ADB may still work |
| Shizuku | Identity, diagnostics, Doze, launch and read-only package inventory | Canta-class uninstall/restore not implemented |
| Installed device | Last dated device snapshot is old; current phone bridge disconnected | Current installed version/device state not examined |

## 4. Execution order

The work is arranged by dependency and risk. Independent tracks may proceed in parallel; the stages below do not force unrelated work to wait.

### Gate 0 — Establish the physical baseline and release truth

**Purpose:** turn the signed candidate into an accepted phone baseline before treating any UI or source change as working.

1. Query the actual installed package identity, versionCode, signer, available storage, app data continuity and source revision from the physical phone.
2. Compare with the signed candidate. Use the BSDIFF40 delta only if installed versionCode and exact installed APK SHA match the metadata base. Otherwise use the full signed APK; never apply a patch to a merely similar version.
3. Stage, verify package ID, version, signer, metadata signature and APK SHA; install in place; record the resulting installed versionCode and post-install health.
4. Exercise first launch, local text turn, settings, crash/restart, update discovery and data continuity. Capture a privacy-filtered device report with no transcript, screen contents or secrets.
5. Keep publishing disabled. A production-signed candidate is enough for physical acceptance.

**Acceptance:** exact installed APK SHA/versionCode/signer recorded; app opens and survives restart; existing identity/data remains; a real text turn completes; no false neural/voice/tablet claims. If bridge is still offline, device state remains explicitly not examined.

**Current blocker:** the phone inspection tunnel is disconnected. No current device state can be inferred from the old 1.0.1590 report.

### Track A — Local neural brain, Stage 1 (highest brain priority)

**Purpose:** produce the first real local neural response without weakening resource safety.

1. Use the existing subscription-backed OmniRoute path (Termux temporarily or Friday's embedded runtime) as an engineering/research worker to help investigate, code, test and review. It is not the human conversation brain.
2. Rebase PR #542 onto current main as a new isolated candidate; do not merge it as-is. Preserve PR #523's no-merge restriction.
3. Regression-first converter work: fix and test Qwen3 Q8_0 ASMBIN header EOS/BOS ordering, Q8_0 row layout, tensor offsets, byte lengths and checksums against an independent real-model oracle. Add malformed/truncated/overflow and round-trip tests.
4. Wire conversion into the actual resident bootstrap/install path. It must install the verified ASMBIN in app-private storage, select that exact artifact, and prove the process-isolated backend consumes it—not the original GGUF by accident.
5. Provision the pinned Qwen3 0.6B asset only with owner authorization, exact SHA/size, resumable download/import and sufficient storage. No automatic multi-gigabyte downloads on metered network.
6. Preserve NAE admission, OS reserve, worker allowance, thermal and battery gates. No hard-coded override to make a model appear loadable.
7. On the physical phone, capture exact model ID, asset SHA, runtime/worker version, first-token latency, tokens/sec, peak RSS/PSS, MemAvailable before/after, thermal/battery state, load/unload, cancellation and restart recovery.

**Acceptance:** a real prompt returns a neural response from the pinned local model; model identity is independently verified; resource measurements remain inside the approved envelope; HEURISTIC is used only as a visibly degraded emergency fallback. No inference claim from compilation or unit tests.

### Track B — Cortex and memory (brain brief Stages 2–3)

**Depends on:** Stage 1 real neural response.

1. Prove every normal text turn enters the production CognitiveEngine/UPA path and wakes the correct local ModelManager tier.
2. Add/verify streaming, cancellation, multi-turn context, partial output failure handling and a truthful degraded result. Keep one local model authority.
3. Prove memory retrieval is injected on every turn, including text and voice. Current TurnPathAssembly replaces the safe unavailable placeholder with ActiveModelPointEmbeddingProvider backed by the already-loaded ModelManager; preserve lexical fallback when no model is warm.
4. Verify working, episodic and semantic memory boundaries, provenance, explicit correction precedence, contradiction handling, retention and restart continuity.
5. Prove that the same experience is not duplicated across the conversation store, graph memory, profile and objective ledger. Each store keeps its existing responsibility.
6. Exercise model unload/reload while memory is in use; no second embedding model may be loaded just for retrieval.

**Acceptance:** multi-turn and cross-session tests prove relevant memories are retrieved, explicit corrections win, data survives process death, and the exact local model is used. A stored transcript alone is not memory/learning.

### Track C — Voice-first presence and failure linkage (brain brief Stage 2, Objective B)

**Depends on:** local Cortex path; only fix proven voice blockers during Stage 1.

1. Keep the existing supervised :voice process and offline Moonshine V2 Arabic/English recognizer; do not add another voice stack.
2. Route final recognized utterances into the same CognitiveEngine/ModelManager path used by text. Preserve one turn, one memory authority and one output.
3. Physically validate Egyptian Arabic, English, code-switching, noisy room, interruption/barge-in, audio focus, permission denial, screen-off/Doze, thermal and long-session behavior.
4. Validate TTS output, pronunciation/vocabulary corrections, latency and cancellation. Distinguish system TTS fallback from the primary engine in telemetry.
5. Unify failure reporting across the existing :voice IPC boundary: VoiceOrganismHost already reports generic synthesis/recognition/fallback/process-death failures to the main FailureSurface; transport the richer VoiceFailureController/VoiceModelManager classifications (provider/model ID, operation, attempt, recoverability, bounded error code) through the host without double-reporting. Feed eligible repeated/systemic failures into the existing ObjectiveExecutionLedgerStore/REA child-task flow. Never upload audio/transcript by default.
6. Establish one content-free voice-turn lifecycle owned by the main process, with a turn ID propagated across capture, VAD, ASR, CognitiveEngine, TTS, interruption and completion. Reconcile the existing VoiceListenTrace, cognitive TurnTraceStore and VoiceTurnLifecycleRecorder; do not create a fourth competing recorder. The current recorder is only an in-memory utility in the inspected source, not an accepted production end-to-end trace.
6. Keep VoiceTurnLifecycle content-free and privacy-preserving.

**Acceptance:** a real microphone utterance is recognized, cognitively processed by the same local brain, spoken audibly, interrupted correctly, and recorded as one correlated content-free turn across processes. Provider/model failure taxonomy reaches FailureSurface and eligible REA tasks without duplicate generic reports. A WAV artifact or service-ready flag is not acceptance.

### Track D — Tablet control as a native Friday capability (parallel with Track A)

**Purpose:** make Friday herself able to control the paired Galaxy Tab A7, not merely expose settings or an external MCP endpoint.

1. Add a typed RemoteTabletCapability adapter to AndroidPlatformPorts.registerCapabilities and the existing CapabilityFabric. Reuse RemoteAdbRuntime, RemoteAdbConnectionManager and RemoteAdbBatchExecutor; no second ADB executor.
2. Keep pairing, persistent host identity, QR/manual enrollment, app-scope approval and revocation local and owner-only. Current QR UI is present; physical QR acceptance is still pending.
3. Preserve AOSP PAKE host authentication from PR #698: Friday's persistent enrolled host identity, private discovered host/current port restriction, correct adbd host certificate authentication. Do not restore a separate tablet server-certificate pin.
4. Route conversational/voice requests through the same decision/permission/capability path as other actions. Ambiguity or stale observations fail closed.
5. Execute bounded sequential tap, tap_label, type, type_focused, swipe, scroll and back actions. Keep password-field protection, HTTPS restrictions, approved foreground packages, fresh observations, per-step receipts and explicit postconditions.
6. Physically test pairing/reconnect, wrong host identity, app approval/revoke, Chrome navigation, tap, type, swipe, scroll, back, interruption and unknown outcome reconciliation.
7. Keep the cloud Live Control bridge as an optional client of the same contract. Do not make local tablet control depend on Railway. Under current zero-budget constraints, do not assume a replacement paid tunnel.

**Acceptance:** Friday's normal text/voice conversation can invoke a tablet action through CapabilityFabric, and the physical Tab A7 visibly changes state with a verified receipt. Pairing alone or external MCP source alone does not count.

### Track E — REA and Builder become a real repair loop (parallel with A–D)

1. Extend the current REA target descriptor/adapter registry beyond Android APK and Neomas website. Required target families: repository revision, installed APK/split APK, voice pipeline, model asset/runtime, tablet/browser and external dependency.
2. Connect voice/model failures to FailureSurface and durable REA child objectives. A log line is not a repair task.
3. Keep one ObjectiveExecutionLedgerStore and ObjectiveExecutionWorker. Do not add a second queue, scheduler or memory database.
4. For every candidate: exact SHA → isolated GitHub candidate branch → original CI → candidate-sandbox build/lint → instrumentation when risk requires → pinned REA when required → exact evidence packet → second-pass review → owner-gated promotion/rollback.
5. Complete one real failure-to-fix cycle, preferably a bounded voice/model defect, and retain before/after measurements plus regression test.
6. Keep CloudVmSandboxExecutor labelled stub; it is not the live GitHub Actions sandbox. SelfRepairLoop is not production-instantiated. Do not advertise either as active autonomous repair.
7. Keep OpenCode Builder hard-disabled. GitHub Actions is a build/test worker, not an AI inference service. Use only the authorized no-additional-payment OmniRoute/plan-seat pool for machine-side reasoning.

**Acceptance:** one real defect is detected from a production failure, REA produces evidence, a regression-first candidate is built, exact-SHA sandbox and independent review pass, and the approved change is delivered/rolled back based on measured outcome.

### Track F — Learning, predictive cognition and developmental continuity (brain brief Stages 4–7)

1. Preserve the already-wired ExpectationStateEngine + JsonFileExpectationStore + CognitiveEngine.observeTurn integration. It currently records successor predictions in TurnTrace; do not claim it already changes behavior.
2. Run held-out calibration and ablation. Only allow bounded behavior influence after prediction improves an outcome against a no-prediction baseline.
3. Finish the brain brief's routing stage using the existing UPA/CognitiveEngine/CapabilityFabric and the one ModelManager. Do not activate GlobalNervousSystem as a competing router.
4. Distinguish the existing lightweight periodic profile-memory promotion loop from true sleep consolidation. Implement any heavy consolidation only while charging, idle and resource-admitted, with durable checkpoints and provenance.
5. Demonstrate learning causally: experience → durable update → changed later held-out behavior; disable/ablate learning and show the change disappears; preserve correction authority and rollback.
6. Add per-turn telemetry for actual model/runtime/tier, retrieved memory IDs, capability execution, failure/degraded state, resource cost and latency. No false neural/learning labels.

**Acceptance:** held-out, ablation-backed behavior improvement across restarts, with no regression to identity, privacy or resource limits.

### Track G — Shizuku and Android capability acquisition

1. Complete the actual Android capability inventory: manifest, special access, Shizuku grants, ADB, package operations, background restrictions and runtime reachability.
2. Extend current read-only Shizuku inventory/diagnostics into reversible owner-approved package operations: exact package + user/profile + action + preflight + explicit approval + post-action readback + rollback.
3. Implement Canta-class uninstall/restore/disable/enable only after harmless read-only and reversible operations pass physical acceptance. No bulk removal, no guessing from package name and no APK-size-as-resource estimate.
4. Develop signed/provenanced capability packages and declarative workflows with resource/permission contracts and rollback. Do not load arbitrary DEX/JAR/native code or request broad permissions on first launch.

**Acceptance:** every operation is exact-target, explicitly authorized, independently read back, reversible where possible and recorded with an evidence receipt.

### Track H — Independent immune/recovery core and evolution

1. Keep current FailureSurface/RecoveryController/ImmuneSystem as the shared in-process authority. Do not duplicate them.
2. Design a minimal independent recovery anchor/process with separate durable state that can observe/recover when the main Friday process dies. It must obey Android lifecycle/force-stop rules; no impossible promise of silent resurrection after force-stop.
3. Add privacy-safe crash/ANR/native failure evidence, checkpoint integrity, repair budget, bounded retry, known-good restore, post-restart health and rollback.
4. Use the private virtual phone twin with synthetic/sanitized state capsules to test lifecycle, OEM, network, resource pressure and update failure. Never copy personal phone data, keystore, contacts or messages into CI.
5. Extend update-without-reinstall only through signed, content-addressed declarative/capability/workflow packages. Native code/manifest changes still require a signed APK update.
6. Prove the immune core can recover a broken main core without becoming a second assistant or granting itself new privileges.

**Acceptance:** injected main-process failure is detected by the independent anchor, evidence is preserved, an authorized recovery is applied, health is independently verified and rollback works. Force-stop/disable boundaries are reported truthfully.

### Track I — Collaboration, council and business capabilities

These are subordinate to the same Friday identity, capability and evidence architecture; they do not delay local brain, phone, voice or tablet acceptance.

1. Restore a reachable zero-cost, owner-approved ChatGPT/Claude ↔ Friday task/evidence transport. Current Railway service is offline. If no compliant free transport exists, keep this external round-trip explicitly blocked; local Friday must still function.
2. Use typed task requests, agent identity, scope, provenance, expiry, bounded result packets and owner approval. Never scrape consumer ChatGPT/Claude histories or impersonate agents.
3. Implement VisionQuest/multi-provider council only with real authenticated participants, attributed responses, supported API/plan entitlements, privacy approval and quota accounting. Mock personas do not count as participants.
4. Build the business track as Friday capabilities: research, client ledger, website artifact, preview, proposal/quotation, owner-approved publishing and consent-bound follow-up/payment-status tracking. No claim of sent/published/charged/paid without provider confirmation.
5. Keep Notion and other hosted knowledge bases from becoming a second source of truth. Friday's local memory/Obsidian boundary remains authoritative.

**Acceptance:** one real task crosses the authorized transport, each participant/result is attributable, and business actions are verified at the provider boundary.

### Track J — Package size, runtime delivery and CI hygiene (parallel efficiency track)

1. Keep OmniRoute optional for the core. Split the pinned 160.44 MB compressed runtime archive out of the base APK into a resumable, SHA-verified optional first-use component. Initially retain libnode in APK if dynamic loading from app-private storage is not proven.
2. Separately test whether libnode can be safely loaded from app-private storage; only split it after ABI, linker, signature and restart tests pass.
3. Measure base APK, optional runtime size, extraction size, first-start time, disk peak, memory peak and successful subscription request before/after. Do not claim a size gain before a rebuilt artifact is measured.
4. Keep the current BSDIFF40 updater. It already verifies exact base versionCode/SHA, patch SHA, reconstructed APK package/version/signer and falls back to full APK. Do not add a duplicate delta implementation.
5. Remove or hard-disable stale workflows: one-time identity migration with direct main write permission (trigger/script absent), screenshot/1463 extractors with deleted inputs, and path-filter the unrelated textbook OCR workflow.
6. Finish dependency/license/SBOM and third-party Action pin audit; preserve the signed update identity and backup/recovery evidence.

**Acceptance:** measured smaller base APK with optional runtime independently verified; no regression in core offline operation; signed update and exact-base delta tests pass; CI minutes and stale automation reduced.

## 5. Parallelization and dependency graph

- **Immediate parallel work:** Gate 0 physical baseline; Track A Qwen converter/model bootstrap; Track D tablet capability registration; Track E voice/model failure-to-REA wiring; Track J runtime-size experiment and workflow cleanup.
- **Hard dependency:** Track B Cortex requires Track A's first real local neural response.
- **Voice dependency:** Track C's full neural voice turn depends on Track B's local Cortex path; voice failure reporting can be wired earlier.
- **Learning dependency:** Track F behavior-changing learning depends on stable Cortex + memory (Track B) and a measurable outcome/ablation harness.
- **Self-repair dependency:** Track H's autonomous repair depends on Track E's verified repair loop and Track J's trusted update/rollback.
- **Risk ordering:** destructive Shizuku operations, dynamic capability loading, independent immune recovery and autonomous promotion come only after their read-only/typed/rollback contracts are verified.
- **Council/business:** Track I can proceed in design/contracts, but real external participants/actions remain gated by verified transport, entitlements and consent.

## 6. First execution queue

1. Keep main untouched while reconciling this proposal into the canonical plan and preserving the packaged plan/brief parity.
2. Rebase and reduce PR #542 to the smallest testable Qwen converter/bootstrap candidate; no merge until oracle parity, production artifact selection and memory accounting pass.
3. Add the missing RemoteTabletCapability registration into AndroidPlatformPorts and a production-composition test proving it is reachable from CognitiveEngine/CapabilityFabric; use the existing executor.
4. Route VoiceFailureController reports into the shared FailureSurface/ObjectiveExecutionLedgerStore; add a failing regression test first.
5. Complete one exact-SHA REA/Builder repair cycle using the current GitHub Actions sandbox.
6. Physically install/accept the signed candidate and verify local text/voice/tablet behavior as the device bridge becomes available. If the bridge remains offline, keep phone state not examined and do not claim acceptance.
7. Re-rank by measured results and continue through the tracks above.

## 7. Explicitly not accepted as done

- Current signed candidate is not installed or physically accepted.
- Local Qwen neural response is not verified.
- Embedded OmniRoute successful request is not verified.
- Voice complete physical turn is not accepted; generic host-level failure reports reach FailureSurface, but provider/model-specific VoiceFailureController and VoiceModelManager reports remain log-only.
- Tablet is not a local CapabilityFabric capability and has not been physically action-tested.
- Public Live Control relay is offline.
- REA target coverage is narrow; Builder has not completed a real repair cycle.
- Predictive state is wired for observation/trace but not accepted as behavior-changing learning.
- Heavy sleep consolidation/causal learning is not accepted.
- Shizuku Canta-class package management is not implemented.
- Independent immune recovery process is not implemented.
- Full update-without-reinstall evolution package path is not accepted.
- VisionQuest/council and business actions are not operationally verified.

## 8. Audit scope and limitations

Reviewed: all 23 current GitHub Actions workflow definitions; the current canonical plan, vision, owner words, brain brief and packaged mirrors; the current main plan/spec/vision candidates were inventoried, with detailed semantic reads of the controlling and high-impact documents recorded in the foundation map; the 98-path reconciliation inventory and its proposed programme/decision register; all 46 open PR titles/status and body excerpts; all 64 open issue titles/status and body excerpts, with full-body reads for relevant owner outcome/blocker issues; high-impact PR reviews/comments (#523, #542, #556, #561, #581, #583, #595, #596, #605, #646, #688, #690, #691, #698–#700); production source paths for the turn, model, memory, voice, tablet, REA, Builder, Shizuku, immune and update systems; Notion's only Friday engineering log; Railway/Supabase Friday service state; the exact signed APK and its upstream REA artifact; and the connected repository inventory. PR inventory (625 total; 46 open/579 closed): https://github.com/mhw77655-hue/Friday/blob/audit/plan-consolidation-2027-01-01/.ralph/FRIDAY_PULL_REQUEST_INVENTORY_2027-01-01.md. Issue inventory (76 total; 64 open/12 closed): https://github.com/mhw77655-hue/Friday/blob/audit/plan-consolidation-2027-01-01/.ralph/FRIDAY_ISSUE_INVENTORY_2027-01-01.md.

Not exhaustive: all 579 closed PR diffs/reviews/comments; all 12 closed issue timelines; all 707 branch diffs/history; all 12,712 artifact contents (only the exact signed release and REA artifact were downloaded); every source/test file; full SBOM/license/security audit; every historical JARVIS vault line; and sensitive device dumps/logs/.env files (deliberately not opened). Personal Gmail/Calendar and unrelated connectors were not searched because they are not evidenced Friday sources. No physical phone/tablet state was available because the bridge was disconnected.

This plan must be updated when new owner instruction, live source, CI evidence or physical-device evidence changes a decision. Never promote a historical report to current status without rechecking.
