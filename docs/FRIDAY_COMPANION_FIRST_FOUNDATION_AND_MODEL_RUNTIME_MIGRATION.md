# Friday companion-first foundation, algorithm register and model-runtime migration

**Decision record:** 2027-01-01  
**Applies to:** Friday Android product, model/runtime work, Builder/REA, voice, memory, tablet and future capabilities  
**Status:** owner-direction addendum for review; not a replacement for the canonical delivery plan until reconciled and synchronized  
**Working implementation branch:** `fix/native-llama-mmap-b12971-20261223` (existing PR #566; do not merge merely because this addendum or its build passes)

## 1. Product outcome and governing principles

Friday is one continuing digital individual. Her human-world side is her identity, personality, memory, relationships, understanding, judgment, motivation, learning, imagination and continuity. Her machine-world side is the open-ended set of models, algorithms, compute, storage, software, tools, networks, sensors and devices she can use or develop.

Friday is a companion first. Build in this order, with a real installed-phone acceptance outcome at every stage:

1. **Talk:** real local model reply in airplane mode.
2. **Remember:** durable personal memory with export, backup, reinstall and restore.
3. **Speak:** offline Egyptian-Arabic speech input and natural voice output; then interruption and wake-word.
4. **Become someone:** stable, inspectable and correctable personality/preferences/continuity across model swaps.
5. **Act:** add phone capabilities one at a time, with permission and postcondition verification.
6. **Initiate:** optional proactive check-ins and suggestions, learning from acceptance/rejection.
7. **Grow:** Builder-assisted skill/code improvement; tablet and other devices follow, not precede the companion.

This is the current owner-directed product order. Earlier plan text that pins Friday's conversational architecture to one named model or one inference engine must be reconciled against this newer model-neutral requirement. Model names are candidates, never architecture identifiers.

### Non-negotiable engineering rules

- One task, one goal, one task branch and one PR.
- Builder/CI builds; phone is the real acceptance device.
- Independent AI review of the implementation, not self-approval.
- Three failed attempts maximum, then stop with exact error, failing step and evidence.
- No weakening resource reserves, tests, permissions, privacy, or security gates to force a success.
- No cloud fallback for a task whose acceptance says offline.
- No model, language, framework or research technique becomes mandatory merely because it is fashionable.
- Keep one model lifecycle authority (ModelManager), one production inference service boundary, one resource-admission authority (NAE/Nano), one task ledger and one canonical delivery plan.
- Preserve all existing capabilities until replacement is demonstrated; use reversible migration and rollback.
- CI success is build/test evidence, not physical phone acceptance.

## 2. Immediate critical path: model-runtime independence

### Current source evidence (rechecked against main and PR #566)

Main at the time of this record: `f43ba9a5bf1a245d89a3d290cd308f30c27a2915`.

Relevant main paths:
- `mobile/app/src/main/java/ai/friday/assistant/model/InferenceService.kt`
- `mobile/app/src/main/java/ai/friday/assistant/model/ModelBackend.kt`
- `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt`
- `mobile/app/src/main/java/ai/friday/assistant/model/InAppLlamaModelBackend.kt`
- `mobile/app/src/main/java/ai/friday/assistant/model/adapters/LocalInferenceEngine.kt`
- `mobile/app/src/main/java/ai/friday/assistant/model/adapters/LlamaCppAdapter.kt`
- `mobile/app/src/main/cpp/CMakeLists.txt`
- `mobile/app/src/main/cpp/llama_jni.cpp`
- `mobile/app/src/main/cpp/llama_jni.h`
- `mobile/app/src/main/java/ai/friday/assistant/model/storage/GgufInspector.kt`
- `mobile/app/src/main/java/ai/friday/assistant/model/storage/UniversalGgufImporter.kt`

Verified observations:
- Production `InferenceService.onCreate` constructs the Nano-aware AArch64 ASM backend; the production service is not selecting the llama.cpp JNI implementation.
- Main CMake excludes the legacy llama JNI sources from production compilation.
- Legacy `llama_jni.cpp` and Kotlin `LocalInferenceEngine` remain in the repository, but source presence is not production reachability.
- `InAppLlamaModelBackend` exists but its legacy `friday_llama_jni` library is not the packaged production backend.
- GGUF inspection/import support exists, but importability does not prove that a backend supports the model architecture, tokenizer, template, tensor types or operators.
- ASM backend documentation/source describes support restricted to Qwen3/Qwen3.5 families. This is a genuine model-family restriction.
- `ModelBackend` already provides a backend abstraction; `ModelManager` is intended to remain the single lifecycle authority.
- PR #566 already adds a pinned llama.cpp b12971 native build/JNI foundation and corrected conservative mmap admission. Its own PR description says it is not production-wired and its JNI surface does not yet satisfy the full production contract.
- PR #566 branch currently still constructs `NanoAwareAarch64AsmBackend` in `InferenceService`. Do not confuse a compiled native library with a selected production backend.
- PR #542 is a separate Qwen-specific demand-paged ASMBIN path, is behind main, and does not solve general model-family portability. PR #523 remains unmerged while its Q8_0 accounting is under-counted. Do not merge either as a shortcut or weaken their memory-accounting rules.

### Target architecture

```
Friday identity / personality / memory / cognition
                    |
          stable model-neutral API
                    |
       ModelManager (single lifecycle)
                    |
     isolated :inference service process
                    |
     selected backend + capability report
          /              |             \\
   llama.cpp          ASM legacy       future engines
          |
   imported compatible GGUF models
```

The model runtime and the model are replaceable resources. Friday's identity, memory and personality must survive changing both.

### Required migration work

1. Pin an exact upstream llama.cpp commit (PR #566 currently uses b12971); record source, license, API compatibility and update procedure. Do not build an unpinned moving branch.
2. Build Android ARM64 native libraries in GitHub Actions with Android NDK/CMake. Use portable Android settings (`GGML_NATIVE=OFF`, `GGML_OPENMP=OFF`, `GGML_LLAMAFILE=OFF`, `LLAMA_OPENSSL=OFF` unless a reviewed need changes them). Do not enable host-specific CPU flags in cross compilation.
3. Integrate llama.cpp behind the existing production `ModelBackend` contract and preserve the isolated `:inference` process.
4. Preserve streaming, cancellation, unload, model identity, POINT embeddings (or explicitly negotiate unsupported capability), runtime diagnostics, transactional replacement and resource re-admission. A complete-string JNI demo is not an acceptable production replacement.
5. Use GGUF metadata and llama.cpp's tokenizer/template facilities. Prefer the model's embedded chat template; support validated explicit overrides only when needed. Never assume Qwen's format for every model. Fail with a clear unsupported-template/architecture diagnostic rather than silently formatting a wrong prompt.
6. Model discovery/import must be code-independent: new compatible GGUF model files should not require an app release. Validate architecture, tokenizer, tensor types, quantization, special tokens, chat template, context and backend operator coverage before advertising compatibility.
7. Keep ASM as a reversible fallback during migration. Remove it only after production parity, performance and physical acceptance; do not create a second ModelManager or model loader.
8. Resource admission must account for mapped tensor pages as potentially resident, KV cache, compute/scratch buffers, auxiliary tensors, runtime/worker overhead, Android reserve and concurrent workloads. mmap is not zero-RAM. Preserve established reserve/worker allowances until real device measurements justify a reviewed change.
9. Re-admit/reduce context/unload safely under pressure. Record requested and effective context, file size, estimated working set, measured PSS/RSS/VmHWM, RssAnon/RssFile, faults, MemAvailable, PSI/swap where available, load time, first-token latency and tokens/sec.
10. Test two materially different GGUF architecture families through the installed app in airplane mode. Test import, load, reply, streaming, cancel, unload/reload, app/service restart, template correctness and memory safety. Physical phone evidence remains mandatory.

### Acceptance for Task 1

- CI-built APK from the task PR with versionCode/source revision.
- Two materially different compatible model families imported without application code changes.
- Both generate real responses through Friday's production chat path in airplane mode.
- Logs prove exact model file identity/hash, architecture, selected backend, template source, load success, generation completion and resource measurements.
- No heuristic/cloud response is misreported as neural inference.
- Switching model leaves identity/personality/memory unchanged.
- Existing tests plus new regression tests pass; emulator instrumentation passes.
- Owner confirms the actual APK on the phone. Until then status is CI/source-only, not phone-accepted.

## 3. Egyptian Arabic model evaluation

A runtime does not make a weak model linguistically capable. Run a controlled bake-off after model-family portability is restored.

- Use the same fixed 20-message Egyptian Arabic evaluation set for every candidate; include colloquial everyday conversation, ambiguous phrasing, spelling variation, humour, instruction following, multi-turn references and memory-grounded questions.
- Compare multiple open model families and 1–4B candidates only where measured phone memory permits; do not assume a parameter-count winner.
- Measure native dialect naturalness, comprehension, factuality, conversational consistency, refusal correctness, prompt adherence, first-token latency, generation throughput, load time, peak PSS/RSS/VmHWM, context capacity, thermal/battery impact and stability over repeated turns.
- Blind-score responses with a fixed rubric and retain raw prompts/responses, model hashes, quantization, runtime version and device state.
- Select the best model that actually fits the phone safely. If none reaches the quality threshold, document the gap and evaluate fine-tuning/distillation on a suitable machine; do not keep changing Android app code to compensate for model quality.
- Keep model catalog entries as metadata/capability descriptions, not hard-coded branches in the architecture.

## 4. Algorithms and methods discussed for the whole project

This is a research/implementation registry, not a list of things that must all be built. Each method must have a destination, evidence, baseline, cost, risk and benchmark before adoption.

### 4.1 Inference and model optimization
- GGUF metadata inspection; tokenizer discovery; model-embedded chat-template application; architecture/operator capability negotiation.
- mmap and demand paging; proof-backed file-backed weight accounting; bounded page residency; incremental model loading.
- Quantization: Q2/Q3/Q4/Q5/Q6/Q8 and precision/quality comparisons; per-layer or mixed precision where supported.
- KV-cache sizing and optional KV quantization; context-length adaptation; bounded batch and micro-batch sizing.
- Flash attention where supported; CPU SIMD and runtime kernel dispatch; Arm KleidiAI; optional Vulkan/OpenCL only after device-specific validation.
- Speculative decoding/draft-model verification when the target and draft are compatible and measured faster.
- Prompt/context compaction; token budgeting; progressive response refinement; streaming decode.
- Model-load and generation telemetry; first-token and tokens/sec measurement; thermal-aware thread selection; adaptive context reduction.
- Weight/model deduplication, checksummed downloads, resumable import, atomic promotion and safe unload/reload.
- Model bake-offs, held-out evaluation, regression corpora and quality-constrained optimization.

### 4.2 Memory and continuity
- Working, episodic, semantic, autobiographical, relationship, procedural, emotional, prospective and self-memory representations (logical categories; not necessarily separate databases).
- Similarity/embedding retrieval, recency weighting, importance weighting, relevance weighting, novelty, reliability and provenance.
- Bounded context reconstruction and memory injection; temporal and causal relationships.
- ExperienceRecord, MemoryCandidate, PromotionFactors, MemoryConsolidator, MemoryUpdateEngine, MemoryConflictResolver and ContinuityPersistence patterns.
- Promotion/rejection/defer decisions; recurrence and confidence; source reliability; correction/supersession without destroying history.
- Temporal edges: BEFORE, DURING, CHANGED_TO, SUPERSEDED_BY, DERIVED_FROM, CONTRADICTS and CAUSED.
- Fast experience capture and slower consolidation; replay, reflection/dreaming, multi-timescale learning, selective reinforcement, forgetting propagation and backup/restore.
- Held-out retrieval tests and model-swap continuity tests. Repeating old chat in a prompt is not evidence of learning.

### 4.3 Learning and predictive cognition
- Successor Representation for expected future-state occupancy and useful predictive caches.
- JEPA-style latent prediction (situation/video) as research, with representation prediction, observation, prediction error and held-out evaluation.
- Prediction-to-reflex promotion only after repeated evidence, calibration, baseline advantage, lower compute cost, low risk and reversibility.
- Prediction, plasticity, replay, credit assignment, neuromodulation-inspired weighting, developmental growth/pruning, social learning and multiple timescales.
- Causal learning, curiosity/gap discovery, imagination/simulation, metacognition, reflection, transfer, preference development and world-model construction.
- Uncertainty calibration, contradiction detection, source-reliability learning and inner-speech/efference-copy-inspired prediction as computational analogies, not claims of biological equivalence.
- Bounded possibility cascades: novelty, benefit, evidence, risk, cost and testability; every branch must have a falsifiable prediction and stopping condition.

### 4.4 Resource adaptation and systems optimization
- Live telemetry: RAM/PSS/RSS, CPU, GPU/NPU, storage/bandwidth, battery/charging, thermal state, foreground/background and network state.
- Resource-state governor: normal, low-memory, high-memory pressure, thermal pressure, battery pressure, background and recovery; hysteresis to prevent oscillation.
- Admission control, headroom, resource negotiation, fair scheduling, deadline/priority/risk/cost budgets and graceful degradation.
- Streaming, paging, culling, caching, prefetch, pooling, speculation, compression, dependency closure, async I/O, scheduling and fault isolation.
- Utility/relevance culling for irrelevant work/context only; never cull protected identity, critical memory or safety dependencies.
- Predictive prefetch for both model resources and memory/tool context; measure actual avoided latency and I/O.
- Host fingerprinting/adaptation, staged configuration, validation, atomic activation and rollback.
- UniversalAdaptiveFabric / Adaptive Methods Fabric principle: generalize a method across at least two materially different domains before calling it universal.
- Expert Fabric concepts: mmap-backed expert storage, bounded host cache, shared-expert pinning and route-history prefetch; require Android runtime proof before acceptance.

### 4.5 Reasoning, planning and capability choice
- Logical, causal, abstract, analogical, constraint-based, probabilistic and uncertainty-aware reasoning.
- Hypothesis generation/testing, evidence ranking, contradiction resolution, search/exploration, deterministic solvers and neural specialist inference.
- Dependency-aware task/goal graphs, multi-step planning, cost/risk/benefit scoring and plan verification.
- Adaptive deliberation: deterministic/reflex, memory-only, neural, retrieval-augmented, tool-assisted or combined path according to task complexity and risk.
- Capability contracts describing outcome, prerequisites, permissions, resources, risks, quality and postcondition verification.
- Keep the chooser replaceable; do not create duplicate schedulers or execution authorities.

### 4.6 Voice and perception
- VAD, wake-word, STT, streaming transcription, end-of-turn/silence detection, turn ownership and interruption/barge-in.
- TTS, voice identity/prosody, punctuation-aware segmentation, chunk pre-roll, asynchronous synthesis, playback timing, audio focus and cancellation.
- Attention fusion across touch, screen, microphone and permitted notifications; monotonic clock arbitration and stale-state fallback.
- Image/video/audio encoding, keyframe extraction, temporal representation, scene/motion prediction, multimodal fusion and provenance/confidence.
- Offline Egyptian Arabic STT/TTS evaluation is an acceptance requirement, not assumed from a model's language label.

### 4.7 Builder, REA and engineering intelligence
- Durable single task queue; acceptance criteria; task dependency graph; leases, idempotency, checkpoints, interrupted-task resume and no-progress detection.
- Source/artifact acquisition, static/runtime inspection, behavior reconstruction, root-cause hypotheses, competing-hypothesis testing and evidence-linked diagnosis.
- Isolated candidate branch, CI build, regression tests, independent review, authorized promotion, rollback and installed-device verification.
- Three failed attempts then stop/report; no endless blind retries.
- REA static APK/DEX/native/dependency/build graph inspection, runtime traces, artifact hashes and evidence provenance.
- Reproducible experiments, A/B tests, historical baselines, benchmark records, failure memory and reusable regression detectors.
- One worker writes, another independent AI reviews; neither can weaken tests or declare its own work accepted.
- 24/7 means durable queue, observable worker heartbeat, checkpointed progress and safe resumption; it does not mean an external model autonomously wakes without a trigger or a guaranteed always-on Android process.

### 4.8 Security, reliability and recovery
- Cryptographic hashes/signatures, immutable artifact identity, provenance, atomic writes/promotion, idempotency, schema versioning and dependency closure.
- Timeouts, cancellation, circuit breakers, bounded retries, resource reclamation, graceful degradation, fault isolation and verified rollback.
- Regression, property-based, fuzz, concurrency, stress, soak, fault-injection, resource-pressure, thermal, leak, crash and ANR tests.
- Independent immune/recovery failure domain; detect, classify, preserve unaffected state, contain, recover, verify, rollback and record.
- Convert confirmed failures into regression tests and detection rules.

## 5. Programming languages and research technologies

Languages are tools, not architectural pillars. No language is adopted because it is new.

- Kotlin: Android UI, lifecycle, orchestration and platform integration.
- C/C++: JNI, native inference and optimized kernels.
- Rust: memory-safe native components where measured value justifies FFI and build cost.
- Python: training, conversion, evaluation, automation and benchmarks.
- JavaScript/TypeScript: OmniRoute, Builder integrations and machine-side tools.
- Zig: small native utilities and systems experiments.
- Mojo: tensor/AI kernel research; not a required Android runtime.
- MoonBit: portable sandboxed computation experiments.
- Blood: investigate compiler maturity, safety guarantees, target support, ecosystem and interop before any production use.
- Gleam: fault-tolerant coordination/service research, not an Android app rewrite.
- Unison: reproducible code identity/distributed computation research.
- Hare: minimal systems experiments.
- Roc: functional algorithm experiments.
- Carbon: possible C++ interoperability research; not a current dependency.
- Hylo: memory-safe data-structure/language research.
- NASM: architecture-specific assembly experiments only where portability and maintenance costs are justified.
- Any other emerging language: record version, license, maturity, Android/NDK support, toolchain reproducibility, interop, binary size, performance, safety and a benchmark before adoption.

## 6. Companion implementation order and acceptance gates

1. **Talk:** production local neural response, model-neutral runtime, airplane-mode acceptance.
2. **Remember:** durable memory capture/retrieval/consolidation, export/backup/reinstall/restore.
3. **Speak:** offline Egyptian Arabic STT/TTS, turn-taking and interruption.
4. **Become someone:** inspectable/correctable personality and preference continuity across model swap.
5. **Act:** one permissioned phone capability at a time with verified postconditions.
6. **Initiate:** owner-controlled proactive suggestions with opt-out and feedback.
7. **Grow:** Builder/REA, self-improvement, tablet and other devices.

OmniRoute is a machine-side engineering/tool environment, not Friday's human-world brain. Its phone and tablet installations are separate device runtimes with distinct capabilities, resources, permissions and state; one device's successful operation does not prove the other's.

## 7. Evidence ledger for this task

| Claim | Current status |
|---|---|
| Main production inference path is ASM, not llama.cpp | Source-confirmed on main and PR #566 |
| Legacy llama JNI/Kotlin sources exist | Source-confirmed |
| Legacy JNI is not the production selected backend | Source-confirmed |
| PR #566 builds pinned b12971 native foundation | PR description and branch CMake/source-confirmed |
| PR #566 uses b12971 in production | False; InferenceService still constructs ASM |
| Full production streaming/cancellation/POINT contract is implemented by b12971 bridge | Not established; PR description says incomplete |
| Two different model families reply in airplane mode on physical phone | Not tested / not accepted |
| Egyptian Arabic winner selected by controlled benchmark | Not tested |
| Model swapping preserves companion continuity | Not tested |
| CI build from this addendum branch | Pending after commit |
| Physical phone acceptance | Not available in this GitHub-only task |

## 8. Immediate Builder task: complete the llama.cpp production migration

**Task ID:** `model-runtime-independent-llamacpp-001`

**Goal:** make llama.cpp the first-class production GGUF backend behind Friday's existing model lifecycle, without losing ASM as a reversible fallback, and enable two distinct compatible model families to answer offline.

**Instructions:** inspect current main, this PR and all relevant tests before editing. Do not blindly reuse the legacy JNI wrapper. Complete the native API and Kotlin adapter so it satisfies the real production streaming, cancellation, unload, embedding capability negotiation, diagnostics and model identity contract. Wire it into the existing isolated inference service and ModelManager. Use model metadata/tokenizer/template facilities rather than Qwen-specific prompt formatting. Preserve NAE admission and all Android reserves. Add failing regression tests first. Add explicit architecture/template incompatibility tests. Keep the ASM backend as fallback until llama.cpp passes the same production contract. Do not merge PR #523; do not weaken its memory accounting. Do not merge PR #542 as a shortcut. Do not change Builder security/workflow authority, signing, permissions or cloud policy.

**Acceptance criteria:**
1. CI builds ARM64 native llama.cpp from exact pin and assembles an installable APK with versionCode and source SHA.
2. Unit/contract tests cover lifecycle, streaming, cancellation, model identity, template selection, unsupported model diagnostics, transactional switching and resource admission.
3. Android emulator instrumentation proves native library load, GGUF metadata discovery, real token generation, stream cancellation and unload.
4. On the owner's physical phone, two different supported GGUF architecture families both answer in airplane mode; logs identify model hash, architecture, template and backend.
5. Model switching preserves Friday identity/memory; no cloud/heuristic fallback is counted as neural response.
6. Resource telemetry is captured under load; no reserve is bypassed and no OOM/ANR is observed in the acceptance run.
7. Independent AI review checks the diff and evidence.
8. Three failed attempts maximum; then stop and report exact failure.

**Do not claim completion from CI alone.** CI can prove compilation and emulator behaviour. The physical installed phone remains the acceptance gate.

## 9. Sources and related work to reconcile

- Canonical plan: `.ralph/FRIDAY_DELIVERY_PLAN.md` (sole active delivery plan; this document is an addendum pending reconciliation).
- Brain outcome brief: `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` (contains an earlier Qwen-pinned sequence; reconcile its engine/model assumptions with the newer owner-directed model-neutral requirement).
- Adaptive Model Execution Fabric: `docs/FRIDAY_ADAPTIVE_MODEL_EXECUTION_FABRIC.md`.
- Predictive cognition / JEPA strategy: `docs/PREDICTIVE_COGNITION_JEPA_VIDEO_AND_MODEL_STRATEGY.md`.
- Host adaptation control plane: `docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md`.
- PR #566: pinned llama.cpp b12971 native foundation and conservative mmap admission; not yet production-wired.
- PR #542: Qwen3 demand-paged ASM/ASMBIN candidate; separate from general runtime portability.
- PR #523: keep unmerged while Q8_0 memory accounting under-counts.
- Upstream llama.cpp Android/build documentation: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md and https://github.com/ggml-org/llama.cpp/blob/master/docs/build.md.

## 10. Change-control note

This addendum records the conversation's product direction, model-runtime diagnosis, algorithm inventory, language research placement and acceptance strategy in one durable GitHub document. It does not silently rewrite or supersede the canonical delivery plan. The next reconciliation must update the canonical plan and its APK-bundled mirror together, then pass the repository's plan-consistency checks.
