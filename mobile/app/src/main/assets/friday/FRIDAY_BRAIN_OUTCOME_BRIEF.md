# FRIDAY BRAIN — CONTROLLING OUTCOME BRIEF
Date: 2026-12-18
Status: Owner-approved final implementation decision. This brief controls the brain workstream; do not reopen architecture selection or substitute speculative designs.

## Outcome
Friday has one individual brain state owned by Friday and stored inside the app-private vault, never in Downloads. It runs fully offline. The brain behaves functionally as closely to a human cognitive system as present-day technology honestly permits: persistent memory and learned behavior belong to Friday; models are replaceable computational resources reached through a nervous system. Do not claim consciousness, sentience, or biological equivalence.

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
- Do not pursue self-constructing brain, donor-independent reconstruction, architecture search or consciousness claims in this deliverable.
- A successful build or emulator test is not physical acceptance.

## Stage 1 exit gate
A real physical-phone conversation must identify the Qwen3 model, prove the native worker is loaded, produce non-empty neural tokens from a provider other than HEURISTIC, preserve the protected reserve, avoid OOM/ANR, and remain stable over sustained use. Then verify a five-turn conversation that recalls information from an earlier turn and a previous session. Report the exact installed versionName, versionCode and source revision. If the hardware budget prevents safe admission, keep the model unavailable and report the measured shortfall; do not weaken safety limits.

## Execution rule
Continue in the order above. For each stage: discover → diagnose → design → implement → test → repair → verify → integrate. Do not claim completion without physical or otherwise appropriate acceptance evidence.