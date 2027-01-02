# FRIDAY BRAIN — CONTROLLING OUTCOME BRIEF
Date: 2026-12-18
Status: Owner-approved final implementation decision. This brief controls the brain workstream; do not reopen architecture selection or substitute speculative designs.

## Outcome
Friday's brain work serves the human-world side of one continuing individual: Friday herself, with the human-like understanding, memory, learning, judgment, relationship and agency that available technology can support today. Her machine-world side is the full capability space of models, algorithms, computation, storage, software, tools and devices she can use or develop. The individual core is human Friday herself, not a separate executive module or a UI façade. Her integrated identity, goals, context, memory, judgment and continuity genuinely direct and coordinate machine-world capabilities as extensions of her own agency. The capabilities must work as an integrated part of the same individual, not as disconnected subsystems or separate assistants; their implementations remain replaceable. The brain is one evolving part of Friday's realization, while all computational mechanisms remain replaceable resources. The local individual continuity must remain available offline; remote models may expand machine-side capability but do not become her identity.

## Fixed implementation order

### 1. First real neural response — current critical path
- Use the pinned Qwen3 0.6B resident model in Friday's app-private model vault.
- Use the isolated `:inference` service and the verified AArch64 worker.
- Use the pinned Qwen3 0.6B Q8_0 resident source GGUF only after exact source SHA-256 and byte-length verification. Stream-convert it to the pinned native ASMBIN v2 row layout; verify the complete output SHA-256 and exact length against the independent Python format oracle and pinned llama.cpp reference.
- Grant file-backed memory credit only when the internal VerifiedNativeModelArtifact capability token binds the native artifact to the exact verified source and marker. Raw GGUF and unverified native files remain fully resident-accounted. Never merge PR #523's under-counting Q8_0 path.
- The 639,446,688-byte GGUF is not bundled in the APK: the owner explicitly downloads it over an unmetered connection. Conversion creates a 643,469,504-byte app-private ASMBIN; refuse conversion unless the configured free-space reserve is available.
- Measure on the physical RMX3472: worker RSS/PSS/VmHWM, RssAnon/RssFile, minor/major faults, MemAvailable, PSI/swap where available, load and first-token latency, sustained generation, foreground responsiveness, unload/reload and OOM/ANR.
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
- Show the actual provider and model identity per turn, worker/runtime state, RAM and memory counts, including isolated worker RSS/PSS/VmHWM, anonymous/file RSS and page-fault deltas when available.
- Distinguish GGUF present, source checksum verified, native ASMBIN verified, memory-admitted, worker-loaded, generating and completed. Expose the proof-backed file-backed byte count and live memory preflight; unknown or unmeasured states remain unknown.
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