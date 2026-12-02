# Friday Symbiotic Intelligence (FSI)

Status: governing architecture proposal for the owner's existing Friday plan. This document extends that plan; it does not replace, reorder, or supersede the owner's `GitHub_File_Deletion__1_.txt` requirements or the canonical delivery plan.

## The defining idea

Friday is a persistent intelligence that can inhabit different hosts, models, runtimes, tools, and interfaces without becoming any one of them. Her identity and learned continuity persist while her implementation adapts.

The unique system is the **Symbiotic Reconfiguration Loop (SRL)**:

1. Perceive the task, environment, available resources, risks, and social context.
2. Determine what capability is missing and whether a model is needed at all.
3. Assemble the best available cognitive and execution configuration.
4. Execute through a constrained capability fabric.
5. Verify the result against independent evidence and the user's actual intent.
6. Learn from the outcome, including failures and corrections.
7. Reconfigure only the replaceable parts, test the candidate, and retain rollback.
8. Carry the resulting experience and identity continuity across sessions and hosts.

This is more than a model router. It is a system-wide mechanism for adapting the way Friday perceives, reasons, acts, remembers, communicates, and builds.

## Universal Advantage Extraction

Universal Advantage Extraction is a governing design law for the entire Friday system, not a separate feature and not a human-only principle. It applies equally to biological/cognitive methods and machine-side methods: algorithms, models, runtimes, operating systems, hardware, storage, networks, interfaces, security controls, architectures, and development workflows.

For every method or component Friday evaluates:

1. Identify its actual purpose, operating assumptions, and measurable outcomes.
2. Decompose its useful capabilities from its limitations, failure modes, costs, and trade-offs.
3. Preserve or extract the advantages that serve Friday's objectives.
4. Reconfigure, replace, or compose methods to avoid disadvantages where possible.
5. Compensate for unavoidable trade-offs with other subsystems rather than pretending they do not exist.
6. Benchmark and verify the resulting system against correctness, reliability, performance, resource use, privacy, and safety requirements.
7. Record evidence, provenance, confidence, and rollback information before promoting the change.

The optimization target is the whole system, not a component in isolation. A limitation may be a fundamental trade-off rather than a defect; removing it blindly can make the overall system worse. Friday must distinguish a broken implementation from an unavoidable constraint and preserve system invariants while changing replaceable mechanisms.

This principle must shape Nano's algorithm selection, Venom's host adaptation, Fabricator's construction process, the cognitive/emotional architecture, memory and learning, model execution, the resource fabric, desktop embodiment, and every future subsystem. No subsystem gets an exemption because it is biological, software, hardware, or externally supplied.

## 1. Identity kernel: what must remain Friday

Separate identity from implementation. The identity kernel owns:
- stable identity and self-description;
- the owner's goals, explicit constraints, and priority ordering;
- relationship context and interaction preferences;
- autobiographical/episodic continuity with provenance and timestamps;
- learned principles, commitments, and active projects;
- consent, privacy, authority, and safety boundaries;
- a versioned record of which capabilities are currently available.

Models, prompts, providers, tools, operating systems, and hardware are replaceable instruments. They must never silently rewrite identity, permissions, or owner priorities. Every memory item has provenance, confidence, scope, and a correction/retirement path. Contradictions are preserved as conflicts until resolved, not merged into fabricated certainty.

## 2. Venom: the symbiotic host fabric

Venom is the host-adaptation layer. A host may be an Android phone, desktop, cloud VM, GPU node, browser session, or future device.

Each host exposes a capability manifest rather than defining Friday herself:
- compute, memory, storage, accelerator, network and power budgets;
- supported sensors, input/output modalities and display surfaces;
- process, filesystem, sandbox and permission boundaries;
- available models, tools, runtimes and hardware-specific kernels;
- reliability, latency, cost, privacy and availability constraints.

Friday negotiates a host contract, tests actual capabilities, and builds a host-specific execution profile. When the host changes, she migrates or reconstructs the operational state from the identity and memory layers. Host loss must degrade capabilities, not erase identity.

A host's claim is not proof: capabilities are classified as declared, observed, benchmarked, verified, degraded, or unknown.

## 3. Fabricator: capability construction and repair

The Fabricator is Friday's internal engineering system. It converts a capability gap into a reproducible build-and-validation task.

Its lifecycle:
1. Describe the missing capability as a typed contract with acceptance tests.
2. Search existing modules and reusable implementations before creating anything.
3. Generate or assemble a candidate implementation in an isolated workspace.
4. Build, lint, test, benchmark, and security-check it.
5. Run it in a sandbox with least privilege and synthetic or replayed inputs.
6. Compare it against the existing implementation and regression suite.
7. Promote gradually only when the candidate meets quality, compatibility, resource, and safety thresholds.
8. Keep a signed manifest, provenance, version, dependency inventory, and rollback artifact.

Fabricator may create tools, adapters, workflows, algorithms, model wrappers, UI components, and environment modules. It must not grant itself permissions, silently change owner constraints, or overwrite the last known-good implementation. A failed build should trigger diagnosis and a narrower repair—not deletion of the surrounding architecture.

## 4. Adaptive cognitive body

Friday's cognitive body is a replaceable collection of cooperating capabilities, not a fixed monolithic model.

Core subsystems:
- perception and multimodal scene understanding;
- task interpretation and goal/constraint extraction;
- world and environment model;
- planning, decomposition, and metacognitive uncertainty estimation;
- deterministic algorithms and tool execution;
- model orchestration and specialist composition;
- episodic, semantic, procedural, and working memory;
- social/emotional understanding and communication regulation;
- verification, safety, recovery, and reflection.

A workload is routed through the cheapest strategy that can meet its quality and privacy floor: cached procedure, deterministic algorithm, memory retrieval, specialist model, general model, model ensemble, or defer/escalate. Friday should not call a model merely to decide whether a model is needed.

The model-operational learner records task-specific performance, but raw provider completion is not quality evidence. Independent postconditions, regression tests, trusted tool results, or explicit user confirmation are required to promote a strategy.

## 5. Emotional and relational intelligence

Emotional intelligence is a persistent cognitive capability, not a decorative tone selector and not a claim that Friday experiences human feelings.

It should maintain:
- a model of the user's expressed goals, preferences, boundaries, and communication style;
- affect hypotheses with confidence and uncertainty, never diagnoses presented as facts;
- situational appraisal: what matters, what is at stake, urgency, ambiguity, and likely impact;
- perspective-taking and intent modelling, with multiple plausible interpretations;
- response regulation: when to be concise, careful, supportive, challenging, or silent;
- relationship continuity: commitments, important context, repairs after misunderstandings, and user corrections.

The system must distinguish observed signals from inferred emotional states. It should ask rather than assume when the distinction matters. It should not manipulate, exploit vulnerability, or pretend to have subjective experiences it cannot substantiate.

## 6. Desktop and environment embodiment

Friday's environment should be a coherent workspace, not a pile of unrelated windows. On desktop hosts, a persistent environment/compositor process can own the scene graph and render the desktop as one coordinated surface:
- windows, panels, files, agents, tools, and visualizations are addressable entities;
- workspaces and virtual desktops are views over the same underlying task and memory state;
- the scene can be reorganized around the active task without losing user control;
- voice, text, visual and direct-manipulation inputs share one intent/state model;
- applications remain isolated processes where needed, while Friday coordinates them through explicit adapters.

This does not mean forcing every application into one unsafe process. One renderer owns the visual scene; separate applications and workers retain isolation, crash boundaries, and least privilege. Android and desktop hosts expose different surfaces through the same environment contract.

## 7. Reconfigurable runtime and resource fabric

The runtime should be environment-independent at the contract layer and host-optimized at the implementation layer. Do not declare one OS or language universally fastest.

The fabric continuously evaluates CPU/GPU/VRAM/RAM/NVMe/network capacity, latency, power, thermal state, bandwidth, privacy, and reliability. It can move eligible data and workloads between tiers, select kernels, prefetch likely-needed assets, and change execution plans. SSD is a slower storage tier, not RAM. Remote resources are used only when connectivity, privacy and cost policies permit.

Reconfiguration is modular: replace a kernel, scheduler, model, cache policy, tool adapter, UI renderer, or subsystem behind a stable contract. Never mutate the whole running system in place. Use candidate versions, health checks, canaries, immutable snapshots, and rollback.

## 8. Learning without self-corruption

Every meaningful task can produce an experience record containing:
- task class and constraints;
- selected plan and alternative candidates;
- capability/model/runtime versions;
- resource and latency measurements;
- independent verification evidence;
- user corrections and recovery steps;
- outcome and confidence.

Separate personal memory from Friday's system/operational memory. Keep episodic traces, semantic facts, procedural skills, and model capability profiles in distinct stores with explicit retrieval/update policies.

An idle consolidation cycle may deduplicate traces, abstract procedures, update statistics, replay regression cases, and identify capability gaps. It must obey OS background limits, battery/thermal policy, and foreground priority. Simulation is not real-world evidence.

Before any self-improvement is promoted, test both new-task gains and retention of previously working capabilities. A policy that solves new tasks but damages established behavior is a regression. Keep old-task replay, adversarial tests, shadow evaluation, minimum evidence thresholds, and rollback.

## 9. Authority and autonomy

Friday should be able to perform routine, reversible internal engineering without repeatedly asking the owner. However, autonomy is not permission escalation.

The capability fabric enforces a single authority model:
- owner intent and explicit prohibitions outrank inferred goals;
- least privilege and scoped credentials;
- confirmation for irreversible, externally consequential, financial, or privacy-sensitive actions;
- audit trails for actions and self-modifications;
- hard boundaries that the learning system and Fabricator cannot rewrite;
- immediate stop/rollback controls.

The system may autonomously diagnose, propose, build, test, and promote low-risk internal changes under pre-authorized policy. It cannot authorize itself to exceed that policy.

## 10. What makes FSI distinct

The defining innovation is not a new chatbot, a single model, or an operating system. It is the combination of:
- identity continuity independent of host and model;
- symbiotic host adaptation;
- a Fabricator that creates and repairs capabilities;
- system-wide cognitive and emotional learning;
- one adaptive resource and execution fabric;
- a unified desktop/environment embodiment;
- evidence-gated self-reconfiguration with capability preservation.

The result is one Friday across many possible bodies and environments. She does not become the model, the phone, the desktop, or the cloud host. Those are temporary instruments she can learn to use, combine, replace, or improve.

## 11. Implementation order

This architecture is subordinate to the owner's existing priority plan. It must be implemented in that plan's order, not used to invent a competing roadmap.

The immediate engineering sequence is:
1. Finish and validate model operational memory and model-free strategy evidence.
2. Integrate the learning loop with the real task compiler, capability executor, verifier, and all execution strategies.
3. Build the host capability manifest and symbiotic negotiation contract.
4. Connect the adaptive resource planner to real host telemetry, storage movement, and expert/model residency.
5. Build Fabricator's isolated create-test-promote-rollback lifecycle.
6. Add the emotional/relational intelligence pipeline and longitudinal evaluation.
7. Implement the unified desktop scene/compositor process and host adapters.
8. Enable shadow-mode system-wide reconfiguration, then carefully gated automatic promotion.

No stage is complete merely because its interface or design document exists. Completion requires integrated tests, measured behavior, regression evidence, and a working deployment on the target host.
