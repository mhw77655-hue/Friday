# Phase 2 — component and production-reachability audit

This is a risk-weighted component review, not a claim that all 118 Android packages have been line-by-line reviewed. All 1,800 Git-tree paths are separately inventoried. Status vocabulary: **phone-verified**, **CI-only**, **source-wired**, **source-only/optional**, **blocked**, **unmeasured**.

## Production path and core components

| Component | Purpose / objective | Production reachability and current status | Bottleneck / hidden dependency / next proof |
|---|---|---|---|
| Android host / app startup | Embodiment, permissions, lifecycle, navigation | `MainActivity` / `FridayApplication` / `FridayEngine` are production source path; installed app 1.0.1516 on RMX3472. Startup and services are present. | Physical end-to-end capability acceptance is incomplete. The app's main-process PSS is 39 MiB; this is not worker memory. |
| TurnPathAssembly | One production composition for identity, memory, cognition, process algorithm, capability fabric and latency | Constructed by `FridayEngine`; source-wired. | 50-node system graph is all NOT_MEASURED; need runtime trace from actual UI/voice entry to persisted outcome. |
| CognitiveEngine / UnifiedProcessAlgorithm | Reasoning, context, emotion/social, prediction and learning | Constructed by `TurnPathAssembly`; source-wired. | No held-out multi-turn or causal developmental-learning acceptance; objectives A–E unassessed. |
| Forget / tombstone propagation | Honor explicit forget and prevent re-learning across body memory, individual experience, graph, vector index, traces, derived summaries and caches. | Main production path is NOT WIRED: `PlatformPorts.memoryForgetter()` defaults null; AndroidPlatformPorts does not override; TurnPathAssembly passes null; CognitiveEngine skips purge. PR #525 wires a local tombstone/purge path but has correctness risks: 4-character token floor, ANY-token overblocking, broad `remember` un-tombstoning, non-atomic rewrite, silent malformed-record drops, false `completed`, missing VectorStore. | Treat as a privacy-critical gate. Add exact phrase/source IDs, narrow token-family matching, atomic/fsync persistence, fail-closed corruption handling, per-carrier receipts and byte-scan + crash-injection tests before merge. |
| Identity / continuity / memory stores | Preserve one individual across process/model changes | App-private store abstractions and identity/memory graph are constructed. | Several distinct stores and legacy packages exist; semantic embeddings are unavailable (active point embedding count 0). Need restart/upgrade/forget/restore and replay-blocked tests. |
| ModelManager | Model catalogue, import, admission, lifecycle and provider selection | Constructed in production; local inference service is READY. | Current active provider is HEURISTIC; zero active generations. A loaded generic backend handle is not a loaded neural model. |
| UniversalGgufImporter / OfflineModelLibrary | App-private model vault and provenance | Uses app-private `filesDir/models`; importer records and verifies SHA-256. Qwen3-0.6B catalog artifact is installed/hash-verified. | Raw GGUF is copied; no one-time install converter or verified engine-layout artifact. Imported model status is size-matched until load-time checksum verification. |
| ProcessIsolatedModelBackend / AArch64 worker | Offline neural inference isolated from UI | Production ModelManager receives process-isolated backend; ARM64 worker build and QEMU/reference tests pass on main CI. | Phone has no neural generation; 832 MiB admission deficit. Worker-specific RSS/anon/file/KV telemetry is absent. |
| PR #523 demand paging | File-backed dense weights and conservative admission | Draft only. Mapping is unconditionally routed to anonymous allocation; Kotlin file-backed bytes are zero. | Q8 test currently fails in Python dequantization; no verified install conversion, golden real-model token or phone memory measurements. Do not merge. |
| Voice input / VoiceOrganismHost | Speech capture, ASR, interruption and lifecycle | Host BOUND/READY; lifecycle shows some final transcripts and replies. | 8 empty results, 13 STT failures, VAD FAILED, one voice process crash. Locale support inconsistent/pending. Voice is frozen during brain phase unless it blocks integrated turn. |
| Voice output | Audible reply | Production VoiceOutputPath exists; default provider is Android System TTS. | Kokoro model is absent; do not claim neural voice identity. Seven TTS completions are lifecycle events, not a quality benchmark. |
| OmniRoute embedded runtime | Optional local gateway for external provider routing / Builder | Packaged by CI; local runtime service and management client exist. | No cloud reasoning provider configured; runtime.status has no active provider connections. Four historical `:omniroute` native process-exit records. It is not the local brain. |
| AntiGem bridge | Local pairing, redacted diagnostics and explicit task handoff | Settings UI, loopback client and encrypted credential store exist; focused JVM regression history exists. | No current phone pairing/report-to-Builder round-trip evidence. It is a manual handoff, not autonomous Builder execution. |
| Builder / Fabricator | Execute engineering tasks, produce patches and verify outcomes | Task/ledger orchestration and artifact-store classes exist. | No production FabricationBackend; local source synthesis disabled; worker inactive; no eligible no-additional-payment resource. BLOCKED. |
| Objective/task ledger | Plan sync, decomposition, evidence, completion | Live ledger accessible and read; 7 objectives / 9 milestones / 67 tasks. | A–E unassessed, F/G reassessment, milestones 0–8 zero evidence refs; stale tasks and blocked decomposition. |
| Shizuku / Android agency | Typed privileged package/system operations | Shizuku READY; one helper process; no stale candidates in latest snapshot. Typed package query, app launch/screen capture and limited settings actions exist in source. | Broad package disable/uninstall/restore is not proven. UI/accessibility and second-screen actions require physical acceptance. PR #502 is non-mergeable and over-scoped. |
| GitHub integration / updater | Repository provenance, signed updates and task relay | GitHub credential configured; signed candidate 1.0.1520 exists. | Current remote Live Control still uses Railway/Supabase; canonical plan says migrate to GitHub-only authenticated bounded queue. Update/rollback physical acceptance is not proven. |
| UI routes | User-facing access to product capabilities | Current `FridayNavHost` has 15 composable routes. | The screen matrix records 9 routes with interaction coverage and 6 read-only routes. Historical 21-route audit is superseded. |
| Vision / camera presence | Optional visual presence | `CameraPresenceController` uses Google ML Kit face detection; source path exists. | Vendor SDK conflicts with strict open-source-only constraint; physical camera outcome not accepted. Replace or remove only after dependency/use audit. |
| Device health / Sentinel | Detect failure, verify outcomes and report evidence | Static source inventory, Kotlin audit, test shards and diagnostic snapshots exist. | Sentinel contract requires independent mutation/negative-control tests, persistence/fault injection and long-run health probes; mutant test is skipped in latest main CI. |
| Updates / release / recovery | Signed APK, install, verify, rollback | Production-signed candidate 1.0.1520 / code 2520 verified by CI and retained as Actions artifact. | No physical install/upgrade/rollback acceptance. Latest published GitHub Release is 1.0.1178; public release intentionally withheld. |

## Forget candidate review

PR #525 is open/non-draft (36 commits, 14 files), latest head 22df296; run #50340446501 was cancelled and #50340952282 is in progress. It wires `JsonlTombstoneStore` into the Android turn composition, but it does not yet prove complete erasure. The production call passes a provenance ledger, trace store, graph store, memory store and individual experience; it does not pass a VectorStore. The current implementation uses unsalted token hashes, ignores tokens shorter than four characters, suppresses on any single token overlap, and the CognitiveEngine selects and tombstones entire memory contents on ANY token overlap. Explicit remember clears all tombstones sharing any token; the tombstone file is rewritten non-atomically, malformed lines are silently skipped, and completion is reported without per-carrier proof. The current test set has a specific locker-code case but lacks short-token, common-token collision, corruption, crash, partial-failure and full Android end-to-end byte-scan tests. Do not merge until repaired.

## Source-only, optional, legacy or misleading surfaces

- `InAppLlamaModelBackend`, `LlamaCppAdapter`, `OllamaAdapter` and the stale `.ralph/model_backend_proof.md` are not the selected production brain route. Current CMake explicitly excludes llama.cpp/Ollama. The owner-selected path is llm.asm; do not reintroduce llama.cpp.
- `JevDecisionClient` is a credential-gated HTTPS decision adviser, constructed in the production engine but optional. It is not an open-source local model and must not be treated as Friday's brain.
- `CloudModelRouter` / OmniRoute external-provider adapters are optional machine-side routes. Current phone status reports no configured cloud reasoning provider; they do not provide local neural inference.
- `MLKit` is a proprietary Google vendor SDK in the optional camera presence path. It is not part of the local model brain.
- `HumanCore`, old JARVIS/Companion Core specs and old model portfolio docs contain historical architecture; they are not proof of production wiring.
- The `Model-free Device Lab` is a screening/measurement tool, not a language model or inference engine.
- Tools and capability screens must report operation-level evidence, not a registry flag or a service READY state.

## Product surface coverage

The current source has 15 navigation routes: Home, Presence, Missions, Memory, Tools, System, Settings, Task Inbox, Task Detail, Alerts, Environment, Model Manager, Voice Studio, Individual and Bootstrap. The acceptance matrix records 9 routes with interaction tests and 6 read-only. A route being composable or visible does not prove its user outcome. The older capability audit's 21-route count is historical and superseded by the current FridayNavHost.

## Runtime evidence snapshot

- Device: realme RMX3472, Android 14/API 34, arm64, total RAM 7,397 MiB.
- Installed app: 1.0.1516 / versionCode 2516; source revision 8d4d. Main is five commits ahead, only plan/brain-brief asset and release-workflow files differ.
- Latest model preflight: Qwen3-0.6B 2,507 MiB required vs 1,675 MiB host (832 MiB short); Qwen3.5-2B 3,526 MiB required vs 1,832 MiB host (1,694 MiB short).
- Current active provider HEURISTIC, zero generations; point embeddings 0.
- Voice lifecycle 26 sessions / 8 empty / 5 final / 4 accepted / 4 replies / 7 TTS; VAD failed; one voice native process exit.
- Process exits: 4 `:omniroute` native-crash classifications and 1 `:voice` classification. No OOM kills; PSI unavailable.
- System graph: 50 nodes / 87 edges; 50 runtime statuses NOT_MEASURED.
