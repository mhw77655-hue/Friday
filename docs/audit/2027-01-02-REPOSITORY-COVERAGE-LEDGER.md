# Friday repository coverage ledger — 2027-01-02

Base: main @ e01c220d9fdc7c8dae8ea4fbb35a22d19ff8d41b
Audit branch: audit/friday-repository-coverage-20270102
Scope: initial live-repository baseline. This is not a claim that every source file, test, historical PR, comment, workflow run, device, or external service has been examined.

## Repository facts — FOUND / EXAMINED
- Canonical repository: mhw77655-hue/Friday (public, not archived).
- Default branch: main.
- Repository size reported by GitHub: 236,013 KB.
- Android module/application identity: mobile/app; ai.friday.assistant.
- Branch enumeration: 731 branch refs returned across 9 search pages; all names enumerated. Individual branch diffs and reachability are NOT YET EXAMINED.
- GitHub Actions runs: 15,225 total recorded at time of query. Only newest sample and selected PR runs examined; historical runs NOT EXAMINED.
- Open issue count reported by repository metadata: 114, including pull-request issue records. Issue-by-issue review NOT YET EXAMINED.
- Open PRs examined include #721, #720, #714, #691, #690, #646, #640, #619, #605, #596, #595, #594, #588, #585, #583, #582. Not a complete pagination-backed PR inventory.
- PR #720 is open against main. It pins llama.cpp b12971 commit b9fcf77a499205b15bed35b7b2f3495571bca8cf, builds Android native libraries and verifies load/revision. Its own description explicitly says production InferenceService remains on ASM; no GGUF load/generation is proved.
- PR #721 is open and tests Builder scheduler cadence (15 min owner keep-alive / 360 min otherwise). Its own description says this does not prove continuous physical execution.
- PR #714 is draft/open. Tablet OmniRoute forwarding and separate credential storage are implemented in the candidate; physical Tab A7 service, authenticated model listing and generation remain unverified.
- PR #691 is an open delta-codec foundation; its description says it is not integrated into FridayUpdateClient or release publishing.
- PR #690 is open and merge-conflicted; do not merge without reconciliation and exact-head checks.
- PR #523 must remain untouched until its Q8_0 memory accounting is independently proven correct.

## Canonical authority — FOUND / PARTIALLY EXAMINED
- .ralph/FRIDAY_DELIVERY_PLAN.md is declared by .ralph/REPO_FACTS.md as the sole active delivery authority. It is approximately 870,800 bytes; full section-by-section reconciliation NOT YET EXAMINED.
- .ralph/VISION.md and .ralph/OWNER_WORDS.md define owner vision; only partial content inspected.
- .ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md inspected. It prescribes a specific first Qwen3 0.6B ASMBIN proof path, followed by cortex, memory, nervous system, sleep and learning. This conflicts with newer model-neutral llama.cpp work and must be reconciled without silently discarding owner-approved requirements.
- .ralph/CONTINUOUS_COMPLETION_DIRECTIVE.md inspected. It prioritizes basic voice loop first, then blockers, neural inference, continuity/memory, device understanding/control, adaptive resources, Builder and recovery.
- .ralph/model_backend_proof.md inspected. It documents a historical live Ollama/LFM2.5 1.2B proof through a production call path, but this is historical device evidence, not current physical-device state or proof of offline operation today.
- .ralph/REPO_FACTS.md inspected.

## Builder — FOUND / EXAMINED
- .github/workflows/opencode-builder.yml exists and is active as a workflow, but its agent job has if: false.
- Workflow comments explicitly prohibit hosted model execution and require admitted on-device reasoning.
- Latest observed repair-loop run 53279201584 on main completed with conclusion skipped.
- Builder scheduler cadence test PR #721 is open. No current live physical-phone start/checkpoint/process-death/resume/complete cycle verified.
- Do not remove consent, authorization, provider, cost, privacy or task-scope controls to make the workflow appear operational.

## Brain / inference — FOUND / EXAMINED
- Main commit e01c220 includes conservative architecture-aware GGUF memory preflight, internal proof constraints and bypass of ASM row conversion for llama.cpp preflight.
- PR #720 adds a pinned native llama.cpp Android foundation, not production inference.
- PR #720 identifies the concrete blocker: InferenceService backend and requireBackend are typed as NanoAwareAarch64AsmBackend.
- PR #720 warns not to wire InAppLlamaModelBackend unchanged because it uses fixed OfflineModelCatalog candidate ladders and an older custom JNI surface.
- No current physical-phone two-family offline generation evidence examined.

## OmniRoute / terminal / tablet — FOUND / PARTIALLY EXAMINED
- Prior merged work #705 terminal and #709 phone Node CLI is referenced by current PR #720 as the single supervised Node CLI runtime; current physical phone acceptance not examined.
- Tablet candidate #714 is separate from phone OmniRoute and remains draft; physical tablet is not verified.
- Historical runtime package-size concern (~364–380 MB) is recorded in conversation but not remeasured in this audit; NOT EXAMINED pending current artifact analysis.

## CI / releases / workflows — PARTIALLY EXAMINED
- Recent Actions run sample includes 53279201584 (repair loop skipped) on main.
- Workflow directory and all workflow definitions need a complete parsed inventory; NOT EXAMINED here.
- Release history, signed artifacts, permanent signing identity, exact current versionCode, APK installability and release-vs-candidate state are NOT EXAMINED here.
- A green debug APK/emulator run is not physical acceptance.

## Modules, tests, dependencies, licenses, security, external systems — NOT EXAMINED
- Every Android/Kotlin/native module, package, resource, manifest permission, Gradle script, CMake script and asset.
- Every test's assertions, reachability from production entry points, and ability to fail.
- Dependency graph, licenses, vulnerabilities, repo history bloat and generated artifacts.
- Full PR/issue/comment/review/release/artifact history.
- Phone telemetry, installed build/source revision, crash logs, model runtime counters, and tablet connection.
- Railway, external repositories, model hosts and other service dependencies beyond limited observations above.

## Immediate engineering ranking
1. Reconcile canonical brain brief with newer companion-first/model-neutral decision. Preserve Qwen3 0.6B ASMBIN as a proof target if still owner-authoritative while designing the backend to remain model-neutral; do not hard-code Qwen into architecture.
2. Finish production ModelBackend abstraction and connect pinned llama.cpp to InferenceService; add model-path loading, tokenizer/template handling, streaming, cancellation, unload and memory admission.
3. Prove real inference on device with two materially different model families, airplane mode, measured memory/latency and no HEURISTIC substitution.
4. Complete basic voice loop per active continuous-completion directive.
5. Verify persistent memory/identity continuity and backup/restore.
6. Prove phone OmniRoute process APIs and physical phone runtime; measure/reduce package size without removing required capabilities.
7. Complete tablet physical pairing/health/authenticated model listing/generation independently.
8. Establish honest Builder execution model: current workflow is on-device-only and agent job disabled. Do not silently switch to hosted reasoning; resolve policy/architecture explicitly.
9. Full test/CI/release/security/dependency and physical-device inventory before calling product complete.

## Audit discipline
Every future entry must distinguish FOUND, EXAMINED, NOT EXAMINED, CI-ONLY, SOURCE-ONLY and PHYSICALLY VERIFIED. Do not mark a component complete from build success alone.