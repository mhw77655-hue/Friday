# December 2026 Friday Completion Plan

> **Execution:** Use the installed Superpowers execution and debugging workflows. Execute bounded workstreams in parallel only where interfaces and dependencies are independent. Owner phone acceptance is the sole product acceptance gate; do not require automated test suites or emulators.

**Goal:** Deliver one coherent, truthful, voice-first Friday on the owner's Android phone by 2026-12-31, with working offline neural cognition, real Builder execution, durable individuality and adaptive resource-aware intelligence.

**Architecture:** Friday is one continuing digital individual with two inseparable aspects: her **human-world side** is Friday herself, with the human-like capacities available technology can support today; her **machine-world side** is the full capability space of the machine world that she can use, adapt, combine, replace and create. These are not two entities or a central core coordinating disconnected subsystems. Preserve one Friday identity and a protected authority/continuity trunk. Models, decision engines, memory strategies, inference runtimes and execution hosts are machine-world capabilities, not separate identities or permanent cognitive owners. Any named capability in this plan (including Microbrain X and generative reasoning paths) is a provisional implementation approach to be evaluated and replaced by evidence, not a definition of Friday's mind.

**Tech Stack:** Existing Android/Kotlin application, native inference boundary, GitHub Actions for reproducible builds/signing (not AI execution), Live Control v2, GitHub repository integration, existing model vault and NAE resource governors. Add dependencies only after runtime and license feasibility is demonstrated.

**Spec:** `.ralph/FRIDAY_DELIVERY_PLAN.md`, especially §§3–6, 21–23, 26, 29–32, 42–48.25.

## Global Constraints

- Friday's identity and offline human runtime must not depend on cloud, provider, model or network availability.
- Never represent HEURISTIC as neural generation or a downloaded model as a loaded, generating model.
- Never bypass Android permission, model admission, thermal, battery, privacy, signing, approval or resource controls.
- GitHub credentials remain least-privilege and task-scoped; never expose secrets or request them in chat.
- No unexpected spend; Builder cloud execution requires an actually reachable, no-additional-payment resource.
- Preserve provenance, uncertainty, correction/forget semantics, checkpoints and rollback.
- Do not claim phone behavior from source inspection, build success, CI, scheduled work or a registered resource.
- The owner's phone is the only product acceptance test; automated test suites and emulators are not acceptance requirements.
- Use source inspection, focused build/signing checks and read-only diagnostics only where they materially reduce risk.

## Review Focus

- Model is downloaded but not loadable or resident — phone must report the exact state and never claim generation.
- Resource telemetry is missing or stale — represent UNKNOWN, never fabricate CPU/RAM values or degrade silently.
- Builder has credentials but no execution resource — remain BLOCKED, never equate GitHub access or scheduled work with active execution.
- Microbrain is confident but wrong or out of domain — abstain/escalate; never grant authority.
- A deep model's apparent success is unverified — do not promote it into fast-path learning.

---

### Task 1: Reconcile the canonical plan and objective ledger

**Files:**
- Modify: `.ralph/FRIDAY_DELIVERY_PLAN.md`
- Inspect: Friday Live Control objective ledger and current installed/source revision.

**Interfaces:**
- Consumes: canonical plan revision/hash and read-only phone status.
- Produces: revision-aware objective decomposition whose task states are explicitly not completion evidence.

- [ ] Fetch mainline plan, latest commit, open PRs, workflows, releases and installed-phone snapshot.
- [ ] Record exact source revision, package version, plan hash, objective/phase/task counts and stale-task state.
- [ ] Ensure the phone re-imports the changed canonical plan when its supported revision-sync path runs; if the installed app cannot sync, record that as a code/release dependency rather than manually rewriting ledger state.
- [ ] Confirm every objective remains unassessed until its actual exit evidence exists.

### Task 2: Restore truthful phone and inference baseline

**Files:**
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt`
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/model/InferenceService.kt`
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/model/ModelTier.kt`
- Inspect: native inference backend, model vault, catalog, adapter and diagnostics wiring.

**Interfaces:**
- Consumes: Task 1 baseline and live phone telemetry.
- Produces: exact state distinction for downloaded, validated, loadable, resident, generating and last-successfully-used model.

- [ ] Trace the production path from model selection/import through vault validation, admission, worker load, generation and status reporting.
- [ ] Identify why current ModelManager defaults to HEURISTIC and which native inference paths remain unsupported or disconnected.
- [ ] Reconcile CPU provenance, Android available RAM, kernel available RAM, Friday PSS, thermal and battery readings without collapsing sources.
- [ ] Repair the earliest proven root cause; preserve fail-closed admission and explicit model identity.
- [ ] Build/sign only after source and integration checks; deliver a candidate only when the phone can verify real local generation.
- [ ] Phone acceptance: owner observes a real offline neural response, correct model identity, truthful resource telemetry, voice interruption and recovery. No heuristic substitution.

### Task 3: Unblock real Builder execution

**Files:**
- Inspect: Builder status/planning/worker/resource registration and GitHub credential scopes.
- Modify only the smallest proven Builder/resource integration seams.

**Interfaces:**
- Consumes: Task 1 live Builder state and Task 2 verified local-model availability.
- Produces: a reachable authorized execution resource and one bounded end-to-end Builder completion.

- [ ] Verify the phone's configured GitHub credential through a least-privilege repository operation; never retrieve or expose the token.
- [ ] Enumerate supported local and no-additional-payment cloud execution providers and their reachability/eligibility contracts.
- [ ] Prefer a working local reasoning model if it is genuinely resident; otherwise find and register a supported free/no-additional-payment worker.
- [ ] Do not count GitHub Actions as a coding agent or a scheduled WorkManager job as active execution.
- [ ] Execute one bounded task through discovery, isolated candidate creation, review, exact-head verification and owner-controlled integration.
- [ ] If no legitimate resource exists, keep Builder blocked and document the exact missing prerequisite; do not fake execution.

### Task 4: Specify and implement the Microbrain X first slice

**Files:**
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/policy/InferencePolicyLayer.kt`
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/cognitive/planning/DecisionEngine.kt`
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/model/CognitiveAdmissionPolicy.kt`
- Inspect: `mobile/app/src/main/java/ai/friday/assistant/voice/JevDecisionClient.kt`
- Create focused typed decision contracts and trace/evaluation components adjacent to existing cognitive/model packages.

**Interfaces:**
- Consumes: Task 2 runtime truth, Task 3 Builder execution capability where available, verified task outcomes.
- Produces: typed state/candidate/decision/outcome contracts with calibrated uncertainty and independent policy gating.

- [ ] Audit NanoJev source, training/evaluation pipeline, checkpoint and decision-head format, license, data provenance and inference dependencies.
- [ ] Prove or reject Android CPU/runtime compatibility; do not assume CUDA/Python, safetensors or custom heads are compatible with GGUF/llama.cpp.
- [ ] Define categorical choice, Boolean, ordinal/continuous score, consequence prediction, confidence/calibration and abstention outputs.
- [ ] Replace keyword-only routing with a state-aware policy interface while retaining deterministic fallback.
- [ ] Choose one narrow first domain (model/resource scheduling or Builder action selection) and define an outcome-verifiable dataset contract.
- [ ] Train or adapt no model until there is a legally usable dataset, reproducible training path and measurable baseline.
- [ ] Promote no model until offline inference, held-out quality, calibration, latency, memory, energy and thermal behavior are measured.

### Task 5: Integrate adaptive cognition and verified learning

**Files:**
- Modify only after Task 4 contracts exist: cognitive routing, working memory, model manager, memory retrieval and NAE scheduling.

**Interfaces:**
- Consumes: Microbrain X decisions and verified deep-reasoning/tool outcomes.
- Produces: fast/everyday/deep cognitive routing with an auditable learning loop.

- [ ] Route routine familiar tasks to Microbrain X; everyday generative work to a compatible resident lightweight model; novel/uncertain/high-impact work to deeper reasoning.
- [ ] Escalate on uncertainty, novelty, consequence severity or failed verification; never let confidence grant permission.
- [ ] Record prediction, action, observed result, independent verification, cost and correction with provenance.
- [ ] Promote only verified reusable lessons; retain frozen baselines, held-out evaluation and rollback.
- [ ] Add retrieval-first context, bounded working state, relevant-memory selection and context compression without losing unresolved constraints.
- [ ] Add cache/prefix/KV reuse only where the runtime supports correct invalidation and measurements justify it.

### Task 6: Finish NAE, memory continuity and the December phone outcome

**Files:**
- Existing model vault, ResourceGovernor, NAE, adaptive methods, memory/continuity and Presence production paths.

**Interfaces:**
- Consumes: Tasks 2–5.
- Produces: one coherent signed phone update with truthful capabilities and durable continuity.

- [ ] Measure demand loading, hot/warm/cold residency, paging, eviction, prefetch, batching, cancellation and quantization on the actual host.
- [ ] Compare quality, verified completion, latency, memory, energy, thermal, storage/network traffic, offline availability and recovery against baseline.
- [ ] Ensure episodic/semantic memory, relationship continuity, correction/forget and task checkpoints survive model/provider swaps, process death and offline use.
- [ ] Integrate voice, image/media/document/web/video understanding through provenance-aware evidence interfaces without claiming unsupported modality coverage.
- [ ] Keep the protected identity/authority/privacy/signing/checkpoint/rollback trunk separate from replaceable cognitive branches.
- [ ] Produce one coherent signed update; the owner performs the final phone acceptance pass.

## Execution order and concurrency

Tasks 1 and independent source audits in Tasks 2–4 may run concurrently. Task 2's verified runtime is a prerequisite for meaningful local Builder execution and on-device Microbrain acceptance. Task 4's contracts precede Task 5 integration. Task 6 integrates only proven slices. Keep work-in-progress bounded; integrate small, source-reviewed changes instead of accumulating parallel branches.

## Completion record

For every task, record exact branch/commit, changed files, source/build evidence, blockers and phone-observed behavior. A successful build is not application acceptance. The final report must separate implemented, built, installed, phone-observed and still blocked capabilities.
