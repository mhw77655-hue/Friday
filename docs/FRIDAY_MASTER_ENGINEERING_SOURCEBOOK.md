# Friday Master Engineering Sourcebook

**Status: FIRST-PASS INDEX — NOT YET COMPLETE OR AUTHORITATIVE AS A RECONCILED ROADMAP**

- Snapshot date: 2027-01-01
- Repository: https://github.com/mhw77655-hue/Friday
- Source branch: main
- Source commit: db133f600ff80a4d539409d7423698fe7d66eaae
- Audit branch: audit/friday-sourcebook-20270101
- Markdown source candidates indexed: **64**
- Connected Notion engineering record: **1,768 lines**, exact last-edited metadata 2026-12-05T23:19:08.971Z; fully read in seven chunks on 2027-01-01.

This is the single working index and integration surface for Friday's plans. It does not replace original source documents: paths and blob SHAs are retained so every requirement and idea remains traceable. This first pass is not represented as a complete reading. The autonomous engineering task must continue reading every source in full, add missing content and conflict analysis here, and report exact sources still not examined. Do not finalize or reorder the delivery roadmap until that reading is complete.

## 1. Authority and evidence rules

1. **Current owner decisions and canonical delivery authority:** .ralph/FRIDAY_DELIVERY_PLAN.md, .ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md, .ralph/VISION.md, plus later explicit owner decisions in current repository history.
2. **Current architecture contracts:** current docs/architecture specifications and docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md. These describe intended/current boundaries, but source and tests must confirm implementation.
3. **Connected decision rationale:** the Notion engineering record below. It is valuable context, not current implementation truth; it is older than current mainline.
4. **Historical/donor research:** JARVIS, TVA and older milestone/research material. Preserve algorithms and ideas, but do not silently import obsolete device assumptions or let donor architecture override Friday.
5. **Implementation evidence:** live source, tests, CI jobs, artifacts, signed APKs, runtime logs and physical-device observations. A plan is not implementation; a passing unit test is not production reachability; emulator success is not physical acceptance.
6. **Conflict handling:** preserve both original requirement and later decision; record which one supersedes the other, why, source commit, residual risk and acceptance evidence. Never delete an idea merely because it is inconvenient.

## 2. What Friday is meant to become

Friday is one persistent, individually developing assistant whose identity, memory, local neural brain, capabilities, execution authority and recovery remain under Friday's control. External models and tools are replaceable resources, not competing brains. The system must work on-device under zero paid-service constraints, adapt to real resource limits, and safely execute owner-authorized tasks across the phone and paired devices.

The Vision explicitly rejects a mandatory fixed cognitive pipeline, permanent semantic owner or closed cognitive taxonomy. Any flow sketch is an illustrative task trace, not a design law. The open exchange surfaces are Need, Affordance, Resource field, Outcome, and Continuity/protected floor. The Unified Process Algorithm coordinates concurrent work, resource use and evidence; it must not become a hidden semantic authority. Each task composes whichever mechanisms are useful now, and the chooser itself remains replaceable and evidence-driven.

Builder, tablet control, OmniRoute, voice, REA, resource management and learning must reuse Friday's existing authorities. They must not create a second scheduler, model authority, memory store, ADB manager or execution router.

## 3. Recovered technical ideas and algorithms

This is the first extracted technical index. The full reading must expand each item with original section, equations/parameters, dependencies, current source implementation, tests, benchmark and decision.

### 3.1 Local neural inference and model efficiency

- GGUF/GGML quantization families (including Q4_K_M and Q8_0), block-wise matrix operations, KV cache and cache accounting.
- CPU inference baseline; optional Vulkan/GPU compute only after device/driver/thermal benchmarking.
- Flash attention, memory mapping, madvise, cache reuse and bounded context.
- Model load/unload lifecycle, cold/warm startup, first-token latency, streaming throughput, cancellation latency and peak/steady-state PSS.
- Adaptive inference classes: MICRO/NORMAL/COMPLEX/SYSTEM with distinct context and token budgets.
- Keep one ModelManager and one local inference authority; external routes must not silently become the human conversation brain.

### 3.2 Voice perception and response

- Silero VAD (LSTM/ONNX) versus WebRTC/Vosk alternatives; adaptive noise floor and speech/silence thresholds.
- STT arbitration between Vosk, Sherpa streaming Zipformer/Paraformer/Whisper and Android platform recognition, selected by confidence, latency, language and resource state.
- Wake-word/command separation, recognizer escalation and bounded fallback.
- Piper local TTS plus Android system TTS fallback; sentence-level streaming, pre-synthesis, voice cache and immediate interruption.
- Predictive prewarming: VAD speech-end warms inference; generation warms TTS; presence can warm STT, all under explicit resource budgets.
- Voice waveform smoothing and state continuity: amplitude/frequency bands drive the reactor's visual language, silence is not end-of-turn, and multi-device identity is shared.

### 3.3 Memory, context and continuity

- Hybrid retrieval using semantic similarity, lexical matching, recency and importance; candidate filtering and top-K ranking.
- Context construction: identity/system law and current request always included; relevant memory selected under a token budget; sliding windows and summarization for older context.
- Memory promotion tiers (ignore, short-term, session, durable) with importance, novelty, duplicate suppression, decay and retention.
- Consolidation/replay during idle or sleep; preserve provenance and distinguish facts, hypotheses and preferences.
- Memory retrieval precision, latency, store/persist cost and promotion quality must be measured, not assumed.
- Continuity replay and durable individuality require evidence that learned changes persist and affect held-out future behavior.

### 3.4 Resource governor and adaptive execution

- Explicit global and per-capability RAM/CPU budgets; reserve emergency memory.
- Admission control using measured RAM, CPU, battery and thermal state.
- Resource states with graceful degradation, reduced concurrency, model unload, lower context/output budgets and delayed optional work.
- Predictive prewarming and lazy loading; prevent competing subsystems from loading duplicate models.
- Historical JARVIS resource numbers target an 8 GB device and are not universal constants; derive current budgets from the actual phone/tablet at runtime.
- Benchmark cold/warm startup, foreground/background transitions, low battery, thermal throttling, memory pressure and recovery.

### 3.5 Developmental learning and adaptive intelligence

- Prediction and expectation models; compare prediction with observed outcomes.
- Plasticity and experience-driven model/strategy changes, with immutable safety/identity constraints.
- Credit assignment and causal attribution; use mechanism-off, replay-blocked and held-out controls to distinguish real learning from memorization.
- Replay and consolidation, cross-domain transfer, learned preferences and strategy selection.
- Durable changes must be traceable, reversible, evaluated on held-out tasks and never allowed to weaken permission/security policy.

### 3.6 Builder, REA and engineering execution

- One durable objective/task ledger, idempotent steps, resumable failures and exact evidence.
- The Android ObjectiveExecutionWorker is scheduled through WorkManager every 6 hours, not continuously. It requires a verified canonical plan, network constraints, GitHub authorization for repository actions and a model resource. Live source shows ObjectiveBuilderCandidateExecutor is cloud-only; PR #703 disables external model providers under the current zero-vendor-account/on-device-only policy. Until a local ModelManager adapter is integrated and accepted, the worker cannot perform model-backed engineering and tasks remain queued/resumable. This is not a continuous 24/7 daemon and its live readiness/physical operation are NOT VERIFIED.
- Discover → diagnose → design → failing test → implement → test → repair → verify → integrate.
- Candidate generation, sandbox isolation, resource-limited execution, CI evidence, artifact provenance and safe rollback.
- Distinguish active GitHub Actions sandbox from stubs (including CloudVmSandboxExecutor); never label a stub production-ready.
- Expand REA coverage beyond APK/website targets to model, voice, tablet, memory and repository targets only when each has a safe backend and acceptance tests.
- Current policy forbids vendor model accounts and hosted inference. A local ModelManager adapter, using the existing single model authority and ResourceGovernor, is required; no subscription or paid API fallback is permitted.

### 3.7 Tablet and multi-device control

- Manual six-digit and QR PAKE pairing, persistent Friday client-key enrollment, private endpoint/port restriction and owner-controlled revocation.
- Reuse one phone-owned ADB manager and typed batch executor; reject arbitrary shell, stale UI trees, unapproved apps, password fields and high-impact actions without explicit approval.
- Fresh UI hierarchy, action receipts, per-step postconditions, stop-on-first-failure and recovery from unknown outcomes.
- Current AOSP limitation, verified from live main source and docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md: adbd authenticates Friday's persistent client key after PAKE, but Friday's host accepts the adbd server certificate without verifying tablet server identity. The pairing and reconnect callbacks in RemoteAdbConnectionManager ignore publicKeyDer and enforce only PAKE-discovered private host/current port. This is not mutual TLS and not server-certificate pinning. RemoteAdbHostIdentityPolicy.kt contains a stale comment claiming the server certificate is separately pinned; AndroidRemoteAdbCertificatePinStore is legacy and is only cleared during forget; RemoteAdbConnectionStatus.certificatePinned remains false. Correct misleading comments before acceptance. Keep the trusted-LAN and owner-pairing boundary explicit; a stronger server-authenticated transport requires a verified protocol change.
- PR #701 exposes status/packages/typed batches to CapabilityFabric but deliberately does not export screenshot bytes. Screenshot export remains a separate privacy-gated objective.
- Physical Tab A7 pairing, reconnect and real action acceptance are not yet verified.

### 3.8 OmniRoute and local-only model routing

- The embedded Friday-owned OmniRoute runtime is on-device, runs in a dedicated Android `:omniroute` process using pinned Node Mobile, extracts its server bundle into Friday-private storage and binds its API/dashboard/WebSocket endpoints to loopback. It must not depend on Railway, Termux, Docker, a VPS or a remote OmniRoute URL.
- Historical PR #472 evidence showed emulator runtime startup/health, local management login, anonymous inference rejection, restricted key creation/revocation and migration away from the retired remote gateway. This did not prove physical-device startup or successful inference. The historical 3.8.55/3.8.56 runtime bundle and APK sizes are not current measurements.
- The old Friday adapter targets `auto/subscription` and therefore requires external subscription providers. Current project policy forbids vendor model accounts and hosted inference. PR #703 was merged to main as 448ad1a1552ffcd5cc7f4ed03a33f5291f225864; external providers are now blocked from production Builder/research composition and provider sign-in UI is removed. PR #702 adds fail-closed guidance for the now-empty external pool. Do not sign in to a vendor provider.
- The local ModelManager is Friday's only model authority. No ModelManager-to-OmniRoute local provider adapter exists yet. The runtime may be retained as a thin local router/proxy only if it can delegate to ModelManager over an authenticated loopback contract without creating another brain or duplicate lifecycle authority. If it adds no measured value, prefer direct ModelManager integration and document the decision.
- Until that adapter exists, Friday's embedded runtime may be health-checked locally but cannot serve Builder/research inference under the current policy. Builder tasks must remain blocked/resumable, not silently use external providers.
- Historical packaging measurements: a universal debug APK from CI run 53064759460 was 299,587,921 bytes and contained a 160,457,812-byte OmniRoute runtime ZIP plus Node native libraries for arm64-v8a and x86_64. A Dec 13 signed candidate was reported at 475,320,595 bytes. These are different historical artifacts; neither is the current release size. Re-measure exact current signed APK, asset, ABI and extracted storage before optimizing.

### 3.9 Identity, interface and visual continuity

- One identity across devices; shared state rather than independent characters.
- Canonical state machine and explicit handoff transitions.
- Reactor visuals respond to smoothed audio and cognitive state, never a second competing waveform metaphor.
- Startup profiles, frame-time/jank and idle battery impact must be measured on physical hardware.

## 4. Current live source anchors (initial)

| Concern | Source anchor | Current evidence/status |
|---|---|---|
| Production turn assembly | mobile/app/src/main/java/ai/friday/assistant/FridayEngine.kt, onefriday/TurnPathAssembly.kt | FridayEngine constructs production turn assembly; one ModelManager/ResourceGovernor; cloud router deliberately not adapted into human conversation ModelManager. |
| Local neural model | onefriday/AndroidPlatformPorts.kt, model/ModelManager | Local model authority exists; real resident Qwen response on the owner's phone not examined in this run. |
| Tablet transport | remoteadb/RemoteAdbConnectionManager.kt, RemoteAdbKadbTransport.kt | PAKE/client-key + private endpoint restriction; no tablet server-cert pin. Physical test pending. |
| Tablet capability | PR #701, RemoteTabletCapability.kt, AndroidPlatformPorts.kt | Draft PR; CI running; source-level registration present. |
| OmniRoute runtime | runtime/OmniRouteRuntimeService.kt, runtime/OmniRouteNodeRuntime.kt | Emulator instrumentation passed 1 test / 19.994s; no real provider connected. |
| Friday OmniRoute route | cloud/OmniRouteCloudProvider.kt, cloud/BuilderCloudProviderPolicy.kt, onefriday/TurnPathAssembly.kt | Subscription-only Builder route and machine-side cloud router exist; real external inference pending owner provider setup. |
| OmniRoute UI | ui/screens/SettingsScreen.kt, ui/components/OmniRouteEmbeddedBrowser.kt | In-app install/start, local management login, embedded provider setup, test and disconnect flows exist in source; physical UI not verified. |
| CI/runtime pack | scripts/prepare_omniroute_android.sh, .github/workflows/release.yml | Runtime preparation succeeds; package size is a major optimization candidate. |

## 5. Conflicts and decisions that must remain visible

1. **Tablet server pinning:** older plans required pinning the tablet server certificate. Mainline correction commit db133f600ff80a4d539409d7423698fe7d66eaae documents that AOSP adbd does not provide host-side server identity authentication. Current PAKE client-key enrollment plus private endpoint restriction supersedes the old pin claim; residual LAN MITM risk remains.
2. **Screenshots:** underlying ADB transport can capture bounded screenshots, but PR #701 does not export screenshot bytes through CapabilityFabric. This is deferred, not complete.
3. **OmniRoute vs Friday brain:** OmniRoute is not the local brain. It is an embedded, governed external route for Builder/machine-side work; ModelManager remains the local human-conversation inference authority.
4. **OmniRoute provider pool:** runtime health and key lifecycle are verified in emulator, but provider pool is empty. A 404 no-executable-targets result is expected fail-closed behavior, not successful inference.
5. **Resource model:** old JARVIS numbers are a historical 8 GB baseline; all budgets must be measured on the target device.
6. **Builder readiness:** source architecture and JVM tests do not prove a complete real repair cycle; stubs and unreachable code must remain marked incomplete.
7. **APK size:** a debug universal artifact is not comparable to an arm64 release APK. Measure exact signed release size and installed footprint before recommending package changes.

## 6. Connected Notion decision record

**Title:** Friday — Complete Engineering Conversation Log and Oracle-First Architecture  
**URL:** https://app.notion.com/p/429133f3c0b581a2b50cffbc6757b425  
**Recorded size:** 1,768 lines (full record must be fetched/read in chunks).  
**Last edited:** 2026-12-05T23:19:08.971Z (exact Notion metadata).

Initial extracted direction: oracle-first engineering, preserve Friday's local identity and model authority, use external intelligence as a replaceable resource, and keep execution, permissions, memory and continuity inside Friday. This is not a complete extraction; the autonomous sourcebook task must read the entire record and link each owner decision to the corresponding GitHub source.

## 6A. Full Notion decision-log extraction — read end-to-end on 2027-01-01

**Source:** Friday — Complete Engineering Conversation Log and Oracle-First Architecture  
**Notion page ID:** 429133f3c0b581a2b50cffbc6757b425  
**Verified URL:** https://app.notion.com/p/429133f3c0b581a2b50cffbc6757b425  
**Last edited:** 2026-12-05T23:19:08.971Z  
**Fetched text:** 186,952 characters; the complete record was read in seven consecutive chunks. The page is a historical decision log, not current implementation truth.

### A. User-originated mechanisms worth preserving

1. **Yade MCP / conversational simulation bridge:** stable, typed, self-describing action surfaces rather than one MCP tool per capability; manifests, schemas, self-tests and capability IDs.
2. **Mobile Agent Testers:** multiple device/persona configurations, real installed-app exploration, screenshots/action traces/reproducible failures; physical phone remains final arbiter.
3. **Openworker / AI co-worker:** durable work queue, checkpoints, connector abstraction, work continuing between interactive sessions, explicit authorization.
4. **Multi-cursor visual construction / live surgery:** operate the real Android UI through semantic/accessibility actions and visual evidence, not source-only assumptions.
5. **Engineering skill that proves work:** falsifiable hypotheses, real execution, preserved failures and independent verification.
6. **CLI-Anything:** inspect interfaces and generate typed adapters; keep the external tool surface small while device capabilities grow. Activation requires schema validation, security review, self-tests and runtime registration.

### B. Oracle-first engineering decision

Correctness belongs to an independent judge, not the engineer proposing a patch.

- Every objective is a signed contract: probe hash, scope, resource/execution budget, maximum risk, required capabilities, known-bad and known-good references.
- Probe admission requires RED on known-bad and GREEN on known-good, repeatability, non-vacuity and immutability during the attempt.
- The proposer cannot modify the probe, verifier or judge. A weakened implementation must still be detected by an adversarial probe.
- The independent judge produces signed verdict/evidence; consequential promotion remains a human approval.
- A missing capability discovered by a failed probe should become a capability-development objective.
- Executors remain necessary but are interchangeable and untrusted for correctness. Oracle-first does not remove scheduling, leases, resource arbitration, checkpointing, cancellation or failure recovery.
- For new features without a historical good build, use an independently specified reference or controlled fixture.

### C. Stable external capability contract

The proposed MCP surface has three fixed tools:

- **Describe:** manifest, schemas, versions, permissions, self-test vectors and manifest hash.
- **Invoke:** capability ID plus typed args, idempotency key and manifest hash.
- **Observe:** event/result stream by cursor.

New abilities become manifest entries, not new MCP tools. Required contract properties include versioning, integrity hash, typed schemas, explicit permission/risk scopes, idempotency/replay protection, persistent result retrieval, revocation, self-tests, compatibility metadata and audit trail. The phone authorizes; remote peers propose. Hardware-backed signing/attestation must be probed, never assumed.

### D. Deterministic Android operator and testing substrate

- Semantic operations: UI snapshot, bounded UI action and screenshot; each action declares selector, allowed scope, expected postcondition, timeout/budget and idempotency key.
- Observe → plan → bounded act → verify actual state → record before/after evidence. Default scope is Friday's own package; cross-app control needs explicit local authorization.
- Use the existing Accessibility service as the likely foundation; verify screenshot API/ROM support.
- Deterministic probes should be the correctness substrate. LLMs may handle unknown screens or author candidate probes but cannot modify a probe during certification.
- Build a normalized screen graph from UI-tree hashes; compare across builds; use emulator matrices plus physical-device acceptance.
- Record seed, action list, tree/screenshot hashes, logs and per-step memory. Use delta-debugging to minimize failures, repeat probes k times to measure flakiness, run N-1 against N, normalize volatile fields and replay device traces through fake backends in JVM tests.
- Agent fleets are exploratory workers over the same contract, not the correctness oracle.

### E. Stable/candidate A/B application slots

- Stable slot remains the live app and independent controller/judge; Candidate is installed and tested under a separate package ID.
- Candidate receives no side effects during shadow mode; only stable logic may act. Promote only after immutable probes and one human approval; otherwise discard Candidate.
- Verify class/asset digests, package-specific manifest differences, shared-state migration, Shizuku authorization for both packages, Accessibility activation, bridge continuity and signing boundaries.
- Two package IDs provide operational separation, not complete security isolation. Shared signing keys may share signature permissions; judge secrets and promotion authority must remain outside candidate write scope.
- Do not promise zero interruption before measurement.

### F. Hot update and bounded Procedure model

Three tiers:
1. Signed data/config updates for prompts, routing weights, thresholds, persona, capability settings and Procedures; validate, stage, activate and roll back.
2. Bounded declarative Procedures: no unbounded loops/recursion, explicit step/time/memory/input limits, no ambient filesystem/network I/O, all effects through declared capabilities, explicit cancellation/recovery. Risk is the maximum risk of reachable capabilities only if effects/budgets are declared.
3. Native code, manifest or permission changes remain signed APK updates.

DEX plugins were explicitly deprioritized: signing is not sandboxing, and dynamically loaded code inherits host app permissions. Shadow mode computes candidate output but stable logic alone may cause side effects.

### G. Durable executor, night shift and event ledger

- SQLite durable objective/task ledger, WorkManager, leases, heartbeats, checkpoints, idempotency, capability-tagged workers, declared read/write/effect dependencies, independent verifier and resource governor.
- Night shift should run short checkpointed deterministic jobs while idle/charging/thermally safe; remote intelligence can be queued asynchronously. WorkManager is persistent scheduling, not an unlimited daemon.
- One append-only event ledger: monotonic sequence, canonical serialization, previous-entry hash, actor/device signatures, externally anchored checkpoints, replayable state fold and independent integrity verifier.
- Events include observations, actions, probe admission, objective creation, leases/checkpoints, patch/build/install metadata, judge verdicts, approvals/promotions, rollback, capability activation/revocation, crashes and recovery.
- Hash chains are tamper-evident, not automatically tamper-proof; keys and checkpoints need independent protection.
- Interchangeable transports include MCP, outbound GitHub mailbox polling and device-local transport. Mailbox commands still require authentication, authorization, replay protection and conflict handling.

### H. Historical repair benchmark and golden engineering loop

Use Friday's own release/commit history as a private SWE-bench: pair buggy builds with known fixes; engineer receives symptom/scope but not fix; immutable probe checks candidate; regression suite follows; score pass@1/pass@k, defect class, repair time and resource use. Keep source/commit/APK mapping and do not rely on expiring Actions artifacts.

Golden loop spans multiple defect classes (regression, UI/layout, update/resume, lifecycle/process death, voice, capability/bridge, persistence/recovery): install known-bad, admit RED/GREEN probe, bounded repair, build/install candidate, independent judge, regression, signed evidence pack, human promotion and rollback. One planted bug (n=1) is only a drill, not a benchmark.

The tablet was proposed as an out-of-band recovery host/judge/probe store. Its independence, pairing persistence, battery/network availability and threat model must be tested.

### I. Owner's human/network boundary

The owner explicitly corrected that network exists to expand the machine/engineering side; human Friday must remain the same continuing individual with ordinary conversation, identity, memory, experience, learning, initiative, goals and continuity fully available with the network removed. Remote research, repositories, CI and external tools may pause/queue; human Friday must not become a reduced mode or depend on cloud inference/synchronization.

Acceptance is an airplane-mode test with network left disabled. This direction aligns with keeping ModelManager/local state as human authority and treating remote services as optional machine-side resources.

### J. Friday is one entity, not a separate HumanCore or feature collection

Friday herself is the entity and entire integrated core. Identity, values, temperament, autobiographical history, self-model, memory, cognition, metacognition, HCEA, perception, communication, agency, learning, adaptive computation and self-maintenance are coordinated organs of one persistent individual, not independent personas or parallel minds. Voice/visual workflows remain separate workstreams and must not be used as evidence that the entity is complete.

HCEA includes uncertain emotion perception, appraisal, bounded artificial affective state (not a claim of felt emotion), cognitive empathy, regulation, theory of mind, social pragmatics, relationship memory, trust calibration and an experience-shaped but bounded personality. The record explicitly rejects claims of subjective consciousness or human-equivalent feelings.

Nano Algorithm Environments (NAE) are problem-specific candidate environments for resource/strategy reconfiguration, benchmarking and evidence-based promotion/rejection. The current NAE host adaptation is resource/workload adaptation; the mutant sandbox executes restricted pure Synth programs and is not an OS security sandbox. Do not execute arbitrary generated source as trusted code or promote on simulated evidence.

### K. Historical inference foundation and adaptive-resource techniques

The owner selected two donor sources in the 2026-12-02 record:
- alesha-pro/llm.asm: x86-64 NASM kernels, SIMD and memory movement; not directly portable to Android ARM64.
- Niko1221/Strata: sparse/MoE model execution, expert paging/caching, GPU/RAM/SSD placement, KV-cache strategies, prefetch and CPU/GPU distribution.

The record's proposed algorithms include hierarchical VRAM/RAM/NVMe/archive tiers; mmap/demand paging/OS page cache; hot/warm/cold expert residency; access frequency/recency/predicted reuse/reload cost; adaptive cache/eviction and asynchronous prefetch; top-k MoE routing and expert locality; KV cache INT8/INT4, Hadamard-assisted and hybrid K8V4 quantization; streaming/eviction/prefix caching; speculative decoding and prompt lookup where supported; BitNet-style 1.58-bit/ternary models only on compatible architectures; SIMD/assembly only when measured faster; hardware/OS/thermal calibration; continual learning with replay, held-out evaluation, forgetting detection, versioning and rollback; and small-model training experiments such as MiniMind.

The record also identifies Strata provenance risk: its checkout contains a vendored MIT ggml subset for oracle tests/optional fallback and separate utilities may use external inference sources. The owner said not to use the legacy inference route and to use exactly the selected raw-material projects. Any prohibition covering code lineage, not just runtime usage, must be resolved before integrating Strata unchanged.

### L. Unified priority order in the Notion record

The historical dependency order is:
0. protect baseline and prove current changes;
1. establish computational body and secure app/core connection;
2. unify executive/entity-state contract;
3. persistent identity and memory;
4. cognition/metacognition;
5. HCEA/social intelligence;
6. dependable agency;
7. learning/consolidation/development;
8. multimodal perception/presence;
9. self-maintenance/recovery/governance;
10. operational release and acceptance.

The record's 2026-12-31 target is explicitly an aggressive integrated-prototype target, not a guarantee of human-level AGI, subjective consciousness or human equivalence.

### M. Historical implementation evidence in the Notion record (must be reconciled against current main)

The record contains a sequence of historical changes and CI claims, not current proof:

- Local Moonshine v2 Arabic/English ASR, isolated :voice process, private PCM16/WAV handoff, explicit offline Android recognizer fallback; initial path waited for completed utterances, 10-second cap, no partial hypotheses, RMS endpointing.
- Silero VAD v5 int8 integration for 512-sample/16 kHz frames, with RMS fallback; still completed-segment handoff rather than streaming ASR.
- Streamed TTS connected from ModelManager deltas to VoiceOutputPath, with sentence/clause segmentation, cancellation and barge-in; backend streaming alone had initially not reached the production TurnPathAssembly path, later corrected.
- Sherpa TTS cached native-instance resource lease fix; local ASR added to Galaxy Memory capability index and then live CapabilityRegistryHolder.
- Acoustic feature extraction (RMS/peak, pause fraction, voiced-frame fraction, median pitch/spread) passed through PlatformPorts into DIRECT_REPLY with unverified speaker attribution; pitch estimator initially failed on a 180 Hz synthetic tone, then corrected to YIN.
- User emotion appraisal and HCEA were added, but a later audit distinguished user-state inference from Friday's own event-driven affective state.
- Durable LocalTurnJournal initially used DiscardOldestPolicy and returned before persistence; PR #337 fixed explicit queue rejection, fsync acknowledgement, schema version/stable event IDs and compaction. Typed multimodal experience stream remained a separate task.
- Deferred-memory reassessment, experience ID uniqueness, social deviation bounds, voice metric rolling window, long-utterance capture, relationship preference content, inference diagnostics, verified model bundle vault, adaptive benchmark harness, bundle activation, Live Truth inspection schema and signed-candidate automation were implemented across historical PRs #338–#350. Their current-main status must be checked from live GitHub, not assumed from this 2026-12-06 log.
- Historical exact-main CI runs often passed six JVM shards, source audit, debug APK and disposable emulator instrumentation. These are historical evidence and do not prove current main or physical handset acceptance.
- Historical physical handset bridge reported stale source revision 313c6a..., malformed v2 snapshot and full command queue; the later 2027-01-01 live bridge/Railway state is different and must supersede this snapshot.

## 6B. Conflicts between the historical Notion direction and current 2027-01-01 constraints

These conflicts must remain explicit; do not silently choose an architecture while the complete GitHub corpus is still being read.

1. **Cloud Strata host versus current on-device/zero-budget constraint.** The Dec 2 Notion plan proposes a persistent cloud VM/GPU/NVMe inference host. The current project directive requires open-source, on-device operation and no paid/vendor cloud APIs. Treat the cloud-host proposal as superseded unless the owner explicitly changes the current constraint. Reassess Strata only as an on-device/local resource or as a non-runtime donor.
2. **Vendor subscription accounts versus no vendor accounts/cloud APIs.** The current Friday source routes Builder/research through ChatGPT Plan OAuth and OmniRoute auto/subscription providers. The current project directive forbids vendor accounts and cloud APIs. Do not connect ChatGPT/Claude or another subscription provider under the current constraint. The embedded OmniRoute runtime can remain an on-device open-source router, but its current subscription-only inference route is not admissible until redesigned for an allowed local provider or the owner explicitly changes the constraint.
3. **Human Friday offline boundary.** The Notion owner correction says human Friday must work fully offline. This aligns with the current local ModelManager as human-conversation authority. The external CloudModelRouter must not become a dependency of ordinary human interaction.
4. **24/7 versus periodic execution.** Notion correctly rejects treating WorkManager as an unlimited daemon. Current ObjectiveExecutionWorker is scheduled every six hours, subject to Android constraints, and is not continuous 24/7. Live readiness is not physically verified.
5. **Tablet TLS pinning versus AOSP reality.** Older tablet plans required server certificate pinning; current mainline correction documents PAKE-enrolled Friday client-key authentication plus private host/port restriction, without tablet server-certificate authentication.
6. **Screenshot export.** The historical Android operator proposal includes screenshot evidence. PR #701 deliberately withholds screenshot bytes from CapabilityFabric; screenshot export remains deferred pending privacy/consent design.
7. **Strata provenance.** The Notion record flags vendored ggml lineage in Strata. Current owner prohibition on vendor dependencies and the selected raw-material policy must be reconciled before any integration.
8. **Human-level claims.** The Notion record explicitly rejects guaranteed consciousness/human equivalence; retain that boundary.

## 6C. Critical Builder contradiction discovered in live source (2027-01-01)

The source currently contains conflicting statements about whether Builder is local or cloud-backed:

- `ModelManager.generateOnTier` has a comment saying it is the offline path used by Friday's own planner/Builder and that it calls the process-isolated ModelBackend.
- The actual `ObjectiveBuilderCandidateExecutor` is explicitly **cloud-first**. It accepts a `CloudResourceRouter`, requires a configured cloud resource and a verified public repository, and states that local conversational models are never a Builder dependency or fallback.
- `ObjectiveExecutionWorker` dispatches a parent task only when `FridayEngine.builderCloudModelRouter.resourceIds()` is non-empty. Otherwise the durable parent remains queued. Child execution and post-CI review also require the cloud router.
- The Builder runs on a WorkManager periodic schedule (six hours), subject to Android scheduling/network constraints. This is not a continuous daemon.
- PR #703's local-only provider policy deliberately makes the production external provider list empty, so the current cloud-only Builder will remain queued and cannot perform model-backed engineering until a local Builder adapter exists.

**This is the real 24/7-system blocker.** The app has a durable periodic worker and task ledger, but not an operational autonomous engineering system under the current zero-vendor-account policy. Do not describe it as active or 24/7 merely because WorkManager enqueues it.

A compliant next implementation must adapt the existing ModelManager as the Builder resource (not create another brain): check a selected local model, acquire/wake the appropriate tier through ModelManager/ResourceGovernor, generate through the process-isolated backend, and return typed success/failure to the existing CloudResourceRouter/Builder contract or replace that misleading abstraction with a local resource interface. It must preserve public/private repository privacy gates, bounded candidate output, immutable acceptance probes, CI/sandbox verification, resumable blocked tasks and human-only promotion. The local model must first produce a real resident response and pass held-out quality/resource tests; source-level adapter wiring alone is not acceptance.

## 6D. Canonical delivery plan — size and reading coverage

**Live source:** `.ralph/FRIDAY_DELIVERY_PLAN.md`  
**Revision:** 2026-12-28; marked the sole active delivery plan.  
**Blob SHA:** `d2a776801e96811100d18510cefb36a7c671b5a7`  
**Size at this fetch:** 831,554 characters, 5,820 lines, 564 Markdown headings.

This plan is far larger than a normal roadmap because it includes the controlling vision, objective programme, cross-objective contracts, chronological delivery log, historical CI/device evidence and later owner corrections. Do not treat every historical status as current. Later owner corrections and the latest live repository/device evidence supersede earlier checkpoints.

### Canonical-plan sections read in full during this pass

- 48.25.36–48.25.40: AntiGem cognition history, OmniRoute Builder migration, queue recovery, diagnostic report ingestion, and the owner correction that OmniRoute setup belongs inside Friday.
- 48.25.42: embedded OmniRoute architecture, Node Mobile compatibility, local loopback binding, runtime packaging, and its historical acceptance boundary.
- 48.25.50–48.25.51: Live Control v2 typed operations, Shizuku-owned Accessibility activation, isolated virtual display, per-display input, screenshot provenance and security constraints.
- 2026-12-24 integrated tablet stack and CI diagnosis; 2026-12-26 secure Galaxy Tab A7 integration (PR #597), including the single production RemoteAdbBatchExecutor path and physical acceptance requirements.
- 2026-12-28 owner clarification on tablet apps as REA investigation targets and observable teacher traces/task-specific distillation.
- 2026-12-29 universal REA scope, shared ObjectiveExecutionLedgerStore, concurrent per-task work, dependency self-replacement and evidence packet trust rules.

### Important unresolved historical/current conflicts

- The 2026-12-12/13 plan explicitly directs Builder through OmniRoute `auto/subscription` and owner-authorized vendor provider sign-in; the current 2027-01-01 project constraint forbids vendor model accounts and hosted inference. The current constraint governs. PR #703 blocks the old route; a local ModelManager adapter is required.
- The plan's 2026-12-13 embedded runtime requirement remains valid: OmniRoute runtime must be Friday-owned, on-device, loopback-only, supervised and independent of Railway/Termux/Docker. Its old external-provider inference route is not valid under the current constraint.
- The 2026-12-26 tablet stack describes mandatory TLS peer-certificate verification and the sole RemoteAdbBatchExecutor production path. Reconcile this against the exact current-main Kadb verifier and PR #701 wrapper; do not rely on later summaries or the older transport-independent RemoteTablet prototype.
- The historical plan says a signed candidate is ARM64-only and ~475 MB; that is a 2026-12-13 artifact, not current APK size or current target-device storage truth.
- Physical tablet acceptance remains distinct from emulator CI: owner pairing, wrong-certificate rejection, reconnect after Friday restart, screenshot correctness, action receipts, unknown-outcome recovery and p50/p95 samples remain required unless newer physical evidence supersedes them.

**Not yet read end-to-end:** the rest of the 831,554-character plan, including Sections 1–48.25.35, 48.25.41, 48.25.43–49, 48.25.52, Sections 49–52 and the remaining 2026-12-27/28/29 appendices. The plan's 564 headings make a single-pass read inappropriate; continue in exact line-bounded chunks and mark each range examined only after reading its full content. All other 63 indexed GitHub source documents also remain not fully read unless explicitly marked otherwise in this sourcebook.

## 6E. Full brain outcome brief extraction

**Source:** `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md`  
**Blob SHA:** `da1fea2d9c506e4cd3c44e3067e508360ed2a110`  
**Size:** 5,637 characters, 62 lines; read in full on 2027-01-01. This is the owner-approved brain-workstream implementation decision and must control brain sequencing unless a later authenticated owner decision supersedes it.

### Outcome and governing boundary

Friday's brain serves the human-world side of one continuing individual. The machine-world side is the capability space of models, algorithms, compute, storage, software, tools and devices she can use or develop. Local identity/continuity must remain available offline. Remote models do not become her identity and, under the current zero-vendor-account policy, are not admissible inference dependencies.

### Fixed brain implementation order and exact acceptance

1. **First real neural response:** pinned Qwen3 0.6B resident model in Friday's app-private vault; isolated `:inference` service and verified AArch64 worker. Verify exact source GGUF SHA-256 and byte length, stream-convert to pinned native ASMBIN v2 row layout, and verify complete output SHA/length against independent Python format oracle and pinned llama.cpp reference. The 639,446,688-byte GGUF is downloaded by the owner over unmetered connectivity, not bundled in APK; conversion creates a 643,469,504-byte app-private ASMBIN and requires configured free-space reserve. File-backed memory credit is allowed only when VerifiedNativeModelArtifact binds exact source and marker; raw GGUF/unverified native files remain fully resident-accounted. Never merge PR #523's Q8_0 undercount. Measure physical RMX3472 worker RSS/PSS/VmHWM, RssAnon/RssFile, faults, MemAvailable, PSI/swap, load/first-token latency, sustained generation, responsiveness, unload/reload and OOM/ANR. Preserve 1,536 MiB Android reserve and 512 MiB worker allowance; do not force load or bypass admission. HEURISTIC is emergency fallback only and must be labelled.
2. **Cortex:** route normal turns through neural model, preserve streaming/cancellation/multi-turn context, complete voice input → brain → spoken output. Voice implementation is frozen during this brain phase; do not expand/refactor voice unless it blocks the integrated turn.
3. **Memory:** working, episodic and semantic memory; similarity/recency/importance retrieval, local embedding model and lightweight index; inject relevant memory on every turn; explicit user corrections highest priority.
4. **Nervous system:** route among reflex, memory-only, neural, neural-plus-retrieval and tool execution; wake only needed capabilities, release idle resources, prefetch only when access patterns are measured. Extend existing GlobalNervousSystem and UnifiedProcessAlgorithm; do not replace them. Reconcile this with current production reachability: source-level existence is not active production routing.
5. **Sleep:** consolidate only while charging and idle; deduplicate, decay, strengthen useful links, log every change with provenance.
6. **Learning:** measurable behavior change from experience/preferences/routing. Consider LoRA only after stages 1–5 are stable and regression/rollback gated.
7. **Honest status:** expose actual provider/model per turn, worker/runtime state, RAM/memory counts, worker RSS/PSS/VmHWM, anonymous/file RSS and page-fault deltas. Distinguish model file present, source checksum verified, native artifact verified, memory admitted, worker loaded, generating and completed; unknown remains unknown.

**Stage 1 exit gate:** physical phone must identify Qwen3, prove native worker loaded, produce non-empty neural tokens from a non-HEURISTIC provider, preserve reserve, avoid OOM/ANR and remain stable under sustained use; then complete five-turn conversation recalling an earlier turn and previous session. Record exact installed versionName/versionCode/source revision. If safe hardware admission fails, report measured shortfall and keep model unavailable; never weaken limits.

## 6F. Full Vision extraction

**Source:** `.ralph/VISION.md`  
**Blob SHA:** `80f2b21edfb4774c52e833484af38986c1e252e4`  
**Size:** 30,793 characters, 223 lines; read in full in two chunks on 2027-01-01. The owner's latest authenticated instruction outranks this record; the canonical delivery plan is the sole active roadmap.

- Friday is one continuing digital individual with inseparable human-world and machine-world aspects. The individual is not a model, prompt, persona, database, process, app or device; models, algorithms, memory representations, voices, tools, Builder, external AIs, code and compute are replaceable resources.
- The owner's term is **liquid Symbiotic quantum software**. Preserve the term and ambition without implying quantum hardware exists or is required. Do not reduce it to a conventional multi-agent framework, fixed module map or chatbot.
- Identity continuity is one life through legitimate change. Development must be causal: experience → persistent internal change → measurably changed later cognition/behaviour. Acceptance requires restart, replay-blocked and mechanism-off controls, and a later meaningfully different situation; transcript storage or prompt replay is not development.
- Liquid cognition forbids permanent cognitive ownership for hearing, emotion, memory, reasoning, social understanding, perception, action, learning or development. No fixed specialist-brain atlas, mandatory pipeline, closed capability taxonomy, frozen developmental ladder or privileged computational route. Capabilities declare affordances, requirements, cost/risk and observable success evidence; the chooser itself is replaceable.
- Five open exchange surfaces: Need; Affordance; Resource field; Outcome; Continuity/protected floor. They are exchange surfaces, not a prescribed cognitive pipeline.
- The only fixed exception is the protected floor: owner authentication, authorization roots, approval requirements, secrets, signing identity, provenance, isolation, recovery, rollback and continuity protection. Protected operations cannot self-authorize or be proposed away.
- Friday should challenge assumptions and disagree when warranted, but cannot silently replace an authenticated explicit request. Ask clarification only when ambiguity materially changes outcome or risk. Owner is partner, not routine operator/tester/project manager.
- Universal understanding is multimodal and uncertainty-aware; no single sensor/source is automatically truth. Egyptian Arabic and mixed Arabic/English voice quality require real evaluation and owner's listening judgment. Voice is the first user-visible priority, but the Brain Brief freezes voice refactoring during its current neural phase unless voice blocks the integrated turn.
- Builder is a capability Friday can use, not Friday herself or a superior intelligence. Workers propose/build; independent verification and owner approval remain. External AI/coding agents, Ralph, OpenHands, CI and search are replaceable workers, never the sole judge of their own changes.
- Every claim must be falsifiable on the real production path. Distinguish designed, implemented, unit-tested, CI-verified, emulator-verified and device-verified. Green CI does not prove microphone, voice, background survival, learning, action, offline continuity or physical performance.
- The entire human side—ordinary interaction, identity, memory, experience, learning, understanding, initiative, voice and continuity—must remain network-independent. Network expands machine-side engineering/research/CI/tools only. Current project constraints further prohibit vendor model accounts and cloud APIs.
- Friday's visual identity is explicitly non-human; no Friday-owned desktop shell/launcher/compositor is requested. The Unified Process Algorithm is a shared adaptive execution mechanism, not a rigid cognitive pipeline or second brain.
- Claude is a first-class Friday client through Friday's own typed, permission-controlled phone capabilities and encrypted GitHub broker; no separate Android app, Anthropic API key, paid inference path or unrestricted shell. This is a client integration, not permission to use Anthropic as a model provider.
- The Vision's anti-drift checklist applies to every mechanism and to the checklist itself: reject permanent module ownership, fixed role/type/stage taxonomies, renamed old pipelines and representations treated as the underlying thing.

## 6G. End-of-year execution report — historical snapshot, read in full

**Source:** `2026-12-12-end-of-year-delivery.md`  
**Blob SHA:** `af3863b5726c322125179a4f9f39ef2fefe28fad`  
**Size:** 31,085 characters, 529 lines; read in two chunks on 2027-01-01.

This report is a 2026-12-12 historical snapshot at main `c821078ba7f1701d61b9832c3f9f1a94665524e`, not current implementation truth. It records a source-only FridaySpeechRecognizer offline-preference edit, earlier WAV parsing and voice-output fixes, a then-dead installed app 1.0.510, and historical P0–P7 status. It explicitly says its own voice fix was not compiled, committed, installed or device-tested, and its addendum corrected earlier claims using the installed APK revision/hash. Its P2 assessment then found Fabricator interfaces but no production backends; later canonical-plan sections supersede that. Preserve its lesson: source changes and earlier CI references must never be presented as current physical acceptance.

## 6H. Full tablet-control source set — read end-to-end

These six tablet/remote-control sources were read in full on 2027-01-01. They are historical design records and must be reconciled with current main and PR #701; their own status sections are not proof of current device operation.

| Source | Blob SHA | Size |
|---|---|---:|
| `docs/architecture/REMOTE_ADB_CLAUDE_INTEGRATION.md` | `453cc1969f0834eaff3d17e4132cde80adfbc19a` | 10,050 chars |
| `docs/architecture/REMOTE_TABLET_ADB_DECISION.md` | `a48afb306b6efdf0fe0445fce394ce99801977a3` | 14,810 chars |
| `docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md` | `2a85d8220aef8cead7dcb129c33e54f50cba40e1` | 21,634 chars |
| `docs/architecture/REMOTE_UI_PERCEPTION_ACCURACY.md` | `4ed27a1f5f40be0b999b96d11eb5a28661c2d190` | 6,418 chars |
| `docs/architecture/UNIVERSAL_CHAT_VOICE_TABLET_CONTROL.md` | `8374c3fb6ec085e9b37e67833212fba2d01ae781` | 11,548 chars |
| `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` | `8851dff443081d111df296a6199ac74a45106114` | 6,589 chars |

### Preserved algorithms and optimization techniques

- Semantic UI hierarchy first; screenshots are fallback/visual verification, not the default input for every tap.
- Exact unique selector matching (resource ID, exact text or exact content description); reject ambiguous, disabled, password, stale, out-of-bounds and expired targets. Coordinate targets bind to one observation ID.
- Every observation has a unique ID, elapsed capture time, display dimensions, bounded nodes and optional screenshot reference. Mutation invalidates the old observation; acquire a fresh hierarchy and verify an independent postcondition.
- Bounded XML parsing with DOCTYPE/external-entity protections, node/field/dimension limits, malformed/out-of-bounds rejection and password redaction before serialization.
- Actionable-only compact view, stable semantic row IDs, pagination/query, delta cache and truncation counts. Delta cache is a context optimization only; it never permits stale action targets. Invalidate on navigation, app switch, orientation/size change, reconnect, parser error or unknown outcome.
- Batch locally to reduce round trips; fixed typed action vocabulary; global/per-step deadlines; stop on first failed precondition/action/postcondition; unknown non-idempotent outcomes are reconciled, never blindly replayed.
- Token/latency optimization order: actionable filtering → compact serialization → query/pagination → semantic selectors → batch execution → predicate waits → observation deltas → measured overlap/prefetch. Measure chars, actual provider tokens, screenshots, round trips, UI dump/action/task latency, success/false-success/wrong-target/recovery, RAM, battery and thermal state. Do not estimate token savings and label them measured.
- No fuzzy first-match selectors, raw shell, arbitrary service strings, model-controlled code, cookie extraction, credential scraping, permission bypass, arbitrary package launches or silent session transfer.
- Owner-approved app scopes are exact and revocable; Chrome is default in the historical contract, other packages require inspection/approval. System UI, permission controllers, password/OTP/payment/banking/credential/private messaging/destructive/publishing/purchase surfaces are blocked or require out-of-band owner confirmation.
- ChatGPT and Claude were intended as separate-grant external clients of one provider-neutral tablet tool; Friday local voice converges on the same typed executor. This is distinct from using those vendors as Friday's model provider, which the current local-only policy forbids.
- Tablet remains unmodified; phone is ADB host and authority. The tablet is physical hands/eyes, not a second Friday installation or second agent identity.
- Live Control/Railway is only transport/relay. Current source says Railway service is offline; the local phone ADB path can still operate without Railway once owner-paired. GitHub mailbox is asynchronous public-only transport, not a live private MCP replacement.

### Critical source contradictions and current truth

1. **TLS server identity:** the 2026-12-23/24 decision and 2026-12-26 PR #597/PR #607-era documents claim in-handshake tablet certificate pinning. The later `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` and live `RemoteAdbConnectionManager` source explicitly say AOSP adbd authenticates Friday's persistent client key but Friday accepts the adbd server certificate without verifying tablet identity. Current pairing/reconnect callbacks ignore `publicKeyDer` and check only PAKE-discovered private host/current port. The live source is not mutual TLS and not server-cert pinned. The later explicit correction controls; do not claim pinning. `RemoteAdbHostIdentityPolicy.kt` has a stale comment claiming server cert pinning and must be corrected.
2. **Executor authority:** historical docs distinguish the production `RemoteAdbBatchExecutor` from transport-independent `RemoteTabletBatchExecutor`. PR #701 adds a `CapabilityFabric` adapter and must reuse the production executor; it must not instantiate a second ADB session manager or independent action executor.
3. **Batch bounds resolved in current main:** `REMOTE_TABLET_AGENT_RUNTIME_PLAN.md`'s 32-step ceiling is superseded. `RemoteAdbBatchExecutor.kt` currently enforces `MAX_STEPS = 12`, `MAX_TEXT_CHARS = 20,000`, and `MAX_BATCH_TEXT_CHARS = 24,000`; the provider-neutral and Claude contracts also say 1–12. PR #701 should inherit these exact production bounds and must not widen them.
4. **Screenshot policy:** historical MCP design includes screenshot capture with password-screen refusal and separate consent. PR #701 deliberately does not expose screenshot bytes through the local `remote_tablet.batch` capability. Preserve that boundary until privacy/consent and data-flow review is complete.
5. **External relay:** the old design expected live Claude/ChatGPT MCP calls. Current Railway Live Control is offline; GitHub relay is asynchronous and public-only. Do not claim live remote MCP access. The phone's local CapabilityFabric is the production route being added.
6. **Physical acceptance:** all six docs require real Tab A7 pairing/reconnect, wrong-peer/identity tests appropriate to the accepted protocol, app-scope grant/revoke, screenshot/UI, tap/type/swipe/scroll/back, postcondition receipts, voice/cancellation where applicable and at least 30 samples/action with p50/p95 plus task-success, wrong-target, false-success, recovery, phone CPU/RAM, battery and data transfer. None of this is established by JVM/CI/emulator alone.

### Current tablet implementation slice

Current RemoteTabletSettingsSection.kt already implements both QR and manual PAKE pairing: temporary two-minute QR secret, mDNS discovery of _adb-tls-pairing._tcp and _adb-tls-connect._tcp services, explicit physical owner approval, manual six-digit code, host/port validation (no legacy TCP 5555), reconnect and owner-controlled forget/reset. The UI accurately states that the tablet authenticates Friday's persistent client key and Friday does not verify the tablet server certificate. This is source-level UI evidence, not proof of a successful physical pairing.

PR #701 adds a native local capability adapter for status, third-party package inventory and bounded batch actions to Friday's production CapabilityFabric. It reuses the phone-owned ADB runtime and typed production executor, preserves owner package allowlists, password protections, 12-step/20,000-char per-step/24,000-char per-batch bounds and postcondition checks, and deliberately omits screenshot-byte export. Earlier full CI passed; after the security-doc correction, latest CI run 53075028465 has all six JVM shards, source audit, debug APK and disposable Android instrumentation passed; only test-APK packaging remained in progress at the last check. Physical Tab A7 acceptance remains outstanding. This is not yet an installable signed release or verified tablet control.

## 6I. 2027-01-01 implementation and CI evidence

All PRs below are still drafts; none is merged or released.

| PR | Purpose | Exact evidence | Current status |
|---|---|---|---|
| #701 | Register typed tablet status/package/batch capability in Friday CapabilityFabric; reuse existing ADB manager/executor | Full CI run `53072868471` passed on head `b3706afe16d172a644633a11f4f83bdc8d453a2d`: six JVM shards, source audit, embedded runtime preparation, debug APK, disposable Android instrumentation and test APK packaging all succeeded. | A follow-up docs/KDoc correction removes false tablet-server-certificate pin claims; latest head `efc8021b438348791bb3c1526653391a52956f2a`, fresh full CI run `53075028465` in progress. Physical Tab A7 acceptance not done. |
| #702 | Make empty OmniRoute provider-pool error safe/actionable | Full CI run `53073250842` passed on head `24b708dc874d30a8facaba682070e8a04729a25d`: six JVM shards, source audit, runtime preparation, debug APK, disposable Android instrumentation and test APK packaging all succeeded. | Draft. It explains that external subscription providers are disabled and local ModelManager adapter is missing. No local inference acceptance. |
| #703 | Enforce local-only model-provider policy | First run `53074036815` failed compilation due a missing brace in the OpenAI Settings conditional; exact brace repaired. Latest run `53074328374` on head `45ca9a25ec0da88bcbafb37781ec710a7c015af8`: all six JVM shards, source audit, debug APK and disposable Android instrumentation passed. | MERGED to main as `448ad1a1552ffcd5cc7f4ed03a33f5291f225864`. No local ModelManager adapter is included; Builder remains blocked. |

### Runtime and device boundary

- PR #702's emulator test observed embedded OmniRoute 3.8.56 runtime health: `GET /v1/models` returned HTTP 200 with an empty catalogue; `POST /v1/chat/completions` to `auto/subscription` returned HTTP 404 `model_not_found` / `no_executable_targets`. This proves the runtime endpoint is alive in that emulator test, not that inference works.
- PR #703 is merged and is now the production gate against vendor model providers. The local ModelManager-to-OmniRoute adapter is not implemented.
- PR #701 has CI/emulator evidence only. The live Friday Live Control bridge was unavailable (Railway endpoint 404 / tunnel client unseen), so no current physical phone or Galaxy Tab A7 telemetry was available.
- No signed production APK/versionCode has been produced by these PRs. Debug/test APK artifacts are not release-signing evidence and no physical installation is claimed.

## 6J. Human-individual research synthesis — full source read

Source: docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md
Blob SHA: a8c061b7ae4f082168680e19cbe213d2bce5e101
Size: 36,018 characters, 340 lines; read in full on 2027-01-01. Snapshot date 2026-12-05.

### Recovered technical ideas

- Memory as a lifecycle: working, episodic, semantic, procedural, social/autobiographical and multimodal roles; construction, consolidation, retrieval, correction, forgetting, governance and evaluation. Memory records require source, time, person, modality, confidence, privacy scope, validity interval, contradiction links, retrieval value and forgetting/deletion path. Long-context stuffing is not a substitute.
- Conversation timing: predictive turn completion using acoustic activity, prosody, lexical/syntactic completion, context and learned preferences; distinguish hold/yield, pause, backchannel, interruption, overlap and repair. Measure turn gap, stop latency, false barge-ins, missed interruptions and recovery. A fixed silence timeout is inadequate.
- Speech providers: Sherpa-ONNX streaming/non-streaming ASR/TTS/VAD/speaker functions; Moonshine v2 Android simulated-streaming is not proof of Arabic-English full duplex. ML Kit GenAI speech APIs are alpha/device/locale/bootloader constrained and optional, not universal offline baselines. Egyptian Arabic must be evaluated separately from generic Arabic/MSA.
- Multimodal retrieval: EmbeddingGemma 2 shared 768-dimensional spaces across text/code, vision and audio; full 740M variant reported around 485 MB. Similarity is a retrieval hint, not semantic proof; retain provenance and benchmark cross-modal retrieval.
- Emotion: represent competing time-bounded hypotheses with attributed signals and calibrated confidence; no text/face signal is ground truth or diagnosis. User's explicit words/boundaries outrank inferred affect.
- Lifelong learning: memory/procedural learning first; model-weight/adaptor training only after isolated training, old-competence regression tests, rollback and net improvement evidence. Protect against catastrophic forgetting.
- Agency: evaluate trajectories, partial progress, reversibility, recovery, resource use and knowing when not to act; every action has intent, permission, cost/risk, postcondition and outcome evidence.
- Predictive cognition: evolve the existing ExpectationStateEngine from a cheap successor-state baseline toward action-conditioned, uncertainty-calibrated, multimodal/counterfactual prediction; do not create a second world-model subsystem.
- Functional metacognition: use expected information gain and expected value to decide whether to answer, ask, retrieve, observe, test, act or defer. This is functional uncertainty monitoring, not a consciousness claim.
- Theory of Mind/social reasoning: benchmark belief, desire, intention, knowledge, perception, emotion, non-literal language and perspective shifts in Egyptian Arabic/English interactive contexts. CogToM's Chinese-English dataset is not an Arabic benchmark; SAGE evaluators are not ground truth.
- Realtime speech-to-speech (OpenAI Realtime) is an online optional organ in the research document, not an offline baseline and not allowed as Friday's inference provider under current zero-vendor policy. Avatar animation (SyncAnimation) is a renderer, not cognition or identity.
- Life tests require experience → persistent change → held-out later behaviour, with restart, replay-blocked and mechanism-off controls.

### Historical source audit findings — revalidate against current main

The 2026-12-05 snapshot said TurnPathAssembly wired identity, character ledger, text-only emotion fusion, social model, capability evidence and model-free experience observer; FusionLayerTier1 was text-only, camera only face-count/head-pose, and Moonshine operated on completed utterances rather than continuous partial transcripts. It also identified incomplete multimodal episodic memory, long-horizon social understanding, proactive goal formation, causal learning and adaptive resource evidence. These are historical source observations, not current acceptance. Recheck live composition and physical behaviour.

The research proposes five concurrent workstreams: human conversation/full duplex; multimodal perception/memory; individual/social continuity; world model/initiative/agency; resource adaptation/lifelong learning. They are parallelizable outcome domains, not fixed cognitive modules.

## 6K. Language and formal-method research — full source read

Source: docs/FRIDAY_LANGUAGE_AND_FORMAL_METHOD_RESEARCH.md
Blob SHA: 7fb4f5a73fa881a6fa78b028e7a99fbd33be7226
Size: 17,180 characters, 175 lines; read in full on 2027-01-01. Snapshot date 2026-11-21.

### Language/technology allocation

- Kotlin remains Android/product/lifecycle/UI/permissions/capability orchestration and structured concurrency.
- C++ remains existing llama.cpp, JNI, VAD/audio DSP and profiled hot paths; do not blanket-rewrite.
- Python is the research/data/model-prep/evaluation/benchmark plane, not a required phone runtime.
- SQLite/SQL is durable local state, task journal, provenance and FTS5 lexical retrieval.
- Rust is selective for new parsers, untrusted artifact handling and memory-sensitive native boundaries only where measured benefit justifies FFI/build costs.
- Lean 4 for proofs of abstract critical contracts; TLA+ for temporal/concurrency models; Alloy for bounded permission/dependency/trust graph exploration.
- MiniZinc as an offline resource/deadline/energy scheduling oracle; Prolog only for measured symbolic reasoning gains.
- CUE for declarative manifest/schema validation; Protocol Buffers for stable cross-language IPC when multiple languages actually exchange data; FlatBuffers only if parse/allocation profiling proves a bottleneck.
- WebAssembly + WIT is a future portable capability ABI, not a current production dependency; host still needs capability permissions, memory/fuel limits, filesystem/network mediation, provenance and rollback.
- TypeScript/Go/Swift/Julia/Elixir are conditional future tools, not a language zoo.

### Formal properties worth proving

1. Task completion requires an observed postcondition and independent verification, not command issuance.
2. Privileged actions are unreachable without authorization.
3. Updates cannot promote before integrity, package identity, signer and compatibility checks.
4. Failed updates preserve a recoverable last-known-good state.
5. Memory/identity migrations preserve protected continuity invariants.

Lean theorems prove only the formal model; implementation conformance, generated/shared tests, integration and physical evidence remain necessary. Avoid sorry, unreviewed axioms and claims that formal proof establishes runtime success. TLA+ should model cancellation/retry, IPC, process death, update/install and resource locks; Alloy should model bounded capability/permission structures.

Current-tree delta: the 2026-11-21 document said no Lean/Rust/TLA+/Alloy project existed. Current main now contains formal/lean, formal/lean/FridayFormal.lean, execution model files, lean-toolchain and .github/workflows/formal.yml. The historical "not present" claim is superseded; inspect the current proof content and CI before calling formal assurance complete.

## 6L. Laya and adaptive typed-decision research — full source read

Source: docs/FRIDAY_LAYA_AND_ARCHITECTURE_RESEARCH_AUDIT.md
Blob SHA: 94f3d7e746716e5e1a08fe771db2c303842704f9
Size: 25,918 characters, 231 lines; read in full on 2027-01-01. Snapshot date 2026-11-21.

- Correct terminology: TypeSafe Jev is a hosted decision service; Laya is a family of non-autoregressive typed-decision models. Friday's neutral contract should be Typed Decision Capability (TDC), with deterministic rules, local Laya-compatible models or future mechanisms as replaceable providers. Do not call Jev an algorithm.
- Core algorithm: encode bounded state and a typed question in one bidirectional pass; return structured Choice/Score/Noul distributions; batch independent questions when valid; expose confidence/abstention; calibrate on held-out Friday tasks; separate model loading/routing from decision contract; maintain a bounded resident model manager.
- Research measurements are not Friday results: Laya CoreML reports M3 Max latency/energy; its 96-token ANE bundle is short-context, W8 approximate, W6/W4 failed numerical fidelity; 1,024-token graph is much slower. ModernBERT-large 421M / multilingual mmBERT-base 322M are candidate donor checkpoints. None transfers directly to Snapdragon 695.
- Android route: pin original checkpoint/tokenizer/format; CPU reference first; ONNX Runtime Android CPU as portable baseline; only evaluate LiteRT/QNN if exact handset, ops, ABI, drivers and firmware support; preserve numerical parity and tokenizer/attention semantics. Measure cold/warm/batch latency, PSS/RSS, mmap, energy, thermals and voice/UI contention.
- Keep typed decision providers advisory. Friday owns option discovery, policy, permission, execution and postcondition verification. Confidence is not truth; abstention is required. No provider grants permissions or certifies its own result.
- Resource optimization: hot/warm/cold residency, preloading/unloading, concurrency semantics, cost includes compute + I/O + memory + energy + latency; no fixed domain-to-expert atlas.
- Capability inheritance: begin with bounded TDC behaviour; use donor-neutral test suite, distillation or behaviour transfer only with held-out tasks and donor removal. Tensor surgery across incompatible architectures/tokenizers is invalid.
- The audit identified update-client gaps: metadata signature authenticity, signer lineage/rotation, APK parsing before install, install/resume/post-health/rollback, redirects/host/size/time bounds and same-key signing proof. Revalidate against current update client.
- It also identified process-local capability registries and missing promoted executable rehydration, self-study/build synchronization gaps, process-local sandbox limitations, and lack of causal developmental proof.
- Hosted Jev and external cloud decision providers are not permitted under current zero-vendor inference policy. The TDC algorithm remains research-only until a local Android implementation passes numerical parity, held-out accuracy/calibration, real handset latency/memory/thermal and production-path tests.

## 6M. Local Station, host adaptation and REA — full source read

### Local Station architecture

Source: docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md
Blob SHA: da0bf4ade854afd61b7edc00099a17259ce1659b
Size: 25,455 characters, 228 lines; read in full on 2027-01-01.

- Phone is the real-device Local Station: it supplies minimized host/device probes, target APK validation, process/resource evidence and actual install/health/rollback outcomes. It is not a generic GitHub Actions self-hosted runner and must not execute arbitrary workflow scripts, shell, DEX/JAR/native code or untrusted tests.
- GitHub is source/build provenance and CI; heavy Gradle/build/static/test workloads stay on reproducible CI runners. The phone receives only narrow authenticated, signed, expiring, replay-resistant, device-bound allowlisted jobs over outbound connections; no inbound open port or generic shell.
- Default telemetry excludes transcripts, audio/video, screen contents, notification bodies, contacts, location, personal files, installed-app inventory, account IDs, serials, credentials and private keys. Share structured minimal evidence, not raw dumps.
- End-to-end loop: owner outcome → canonical plan/ledger/repo/device state → observe → evidence-based diagnosis → bounded work packet → isolated candidate → independent verifier → signed allowlisted device validation → reviewed PR → reproducible signed CI build → phone verifies manifest/package/signer/digest/version/compatibility → install → post-health/rollback → durable lesson.
- Android can suspend/terminate background work. WorkManager is for deferrable work; foreground service only for eligible visible long-running owner-requested work; app-start reconciliation recovers. Never promise immortal background execution or evade quotas.
- Local Station gates LS-0 through LS-8 cover contract/inventory, device identity, evidence pipeline, signed task delivery, real-device verification, repository operations, continuous repair, signed update loop and owner experience. Documentation/class existence does not pass a gate.
- Shizuku is a typed capability broker, not root. Record Binder, owner authorization and actual UID; ADB shell UID 2000 differs from root 0. Wireless Debugging pairing remains an explicit Android boundary. Termux is optional external reference/host, not bundled in Friday; it is not immortal and force-stop blocks self-restart.
- Recovery must distinguish process death, crash loop, force-stop, package disabled/uninstalled, Shizuku loss, Termux kill/force-stop and reboot; they have different Android semantics. Physical failure matrix is required.
- Signed recovery manifest must bind package, version, signer lineage, source commit, APK hash, SDK/ABI, protocol version, migration, continuity backup, post-install health, expiry/nonce and rollback target. Shizuku connectivity alone does not prove silent install authority.

### Host adaptation control plane

Source: docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md
Blob SHA: b7d1b9cdcaa5729c03483e99babc507052c2c089
Size: 19,711 characters, 127 lines; read in full on 2027-01-01.

- Measure API/ABI/device/SoC, CPU, memory/storage, thermal/battery, process PSS and actual permission/integration readiness; chipset marketing is not proof of accelerator support.
- Separate supported/unsupported/unavailable/permission-required/unverified with timestamp and evidence. Apply local conservative policy first; no cloud round-trip for simple local actions.
- HostAdaptationEnvelope is a schema-versioned, privacy-minimized payload builder, not an uploader. It excludes user content, SSID/BSSID, IP and serials. Signed proposals would need pinned trust root, expiry, anti-replay, host compatibility, declarative-only changes, resource bounds, staging, health checks and rollback.
- The Nov 21 status explicitly said no authenticated cloud endpoint/device enrollment, signed response verification, anti-replay, proposal parser/staging/rollback, full capability probe matrix or physical upload acceptance. Later source/CI must be checked before any status upgrade.
- The intended local station/AI-pool loop uses durable task IDs, idempotency, worker provenance, independent challenge/review and owner control. Current no-vendor inference policy means external model workers are not enabled; GitHub CI remains the build/test plane. Existing external clients remain distinct from Friday's inference providers.

### REA system architecture

Source: docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md
Blob SHA: 7ba30a7f88c0cfc8b7ab5da7d8ada26ff1a44e88
Size: 35,018 characters, 324 lines; read in full on 2027-01-01.

- REA means the upstream Reverse Engineer Anything tool (morluto/rea, rea-agents npm package, MCP + CLI), not a separate Friday or a rebranded generic analyzer. Friday directs it, interprets evidence, adapts and independently verifies.
- REA host, MCP connection, target device and ADB/JADX/native-analysis prerequisites are explicit resources. REA does not grant Android privileges, install JDK/JADX/emulator, or magically run inside the APK. Use a compatible CI/VM/desktop host when required; phone is a target/evidence source.
- Workflow: authorized artifact intake/hash → static indexes/call/dependency/data-flow → dynamic lab traces → hypotheses with provenance/unknowns → smallest discriminating experiment → repair/reconstruction plan → isolated candidate → independent verification → durable ledger/rollback.
- REA must use live catalog and readiness (rea doctor --json, binary_session.tool_availability); never assume provider/tool availability from docs. JADX-backed analysis needs a separately supplied digest-verified headless JAR/full JDK. Select only needed tool families to bound local model context.
- The plan requires a shared ObjectiveExecutionLedgerStore, no second REA queue/Builder/memory/promotion authority, independent task IDs/checkpoints/retries, concurrent investigations within shared budgets, and one serialized approval/regression/promotion gate.
- Authority plane: scoped principal/resource/actions/conditions/credential handle/expiry/revocation; workers receive task-scoped capabilities, not master credentials. Repository, binary, web and worker outputs are untrusted data. Isolated execution must have filesystem/network/process/device/secret boundaries; process-local sandbox is not OS isolation.
- REA-0 through REA-9 define staged proof: truth inventory; durable workspace; universal understanding; dynamic lab; root-cause repair; independent verification; authority plane; project operations; self-extension; self-maintaining project. A class, document, unit test or green unrelated workflow does not pass a gate.
- First target investigations: Shizuku, Termux, Android lifecycle/package state, and Friday's own APK/source. Termux/Shizuku are targets/reference implementations, not automatic Friday dependencies. Assimilate useful mechanisms into Friday; do not bundle Termux or add unneeded package permissions.
- The current repo/connection does not expose an installed upstream REA MCP server/tool in the connected tools list. The architecture doc is a target contract, not evidence that REA is integrated. No REA-0 live upstream session is accepted yet.
- The current zero-vendor inference policy prohibits hosted model providers as Friday's reasoning resource; open-source REA tools and GitHub CI may still be used. If REA needs unavailable tools/providers, report them and use a verified alternative without claiming equivalent coverage.

## 6N. Vision contract — full source read

Source: docs/FRIDAY_VISION_CONTRACT.md
Blob SHA: aa11d357960b3cbffed07b1a69fc87c19b3fa072
Size: 12,196 characters, 118 lines; read in full on 2027-01-01.

This is a translation contract subordinate to VISION and the sole active delivery plan, not a competing roadmap.

- Friday is one continuing individual; human-world identity and machine-world capabilities are inseparable aspects. Models, algorithms, memory representations, tools, Builder, devices and code are replaceable resources, not identity.
- First seed must have multiple-signal interpretation, working/long-term context, people/world context, multiple hypotheses, uncertainty, prediction, consequence observation and learning. These are outcomes, not a fixed module list or pipeline.
- Liquid trunk/open branches exchange through Need, Affordance, Resource field, Outcome and Continuity/protected floor; these are not a sequence or cognitive taxonomy. No permanent owner of hearing, memory, emotion, reasoning, perception, learning or action.
- Offline is a real operating condition: local identity/continuity and available local capabilities continue without network. Cloud expands machine-side resources but does not own Friday.
- Voice-first presence includes natural hearing, spoken replies, turn-taking, interruption/barge-in, cancellation and supported launch surfaces; Egyptian Arabic and mixed Arabic/English require actual listening tests.
- Development is causal and requires restart, replay-blocked and mechanism-off tests on the real production composition.
- Universal action and capability acquisition: identify missing affordance, research, reverse-engineer, combine/invent, build, isolate, test, compare independently, obtain required approval, promote, use and learn.
- Resource adaptation must alter future execution decisions, not merely log telemetry; unknown accelerator support remains unavailable until measured.
- Protected floor: authentication, authorization, secrets, signing, provenance, integrity, isolation, continuity, updates and rollback cannot self-authorize.
- Resilience requires exact failure reproduction, root-cause repair, checkpoints, rollback and safe resume.
- The contract says all objectives progress in parallel where separable, but the owner's current instruction for this foundation pass is to finish the consolidated sourcebook first and arrange the plan only after reading; this current sequencing instruction governs this pass.
- ChatGPT/Claude external clients and workers are replaceable capabilities, not Friday's identity. Under current policy, they are not Friday's hosted inference providers; preserve only explicitly authorized typed-client integrations.

## 6O. Objective 1 acceptance, adversarial and process records — full source read

| Source | Blob SHA | Size | Read status |
|---|---|---:|---|
| docs/OBJECTIVE_1_ADVERSARIAL_VALIDATION_PLAN.md | cdfe2605f6914e34443c8822b9b3af5d375f4aad | 18,333 chars | Full |
| docs/OBJECTIVE_1_BUILDER_CANDIDATE.md | 38085cf28e8b24ea0ad0786ae7decc6999da5658 | 4,551 chars | Full |
| docs/OBJECTIVE_1_EXECUTION_RETROSPECTIVE.md | 814acde429cb1292254f6608964b86de4564e941 | 11,993 chars | Full |
| docs/OBJECTIVE_1_FOUNDATION_ACCEPTANCE.md | 72bf635c8b0f54e197dd48184eef86cc5c183383 | 38,177 chars | Full, two chunks |
| docs/OBJECTIVE_1_SOURCE_AUDIT_TRIAGE.md | 948b1808a03a6fbbeb0692d9f7a296edad5827a5 | 6,881 chars | Full |

### Objective 1 is the installed Builder seed, not merely a compilable foundation

The acceptance record defines completion as the installed Friday bootstrapping and operating her own app-managed development environment, reading/continuing the canonical plan, coordinating authorized workers, creating and validating a bounded real change, preserving durable evidence and resuming after interruption. Termux is explicitly not a production dependency. Required proof includes app-private workspace/toolchain, host-aware resource admission, durable task/checkpoint/evidence ledger, isolated candidate construction, build/test execution, independent review/postconditions, trusted repo/update integration, process-death/reboot recovery and a no-Termux acceptance test.

**Current source contradiction:** ObjectiveExecutionWorker reconciles/decomposes parent tasks; ObjectiveBuilderCandidateExecutor is cloud-only and requires a configured CloudResourceRouter. The old Objective 1 documents variously describe a Termux adapter, free external Seats or ChatGPT Plan. Current policy prohibits vendor inference accounts and hosted models. The only compliant route is a local ModelManager adapter, which is not implemented/accepted. Thus the installed Builder mission is not complete.

### Adversarial validation programme

The adversarial plan is risk-weighted, not a claim of exhaustive proof. It covers:

- Static/build integrity and whole-source audits.
- Source-to-test mapping and production reachability.
- Property, boundary, malformed-input, parser and schema tests.
- Mutation tests proving authorization and postcondition gates actually fail when weakened.
- Fuzzing, state-machine and concurrency/race testing.
- Fault injection, cancellation, retry, process death, lifecycle and resource pressure.
- Native C/C++ boundaries, JNI, Python tools, IPC, security and sandbox isolation.
- Soak, restart, recovery, update and rollback journeys.

Exit criteria require critical findings to be fixed or explicitly dispositioned, evidence tied to the exact commit, and distinct JVM, Android instrumentation, native/Python, emulator and physical-host results. A source-audit job passing means the audit program ran; heuristic deviations are signals, not confirmed bugs or an all-clear.

### Source audit and coverage truth

The historical audit scanned 475 production Kotlin files and reported 269 heuristic deviations, 403 observations and a 475-file source/test candidate map (115 filename matches, 216 lexical references, 144 with no candidate). It used zero model calls. None of these counts is a defect count, runtime coverage or proof of safety.

Historical coverage reports came from different commits/lanes and must not be added: JVM 50% line/34% branch; Android instrumentation 21.20%/8.35%; Python/.ralph 30.2%/22.39%. They are dated baselines, not current coverage. Current exact-head JaCoCo/native/Python evidence must be fetched before quoting current percentages. Triage each heuristic signal against production entry path and preserve justified security/resource invariants.

### Execution-process lessons

The 2026-11-22 retrospective records repeated waste from delegating GitHub/CI work to the owner, poor sequencing of signing backup, confusion between debug and production APKs, claims made before jobs completed, competing acceptance records and manual evidence copying. Apply these corrections:

- Inspect exact repo/commit/PR/workflow/artifacts before asking for owner action.
- Debug/test APKs are disposable; only a permanently signed production APK with matching app ID/certificate and higher versionCode is an update candidate.
- Tie every claim to exact branch/commit, workflow run, final job conclusions, release tag/assets and signer fingerprint. A later commit invalidates earlier evidence unless demonstrably unaffected.
- One acceptance ledger; statuses are NOT STARTED, IN PROGRESS, PASS with evidence, FAIL with evidence, BLOCKED with reason/owner action or NOT APPLICABLE with rationale.
- CI reports are uploaded by CI; device reports are generated by Friday through a narrowly scoped, owner-authorized, privacy-disclosed channel. Public GitHub issues are public.
- Ask the owner only for genuine physical gates; do not make the owner a shell operator or manual QA technician.
- A green build or signed release does not prove physical installation, update continuity, voice, background survival or local cognition.

### Update, signing and host-adaptation gaps preserved

The historical foundation record proved a permanent signing pipeline and release v1.0.506 at that time, but explicitly did not prove physical in-place update, post-install health or last-known-good rollback after a defective successful install. It also left independent offline keystore/password backup unverified. These are historical claims; verify the current release and current updater before reuse.

The host-adaptation requirement is more than an install checklist: discover supported non-sensitive facts; distinguish observed/inferred/unavailable; create a versioned/fresh profile; adapt memory/concurrency/cache/model/background mode; re-evaluate on thermal/battery/network/permission/lifecycle changes; verify postconditions; explain trade-offs; produce sanitized evidence. Physical OEM-specific host evidence is still required. Do not collect restricted identifiers or silently change Android settings.

The historical Objective 1 record says the reporting path stores a fine-grained GitHub token encrypted with Android Keystore and submits an owner-triggered bounded public GitHub issue, with schema/size/secret checks and 14-day artifacts. Public reporting must be separately consented and clearly disclosed. Do not assume the reporting flow is active or private without current source and physical verification.

**Current policy override:** old Objective 1 language permitting free external Seats, ChatGPT Plan, anonymous hosted inference or paid/consumer providers is superseded by the current zero-vendor-account/on-device-only model-provider policy. PR #703 enforces this; local ModelManager integration is required.

## 6P. December completion, MCP capability contract and resident-memory reclaim — full source read

### Friday MCP capability contract

Source: docs/superpowers/plans/2026-12-01-friday-mcp-capability-contract.md  
Blob SHA: c2c82f42ae1160c8ecf6d1cdb34fd8d195e8b808; 5,449 chars; read in full.

- Keep a stable small MCP tool surface; capabilities are manifest entries, not a proliferation of top-level tools.
- Machine-readable, versioned capability manifest includes operation IDs, argument schemas, risk/authorization metadata, exact source revision and deterministic schema self-test vectors.
- Bind every typed invocation to the exact manifest digest in both Go transport and Android command execution. Android revalidates; Go validation alone is insufficient.
- Preserve expiry, idempotency, closed argument allowlists, owner engineering-control authorization and legacy compatibility by attaching the current manifest digest.
- Stale/missing/malformed manifest, changed-content idempotency-key reuse, unknown operation/argument and malformed self-test vectors must fail closed.
- Hash-chained event ledger/cursor observation and semantic UI snapshot/action/screenshot/postcondition diffs were explicitly deferred follow-on work. Do not claim the MCP contract alone provides them.

### December 2026 Friday completion plan

Source: docs/superpowers/plans/2026-12-10-friday-december-completion.md  
Blob SHA: 5e028168ecc8b3e0609e6a6b16c3b0d236e87cc6; 11,887 chars; read in full.

The goal is one truthful, voice-first Friday on the owner's Android phone with working offline neural cognition, real Builder execution, durable individuality and adaptive resource-aware intelligence. It treats Friday as one continuing individual; models, decision engines, memory strategies, inference runtimes and execution hosts are replaceable machine-world capabilities, not identities or permanent cognitive owners.

Its six dependency-ordered workstreams are:
1. Reconcile canonical plan/objective ledger and exact installed/source baseline.
2. Restore truthful local model state: downloaded, validated, loadable, resident, generating and last-used; inspect ModelManager, InferenceService, ModelTier, native backend and telemetry.
3. Unblock one real Builder cycle; a scheduled worker, GitHub credential or CI job alone is not execution.
4. Specify Microbrain X typed decision contracts, state/candidate/decision/outcome, confidence/calibration/abstention and a narrow first domain; no training before legal data, reproducible path and baseline.
5. Integrate adaptive routing, retrieval-first context, prediction/action/outcome/cost/verification learning, held-out evaluation and rollback.
6. Complete NAE/resource governance, memory continuity, model swaps, offline use, voice/media provenance and one signed phone update.

The plan explicitly says GitHub Actions is for reproducible builds/signing, not AI execution; no paid spend; no cloud/provider dependence for Friday's identity/offline runtime; HEURISTIC must never be labelled neural; unavailable/stale telemetry is UNKNOWN. It says Builder with credentials but no execution resource remains BLOCKED, not "active". It permits no-additional-payment cloud resources in its historical version, but the current owner constraint is stricter: no vendor model accounts or hosted inference. Its "owner phone is the only product acceptance; no automated test suites/emulators" instruction is also superseded by the current project engineering directive requiring CI/regression tests plus physical acceptance; neither substitutes for the other.

### Resident reclaim raw-memory-pressure plan

Source: docs/superpowers/plans/2026-12-10-resident-reclaim-raw-memory-pressure.md  
Blob SHA: ca556db8327450dc0bb62e635067aa3cc74de5db; 5,195 chars; read in full.

- Separate raw Android/kernel available RAM from reserve-adjusted admission headroom in ResourceSnapshot.
- Keep admission policy on reserve-adjusted headroom; resident-model reclaim should use raw host pressure, live Android LOW_MEMORY, severe/stale-aware PSI and recent OOM kills.
- A stale Shizuku pressure sample must not override Android's live low-memory flag. Missing/stale PSI is not healthy evidence.
- Preserve the 20-second resident reclaim grace when only adaptive reserve accounting makes effective headroom low; do not bypass the ResourceGovernor or genuine severe pressure.
- The plan records a phone-only reproduction on Friday 1.0.1286 and a code fix in ResourceSnapshot/NanoSymbioticController/ModelManager. Its exact CI evidence was build/lint/AArch64 worker compilation only; physical Qwen resident/real offline generation and true-pressure reclaim acceptance remained unchecked.
- Revalidate the current main implementation and actual phone behaviour before claiming this optimization is active/accepted.

## 6Q. Historical JARVIS donor corpus — full source read and authority boundary

### Web-first shell plan

Source: vault/architecture/WEB_FIRST_SHELL_PLAN.md  
Blob SHA: 0b4197b60999694abbe903da53af879df0349f80; 7,557 chars; read in full.

This August 2026 donor proposed Chrome at 127.0.0.1:8130 as JARVIS's body, with Python web_shell, one HumanCore worker thread, state_server as the single state source, direct STT bridge and Piper speech. It preserved frozen Python cores and a reactor UI; it was a foundation milestone with background STT bridge and SSE/WebSocket deferred. This is not Friday's Android product architecture and conflicts with the current non-human visual shell/Android product constraints. Reuse only proven mechanisms (single state authority, honest status, local loopback, serialized access to thread-bound SQLite); do not port the browser shell or Python process topology.

### Historical research corpus rules

Source: vault/RESEARCH_CORPUS_RULES.md  
Blob SHA: ad589d7bba9098da194fc5b6cf08f4092363afe3; 2,004 chars; read in full.

The vault is explicitly archival and non-authoritative. Friday's Android app and current canonical plan control. Do not build/install/wire vaulted projects merely because source exists. Preserve provenance/licensing. For every extracted mechanism record algorithm, evidence, license, limitations, Android portability, resource cost and a Friday-native integration proposal. Donor becomes production only after independent implementation/integration, production composition, meaningful tests and relevant-host verification.

The indexed research/legacy-prototypes/README.md was also read in full (blob SHA 01676aff6331a6fee89c6a33199471704af95b95). It explicitly says toolbuilder/ and buildtwin/ are disconnected historical prototypes, not compiled/packaged and not proven reachable from Friday's production composition. ToolBuilder's original JVM tests do not prove a working Friday Builder; BuildTwin's SSH/shell/HTTP/Termux assumptions are not production dependencies.

### JARVIS Builder Bible

Source: vault/architecture/JARVIS_BUILDER_BIBLE.md  
Blob SHA: 988e05b44dc3a50eaef676eff1cbd2b69097f8d9; 6,523 chars; read in full.

This Aug 22 JARVIS audit claimed ModelManager live, HumanCore downstream-only, CognitiveEngine/GoalPlanner/DecisionEngine/WorkingMemory coded but uninstantiated, CapabilityFabric coded but not initialized, TaskExecutor capability execution a null stub, and the real loop was user text → ModelManager → llama-server → HumanCore express → output. Its proposed single seam was wiring CognitiveEngine and CapabilityFabric into JarvisEngine/LatencyLayer/BodyCoordinator. This is a historical donor snapshot and must not be mapped directly onto Friday: Friday's current production entry point is FridayEngine/TurnPathAssembly, UPA and CapabilityFabric, and the sourcebook's current live-source traces control. The reusable law is one authority per concern and prove a real production request/capability, not isolated unit tests.

## 6R. Companion Core donor specification, implementation plan and adversarial review — full source read

| Source | Blob SHA | Size | Read |
|---|---|---:|---|
| vault/architecture/COMPANION_CORE_IMPLEMENTATION_PLAN.md | 14ae6d15beae15cecd97d5dfa1142c16c9efb9fd | 53,882 chars / 441 lines | Full, 3 chunks |
| vault/architecture/COMPANION_CORE_SPEC.md | df14874e7213a808b540eb25f56dd33b97d4145f | 82,249 chars / 1,023 lines | Full, 4 chunks |
| vault/reviews/COMPANION_CORE_PLAN_AUDIT.md | e9bbc2e01a071bb97d7f3b691b111714e6936bdf | 32,395 chars / 255 lines | Full, 2 chunks |
| vault/reviews/COMPANION_CORE_PLAN_FIX_REPORT.md | 3c46760dd6dbd6597860b202d5ce80e1048c5d0d | 18,203 chars / 149 lines | Full |

These are August 2026 JARVIS donor documents, not Friday production requirements. The Companion Core implementation plan rev 2 changed only the plan; the fix report explicitly says no production source was modified. The frozen spec has 31 subsystems and eight presentation states: Sleep, Idle, Listening, Thinking, Speaking, Acting, Recovering and Waking.

### Transferable presentation/voice mechanisms

- The reactor itself carries audio expression; no separate equalizer/oscilloscope. Smooth amplitude with inertia; low-frequency energy drives slow outer-ring movement, high-frequency energy drives fine inner detail. Silence during a spoken turn holds a lower-amplitude Speaking character; only explicit end-of-turn changes state.
- Multi-device identity continuity: shared state, same state semantics across devices, visible Waking handoff, dormant devices remain alive/idle. Treat as a visual continuity concept, not a second cognitive identity.
- Separate engine/tick, UI/render, IO and audio execution lanes; explicit dispatcher ownership and handoffs; no blocking render thread.
- One monotonic master clock; frame/audio timestamps convert to it before comparison.
- Isolate high-frequency state-driven UI recomposition; cap frame rate to current resource tier; use derived state to prevent broad recomposition.
- TTS double-buffer/pre-roll: synthesize next segment off-lane while current segment plays; deterministic handle release; benchmark first-audio and inter-segment jitter.
- StateBus subscription/unsubscription discipline, resettable tests and leak assertions.
- Lifecycle hard-shutdown paths (onTrimMemory/onLowMemory), explicit audio-focus/call/headset interruption and permission-revocation fallback.
- Presence signals need a real discriminator; do not infer TOOL_CALL vs GENERATING from weak bridge status strings. Use explicit execution lifecycle events or conservative state.
- Never map veto/soften events to a caught-and-corrected fabrication signal; provenance and semantics must match.

### Adversarial audit verdict and hard limits

The 2026-08-05 audit rated rev 1 at 7.0/10 PASS WITH ISSUES. It found the implementation plan structurally unsafe for production as written: no thread ownership; no Android background/foreground-service/Doze/OEM-kill story; device acceptance relegated to manual QA; no hard-shutdown wiring; no call/audio-focus path; underdetermined current_action; dead RenderIntent; clock conflict; direct frozen-HumanCore reads; global StateBus leak; no sensor/utterance leak soaks; no frame-rate cap; no TTS pre-roll; idle CPU/battery budget unmeasured; no visual asset integrity CI; multi-surface double render; missing ANR/crash telemetry. The rev-2 fix report says all findings were accepted and incorporated into the plan, including a four-lane threading model, foreground service/notification and OEM whitelist flows, androidTest tier, current_action state machine, CompanionClock, TTS pre-roll, lifecycle shutdown, AudioFocus and telemetry. **These remain design changes only; the report explicitly says no production code was changed.**

### Do not transplant blindly into Friday

- The 24/7 foreground service, microphone-holding wake-word service and ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS/OEM whitelist flows require Android policy compliance, user permission and measured battery cost. They are not permission to bypass Android restrictions or promise immortal background execution.
- The spec's 30Hz tick, 60fps render, 1Hz Doze tick and continuous Vosk VAD were not measured and contain cadence/CPU contradictions. Do not implement them without a realistic Android lifecycle design and device benchmarks.
- JARVIS HumanCore/StateBus/JarvisEngine ownership is not Friday's FridayEngine/UPA/CapabilityFabric architecture. Do not import a second brain or global bus.
- A fixed presentation state machine can be useful for UI, but it must not become a mandatory cognitive pipeline or permanent owner of emotion/reasoning/action; Friday Vision forbids that.
- Treat the audit's threading, clock, TTS pre-roll, lifecycle, leak, frame-cap and audio-focus ideas as hypotheses to map to Friday's actual production code and benchmark—not as already implemented Friday capabilities.

## 6S. JARVIS fundamental loop and Phase 1 research records — full source read

| Source | Blob SHA | Size | Read |
|---|---|---:|---|
| vault/architecture/JARVIS_FUNDAMENTAL_LOOP_MILESTONE.md | f997099ba1a18dfd3b9f3654c345213d0e4a9cc3 | 9,000 chars | Full |
| vault/architecture/JARVIS_PHASE1_MILESTONE.md | 1ba8a7c5a7dcdd016fdb118a9a1727ef529dc607 | 10,658 chars | Full |
| vault/architecture/JARVIS_PHASE1_IMPLEMENTATION_SUMMARY.md | 1c732d9545fcc1929349a0fba0e5dd4a216aa8d0 | 11,638 chars | Full |
| vault/architecture/JARVIS_PHASE1_ASSET_INVENTORY.md | 9615fcbff187272f83bde8b0c79e2357b50a2e8a | 13,042 chars | Full |
| vault/architecture/JARVIS_PHASE1_CAPABILITY_MATRIX.md | 0214d255a3134bdd418ac8c357eb94a6a16352ff | 16,773 chars | Full |
| vault/architecture/JARVIS_PHASE1_BENCHMARK_REPORT.md | 7826f7c02e5e6b674bfbfb4441e5a5e60ca22573 | 16,107 chars | Full |
| vault/architecture/JARVIS_INTEGRITY_AUDIT.md | 212bc6f96e819e0463d9b528796c5db146edecf4 | 24,455 chars | Full, two chunks |

### Fundamental-loop algorithms and their actual evidence

The Aug 2026 milestone describes a one-directional evolutionary loop: capability-gap detection → universal research (source fact → abstraction → hypothesis → verified) → declarative design/genome → three candidate synthesis strategies (deterministic, cached, heuristic) sharing one generated test suite → disposable mutant habitat → build/test/failure-test → resource benchmark/score → regression gate → archive → atomic promotion/rollback → nervous-system registration. It includes ResourceGovernor admission, watchdog interruption, lifecycle-enforced disposable environments, port-to-port organism composition, deterministic arbitration (priority → confidence → freshness), predictive prewarming (prepare, never execute), durable archive and rollback.

**Critical qualification:** its 423/423 tests and full debug APK were JVM/build evidence only. No LLM was in the loop; the behavior catalog contained only five seeded behaviors; the test called ToolBuilder directly, not a real user request through the production body; the report explicitly says the next step—connect real capability gaps from BodyCoordinator and expand the mechanism catalog—was not done. This is not proof of a working Friday self-evolving Builder or 24/7 autonomy. The JARVIS GlobalNervousSystem and BodyCoordinator are donor code, not Friday's production routers.

### Phase 1 model/voice/memory mechanisms and stale assumptions

The Aug 9–10 inventory/implementation/milestone documents describe a proposed Qwen3-1.7B Q4_K_M local inference engine, Silero VAD, Vosk wake/command, Sherpa Zipformer/Whisper escalation, platform Arabic STT, Piper Arabic/English TTS, AdaptiveContextBuilder, MemoryPromotion, CapabilityRegistry/Arbitrator, InferencePolicyLayer, ResourceGovernor and predictive prewarming.

Transferable ideas:
- VAD gate before STT; confidence-based escalation rather than running every recognizer concurrently.
- MICRO/NORMAL/COMPLEX/SYSTEM compute tiers and adaptive context/token budgets.
- Context scoring by priority, recency, semantic relevance and importance; compress only when over budget.
- Memory promotion tiers IGNORE → SHORT_TERM → SESSION → EPISODIC → SEMANTIC → USER_PREFERENCE → VOCABULARY → IDENTITY, with recurrence, importance, specificity, confidence, contradiction and future-use criteria.
- Capability metadata for RAM/CPU/startup/thermal/battery/latency/language/quality/confidence/state/health/fallback/recovery; lifecycle DORMANT→LOADING→LOADED→ACTIVE→IDLE→SUSPENDED→UNLOADING.
- Lazy model loading, explicit unload/reload, streaming cancellation, TTS registry and per-engine fallback.
- Environment-specific VAD thresholds (quiet/normal/noisy/vehicle/outdoor/custom), predictive warm only from measured access patterns.

**Do not reuse its numbers as measurements.** The matrix explicitly says values are estimates. The benchmark report is a template with all result cells TBD; its 15 physical scenarios and median/P90/P99, CPU/PSS, thermal, GC, battery and audio-quality metrics are useful acceptance methodology, not results. Its proposed self-hosted Pixel 8 runner is not available evidence and is not the owner's phone.

Historical mismatches: the asset inventory recommends Qwen3-1.7B (1.28 GB) while the current Brain Outcome Brief pins Qwen3 0.6B and exact GGUF/ASMBIN hashes; current brain brief controls. The old platform Arabic STT fallback can be network-dependent; current Friday human-side inference must remain offline. The old documents report local model, VAD, Zipformer, Piper and many integrations as code-complete or inferred while also listing native build, assets, wiring and device benchmarks as pending. Treat every such status as historical and revalidate Friday's current production path.

### Integrity-audit technique worth retaining

The Aug 7 JARVIS integrity audit distinguishes alive, partial, dead and unreachable capabilities; traces input→execution→output; detects direct-route bypasses, duplicate session/reflection systems, dead registrations, timeout mismatch, heartbeat starvation, retry loops and dead UI/data. It is a useful audit method, not evidence about Friday. Apply the method to Friday's actual production entry path and durable ledger; do not import its seven JARVIS defects as Friday bugs.

## 6T. JARVIS identity-engine specification — full source read

Source: vault/architecture/JARVIS_IDENTITY_ENGINE_SPEC.md
Blob SHA: 18f628b3cedb2d2dfb8b0c152a19a57101c2971d
Size: 22,261 characters, 247 lines; read in full in two chunks on 2027-01-01. This is JARVIS-specific design law, not automatically Friday's visual authority.

Transferable ideas:
- One identity across phone/tablet: shared state, identical state semantics, visible Waking handoff, no contradictory independent animation loops.
- Reactor as non-human state renderer: energy/light/rhythm, not a face or mascot; no equalizer overlay, generic spinner, badges, progress percentages, gamification or stock sounds.
- Voice-reactive visuals should use real audio amplitude and frequency bands, smoothed with inertia; low-frequency energy drives slower outer motion, high-frequency energy drives fine inner detail. Brief speech pauses retain Speaking at reduced amplitude; only explicit end-of-turn changes state.
- Physical visual continuity: damped transitions, arcs, falloff, energy conservation under degraded states, restrained sound, explicit critical cues only.
- Environmental cues (charging, low battery, network loss) should reuse existing visual language rather than create ad-hoc badges/icons.

Authority boundary:
- The spec fixes exactly eight JARVIS states (Idle, Waking, Listening, Thinking, Speaking, Warning, Critical, Sleep), a reactor's layers and specific lighting/sound laws. Friday's own visual bible and current product requirements must be checked before importing these. The Friday Vision only establishes non-human identity and continuity; it does not automatically adopt JARVIS's exact state taxonomy, palette, or "never fully dark" rule.
- The JARVIS spec's "always visibly alive" requirement may conflict with Android background/Doze/battery constraints. Do not force a 24/7 animation or bypass lifecycle controls; render only while the app/surface is allowed to run and preserve shared identity state durably.

## 6U. JARVIS Phase 1 algorithm research and resource model — full source read

| Source | Blob SHA | Size | Read |
|---|---|---:|---|
| vault/architecture/JARVIS_PHASE1_RESEARCH.md | 56ecd9eeb9f648c57815acc829245383e6bb33a4 | 29,817 chars / 722 lines | Full, two chunks |
| vault/architecture/JARVIS_PHASE1_RESOURCE_MODEL.md | 1a25e0b0da77560b26dc5477dcc28227c8d6881d | 22,931 chars / 587 lines | Full, two chunks |

### Algorithm and optimization catalogue

1. **Local inference:** llama.cpp/GGUF parsing; Q4_K_M/Q5_K_M/Q8_0 block quantization; KV-cache rotation/prefix sharing; optional flash attention; RoPE/ALiBi; grammar-constrained sampling; sliding context; batched/speculative decoding; mmap + madvise; CPU/GPU model splitting; thread affinity; dynamic per-layer quantization. CPU is the reference/default; Vulkan is only enabled after exact-device benchmark showing >1.5x benefit and acceptable thermal stability. Memory bandwidth, KV cache and first-token latency are primary bottlenecks; GPU marketing is not evidence.
2. **VAD:** Silero ONNX LSTM, 512-sample frames at 16kHz, carried 2x128 hidden state, speech probability, adaptive noise-floor threshold, environment profiles, hangover and pre-speech padding. VAD gates expensive STT; uncertain probabilities extend observation rather than forcing a binary decision.
3. **STT arbitration:** Vosk wake/command → Sherpa Zipformer → offline Whisper, with platform recognition only when truly local/available and policy-permitted. Escalate on calibrated low confidence, language mismatch, timeout/error or domain difficulty. Confidence scales differ across recognizers and must be calibrated; do not run all recognizers concurrently by default. Fast LID in the first 1–2 seconds can route Arabic/code-switching.
4. **TTS:** Piper VITS/ONNX with eSpeak phonemization, per-language voice routing, sentence-level streaming, synthesize sentence N+1 while N plays, common-phrase cache, immediate interrupt/queue clear, vocabulary phoneme overrides. Arabic requires normalization/diacritization. System TTS is only an actually-local fallback under offline policy.
5. **Compute policy:** MICRO/NORMAL/COMPLEX/SYSTEM budgets (<50/128/512/variable tokens in the historical proposal). Patterns for obvious stop/yes/no/cancel; classifier/heuristic for ambiguous complexity. This is a resource-admission policy, not a permanent cognitive taxonomy or mandatory semantic pipeline.
6. **Context budget:** always include identity/system contract and current input; prioritize recent turns, retrieve memories by relevance/recency/type/importance, include profile/preferences, lower-priority system state, reserve output tokens; hard cap. Sliding window + hierarchical summaries + retrieval + compression. Summarization is expensive and requires a working local model.
7. **Hybrid memory retrieval:** lexical inverted index → semantic embedding candidates → associative graph/tag/entity/temporal expansion → score fusion/rank/confidence → dedup → context compression. MinHash/SimHash for near duplicates; multilingual/Arabic embeddings must be evaluated. Metrics include retrieval latency and precision@K.
8. **Memory promotion:** IGNORE, SHORT-TERM, SESSION, EPISODIC, SEMANTIC, USER-PREFERENCE, VOCABULARY, IDENTITY. Signals include explicit teaching, recurrence, correction, task relevance, contradiction, future usefulness and emotional salience; promotions need provenance and audit trail.
9. **Resource Governor:** concurrent architecture, selective computation. Historical 7 states: NORMAL, LOW_RAM, HIGH_RAM_PRESSURE, THERMAL_PRESSURE, BATTERY_PRESSURE, BACKGROUND, RECOVERY. Per-capability budgets include RAM, CPU, startup, thermal, battery, latency, quality and priority. Use hysteresis (5% RAM margin), 10s minimum dwell, emergency overrides only for true critical pressure. Constrained-state action order: stop optional work → reduce context/tokens → unload dormant models → stop prewarm → downgrade fallbacks → throttle visuals. Recovery is lazy; do not eagerly reload everything.
10. **Predictive prewarming:** speech-end can warm the LLM, generation-start can preload TTS, measured presence/foreground can warm critical paths; budget speculative work (historical proposal: max 10% RAM/5% CPU) and auto-cancel under pressure. Prewarm prepares only; it never executes a user action.
11. **Capability registry:** declarative capability metadata includes dependencies, model, RAM/CPU/startup/thermal/battery, latency, language, quality, measured confidence, lifecycle state, health, fallback and recovery strategy. Registry is an index, not another executor/brain.

### Measurement and status caveats

The resource model's 8GB/5.5GB available baseline, 5.5GB budget, 2GB max model, per-capability RAM/CPU, idle-unload timers and latency targets are estimates from an August 2026 generic device profile. They are not Friday handset measurements. The benchmark report remains a template; all physical results were TBD. Its required measurements include cold/warm load, first token, tokens/s, peak/average RAM, CPU, thermal, cancellation, STT latency/WER proxy, TTS first-audio/interruption, VAD false positives/negatives, memory precision@5, persistence, visual frame-time p99, cold/warm app start, background recovery and low-battery/thermal degradation.

The current Friday Brain Outcome Brief supersedes the donor's Qwen3-1.7B target and generic budgets with its pinned Qwen3 0.6B artifact, exact GGUF/ASMBIN verification, 1,536MiB Android reserve, 512MiB worker allowance and physical RMX3472 admission tests. Do not port estimated numbers or call the research algorithms production without current source wiring and measured device evidence.

## 6V. JARVIS engineering handoff — full source read

Source: vault/architecture/JARVIS_ENGINEERING_HANDOFF.md
Blob SHA: bd1059305d64dbf87932c2e610b2150b0b633528
Size: 64,433 characters, 785 lines; read in four chunks on 2027-01-01. Snapshot 2026-08-07; JARVIS is a separate donor project, not Friday's runtime.

Key transferable lessons:
- Separate fast acknowledgement from slow model reasoning; never let long inference block immediate user feedback. Pre-render acknowledgement audio, rate-limit it and surface preload failure.
- Rule-first intent routing for obvious micro/refusal/continue/tool cases; only invoke the model when ambiguity or complexity warrants it. Refusals are deterministic and not generated.
- Durable task/session continuity must survive process restart; task memory is separate from personality/identity state and has explicit ownership.
- One worker thread for thread-bound SQLite; never call a DB-owning HumanCore from arbitrary HTTP handler threads. Distinguish UI/presence event bus from cognitive event stream.
- A runtime scheduler owns bounded queue, backpressure, timeouts, cancellation, metrics, resource monitoring and health. It executes capabilities but does not own task meaning or identity. Friday already has ObjectiveExecutionLedgerStore/WorkManager/UPA; do not add a second scheduler.
- Capability registry wraps tools with schema, permission, timeout, retry, health and typed ToolResult. Every failure is represented, not thrown away. Retries must be bounded and only for idempotent/retryable errors.
- Config-driven model registry should have one endpoint/model authority; the handoff itself admits the frozen body still had two endpoint sources. Friday must keep ModelManager as its one model lifecycle authority.
- Offline honesty: model-down means explicit unavailable/soft failure; tool failure is reported; unknown battery/state remains unknown; no fabrication.
- Tool execution, self-modification and privileged writes require an independent human approval gate; an existing but unused DecisionGate is not a working safety boundary.
- Loopback-only HTTP without auth is acceptable only for strictly private same-process/same-device surfaces; CORS * and unauthenticated POST endpoints still need an explicit threat model.
- New code should be hermetic with fake model, temporary DB and ephemeral HTTP ports; physical live-model tests are separate acceptance.
- A "live body" outside Git has no rollback/history and must be mirrored or removed from production authority. Friday's source repository and signed CI artifacts must remain canonical.

Non-transferable/obsolete JARVIS details:
- The handoff describes a Termux+proot Python web body and a separate, parallel Kotlin Android app; the actual JARVIS live body was outside its Git repo. This is not Friday's Android-only product architecture.
- JARVIS HumanCore, Cognitive Gateway, JRE Runtime, Reactor state bus, jarvis.db, cognitive.db, llama-server endpoint and 12-state Companion Core must not be imported as a second Friday brain, memory or scheduler.
- Its Android voice pipeline was disabled and its screen tool used raw Shizuku sh -c; that is not an acceptable Friday production capability.
- The document's model registry aspirations for GitHub Models/Groq/NVIDIA NIM/HF Space are incompatible with the current zero-vendor inference policy.
- Its 38 cognitive +45 runtime Python tests (83 total) are JARVIS tests, not Friday tests or Friday Builder evidence.

## 6W. Full-inspection objective and superseded build-plan pointer — full source read

### Claude full-inspection objective

Source: .ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md
Blob SHA: bc1107918389b4142b5bc93e5070194a8d7a27e3
Size: 5,571 chars, 45 lines; read in full on 2027-01-01.

This is the explicit owner objective for an evidence-based inspection surface: identity/version/revision/manifest/grants; paginated phone read surfaces; every repository object/comment/review/release/workflow/job/log/artifact/commit; every source directory/module/native/build/manifest/permission/resource/dependency/plan/spec/objective/ledger/doc/test; assertion quality and production reachability; cross-check installed revision vs main and CI SHA vs tested source. It requires page-aware reads, bounded line ranges, read-only operations behind existing grants, secret redaction, no shell/arbitrary file access/signing privileges, and an honest found/examined/not-examined ledger.

Acceptance includes live credential permission checks (401/403/404/rate limits), all page families, full CI, signed in-place update without data loss, installed skill reload, and exact reasons for inaccessible surfaces. It explicitly says GitHub artifact ZIP contents cannot be inspected through the current surface; metadata alone is not artifact-content examination. The former Railway deployment-success criterion is now blocked by the live Railway service being offline; do not claim it passed. The current dedicated audit branch audit/friday-sourcebook-20270101 replaces the historical audit/friday-full-coverage-20261221 branch.

### Friday build-plan pointer

Source: .ralph/FRIDAY_BUILD_PLAN.md
Blob SHA: 9b75c0ccf6738078bacb5723c34a804a9d4d71d3
Size: 1,522 chars, 17 lines; read in full.

This is deliberately a superseded pointer. The only active delivery route is .ralph/FRIDAY_DELIVERY_PLAN.md; current owner instruction, VISION, OWNER_WORDS and FRIDAY_VISION_CONTRACT govern. Do not revive old stage lists, dates, branch names, PR numbers or assistant-authored roadmaps. The current user's sequencing instruction for this pass is sourcebook first, plan arrangement only after reading.

## 6X. Historical JARVIS milestone reports — full source set read

All 11 indexed milestone reports below were read in full on 2027-01-01. They are separate JARVIS prototypes/milestones, not Friday production evidence.

| Source | Blob SHA |
|---|---|
| vault/agent-logs/BODY_FAILURE_SURFACE_MILESTONE_REPORT.md | cc851001441bbb5dd362228b62cfa9e08b65cde5 |
| vault/agent-logs/BODY_GENOME_EVOLUTION_MILESTONE1_REPORT.md | 4724e84735d795ebc62af4d5a5b36b672d460367 |
| vault/agent-logs/BODY_NERVOUS_SYSTEM_MILESTONE1_REPORT.md | dd623748ca09b9fa314fb84b918bb21f01f32c6d |
| vault/agent-logs/CONSCIOUSNESS_GATEWAY_MILESTONE1_REPORT.md | c5ec0800a2244c2df98f00627fc316321a20f776 |
| vault/agent-logs/JARVIS_OS_MILESTONE1_REPORT.md | 8992d67871175bbf526825d2ce906754072ab81f |
| vault/agent-logs/JRE_MILESTONE1_REPORT.md | d565f6d81f6b915ec9e2d5083cf378dfdf1d3573 |
| vault/agent-logs/WEB_FIRST_SHELL_MILESTONE1_REPORT.md | b9e79aa1afdd52d309627c1d3611470e1e61ef48 |
| vault/agent-logs/WEB_FIRST_SHELL_MILESTONE2_REPORT.md | 78fc28a4694378dd0af4a41d83fbc1f62cf08b29 |
| vault/architecture/MILESTONE_REPORT_cognitive_continuity.md | d9cd84f96e12d0f7b15635d58425a75adc585287 |
| vault/architecture/MILESTONE_REPORT_execution.md | e5db18c1ae7629ec5654abce998cc39f7bb1e3db |
| vault/architecture/MILESTONE_REPORT_immune_resilience.md | 7d8333725bb3cadcfa577b64462b0992ac727a3c |

### Reusable mechanisms and evidence boundaries

- Failure Surface: health states, heartbeat, watchdog, fault classification, circuit breakers, recovery proposals and failure ledger. The milestone's state and health data are in-memory and its recovery code runs in the same process; it cannot recover a dead Friday Core. It is not an independent immune supervisor.
- Genome Evolution: versioned declarative capability specifications, bounded mutation/candidate generation, test-before-promote, regression gate, rollback and provenance. The milestone's candidate synthesis is deterministic/template-driven, not a real model-backed self-repair cycle.
- Nervous System: central coordination, resource-aware admission, capability arbitration, bounded task queues, lifecycle and predictive prewarming. This is JARVIS architecture; Friday must reuse FridayEngine/UPA/CapabilityFabric/ResourceGovernor rather than add a parallel router.
- Consciousness Gateway: separates HumanCore from an external intelligence/tool interface. Its external provider path is incompatible with current local-only inference policy; the typed capability boundary is the transferable part.
- JARVIS OS/JRE: layered perception/cognition/execution/memory/security/evolution and a runtime/task/plugin manager. The milestone tests were JVM/build tests and did not establish an Android OS, process isolation, production plugin execution or Friday integration. Friday Vision also rejects fixed permanent cognitive ownership.
- Web-first shell milestones: local browser shell, loopback service, WebSocket/SSE and visual reactor; useful for single state authority, explicit lifecycle and honest status, but not Friday's Android app shell.
- Cognitive continuity: durable state/event history and recovery are useful, but the report's tests do not prove causal developmental learning. Experience must change future held-out behaviour after restart, with replay-blocked and mechanism-off controls.
- Execution milestone: typed action, policy gate, deadlines, cancellation, retries, result evidence and recovery are reusable. Its own limitations deferred production synthesis, real test/benchmark execution, environment backends and Android registration; it was not a complete Builder.
- Immune resilience: fault classification, escalation, health snapshots and recovery strategies are useful, but process-local monitoring shares the main app's failure domain. Friday's independent recovery objective remains open.

All test counts in these milestone reports (including 164, 369, 423 and individual 22/23-test milestones) belong to JARVIS modules and must never be counted as Friday tests, Builder acceptance or phone verification. The vault corpus rules govern donor reuse: provenance/license/limitations, Friday-native integration, production entry-point reachability and relevant-host evidence are mandatory.

## 6Y. ChatGPT Plan Seat design — full source read, currently prohibited

Source: docs/CHATGPT_PLAN_SEAT.md
Blob SHA: 3af1e9a99a4ad092c0224291ceca3e8f5ce81665
Read in full on 2027-01-01.

This design implements ChatGPT-plan OAuth as an external inference Seat, not as a ChatGPT client invoking Friday's tools. It uses SIWC dynamic-agent registration, system-browser loopback callback, state/nonce/PKCE S256, OpenID discovery endpoint-origin validation, JWKS RS256 ID-token verification, direct-plan scope gating, encrypted Android Keystore credential storage, serialized refresh-token rotation, remote revocation, Responses API with store=false/stream=true and response.completed acceptance, PUBLIC + externallyShareable data gate, background consent default-off, no paid API fallback, and external replies as untrusted advisory input. Tests mock token/JWKS, consent, data-class rejection, request flags, stream completion and rate-limit behaviour; real account authorization/model availability remained owner acceptance.

**Current policy:** this is an external vendor inference account and hosted Responses API. It is prohibited by the current zero-vendor-account/on-device-only project constraint. PR #703 is merged and disables the production Seat/provider registration and sign-in UI. Do not reactivate it or use the OAuth credentials. This is distinct from the Vision's optional ChatGPT/Claude external-client concept, where those apps call Friday's typed, permission-controlled capabilities; client use does not make them Friday's inference brain.

Reusable security ideas only if policy ever changes: explicit independent identity/use/background grants; scope check before token access/network; public-data-only classification; encrypted rotating credentials; strict issuer/audience/nonce/expiry verification; stream completion before accepting output; external output always untrusted; honest rate limits and no hidden paid fallback.

## 6Z. JARVIS Human Core specification — full source read

Source: vault/architecture/JARVIS_HUMAN_CORE_SPEC.md
Blob SHA: 1c8159d734528e1be0eb5d129f340208f356b264
Size: 107,757 characters, 1,008 lines; read in four chunks on 2027-01-01. This is a detailed JARVIS subsystem specification, not a Friday architecture mandate.

### Valuable algorithms and distinctions to preserve as candidates

- **Bounded exponential decay:** fast state moves toward a baseline as baseline + (old − baseline) × decay_factor^elapsed_units. One shared, parameterized decay implementation is preferable to unrelated ad-hoc decay curves.
- **Evidence-weighted learning with shrinking learning rate:** slow traits update by learning_rate × (observation − current) × confidence; learning rate decreases with accumulated evidence so early observations move faster and later changes stabilize. Every update needs provenance and a bounded range.
- **Two-key veto:** a veto/soften requires both a triggering state and a loggable reason. No silent action/response veto.
- **Separate timescales and stores:** immutable-by-default identity/values; slow evolving character/preferences; fast ephemeral affect; durable relationship history; world facts stored separately. Explicit user preferences apply immediately, inferred preferences update cautiously.
- **World memory vs relationship memory discriminator:** would the fact still be true if Friday and the owner had never met? If yes, world memory; if it describes their interaction/bond, relationship memory. Never duplicate world memory in a second subsystem.
- **Confidence-aware perception:** affect or social-state estimates are structured hypotheses with confidence and explicit UNKNOWN/insufficient-data; heuristic signals can bound a model classifier; low confidence must not force a guess.
- **Baseline deviation:** compare a user's current communication signals to their own running mean/spread, not a universal norm; return insufficient-data for new/uncertain baselines.
- **Trust vs familiarity:** knowing someone and trusting a specific recommendation/action are different axes. Trust-damaging evidence may outweigh positive evidence, but this is a research candidate requiring anti-manipulation review; do not use relationship scores to bypass permissions or safety.
- **Saturating accumulation:** bond/history depth plateaus instead of growing without bound; long absence may apply bounded decay, but history loss must be disclosed rather than fabricated.
- **Explicit preference precedence:** explicit current preference > inferred preference > default style. Style transformation must preserve facts; a separate verifier checks authenticity and boundaries.
- **Honest presence:** if background execution evidence is unavailable, default to away/no background activity. Never claim continuous attention or thinking without a recorded running task.
- **Proactive behavior gate:** evidence, relationship context, permission, presence and per-class cooldown/frequency caps; default to not eligible when uncertain. No intrusive background messaging.
- **Cross-device conflict strategies:** immutable audited records require explicit reconciliation; slow scalars can confidence-weight merge; fast ephemeral state can use timestamp LWW; append logs union+dedup; explicit preferences use latest timestamp. These are candidate sync strategies, not proof Friday currently syncs.
- **Durability tiers:** identity/authorization roots highest, durable relationship/preferences high, learned summaries moderate, mood/presence/cache ephemeral. Data loss must be explicit and recoverable where required.
- **Authenticity regression:** tests should tempt fabricated memory, relationship depth, background activity and capability claims, and compare them to durable evidence. Long-horizon simulation should test bounded, explainable adaptation after restart.

### Explicit non-transfer / conflicts with Friday Vision

- The document defines a fixed Human Core hierarchy, sole module ownership, a mandatory Perception → Reasoning → Expression → Integration pipeline and one Human Core State Bus. Friday Vision rejects fixed cognitive ownership and mandatory cognitive pipelines. These may be studied as implementation patterns only; do not create a second Friday brain, bus or pipeline.
- The JARVIS Identity Kernel is nearly immutable and conversationally unwritable. Friday must preserve owner control and legitimate identity development; use protected-floor integrity and explicit revision audit, not an unchangeable identity.
- Mood is a functional state estimate, not proof of subjective feelings. Friday must not claim feelings or consciousness based on these data structures.
- Internal Dialogue is a private generated narrative in this donor spec. Do not create or expose raw chain-of-thought. Friday may retain concise, factual, provenance-backed state summaries and self-review evidence only.
- The spec uses Turso/libSQL and optional external model calls (HF Space, GitHub Models, Groq, NVIDIA NIM). These are not Friday dependencies under current local-only policy. All continuity required by Friday must work offline.
- Its relationship trust/bond scoring and proactive behavior can be manipulative if treated as engagement optimization. Do not use them to maximize interaction, simulate attachment or bypass owner permission. Only adopt measurable, owner-beneficial, opt-in behavior with transparent controls.
- The spec is not code or production proof. Its own acceptance criteria require every store, module, sync rule and long-horizon test to exist; none of that is established for Friday by reading this document.

## 6AA. JARVIS Voice Organism research — full source read

Source: vault/architecture/JARVIS_VOICE_ORGANISM_SPEC.md
Blob SHA: ee5cc394ca42f0100006f62ac36344f4213af49b
Size: 54,733 characters, 601 lines; read in three chunks on 2027-01-01. This is a JARVIS Voicebox-derived research/specification, not Friday implementation evidence.

### Mechanisms worth preserving as candidates

- **Crash isolation:** put crash-prone native voice engines in a dedicated Android process; supervise Binder death and rebuild from a declarative environment recipe. A process boundary contains native faults better than try/catch or in-process circuit breakers.
- **Serialized inference:** one native voice inference worker to prevent TTS starving VAD/KWS/STT; prioritize wake-word/KWS, interactive STT, TTS reply, then background transcription. Keep budgets inside ResourceGovernor.
- **Lazy model lifecycle:** load only on first use; explicit loaded state, progress, unload, size switch and release on suspend. A model is a resource, not a permanent resident.
- **Capability metadata:** per-provider languages and per-language quality, sample rate, supported voices, cloning/streaming/instruct flags, runaway/trim behaviour, startup cost, model size and failure modes. Choose from measured capability data, not hard-coded language branches.
- **Voice identity:** durable named profiles with preset/cloned/designed type, samples, engine defaults, personality/prosody reference, effects chain and provenance. Content-addressed voice-prompt cache keyed by reference audio + transcript; corrupt cache entry is deleted and recomputed.
- **Long-form audio:** sentence/abbreviation/CJK-aware chunking, short-text fast path, per-chunk deterministic seed variation, equal-power crossfade, EOS-runaway detection (speech → long silence → speech), bounded split-and-retry, tail-noise trim. Only enable runaway retry for providers that exhibit the measured failure signature.
- **DSP:** typed effects chain (gain/compressor/EQ/high/low-pass/pitch/reverb/delay/chorus) with parameter bounds, per-profile presets, preserve original audio and version processed output separately.
- **STT cleanup:** collapse repeated-word/substring hallucination loops before refinement; flag-driven cleanup preserving technical terms; few-shot examples as real chat turns rather than inline system prompt for small models.
- **Voice/identity separation:** expression layer emits a typed ProsodyHint (warmth, urgency, formality, pace); voice capability maps it to supported engine/voice/rate/pitch/SSML. Voice owns sound; identity/expression owns meaning and style. No circular imports.
- **Typed contracts:** VoiceSynthesisRequest/Result and VoicePerceptionRequest/Result include profile, language, provider, streaming, priority, provider ID, latency, duration, confidence and provenance; body calls the contract, not engine classes.
- **Failure/recovery:** orphan generation jobs become terminal after process shutdown; queue cancellation distinguishes queued vs running; event pub/sub is bounded/drop-oldest and cannot break generation; restart rebuilds from recipe and falls back to the next valid provider.
- **Promotion loop:** each provider candidate has a baseline, measurable objective, threshold, resource budget, crash soak, interruption, long-text, cold-start and recovery tests; failed habitat is destroyed, recipe/version/rollback record survives.

### Non-transfer and policy boundaries

- The source studies Voicebox (Python/FastAPI/Tauri/PyTorch) as research only; it explicitly says not to install/copy Voicebox. Its Python/PyTorch multi-engine stack is too heavy for the phone by default.
- The JARVIS design proposes a dedicated :voice process with 512MB budget and local Piper/Vosk/Sherpa/Silero; those numbers/models are not Friday measurements and must be revalidated against the actual phone.
- Its platform SpeechRecognizer/cloud fallback and optional remote worker conflict with Friday's current local-only inference requirement. Use only verified on-device/offline engines.
- It defines a VoiceOrganism and a second CapabilityRegistry/Router/ResourceController in JARVIS. Friday must use its existing FridayEngine/CapabilityFabric/ModelManager/ResourceGovernor and avoid duplicate scheduler/brain/registry authorities.
- It says JARVIS HumanCore should emit prosody hints, but Friday Brain Outcome Brief currently freezes voice implementation during the neural brain phase unless voice blocks the integrated turn. Do not let this donor spec reorder the current brain phase.
- The donor's "voice identity" and personality rewrite must not become fabricated subjective feelings, voice cloning without explicit rights/consent, or a new fixed cognitive owner. Any cloning requires a clear consent/provenance/license boundary.
- Current Friday voice acceptance still requires actual Egyptian Arabic/mixed Arabic-English audio corpus, WER/false activation, first-audio, barge-in/interrupt, p50/p95 latency, CPU/RAM/battery/thermal, process-death recovery and physical handset evidence. This JARVIS document does not supply those Friday results.

## 6AB. Live Friday model/OmniRoute production-path trace — current main

This trace was performed against current main after PR #703 and #702 merged.

### One local model authority

- Production root: mobile/app/src/main/java/ai/friday/assistant/onefriday/TurnPathAssembly.kt.
- TurnPathAssembly.assemble creates exactly one ModelManager, one ResourceGovernor and one LatencyPipeline. It obtains stores.modelBackend() and injects that backend into ModelManager; comments explicitly say no cloud adapter is supplied to human conversation.
- Android production backend is ProcessIsolatedModelBackend, a Messenger IPC proxy to InferenceService in the isolated :inference process. It tracks process epochs/handles, invalidates on Binder/process death, streams token events over bounded IPC channels, supports cancellation, point embeddings and worker telemetry. The native model weights/JNI handles do not enter the UI process.
- LocalInferenceEngine.kt is explicitly a legacy local-model adapter retained for tests/tools; TurnPathAssembly says Android production uses ProcessIsolatedModelBackend. Do not wire LocalInferenceEngine as a second inference path. Its old Qwen3-1.7B GGUF defaults also conflict with the current Brain Brief's pinned Qwen3 0.6B ASMBIN target.
- ModelManager is the local model lifecycle/admission authority. It uses the existing backend, ResourceGovernor, selected-model store, adapter manifest and live host clock; it exposes model generation/wake/release/status APIs. Friday's human conversation must remain offline.

### Builder model path — the hard blocker

- TurnPathAssembly creates two separate CloudModelRouter instances: one for machine-side cloud reasoning and one for the Builder's cost-constrained provider pool. This was deliberate separation from human conversation, but it leaves Builder dependent on an external-provider interface.
- ObjectiveBuilderCandidateExecutor consumes the Builder CloudModelRouter and returns a blocked/resumable result when no provider completes. It has no local ModelManager adapter.
- PR #703 merged and makes ExternalProviderPolicy.ALLOW_EXTERNAL_MODEL_PROVIDERS false; AndroidPlatformPorts.cloudProviders() therefore returns an empty list. BuilderCloudProviderPolicy.configuredProviders() also returns no vendor providers. The general and Builder cloud pools are empty. This is correct under current policy but means Builder cannot do model-backed synthesis.
- PR #702 merged and gives OmniRouteCloudProvider a precise empty-pool diagnostic: the historical adapter is pinned to auto/subscription, external providers are disabled, and the local ModelManager is not connected. It does not implement that connection.
- Do not simply put ModelManager behind a second ModelProvider/ModelManager instance. A compliant BuilderLocalModelAdapter must delegate to the already-created local ModelManager (or a narrowly scoped typed interface over that same authority), preserve resource admission, cancellation, token limits, telemetry and provenance, and keep Builder task prompts isolated from user conversation memory unless explicitly required. The adapter needs a distinct Builder request contract and tests for local-only provider identity, no network, resource rejection, cancellation, output bounds and task-resume semantics.

### Embedded OmniRoute runtime — local server exists, local inference route does not

- OmniRouteRuntimeService runs in Android process :omniroute, launches one embedded Node runtime, creates private data/home/temp/cache directories and binds API/dashboard/WebSocket endpoints to loopback. It is a foreground service with START_STICKY, not an immortal 24/7 guarantee; Android/OEM lifecycle, force-stop and battery restrictions still apply.
- OmniRouteNodeRuntime owns Node Mobile lifecycle. The embedded server can be health-checked independently of model inference.
- OmniRouteCloudProvider is a local HTTP client to Friday's 127.0.0.1:20128 endpoint and encrypts its local runtime API key with Android Keystore. But its model is fixed to auto/subscription; it is not a local model provider and must remain unregistered under current policy.
- The emulator test from PR #702 observed /v1/models HTTP 200 with an empty catalogue and chat/completions 404 model_not_found/no_executable_targets. That is a healthy server with no executable model, not successful inference.
- No authenticated bridge from the :omniroute Node process to the one existing ModelManager/InferenceService has been implemented. Therefore "Friday OmniRoute" (OmniRoute serving Friday's own local model) is not complete.

### Architecture decision still to make after full plan reading

Compare two compliant options using measured complexity/value:
A. Direct BuilderLocalModelAdapter → existing ModelManager (simplest, fewer processes and network surfaces).
B. OmniRoute local provider plugin → authenticated loopback bridge → existing ModelManager (only if OpenAI-compatible clients, model routing, tool ecosystem or other measured capabilities justify the additional IPC/HTTP surface).

Both must use the same ModelManager and ResourceGovernor; neither may load a second copy of the model, create another cognitive identity, or depend on external subscriptions. A local model must first pass the Brain Brief's exact artifact, memory-admission and physical inference gates. Until then, adapter tests can use fakes, but product Builder remains BLOCKED.

## 7. Repository source corpus index

The following 64 Markdown files were discovered from the live recursive main tree using plan/spec/vision/roadmap/objective/handoff/research/decision/delivery/architecture/milestone/outcome/ledger filename matching. Blob SHAs bind the index to this snapshot.

| # | Authority group | Source path | Blob SHA | Link |
|---:|---:|---|---|---|
| 1 | 0 | .ralph/FRIDAY_DELIVERY_PLAN.md | d2a776801e96811100d18510cefb36a7c671b5a7 | [open](https://github.com/mhw77655-hue/Friday/blob/main/.ralph/FRIDAY_DELIVERY_PLAN.md) |
| 2 | 1 | .ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md | da1fea2d9c506e4cd3c44e3067e508360ed2a110 | [open](https://github.com/mhw77655-hue/Friday/blob/main/.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md) |
| 3 | 2 | .ralph/VISION.md | 80f2b21edfb4774c52e833484af38986c1e252e4 | [open](https://github.com/mhw77655-hue/Friday/blob/main/.ralph/VISION.md) |
| 4 | 4 | 2026-12-12-end-of-year-delivery.md | af3863b5726c322125179a4f9f39ef2fefe28fad | [open](https://github.com/mhw77655-hue/Friday/blob/main/2026-12-12-end-of-year-delivery.md) |
| 5 | 4 | Friday-End-of-Year-Delivery-Report.md | af3863b5726c322125179a4f9f39ef2fefe28fad | [open](https://github.com/mhw77655-hue/Friday/blob/main/Friday-End-of-Year-Delivery-Report.md) |
| 6 | 4 | mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md | d2a776801e96811100d18510cefb36a7c671b5a7 | [open](https://github.com/mhw77655-hue/Friday/blob/main/mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md) |
| 7 | 4 | vault/agent-logs/BODY_FAILURE_SURFACE_MILESTONE_REPORT.md | cc851001441bbb5dd362228b62cfa9e08b65cde5 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/BODY_FAILURE_SURFACE_MILESTONE_REPORT.md) |
| 8 | 4 | vault/agent-logs/BODY_GENOME_EVOLUTION_MILESTONE1_REPORT.md | 4724e84735d795ebc62af4d5a5b36b672d460367 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/BODY_GENOME_EVOLUTION_MILESTONE1_REPORT.md) |
| 9 | 4 | vault/agent-logs/BODY_NERVOUS_SYSTEM_MILESTONE1_REPORT.md | dd623748ca09b9fa314fb84b918bb21f01f32c6d | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/BODY_NERVOUS_SYSTEM_MILESTONE1_REPORT.md) |
| 10 | 4 | vault/agent-logs/CONSCIOUSNESS_GATEWAY_MILESTONE1_REPORT.md | c5ec0800a2244c2df98f00627fc316321a20f776 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/CONSCIOUSNESS_GATEWAY_MILESTONE1_REPORT.md) |
| 11 | 4 | vault/agent-logs/JARVIS_OS_MILESTONE1_REPORT.md | 8992d67871175bbf526825d2ce906754072ab81f | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/JARVIS_OS_MILESTONE1_REPORT.md) |
| 12 | 4 | vault/agent-logs/JRE_MILESTONE1_REPORT.md | d565f6d81f6b915ec9e2d5083cf378dfdf1d3573 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/JRE_MILESTONE1_REPORT.md) |
| 13 | 4 | vault/agent-logs/WEB_FIRST_SHELL_MILESTONE1_REPORT.md | b9e79aa1afdd52d309627c1d3611470e1e61ef48 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/WEB_FIRST_SHELL_MILESTONE1_REPORT.md) |
| 14 | 4 | vault/agent-logs/WEB_FIRST_SHELL_MILESTONE2_REPORT.md | 78fc28a4694378dd0af4a41d83fbc1f62cf08b29 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/agent-logs/WEB_FIRST_SHELL_MILESTONE2_REPORT.md) |
| 15 | 4 | vault/architecture/MILESTONE_REPORT_cognitive_continuity.md | d9cd84f96e12d0f7b15635d58425a75adc585287 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/MILESTONE_REPORT_cognitive_continuity.md) |
| 16 | 4 | vault/architecture/MILESTONE_REPORT_execution.md | e5db18c1ae7629ec5654abce998cc39f7bb1e3db | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/MILESTONE_REPORT_execution.md) |
| 17 | 4 | vault/architecture/MILESTONE_REPORT_immune_resilience.md | 7d8333725bb3cadcfa577b64462b0992ac727a3c | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/MILESTONE_REPORT_immune_resilience.md) |
| 18 | 5 | .ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md | bc1107918389b4142b5bc93e5070194a8d7a27e3 | [open](https://github.com/mhw77655-hue/Friday/blob/main/.ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md) |
| 19 | 5 | .ralph/FRIDAY_BUILD_PLAN.md | 9b75c0ccf6738078bacb5723c34a804a9d4d71d3 | [open](https://github.com/mhw77655-hue/Friday/blob/main/.ralph/FRIDAY_BUILD_PLAN.md) |
| 20 | 5 | docs/architecture/REMOTE_ADB_CLAUDE_INTEGRATION.md | 453cc1969f0834eaff3d17e4132cde80adfbc19a | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/architecture/REMOTE_ADB_CLAUDE_INTEGRATION.md) |
| 21 | 5 | docs/architecture/REMOTE_TABLET_ADB_DECISION.md | a48afb306b6efdf0fe0445fce394ce99801977a3 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/architecture/REMOTE_TABLET_ADB_DECISION.md) |
| 22 | 5 | docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md | 2a85d8220aef8cead7dcb129c33e54f50cba40e1 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md) |
| 23 | 5 | docs/architecture/REMOTE_UI_PERCEPTION_ACCURACY.md | 4ed27a1f5f40be0b999b96d11eb5a28661c2d190 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/architecture/REMOTE_UI_PERCEPTION_ACCURACY.md) |
| 24 | 5 | docs/architecture/UNIVERSAL_CHAT_VOICE_TABLET_CONTROL.md | 8374c3fb6ec085e9b37e67833212fba2d01ae781 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/architecture/UNIVERSAL_CHAT_VOICE_TABLET_CONTROL.md) |
| 25 | 5 | docs/CHATGPT_PLAN_SEAT.md | 3af1e9a99a4ad092c0224291ceca3e8f5ce81665 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/CHATGPT_PLAN_SEAT.md) |
| 26 | 5 | docs/FRIDAY_ARCHITECTURE_TRUTH_AUDIT.md | 9756f3009b28b641afd6fab0c5647b6a6980adf2 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_ARCHITECTURE_TRUTH_AUDIT.md) |
| 27 | 5 | docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md | b7d1b9cdcaa5729c03483e99babc507052c2c089 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md) |
| 28 | 5 | docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md | a8c061b7ae4f082168680e19cbe213d2bce5e101 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md) |
| 29 | 5 | docs/FRIDAY_LANGUAGE_AND_FORMAL_METHOD_RESEARCH.md | 7fb4f5a73fa881a6fa78b028e7a99fbd33be7226 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_LANGUAGE_AND_FORMAL_METHOD_RESEARCH.md) |
| 30 | 5 | docs/FRIDAY_LAYA_AND_ARCHITECTURE_RESEARCH_AUDIT.md | 94f3d7e746716e5e1a08fe771db2c303842704f9 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_LAYA_AND_ARCHITECTURE_RESEARCH_AUDIT.md) |
| 31 | 5 | docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md | da0bf4ade854afd61b7edc00099a17259ce1659b | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md) |
| 32 | 5 | docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md | 7ba30a7f88c0cfc8b7ab5da7d8ada26ff1a44e88 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md) |
| 33 | 5 | docs/FRIDAY_VISION_CONTRACT.md | aa11d357960b3cbffed07b1a69fc87c19b3fa072 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/FRIDAY_VISION_CONTRACT.md) |
| 34 | 5 | docs/OBJECTIVE_1_ADVERSARIAL_VALIDATION_PLAN.md | cdfe2605f6914e34443c8822b9b3af5d375f4aad | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/OBJECTIVE_1_ADVERSARIAL_VALIDATION_PLAN.md) |
| 35 | 5 | docs/OBJECTIVE_1_BUILDER_CANDIDATE.md | 38085cf28e8b24ea0ad0786ae7decc6999da5658 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/OBJECTIVE_1_BUILDER_CANDIDATE.md) |
| 36 | 5 | docs/OBJECTIVE_1_EXECUTION_RETROSPECTIVE.md | 814acde429cb1292254f6608964b86de4564e941 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/OBJECTIVE_1_EXECUTION_RETROSPECTIVE.md) |
| 37 | 5 | docs/OBJECTIVE_1_FOUNDATION_ACCEPTANCE.md | 72bf635c8b0f54e197dd48184eef86cc5c183383 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/OBJECTIVE_1_FOUNDATION_ACCEPTANCE.md) |
| 38 | 5 | docs/OBJECTIVE_1_SOURCE_AUDIT_TRIAGE.md | 948b1808a03a6fbbeb0692d9f7a296edad5827a5 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/OBJECTIVE_1_SOURCE_AUDIT_TRIAGE.md) |
| 39 | 5 | docs/superpowers/plans/2026-12-01-friday-mcp-capability-contract.md | c2c82f42ae1160c8ecf6d1cdb34fd8d195e8b808 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/superpowers/plans/2026-12-01-friday-mcp-capability-contract.md) |
| 40 | 5 | docs/superpowers/plans/2026-12-10-friday-december-completion.md | 5e028168ecc8b3e0609e6a6b16c3b0d236e87cc6 | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/superpowers/plans/2026-12-10-friday-december-completion.md) |
| 41 | 5 | docs/superpowers/plans/2026-12-10-resident-reclaim-raw-memory-pressure.md | ca556db8327450dc0bb62e635067aa3cc74de5db | [open](https://github.com/mhw77655-hue/Friday/blob/main/docs/superpowers/plans/2026-12-10-resident-reclaim-raw-memory-pressure.md) |
| 42 | 5 | mobile/app/src/main/assets/friday/FRIDAY_BRAIN_OUTCOME_BRIEF.md | da1fea2d9c506e4cd3c44e3067e508360ed2a110 | [open](https://github.com/mhw77655-hue/Friday/blob/main/mobile/app/src/main/assets/friday/FRIDAY_BRAIN_OUTCOME_BRIEF.md) |
| 43 | 5 | vault/architecture/COMPANION_CORE_IMPLEMENTATION_PLAN.md | 14ae6d15beae15cecd97d5dfa1142c16c9efb9fd | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/COMPANION_CORE_IMPLEMENTATION_PLAN.md) |
| 44 | 5 | vault/architecture/COMPANION_CORE_SPEC.md | df14874e7213a808b540eb25f56dd33b97d4145f | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/COMPANION_CORE_SPEC.md) |
| 45 | 5 | vault/architecture/WEB_FIRST_SHELL_PLAN.md | 0b4197b60999694abbe903da53af879df0349f80 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/WEB_FIRST_SHELL_PLAN.md) |
| 46 | 5 | vault/RESEARCH_CORPUS_RULES.md | ad589d7bba9098da194fc5b6cf08f4092363afe3 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/RESEARCH_CORPUS_RULES.md) |
| 47 | 5 | vault/reviews/COMPANION_CORE_PLAN_AUDIT.md | e9bbc2e01a071bb97d7f3b691b111714e6936bdf | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/reviews/COMPANION_CORE_PLAN_AUDIT.md) |
| 48 | 5 | vault/reviews/COMPANION_CORE_PLAN_FIX_REPORT.md | 3c46760dd6dbd6597860b202d5ce80e1048c5d0d | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/reviews/COMPANION_CORE_PLAN_FIX_REPORT.md) |
| 49 | 6 | vault/architecture/JARVIS_BUILDER_BIBLE.md | 988e05b44dc3a50eaef676eff1cbd2b69097f8d9 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_BUILDER_BIBLE.md) |
| 50 | 6 | vault/architecture/JARVIS_ENGINEERING_HANDOFF.md | bd1059305d64dbf87932c2e610b2150b0b633528 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_ENGINEERING_HANDOFF.md) |
| 51 | 6 | vault/architecture/JARVIS_FUNDAMENTAL_LOOP_MILESTONE.md | f997099ba1a18dfd3b9f3654c345213d0e4a9cc3 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_FUNDAMENTAL_LOOP_MILESTONE.md) |
| 52 | 6 | vault/architecture/JARVIS_HUMAN_CORE_SPEC.md | 1c8159d734528e1be0eb5d129f340208f356b264 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_HUMAN_CORE_SPEC.md) |
| 53 | 6 | vault/architecture/JARVIS_IDENTITY_ENGINE_SPEC.md | 18f628b3cedb2d2dfb8b0c152a19a57101c2971d | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_IDENTITY_ENGINE_SPEC.md) |
| 54 | 6 | vault/architecture/JARVIS_INTEGRITY_AUDIT.md | 212bc6f96e819e0463d9b528796c5db146edecf4 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_INTEGRITY_AUDIT.md) |
| 55 | 6 | vault/architecture/JARVIS_PHASE1_ASSET_INVENTORY.md | 9615fcbff187272f83bde8b0c79e2357b50a2e8a | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_ASSET_INVENTORY.md) |
| 56 | 6 | vault/architecture/JARVIS_PHASE1_BENCHMARK_REPORT.md | 7826f7c02e5e6b674bfbfb4441e5a5e60ca22573 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_BENCHMARK_REPORT.md) |
| 57 | 6 | vault/architecture/JARVIS_PHASE1_CAPABILITY_MATRIX.md | 0214d255a3134bdd418ac8c357eb94a6a16352ff | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_CAPABILITY_MATRIX.md) |
| 58 | 6 | vault/architecture/JARVIS_PHASE1_IMPLEMENTATION_SUMMARY.md | 1c732d9545fcc1929349a0fba0e5dd4a216aa8d0 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_IMPLEMENTATION_SUMMARY.md) |
| 59 | 6 | vault/architecture/JARVIS_PHASE1_MILESTONE.md | 1ba8a7c5a7dcdd016fdb118a9a1727ef529dc607 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_MILESTONE.md) |
| 60 | 6 | vault/architecture/JARVIS_PHASE1_RESEARCH.md | 56ecd9eeb9f648c57815acc829245383e6bb33a4 | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_RESEARCH.md) |
| 61 | 6 | vault/architecture/JARVIS_PHASE1_RESOURCE_MODEL.md | 1a25e0b0da77560b26dc5477dcc28227c8d6881d | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_PHASE1_RESOURCE_MODEL.md) |
| 62 | 6 | vault/architecture/JARVIS_VOICE_ORGANISM_SPEC.md | ee5cc394ca42f0100006f62ac36344f4213af49b | [open](https://github.com/mhw77655-hue/Friday/blob/main/vault/architecture/JARVIS_VOICE_ORGANISM_SPEC.md) |
| 63 | 7 | .ralph/archive/FRIDAY_DELIVERY_PLAN_pre_reform_2026-11-26.md | 014835f351ddea2cfc2cc52f91096c1dd650fc40 | [open](https://github.com/mhw77655-hue/Friday/blob/main/.ralph/archive/FRIDAY_DELIVERY_PLAN_pre_reform_2026-11-26.md) |
| 64 | 7 | research/legacy-prototypes/README.md | 01676aff6331a6fee89c6a33199471704af95b95 | [open](https://github.com/mhw77655-hue/Friday/blob/main/research/legacy-prototypes/README.md) |

## 8. Coverage ledger — first pass

- [x] Live main tree enumerated: 2037 paths at db133f600ff80a4d539409d7423698fe7d66eaae.
- [x] 64 Markdown plan/spec/vision/architecture/research/delivery candidates indexed with blob SHAs.
- [x] Canonical Friday delivery plan and brain brief identified as controlling documents.
- [x] JARVIS Phase 1 research, resource model, benchmark report, identity spec, integrity audit and Phase 1 milestone/capability/asset documents read in full. JARVIS Human Core, Voice Organism, Engineering Handoff and archived pre-reform plan remain not read in full.
- [x] Tablet source correction and PR #701 source-level adapter reviewed; physical acceptance not examined because live phone bridge is unavailable.
- [x] OmniRoute runtime, route policy, management flow and real emulator evidence inspected.
- [x] Fifty-nine unique indexed Markdown sources read end-to-end and extracted: `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md`, `.ralph/VISION.md`, `2026-12-12-end-of-year-delivery.md`, five tablet-control docs #20–#24, and architecture/host/human/language/Laya/local-station/REA/vision docs #26–#33 (Sections 6E–6N). The same-blob aliases #5/#42 and #6 need no duplicate reread.
- [x] Canonical `.ralph/FRIDAY_DELIVERY_PLAN.md` metadata and selected current tablet/OmniRoute/REA sections read in full; full plan is 831,554 characters/5,820 lines/564 headings and remains only partially examined (Section 6D).
- [ ] Remaining 2 unique indexed Markdown sources not yet read end-to-end; **NOT COMPLETE**. Additional unindexed source `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` was also read in full and integrated in Section 6H.
- [x] Full 1,768-line Notion record read end-to-end in seven chunks (186,952 characters); owner mechanisms, decisions, algorithms, historical implementation evidence and conflicts extracted in Sections 6A–6B.
- [ ] Every GitHub issue, PR discussion/review, closed PR, branch diff, workflow, run and artifact read — **NOT COMPLETE**.
- [ ] JARVIS/TVA donor repositories and all historical files examined — **NOT COMPLETE**.
- [ ] Connected Railway/Supabase services fully reconciled with current source — **NOT COMPLETE**.
- [ ] Physical phone/tablet telemetry and real local model inference verified — **NOT EXAMINED**; Live Control bridge returned unavailable/404.
- [ ] Final dependency-ordered execution roadmap approved — **NOT STARTED**; do not finalize before the corpus is read.

## 9. Required next sourcebook work

The autonomous engineering operator must now:
1. Read every indexed source in full, including nested sections, tables, code, diagrams and appendices; add a source-by-source extraction of all requirements, algorithms, optimizations, parameters, dependencies, risks and acceptance tests to this file.
2. Read the complete Notion engineering record and connected records; map each explicit owner decision to the corresponding GitHub document and commit.
3. Find additional plan-like files outside this Markdown filename filter (YAML, JSON, TOML, issue templates, PR templates, objective ledgers, project files and Library/Notion attachments); add them to this index.
4. Compare source claims with live code and tests; label every idea as verified production, integrated but unverified, disconnected, partial, stub, research-only, superseded or rejected.
5. Resolve conflicts without deleting historical context; retain original requirement, superseding decision, evidence and residual risk.
6. Stop before declaring a final roadmap. Notify the lead with exact branch/commit, coverage counts and remaining not-examined items. The lead then decides the final plan.

**No roadmap decision in this file is final.**