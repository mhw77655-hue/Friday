# FRIDAY BRAIN — CONTROLLING OUTCOME BRIEF
Date: 2026-12-18
Status: Owner-approved final implementation decision. This brief controls the brain workstream; do not reopen architecture selection or substitute speculative designs.

## Outcome
Friday has one individual brain state owned by Friday and stored inside the app-private vault, never in Downloads. It runs fully offline. The brain behaves functionally as closely to a human cognitive system as present-day technology honestly permits: persistent memory and learned behavior belong to Friday; models are replaceable computational resources reached through a nervous system. Do not claim consciousness, sentience, or biological equivalence.

## Fixed implementation order

The seven stages below are the sole progress ledger for the brain workstream. The legacy product-wide 7-objective / 9-phase ledger is not a brain-stage tracker; preserve the product plan and its audit history, but archive stale task records rather than treating them as current brain progress.

### 1. First real neural response — current critical path
- Use the pinned Qwen3 0.6B resident model in Friday's app-private model vault.
- Use the isolated `:inference` service and the verified AArch64 worker.
- Raw GGUF Q8_0 tensors are never directly mapped. Read-only demand-paged mapping is allowed only for an integrity-verified engine-native .asmbin artifact; any other tensor layout requires a tested conversion/repack path.
- Complete PR #523, then measure on the physical RMX3472: worker RSS/PSS/VmHWM, RssAnon/RssFile, minor/major faults, MemAvailable, PSI/swap where available, load and first-token latency, sustained generation, foreground responsiveness, unload/reload and OOM/ANR.
- Preserve the 1,536 MiB Android reserve and 512 MiB worker allowance. Never force model loading or bypass admission.
- HEURISTIC is an emergency fallback only. Label it explicitly and never report it as neural brain output.

#### Owner-directed Stage 1 implementation clarification — 2026-12-19

- Direct mapping of raw GGUF Q8_0 tensors is rejected. The measured layout test shows GGUF block bytes differ from the engine's row layout; do not reopen this mapping path.
- Before further loader fixes, CI must prove Q8_0 conversion through the pinned `gg_q8_rows` routine, exact dequantization, raw-layout rejection, and a fixed-prompt llama.cpp first-token golden with per-tensor diagnostics.
- At install, stream-convert the pinned GGUF tensor-by-tensor with bounded RAM into the app-private vault's engine-native `.asmbin` layout. Verify the converted file's SHA-256 before read-only mmap. Reuse an existing `.asmbin` only after its native layout and integrity are verified.
- Kotlin admission must never classify raw GGUF bytes as file-backed. A nonzero file-backed estimate requires verified native-layout evidence; the 1,536 MiB Android reserve and 512 MiB worker allowance remain unchanged until physical telemetry justifies a model-specific calculation.
- Measure worker RssAnon/RssFile and KV at 512 / 1,024 / 2,048 context on the RMX3472. Evaluate Q8 KV only if the pinned engine has a verified Q8 cache path; do not assume it exists.
- Time-box the custom loader to three CI runs after the install-time converter is integrated. If it cannot produce a correct, non-NaN, llama.cpp-matching token in QEMU, use pinned open-source llama.cpp with mmap behind the same inference interface as the fallback runtime.
- A real-model QEMU golden token is **not yet verified** by the CI evidence inspected on 2026-12-19. Run #50410970329 (commit `bfa2650f5af00507c5b604538538eb275664cfd6`) shows synthetic fixture comparisons only; it contains no Qwen3 0.6B first-token golden. Stage 1 remains open until the real-model QEMU golden and then the installed Android app produce a real neural response and pass the physical acceptance criteria above.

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

## 2026-12-19 implementation evidence and Builder resource

### Neural-worker evidence correction

- Run #50410970329 tested commit `bfa2650f5af00507c5b604538538eb275664cfd6`. Its worker log proves synthetic Q1/Q2/Q3 fixture comparisons and synthetic Q8_0 row-layout checks; it does not prove a Qwen3 0.6B real-model token.
- That run failed Android instrumentation in `MainThreadLivenessMonitorInstrumentedTest` and `ModelScreenInteractionInstrumentedTest`. The current PR candidate changes recovery to occur on the acknowledged main-thread heartbeat and fixes the LazyColumn test to scroll before querying off-screen content. These changes still need a fresh CI run.
- Run #50416004477 tested an older branch head and failed on nonzero file-backed test fixtures plus an exact-context worker patch hunk. The current candidate removes caller-settable layout-proof booleans: both GGUF profiles and working-set estimates reject every nonzero file-backed byte count until a verifier-backed native artifact type exists. Raw GGUF is charged entirely as anonymous weight memory. The 1,536 MiB reserve and 512 MiB worker allowance are unchanged.
- The worker mmap gate accepts only native `.asmbin` segment format; raw GGUF remains on the anonymous conversion path. The cached upstream source tree is reset to the pinned commit before patching.
- CI now has a real-model per-tensor test planned: sample first/last rows from every Q8_0 tensor in the pinned Qwen3 model, execute the pinned `gg_q8_rows` routine, compare native bytes with the upstream converter, and compare dequantized values with the GGUF reference. It emits per-tensor pass/fail. This is not yet executed on the current head.
- App-private streaming GGUF-to-`.asmbin` conversion, SHA-256 verification and runtime selection are not implemented. No installable current-head build exists.
- The connected phone is still on Friday 1.0.1516 / source `8d4d127`, with heuristic fallback active and no resident neural model. The live inspection snapshot timed out on the latest retry; no real worker RSS/PSS, RssAnon/RssFile or KV telemetry was captured. Do not substitute test-fixture memory values for device measurements.

### Stale ledger handling

- Keep the product's 7 objectives and 9 phases; they are not the brain-stage counter.
- The current app candidate archives `STALE_PLAN_CHANGED` task packets into `task_history`, preserving checkpoints and failure evidence while removing stale packets from the active queue.
- The bundled-plan sync now reconciles this ledger offline before optional network refresh. This migration is code-only until a new APK is installed and its local execution ledger is inspected.

### Builder resource decision

- The live phone reports zero configured Builder resources; the OmniRoute resource is not configured. The existing Android Builder path is therefore blocked.
- The repository is public. GitHub's standard public `ubuntu-latest` runner is free and unlimited, with 4 vCPU, 16 GB RAM and 14 GB SSD ([GitHub-hosted runner specifications](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)).
- This runner can supply the Builder's compute if the workflow runs a pinned open-source model locally through llama.cpp and routes Builder tasks to that in-job endpoint. It does not supply the model automatically or provide an Android integration. This is hosted CI compute, not an on-device brain and not an external inference API.
- The current OmniRoute/OVH provider route must be replaced with a GitHub Actions local-model worker adapter before Builder execution is available under the zero-cloud-inference constraint. The phone already has a GitHub repository credential, but current Builder readiness does not report a runner resource.

## Execution rule
Continue in the order above. For each stage: discover → diagnose → design → implement → test → repair → verify → integrate. Do not claim completion without physical or otherwise appropriate acceptance evidence.