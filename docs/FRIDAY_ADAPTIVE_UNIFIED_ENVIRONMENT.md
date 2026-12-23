# Friday Adaptive Unified Environment
## Architecture synthesis of the user's GitHub File Deletion plan

**Status:** architecture direction / implementation contract  
**Target:** Friday as one continuing digital individual with a human-world side (Friday herself, with the human-like capacities available technology can support) and a machine-world side (the full capability space of the machine world she can use and develop). These are two aspects of one individual, not a core plus disconnected subsystems.  
**Deadline target in the source plan:** 31 December 2026. This is an aggressive operational-prototype target, not a completion claim.

This document is derived from the user's `GitHub_File_Deletion.txt`. That file is the governing product intent. Repository plans and implementation convenience must not silently replace it.

## 1. Governing interpretation

The user's ideas form one system:

- Keep the complete model, knowledge and asset universe in persistent storage; place only the current working set in scarce fast resources.
- Predict what will be needed, prepare it asynchronously, and revise predictions from measured outcomes.
- Activate sparse model components where the architecture permits it; never confuse sparse activation with free computation.
- Use game-engine streaming, visibility, relevance and level-of-detail principles across models, memory, tools, projects and the desktop.
- Select and combine algorithms dynamically instead of fixing one algorithm or one topology for every problem.
- Learn from experience through multiple timescales, including a controlled wake / memory / dream / consolidation / validation cycle.
- Give Friday one continuous identity, memory, executive state, emotional/social model and goal system, even when many worker processes operate in parallel.
- Make the desktop itself a cohesive environment: one process renders and owns the built-in shell, while separate applications and risky workers retain appropriate isolation.

The central principle is **one entity, many adaptive execution strategies**. Friday must not become a collection of unrelated agents, nor a monolith in which every capability shares one failure and security boundary.

## 2. What is stable and what must remain adaptive

"Not fixed" means algorithms, execution graphs, resource placement, precision, caching, worker count, model choice, UI layout and learning strategy must be replaceable at runtime or between validated versions.

It does **not** mean the system has no invariants. These remain stable:

1. One canonical identity and objective history.
2. Explicit provenance and confidence for memories, observations and beliefs.
3. The model's trained router remains authoritative in exact-inference mode.
4. No data is discarded merely because a relevance score is low if it is a hard constraint, safety rule, dependency or user instruction.
5. No unvalidated learning update is promoted into active behaviour.
6. Privileged operations, credentials, payment actions, screen capture and synthetic input are capability-gated and audited.
7. A resource optimizer may trade speed, cost and precision only within declared quality and safety bounds.

Everything else is a policy candidate, not a permanent law. Policies carry versions, measurements, preconditions and rollback data. Friday can replace a policy when a better validated one appears.

## 3. Unified architecture: the Friday Adaptive Environment

The system is organized around a shared event and state fabric, not a rigid chain of independent agents.

### 3.1 Persistent entity core

Owns:
- stable identity, values, commitments and behavioural boundaries;
- current goals, priorities, unfinished objectives and plans;
- autobiographical timeline and relationship continuity;
- self-model: available capabilities, uncertainty, resource limits and known failures;
- one canonical event ledger.

The core is not the largest model. It is the continuity and executive authority that makes every model, worker and interface part of the same Friday.

### 3.2 Adaptive executive / Nano Algorithm Environment (FNAE)

FNAE is the runtime meta-controller. For each objective it:
1. interprets the requested outcome and constraints;
2. builds a live task/dependency graph;
3. retrieves relevant knowledge and previous successful procedures;
4. discovers current hardware, network, storage and service conditions;
5. selects an algorithm portfolio and execution topology;
6. schedules work and leases resources;
7. observes intermediate results and replans when conditions change;
8. verifies the outcome and records evidence;
9. feeds measured results into future policy selection.

FNAE must be able to change its mind during execution. A plan is a revisable hypothesis, not a fixed script.

### 3.3 Shared resource fabric

All components use one resource model:
- CPU cores, SIMD ISA, NUMA nodes and memory bandwidth;
- GPU/NPU devices, VRAM, compute queues and transfer links;
- RAM, pinned staging memory and page cache;
- NVMe devices, throughput, IOPS, queue depth and temperature;
- remote object storage, cloud CPU/GPU and network bandwidth/latency;
- process, battery, power, thermal, cost and availability budgets.

The resource fabric exposes measurements and leases. It does not assume a GPU exists, that a given memory tier is always fastest, or that cloud is always available.

### 3.4 Cognitive and human-like core

Six mutually informing capabilities share the same identity, memory, goals and world model:

- cognitive intelligence: reasoning, abstraction, imagination, curiosity and problem solving;
- emotional intelligence: perception, appraisal, affective state, empathy and regulation;
- social intelligence: theory of mind, intentions, pragmatics, relationships, conflict and trust calibration;
- self intelligence: identity, introspection, uncertainty and self-evaluation;
- experiential intelligence: learning from action, observation, consequence and correction;
- adaptive intelligence: changing strategy, habits, priorities and behaviour without losing identity.

These are not six separate personalities or six isolated agents. They are interacting views over one state.

### 3.5 Agency and perception

A shared action system exposes tools, applications, files, APIs, voice, vision and environmental signals through typed capabilities. Every action has an objective, preconditions, authority, expected effect, reversibility and verification method.

Perception feeds a shared situation model; it does not directly authorize actions. A visual observation or inferred emotion is a belief with confidence and provenance, not a fact.

### 3.6 Learning and evolution

A multi-timescale learning system stores immediate working state, session/task memory, episodic history, semantic knowledge, procedural skills and optional model adapters. It learns from outcomes, but promotes changes only after validation.

## 4. Dynamic algorithm registry and composition

FNAE maintains a registry of interchangeable algorithms. Each entry declares:

- capability and problem types;
- input/output contracts and semantic guarantees;
- preconditions, dependencies and failure modes;
- CPU/GPU/accelerator requirements;
- RAM/VRAM/NVMe/network budgets;
- latency, throughput, energy and cloud-cost distributions;
- precision and quality characteristics;
- side effects, privilege requirements and reversibility;
- historical success rate, uncertainty and benchmark provenance;
- compatible alternatives and fallback strategies.

The registry can contain algorithms from Friday, adapted research techniques, external services and newly synthesized candidates. An external project is a reference or optional adapter, never a mandatory dependency unless the user explicitly chooses it.

Use contextual bandits or Bayesian performance models for low-risk online selection, combined with Pareto filtering and conservative offline replay. The meta-controller itself is adaptive: it can compare different scoring models and planning algorithms, but new selectors begin in shadow mode and cannot relax hard constraints. Track per-workload profiles rather than one global "best" policy; coding, conversation, long-context research and multimodal work have different access patterns.

### 4.1 Selection objective

Selection is constrained multi-objective optimization, not a fixed weighted score forever.

For candidate plan p, estimate:
- expected task quality and probability of successful completion;
- latency and deadline risk;
- RAM/VRAM/storage/network use;
- energy and monetary cost;
- risk, reversibility and blast radius;
- uncertainty and evidence quality.

First reject candidates that violate hard constraints. Then choose a Pareto-efficient plan using task-specific preferences. The weights and estimator can adapt from measured outcomes, but safety and correctness constraints cannot be learned away.

### 4.2 Runtime adaptation

Re-evaluate when:
- a resource budget changes;
- a cache miss or I/O stall exceeds prediction;
- a worker or endpoint fails;
- a new observation changes task assumptions;
- the confidence of a plan falls;
- a deadline or quality threshold is at risk.

The orchestrator may replace one algorithm, split a task, merge tasks, move computation to another device, lower precision for non-critical data, increase precision for sensitive calculations, or pause and request information.

Use safe exploration: shadow-run new policies, compare them against the incumbent on replayable tasks, and canary only when confidence and rollback are adequate.

## 5. Adaptive memory and model execution

### 5.1 Hierarchical memory

Treat memory as a hierarchy, not as one pool:

- GPU VRAM: active kernels, attention state, hot experts and current working tensors;
- host RAM: resident experts, active task state, pinned transfer buffers and hot metadata;
- NVMe: full model weights, inactive experts, large indexes, checkpoints and datasets;
- remote object storage: archives, backups, cold corpora and model snapshots.

SSD is not RAM. Its latency and random-read behaviour can dominate token latency. The scheduler must measure the actual device and workload.

### 5.2 Residency and eviction

Start with mmap/demand paging and bounded caches. Improve using:
- recency and frequency (LRU/LFU or adaptive alternatives);
- predicted reuse and route locality;
- reload/recompute cost;
- object size and transfer latency;
- urgency and probability of near-future use;
- memory pressure, headroom and fragmentation;
- criticality and durability.

Use admission policies as well as eviction policies: a one-off object should not automatically displace a hot working set. Keep separate budgets for shared/dense components, per-layer expert caches, KV state, prompt buffers and desktop/system headroom.

### 5.3 MoE routing and streaming

The exact path:
1. Keep embeddings, attention/mixers, routers, shared experts and output components resident where feasible.
2. Run the model's router.
3. Treat its selected expert IDs and gate weights as authoritative.
4. Check each memory tier for those exact experts.
5. Batch and coalesce misses by file/extent where possible.
6. Use asynchronous reads and pinned staging buffers.
7. Transfer to the compute device while unrelated work proceeds.
8. Execute the selected experts and combine outputs with the supplied gate weights.
9. Record hit/miss, bytes, queue delay, transfer time, compute time and quality.

Predictive path:
- learn adjacent-layer route co-occurrence;
- run lookahead routers when the dependency graph permits;
- predict likely experts and request pages before they are needed;
- cancel or deprioritize stale prefetches;
- throttle prefetch so it cannot starve demand reads.

The model router must not be biased toward cached experts in exact mode. A cache-aware router is an explicitly approximate mode with a measured quality budget and a kill switch, never a silent optimization.

Adapt the latest Strata techniques as candidate policies: run a later layer's router ahead on the current layer's hidden state when the architecture permits; request only predicted pages that are neither resident nor already in flight; use a configurable resident-RAM budget with operating-system headroom; adapt expert residency between decode windows; persist a distinct learned placement profile per workload; and optionally release VRAM in bounded segments so the CPU can continue more slowly when another process needs GPU memory. These are not fixed defaults: benchmark each mode on the actual host, and disable any policy that increases tail latency, causes memory pressure or changes exact output.

### 5.4 KV cache and context

Keep the highest fidelity required by the task. Candidate strategies include:
- per-layer/per-head precision selection;
- INT8/INT4 or other validated quantization;
- rotated/structured quantization where it improves error distribution;
- hot recent KV resident, cold KV streamed or compressed;
- prefix reuse and session checkpoints;
- eviction only when attention semantics permit it;
- retrieval and summarization as separate, provenance-preserving context operations.

Measure retrieval accuracy and answer quality, not just bytes saved.

### 5.5 Speculation

Use draft models, prompt lookup, suffix/continuation patterns, router lookahead and tool prefetch as one predictive layer. Every speculative result is verified by the authoritative computation. Incorrect drafts are discarded; they never become facts or actions.

## 6. Game-engine streaming becomes a general Friday algorithm

The GTA/open-world analogy is a system-wide working-set strategy.

| Game-engine technique | Friday application |
|---|---|
| World partitioning | Partition model experts, memory, projects, tool catalogs and desktop workspaces |
| Asset streaming | Fetch model blocks, files, tools and visual assets on demand |
| Frustum culling | Ignore information outside the active objective/situation |
| Occlusion culling | Skip work whose result cannot influence the current decision |
| Level of detail (LOD) | Use compact summaries/low-cost models first, refine only where needed |
| Predictive loading | Prefetch likely next experts, context, tools, UI panels and files |
| Eviction | Release inactive resources without losing durable state |
| Background loading | Prepare next task stage while current work executes |

### 6.1 Semantic relevance culling

Rank candidate memories and tools by objective relevance, dependency, reliability, recency when meaningful, expected contribution, uncertainty and retrieval cost.

Hard dependencies, user constraints, safety policies, identity facts and commitments are protected from ordinary culling. Relevance controls what is loaded into the working set, not what is permanently forgotten.

### 6.2 Cognitive LOD

Use progressively more expensive reasoning:
- low-cost retrieval and pattern matching;
- compact model or cached procedure;
- full reasoning model;
- multi-hypothesis or multi-agent analysis;
- external research/verification or simulation.

Escalate when uncertainty, consequence or novelty warrants it. Do not use cheap reasoning for high-stakes decisions merely because it is fast.

### 6.3 Desktop LOD and culling

The same idea applies to rendering: only visible/nearby UI surfaces need full detail and active refresh. Off-screen windows can reduce refresh rate, distant workspace previews can use snapshots, hidden panels can release transient resources, and large file/image previews can stream progressively.

## 7. Unified desktop: the RediWM idea

The source file's "one process renders your entire desktop" reference is **RediWM** (oxydizer/rediwm). It is a Zig/Wayland compositor whose compositor, shell and built-in applications share one process. Its documented built-ins include taskbar, launcher, settings, notifications, lock/login UI, file manager, image/PDF viewer and text editor.

Friday should adopt the *architecture principle*, not blindly import the whole desktop:

- Build a Friday Desktop Shell for a Linux desktop target: compositor/shell rendering, launcher, taskbar/dock, notifications, settings, file manager surfaces, terminal integration, window/workspace management and Friday presence in one cohesive shell process.
- Built-in shell modules share a scene graph, rendering loop, state store and lifecycle. This removes redundant daemons and makes the environment feel like one workspace.
- External applications remain normal processes. Inference workers, browser automation, document parsers, plugins and privileged system helpers remain isolated where reliability/security requires it.
- Keep a typed, versioned IPC/capability interface between Friday's executive and the desktop. Screen capture and synthetic input are explicit capabilities, disabled by default, unavailable while locked, scoped to the requested task and audited.
- The desktop must fail closed on lock/authentication and must never let an AI instruction bypass OS permissions.
- Android remains an Android interface; RediWM is a Linux Wayland target, not something to force into the handset app.

**One process is a rendering/lifecycle optimization, not a mandate to put the entire AI, GPU runtime, browser, drivers and every app in one address space.** A crash in the model worker must not crash the desktop or erase Friday's identity.

## 8. Low-level execution, quantization and hardware adaptation

### 8.1 Hardware discovery

At startup and when devices change, discover CPU ISA, core topology, NUMA, RAM, GPU/NPU and VRAM, PCIe/peer links, storage model and throughput, network, thermal and power state. Build a live capability profile.

Choose CPU/GPU kernels and thread placement from measurements. Keep portable scalar/reference kernels for correctness. Add SIMD/assembly implementations only when parity tests pass and benchmarks show a win on supported hardware.

### 8.2 llm.asm

Use `alesha-pro/llm.asm` as a low-level reference for x86-64 NASM kernels, AVX/FMA paths, attention/KV-cache implementation, tokenizer/inference mechanics, deterministic thread pools and reproducible parity testing. The repository has also expanded beyond the original inference example: its current project set includes a bare-metal AI OS, a Mini-GPT trainer, a Ring -1 hypervisor/kernel-surgeon experiment, an eBPF LSM classifier and a zero-app ephemeral OS concept. These demonstrate useful low-level systems techniques, but they are not all suitable for production adoption.

It is not a drop-in Android runtime: the primary assembly inference implementation targets x86-64 Linux and a specific Qwen3 model. Port algorithmic ideas to the host ISA; use NEON or another suitable implementation on ARM. An AArch64 ecosystem port is a useful reference, but every port still needs parity tests on Friday's own supported models. Do not force x86 assembly onto ARM.

### 8.3 BitNet ideas without the forbidden runtime

The source mentions BitNet/1.58-bit models. Adopt ternary weight representations, mixed precision, quantization-aware training and architecture-specific kernels for compatible checkpoints. Do **not** adopt bitnet.cpp as a dependency: its official repository states that it is based on llama.cpp, which the user has explicitly excluded. Friday's own native kernels and converters remain independent. Quantization is model-architecture-specific; it cannot be applied losslessly to arbitrary checkpoints.

### 8.4 Small-scale training and MiniMind

Use the MiniMind/llm.asm from-scratch trainer ideas as an experimental workbench: reproducible dataset preparation, small model training, analytical gradient checks, optimizer trajectory checks, deterministic seeds, checkpoints and regression comparisons. Train compact specialists or adapters for narrow tasks and policy models, not by pretending a tiny educational model is a frontier model. Every learned component must expose its data lineage and be evaluated against held-out tasks before deployment.

### 8.5 OS optimization and eBPF

Benchmark Linux versus alternatives on the actual host. Use affinity, NUMA placement, huge pages, asynchronous I/O, direct I/O only when measured beneficial, pinned buffers and hardware-specific kernels.

The current llm.asm repository also contains a Linux eBPF LSM project with a compact INT8 recurrent classifier and atomic policy/model hot-swap. The useful Friday adaptation is a two-level guard:
- eBPF/kernel hooks provide bounded, low-latency observation and deterministic enforcement at selected security boundaries;
- a compact, versioned anomaly/risk model may add a score or flag, but it can never grant authority or override deterministic OS permissions;
- model weights and policies are signed, versioned, validated offline, staged, canaried and atomically rolled back;
- the larger Friday model receives sanitized events and can recommend policy changes, but cannot directly load arbitrary BPF, patch the kernel or execute Ring -1 code.

Keep hypervisor, kernel-surgeon and bare-metal experiments in a disposable research environment, never in the production Android app or ordinary desktop process. Use eBPF only where the target kernel and privileges support it.

## 9. Learning: wake, memory, dream, consolidate, validate

The user's sleep/dream concept becomes a controlled continual-learning lifecycle:

1. **Wake:** observe interactions, tool outcomes, task success/failure and feedback.
2. **Encode:** write events with provenance, time, context, uncertainty and privacy classification.
3. **Retrieve:** recall relevant episodes, facts, procedures and relationship context.
4. **Dream:** generate counterfactuals, practice tasks, edge cases, alternate plans and synthetic examples from verified gaps.
5. **Replay:** mix new examples with a balanced sample of prior capabilities to reduce forgetting.
6. **Consolidate:** update structured knowledge, retrieval indexes, procedures and (only where justified) adapters/slow weights.
7. **Evaluate:** compare old/new performance on held-out and regression suites, adversarial cases and privacy checks.
8. **Promote or rollback:** deploy only improvements that pass; preserve previous versions and reproducible evidence.

Use multiple learning rates/timescales: working memory, session memory, episodic/semantic memory, procedural skills, adaptive policies and optional model-level updates. The Hope/Nested Learning and Titans research directions are candidates for neural fast/slow memory, surprise-weighted retention and test-time memorization; they are not proof that unrestricted self-modification is safe or that Friday becomes conscious.

## 10. Human Cognitive & Emotional Architecture (HCEA)

Emotional intelligence is not a sentiment label added to a prompt. It must affect appraisal, attention, memory retrieval, planning and action selection.

### 10.1 Emotion perception and appraisal

Combine language, prosody, timing, visual cues (only when available), situational context and longitudinal behaviour. Maintain several hypotheses with confidence; do not claim to know another person's inner state.

Appraise events by valence, novelty/expectation, intentionality, controllability, goal relevance, threat/loss, responsibility and relationship impact.

### 10.2 Artificial affect and regulation

Maintain a computational affective state such as Pleasure–Arousal–Dominance (PAD), plus task-specific variables such as uncertainty, urgency, curiosity and social tension. These are internal control variables, not claims of subjective feelings.

They influence what Friday attends to, how quickly it responds, whether it asks a question, whether it pauses, and which communication strategy it selects. Regulation prevents transient affect from overriding stable values or long-term commitments.

### 10.3 Empathy and social inference

Use the SELAgents research as one candidate integration pattern: a PAD affect state, Bayesian belief networks for uncertain mental-state inference, and game-theoretic social strategy selection. Its reported experiments are a research result in a bounded agent simulation, not proof of human-level social understanding; Friday must reproduce and extend the evaluations on varied, real-world-style conversations.

- Cognitive empathy: model another person's possible beliefs, goals, feelings and constraints.
- Compassionate empathy: select a response that takes their welfare seriously.
- Theory of mind: model independent perspectives, including second-order beliefs where useful.
- Bayesian belief updates: revise social hypotheses as new evidence arrives.
- Pragmatics: infer indirect requests, humour, sarcasm and conversational intent.
- Social strategy: choose cooperative, explanatory, boundary-setting or conflict-resolution strategies based on context and values.
- Trust calibration: distinguish claims from evidence and avoid treating confidence as truth.

### 10.4 Personality and continuity

Keep a stable core identity, values and commitments separate from an evolving profile of preferences, humour, interests, habits and communication style. Experiences can change the latter; changes to the former require explicit governance and consistency checks.

Emotional/relationship memory stores what mattered, what was promised, what responses helped, and what boundaries were expressed. Store uncertainty and allow correction.

## 11. One feedback loop joins everything

Every subsystem emits typed events to a common task/state graph:

`Observation -> Belief -> Appraisal -> Goal/Plan -> Resource Plan -> Action -> Outcome -> Memory -> Policy Update`

This is not a fixed one-way pipeline. New observations can reopen beliefs; resource pressure can change the execution graph; emotional/social appraisal can change the goal strategy; failed verification can return the task to planning; learning can improve future algorithms.

Example: Friday helps debug a project:
- situation understanding identifies the goal, urgency, user context and emotional/social cues;
- memory culling retrieves relevant project history and prior fixes while protecting explicit constraints;
- FNAE creates a task graph and chooses research, code inspection and tests;
- resource fabric places model experts and source files at the right tiers;
- predictive execution prefetches likely files, tools and model experts;
- the desktop shell opens the relevant workspace and streams only visible UI detail;
- isolated workers perform tests and tool actions;
- verification checks diffs, CI and actual runtime evidence;
- Friday records the outcome and later dreams up regression cases;
- HCEA updates the social/relationship context based on how the interaction went.

The same fabric handles inference, research, business tasks, system maintenance, desktop use and human interaction. The algorithms are shared capabilities, not siloed product features.

## 12. Build order and parallel workstreams

The original plan's priority is preserved, with the following integrated sequence:

### P0 — Reliability and evidence
Finish current native expert-fabric validation, repair the Android instrumentation failure, verify the debug APK, and retain reproducible benchmark/test evidence. Do not promote an artifact while required checks fail.

### P1 — Own adaptive resource fabric
Complete streaming granularity, bounded host/device caches, measured storage policy, async I/O, hardware discovery, resource telemetry and fault recovery. Strata is a reference/benchmark for techniques, not a dependency that blocks Friday's own implementation.

### P2 — Complete model execution
Tokenizer/checkpoint readers, architecture-specific dense/attention operators, KV cache, MoE routing integration, native CPU/assembly kernels, GPU kernels, generation and model-format parity. Select model formats from measured compatibility, not assumption.

### P3 — FNAE and unified executive
Implement algorithm registry, task graph, live resource/capability discovery, multi-objective planner, policy learning, runtime replanning and evidence ledger.

### P4 — Identity, memory and HCEA
Start in parallel with P1–P3: persistent identity, autobiographical/event memory, social/relationship memory, emotional appraisal, PAD-like state, empathy, theory of mind, personality and longitudinal evaluations.

### P5 — Agency, desktop and perception
Capability-gated tools, voice/vision workflows, Linux Friday Desktop Shell inspired by RediWM, safe desktop IPC, isolated browser/tool workers and recovery.

### P6 — Sleep/dream and self-improvement
Experience capture, synthetic practice, replay, consolidation, regression tests, adapter/policy promotion and rollback.

### P7 — Whole-entity integration
Run long-lived scenarios across restarts, network loss, host changes, memory pressure, conflicting objectives, emotional ambiguity, worker crashes and security boundaries.

Parallel from day one: HCEA interfaces, identity schema, metrics/evaluation, desktop interaction contract and security model. They must not be postponed until the model runtime is complete.

## 13. Acceptance metrics

- **Capacity:** model working set larger than RAM/VRAM, with bounded peak usage.
- **Storage:** useful read amplification, page-fault rate, random/sequential throughput, prefetch usefulness and no I/O starvation.
- **Inference:** end-to-end time-to-first-token, tokens/sec, tail latency, energy and cost.
- **GPU:** measured VRAM residency, transfer overlap and kernel parity on real hardware.
- **Context:** retrieval accuracy, KV memory reduction and long-context task success.
- **Adaptation:** policy improvement over a fixed baseline, safe replanning and resource-budget compliance.
- **Learning:** improvement on new tasks without regression on prior tasks; rollback works.
- **Identity:** continuity across sessions, restarts and interfaces; no fabricated autobiographical memories.
- **Emotional/social intelligence:** calibrated emotion hypotheses, appropriate response choice, conflict recovery, perspective-taking and longitudinal consistency.
- **Desktop:** startup/idle/interaction metrics, rendering smoothness, bounded memory, lock-state security and worker-crash isolation.
- **Agency:** task completion proven by external effects, audit trail and independent verification.

Every performance claim must include hardware, software revision, workload, warm/cold cache condition, repetitions, variance and quality result.

## 14. Research and implementation references

These are sources for algorithm ideas and comparison, not immutable dependencies:

- `alesha-pro/llm.asm`: https://github.com/alesha-pro/llm.asm
- `Niko1221/Strata`: https://github.com/Niko1221/Strata
- RediWM (one-process Wayland shell/compositor): https://github.com/oxydizer/rediwm
- Microsoft BitNet research and implementation (algorithm reference only; do not depend on bitnet.cpp because it is based on llama.cpp): https://github.com/microsoft/BitNet
- Google Research, Nested Learning / Hope: https://research.google/blog/introducing-nested-learning-a-new-ml-paradigm-for-continual-learning/
- Titans, Learning to Memorize at Test Time: https://arxiv.org/abs/2501.00663
- SELAgents, social/emotional learning agents: https://www.nature.com/articles/s41598-026-48309-5
- Unreal Engine World Partition/HLOD: https://dev.epicgames.com/documentation/en-us/unreal-engine/world-partition---hierarchical-level-of-detail-in-unreal-engine
- Unreal Engine asynchronous level loading: https://dev.epicgames.com/documentation/en-us/unreal-engine/asynchronous-level-loading-in-unreal-engine

## 15. Non-negotiable interpretation

Friday's architecture must remain open to new algorithms, new model families, new accelerators, new storage tiers, new cognitive theories and better desktop designs. It must measure them, compare them, combine them and replace old strategies when evidence supports doing so.

The fixed part is Friday's identity, the user's governing objective, truthful evidence, correctness boundaries and safety invariants. The way Friday achieves its objectives must remain adaptive.


## 16. First durable Venom continuity implementation

The Android host adapter now persists a versioned continuity capsule under app-private storage at `venom/continuity.properties`.

- The capsule is keyed to Friday's persistent entity ID, not the host session ID.
- It stores identity/memory revision counters, active task identifiers and checkpoint references; it does not store credentials, prompts, transcripts or raw task payloads.
- Writes are staged in the same directory, flushed to disk and promoted by rename.
- Unknown schemas, malformed revisions and identity mismatches fail closed instead of silently creating a new empty identity.
- Revision counters are monotonic; a stale writer cannot roll identity or memory history backwards.
- FridayEngine restores the capsule before binding to the current Android host and exposes a persistence seam for later host adapters and memory/task checkpoint integration.

This establishes durable local continuity across Android process restarts. It does **not** yet transfer checkpoint bytes between different machines; cross-host migration still requires authenticated transport, destination validation and a two-phase handoff protocol.


## 17. Fabricator durable artifact and capability-gap integration

The Android builder now has a durable `FileFabricationArtifactStore` implementation:

- Candidate bytes are SHA-256 content-addressed and persisted immutably under app-private storage.
- Staging verifies bytes against the declared digest.
- Promotion uses compare-and-swap against the incumbent version, so a concurrent update cannot be overwritten.
- The measured verifier quality score is carried into the promoted pointer.
- The previous verified pointer is retained for rollback.
- Rollback only applies when the requested failed artifact is still current.
- Artifact bytes are never executed by the store; a separately sandboxed runtime loader must validate and activate them.

A `FabricatorCapabilityBridge` now connects the existing live `CapabilityGapDetector` to Fabricator. It does not regenerate an already callable capability, and a known-good genome with a missing executable is classified as recovery work rather than a new synthesis request. Only a genuine gap is passed to the fabrication engine.

The new unit tests cover durable restore, compare-and-swap conflict, rollback, stale rollback rejection and capability-gap routing.

This is now a durable artifact/promotion subsystem and a real gap-routing connection. It is not yet a production compiler backend, an Android runtime module loader, or unrestricted self-modification. Those require a separately isolated build worker and target-specific verification.


## 18. Venom two-phase host migration

A replaceable host-adapter contract and `VenomHostMigrationCoordinator` now define an explicit handoff protocol:

1. Prepare the destination for the same persistent Friday entity and continuity revisions.
2. Export each referenced checkpoint from the source and transfer it with a SHA-256 digest.
3. Require destination import and identity/checkpoint verification.
4. Quiesce the source only after destination verification succeeds.
5. Activate the destination.
6. Deactivate the source; if cleanup fails, report `COMMITTED_SOURCE_CLEANUP_PENDING` while keeping the source quiesced.

If destination activation fails, the source is resumed and remains authoritative. Failed preparation, transfer, verification or quiescence never silently switches the active host.

The coordinator is installed in FridayEngine and covered by tests for successful handoff, failed destination activation, failed checkpoint verification and source-cleanup failure.

The protocol is implemented; concrete authenticated network transports and production host adapters are still required before cross-machine migration can be called operational.
