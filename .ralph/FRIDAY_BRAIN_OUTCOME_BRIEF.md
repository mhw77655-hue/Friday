# FRIDAY BRAIN — CONTROLLING OUTCOME BRIEF
Date: 2026-12-18
Status: Owner-approved final implementation decision. This brief controls the brain workstream; do not reopen architecture selection or substitute speculative designs.

## Outcome
Friday's brain work serves the human-world side of one continuing individual: Friday herself, with the human-like understanding, memory, learning, judgment, relationship and agency that available technology can support today. Her machine-world side is the full capability space of models, algorithms, computation, storage, software, tools and devices she can use or develop. These are not separate entities or a central core plus disconnected subsystems. The brain is one evolving part of Friday's realization, while all computational mechanisms remain replaceable resources. The local individual continuity must remain available offline; remote models may expand machine-side capability but do not become her identity.

## Fixed implementation order

### 1. First real neural response — current critical path
- Use the pinned Qwen3 0.6B resident model in Friday's app-private model vault.
- Use the isolated `:inference` service and the verified AArch64 worker.
- Map only proven byte-identical dense tensors read-only from the verified GGUF; use file-backed, demand-paged weights. Keep conversion/repack paths for tensors whose layout is not proven identical.
- Complete PR #523, then measure on the physical RMX3472: worker RSS/PSS/VmHWM, RssAnon/RssFile, minor/major faults, MemAvailable, PSI/swap where available, load and first-token latency, sustained generation, foreground responsiveness, unload/reload and OOM/ANR.
- Preserve the 1,536 MiB Android reserve and 512 MiB worker allowance. Never force model loading or bypass admission.
- HEURISTIC is an emergency fallback only. Label it explicitly and never report it as neural brain output.

### 2. Cortex
- Route every normal turn through the neural model.
- Preserve streaming, cancellation and multi-turn context.
- Complete the path voice input → brain → spoken output.
- Voice implementation is frozen during this brain phase; do not expand or refactor voice unless a blocker is proven to prevent the integrated turn.

### 3. Memory
- Implement working, episodic and semantic memory.
- Retrieve by similarity, recency and importance, with a local embedding model and lightweight local index.
- Inject relevant memory on every turn.
- Treat explicit user corrections as highest-priority evidence.

### 4. Nervous system
- Route each turn among reflex, memory-only, neural, neural-plus-retrieval and tool execution.
- Wake only required capabilities and release idle resources.
- Add predictive prefetch only when supported by measured access patterns.
- Extend the existing GlobalNervousSystem and UnifiedProcessAlgorithm; do not replace them.

### 5. Sleep
- Consolidate only while charging and idle.
- Deduplicate, decay, strengthen useful links and log every change with provenance.

### 6. Learning
- Demonstrate measurable behavior change from experience, preferences and routing.
- Consider LoRA only after stages 1–5 are stable and gated by regression/rollback evidence.

### 7. Honest status
- Show the actual provider and model identity per turn, worker/runtime state, RAM and memory counts.
- Distinguish file present, checksum verified, admitted, loaded, generating and completed.
- Unknown or unmeasured states remain explicitly unknown.

## Constraints and exclusions
- Zero budget; no paid/vendor SDKs, accounts or cloud APIs for the offline brain.
- Open-source, on-device components only.
- The user works from a phone; GitHub CI must produce installable builds.
- Keep this deliverable focused on the measured production brain path and the owner's human-world/machine-world definition; do not divert it into speculative philosophical debate.
- A successful build or emulator test is not physical acceptance.

## Stage 1 exit gate
A real physical-phone conversation must identify the Qwen3 model, prove the native worker is loaded, produce non-empty neural tokens from a provider other than HEURISTIC, preserve the protected reserve, avoid OOM/ANR, and remain stable over sustained use. Then verify a five-turn conversation that recalls information from an earlier turn and a previous session. Report the exact installed versionName, versionCode and source revision. If the hardware budget prevents safe admission, keep the model unavailable and report the measured shortfall; do not weaken safety limits.

## Execution rule
Continue in the order above. For each stage: discover → diagnose → design → implement → test → repair → verify → integrate. Do not claim completion without physical or otherwise appropriate acceptance evidence.

## 2026-12-24 memory-admission clarification

The b12971 mmap path must not interpret memory mapping as zero physical RAM. Admission must count the complete mapped GGUF tensor working set, auxiliary tensors, context scratch and native-runtime allowance, while retaining the protected Android headroom reserve (including the existing 1,536 MiB minimum and device-scaled/threshold reserves) plus HostStudy/NAE reserves. It may omit only the *second converted-weight arena* that the old worker created; it must not omit the original mapped tensor pages. Incomplete working-set profiles fail closed. If the measured host cannot cover the model plus these reserves, Friday must defer loading rather than weaken the gate.

The initial PR #566 mmap implementation violated this by returning requiredMemoryMb=0 and removing the reserve/runtime allowance. That implementation was corrected in the candidate. The corrected policy is not yet CI-verified and is not yet connected to the production backend.


## 2026-12-24 production wiring audit

Verified the current production construction in `InferenceService.onCreate`: it creates `NanoAwareAarch64AsmBackend`, which wraps `Aarch64AsmModelBackend` and the selected AArch64 worker. The b12971 `LlamaCppNative` class is not referenced by that production path. Its current JNI surface only provides load, complete-string generation and unload; it does not yet provide true streaming/cancellation or POINT embeddings, and it does not preserve the existing typed message/sampler contract. Therefore the compiled b12971 library is not yet Friday's production brain.

A separate `InAppLlamaModelBackend` / `LocalInferenceEngine` path calls `System.loadLibrary("friday_llama_jni")`, but no matching packaged library or CMake target was found in the repository. Do not use it as a shortcut.

The native integration remains blocked on a contract-preserving adapter, native streaming/cancellation, POINT embeddings, model lifecycle and production composition wiring. Do not mark Stage 1 complete until the installed app generates a real response through that path.
