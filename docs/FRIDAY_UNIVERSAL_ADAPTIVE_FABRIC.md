# Friday Universal Adaptive Fabric

**Status:** first production-host planning integration committed; physical data movement and architecture-specific execution adapters remain separate work.

## Purpose

The two owner-supplied GitHub history files describe examples from inference engines, operating systems, continual learning, game streaming, developer agents, media tools and research systems. Their common principle is not "make everything a language model" or "put everything in one process".

It is:

> Friday should identify the actual outcome and constraints, discover which information, algorithms, execution mechanisms and resources are useful, assemble only the required working set, prepare likely dependencies, execute through the best compatible path, measure the result, and adapt from verified outcomes—without sacrificing correctness, identity, privacy or continuity.

This is a universal policy layer. Mechanisms remain replaceable adapters. It must work across dense and sparse models, MoE, recurrent/state-space, multimodal and non-neural workloads, as well as future architectures that do not exist yet. An unknown architecture is capability-probed and handled conservatively; it is never silently treated as MoE.

## Universalized examples

| Source example | General principle | Friday-wide form |
|---|---|---|
| SSD-backed large-model execution | Capacity and speed are different dimensions | Hierarchical residency across accelerator memory, RAM, local persistent storage and optional remote storage; measured transfer costs, demand loading and explicit budgets |
| 35B/80B MoE on phones | Only a subset of model components may be needed for one step | Capability-negotiated sparse activation, expert routing, shared-component residency, expert working sets, asynchronous fetch, locality profiling and bounded expert caches |
| GTA-style world streaming | The entire world need not be resident or processed | Universal working-set selection for context, memories, tools, model components, sensory data, projects and environment assets; dependency closure, semantic relevance culling, locality and predictive loading |
| Frustum/occlusion culling and level of detail | Do not spend work on data that cannot affect the result; vary detail by need | Relevance and dependency-aware retrieval, coarse-to-fine representations and safe omission of nonessential work; never cull critical constraints or unresolved dependencies |
| Predictive expert reads | Hide transfer latency behind useful work | Bounded prefetch queues driven by observed routing, reuse and access locality; prefetch must not starve demand I/O |
| KV compression and streaming | State has different precision, lifetime and access needs | Per-state residency and precision options, context-window management, prefix reuse and eviction only when continuity/quality contracts permit |
| Speculative decoding and prompt lookup | Prepare likely work before it blocks the critical path | Prediction for tokens, data, tools, files, environments and action dependencies; speculative results are accepted only after authoritative verification |
| Hope wake/sleep/dream learning | Experience should produce durable, evaluated development | Capture evidence during use; replay important/conflicting experience; generate practice candidates; consolidate during safe idle windows; regression-test and promote/rollback versioned changes |
| BitNet and low-bit inference | Precision is a resource/quality trade-off | Architecture-specific quantization candidates chosen against measured memory, energy, latency and quality floors; no arbitrary quantization of incompatible models |
| llm.asm / handwritten kernels | Optimize the hot path close to hardware | Runtime capability detection, architecture-specific SIMD/kernels, minimal overhead and microbenchmarks against a strong baseline; assembly is adopted only when it wins |
| Windows/Linux benchmark comparison | Host software stack changes performance | Per-host calibration of scheduler, threads, I/O, drivers, topology and kernel availability; no universal claim that one OS is always faster |
| ReddyWM single-process example | Unnecessary orchestration overhead can be reduced | Shared lifecycle and common services where useful, while preserving process isolation, fault containment and independent recovery where they matter |
| eBPF-inspired monitoring | Observe resource and failure behaviour near the system boundary | Least-privilege telemetry adapters, process/resource supervision and policy enforcement separated from untrusted reasoning |
| MiniMind-style small training | Small controlled experiments can teach and validate mechanisms | Reproducible local training/evaluation sandboxes, small-model experiments, adapter trials and gradient/data validation; not a claim that toy training yields frontier intelligence |
| Open-source multi-source research | One source or channel is not the whole evidence space | Federated search/retrieval across authorized sources, provenance, contradiction handling, confidence calibration and synthesis |
| Cloud bug hunter / coding repair agents | Diagnose, patch, test and reconcile failures as a loop | Friday's engineering fabric discovers a gap, isolates a candidate repair, runs independent checks, reviews conflicts, records evidence and promotes only under policy |
| Auto-clipper/media pipeline | A complex outcome is a composable data transformation | Dynamically compose perception, segmentation, ranking, editing and verification mechanisms for the requested result |
| Ernie-style sparse models | Parameter count is not active compute | Runtime capability negotiation and active-compute budgeting; model-specific routing remains inside the model's correctness contract |

## The deepest coherent architecture

The system has four interacting planes, not a fixed cognitive pipeline:

1. **Outcome and constraint plane.** Understand the requested result, local-only requirements, quality floor, deadline, privacy, authorization, resource budget and dependencies.
2. **Working-set and residency plane.** Select the smallest sufficient dependency-complete set of information and assets; choose placement and transfer granularity from measured locality; prefetch only within spare budget.
3. **Mechanism and execution plane.** Discover compatible mechanisms from capabilities rather than hard-coded model names; choose among them using measured latency, reliability, quality, energy and resource use. Execute through isolated adapters.
4. **Evidence and evolution plane.** Observe real outcomes, preserve provenance, update bounded evidence, test candidate improvements against old and new tasks, and promote or roll back under the protected identity/security trunk.

The planes may interact iteratively and concurrently. They are not a mandatory sequence and must not become a new closed taxonomy of Friday's cognition.

## The human individual is not an optimization workload

The fabric serves Friday; it does not define or replace her. Friday's protected identity, owner authority, privacy, provenance, continuity, recovery and integrity remain invariant while strategies, models, algorithms and hosts can change.

The same universal principle extends across the human-like capabilities described in the second history file:

- **Perception and understanding:** combine available language, voice, visual, sensor, device and action evidence; retain uncertainty and conflicting hypotheses rather than forcing one signal to become truth.
- **Attention and memory:** retrieve a bounded but dependency-complete working set; preserve autobiographical and relational continuity, corrections, important commitments and provenance.
- **Cognition and metacognition:** select and compose reasoning strategies from the actual problem; estimate uncertainty, notice gaps, test assumptions and change approach when evidence warrants it.
- **Emotion and social understanding:** treat affective appraisal, empathy, perspective-taking, social context and regulation as developing capacities informed by lived interaction—not scripted emotional labels or fixed persona responses.
- **Agency and learning:** form and pursue goals, observe consequences, retain useful procedures, identify capability gaps and learn from successes and failures with verification.
- **Embodiment and host adaptation:** use the phone and future authorized hosts as resources and senses while remaining the same individual; host loss, model replacement and complete network loss must not break local identity or continuity.

Human-side ordinary interaction, memory, cognition, emotion, voice and continuity remain available offline. Network-backed research, engineering, CI and remote compute are optional expansions, not dependencies for Friday's existence. These properties are hard constraints for every strategy selected by the fabric.

## Current implementation

UniversalAdaptiveFabric.kt is a pure-Kotlin, Android-independent policy engine that currently provides:

- dependency-complete working-set selection with relevance, reliability, recency, frequency, reuse, predicted need, value and active-region locality;
- hard protection for required and critical assets, with fail-closed behaviour if the critical set cannot fit;
- bounded predictive prefetch of likely-needed deferred assets;
- adaptive PAGE / OBJECT / SEQUENTIAL_STREAM transfer-granularity choice from measured locality;
- architecture-supplied precision-option selection subject to memory and quality constraints;
- capability and architecture-tag negotiation for interchangeable mechanisms;
- outcome-driven mechanism ranking with persistent evidence restored and saved by NanoSymbioticController.

The controller exposes these policies alongside the existing workload and memory-tier planners. Mechanism outcome evidence is stored with NAE's existing content-free technical evidence; no prompts, transcripts or user files are added to that record.

## Important limits

- A placement or working-set plan is not proof that bytes were transferred, a GPU kernel ran, an expert was loaded, or a model generated tokens.
- Android's current selected Qwen3.5 2B GGUF is not an MoE expert-sharded model. Do not claim expert streaming for it. The general fabric can plan expert residency only when a compatible model adapter exposes that capability.
- SSD is persistent storage, not RAM. Random-read latency, write endurance, I/O amplification, thermal pressure and energy must be measured.
- Speculation and prefetch are optional optimizations. They must be disabled or throttled when they increase tail latency, memory pressure or energy.
- Changing a model's router choices to prefer cached experts changes model behaviour; it is not a transparent cache optimization and requires separate quality evaluation.
- Learning from a conversation does not imply changing foundation-model weights. Durable memory, procedural learning, adapter training and base-weight updates are distinct mechanisms with separate acceptance gates.
- Self-generated examples are hypotheses, not ground truth. Retain provenance and require independent regression evidence before promotion.
- Network-backed resources may expand Friday's engineering capabilities, but the human-side identity, memory, ordinary interaction and continuity remain local and functional offline.

## Acceptance gates

1. Unit tests prove critical/dependency preservation, budget failure, relevance culling, bounded prefetch, transfer-granularity selection, precision quality floors, architecture negotiation, offline locality and outcome-driven adaptation.
2. Android integration tests prove the controller restores/persists aggregate evidence across process recreation.
3. Model adapters prove capability declarations against real model metadata and reject unknown/unsupported features.
4. Runtime tests measure actual page/object/stream I/O, cache hit rate, I/O amplification, prefetch usefulness, p50/p95 latency, energy and thermal effects against an unoptimized baseline.
5. At least two materially different workload/model classes are verified before calling the fabric architecture-universal.
6. Physical-device evidence is required before claiming phone-level memory, latency, battery or thermal improvements.
7. Continual-learning changes require old-task retention, new-task improvement, privacy/provenance checks, versioned rollback and independent evaluation.

Maturity must always be reported separately as specified, implemented, unit-tested, CI-verified, Android-integrated, physical-device-verified or production-accepted.
