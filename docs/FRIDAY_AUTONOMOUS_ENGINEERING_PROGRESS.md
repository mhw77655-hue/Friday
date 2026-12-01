# Friday autonomous engineering — progress record

**Run date:** 2026-12-01  
**Owner milestone:** developmental individual milestone by 2026-12-31  
**Canonical source of truth:** `.ralph/VISION.md` and `.ralph/FRIDAY_DELIVERY_PLAN.md`  
**Repository:** `mhw77655-hue/Friday`

## Owner direction being implemented

Friday is one continuing digital individual, not a chatbot, fixed agent hierarchy, or collection of permanent specialist modules. The owner's term **liquid Symbiotic quantum software** is preserved as the design ambition. Friday should learn through experience in ways that persist and measurably change later behaviour; models, algorithms, memory representations, voice providers, tools, Builder and external intelligence are replaceable resources, not her identity.

The owner's intended authority transition is also explicit: the owner supplies outcomes and direction; Friday increasingly determines and carries out the engineering route within the protected authorization and continuity floor. This record does not claim subjective consciousness.

## Verified repository and release state

- Main after the identity-continuity merge: `1a23382cd5b3dc09cdf4e3fd81831e4663ee0342`.
- PR #248 (resumable updater) is merged at `0a2abdc8b6a3c9595850df6bf9e2b57cda3e8f27`.
- Signed release `friday-v1.0.894` was built from the main revision containing PR #248. After PR #251 merged, signed release `friday-v1.0.895` was published from exact main commit `1a23382cd5b3dc09cdf4e3fd81831e4663ee0342` with APK, metadata and SHA-256 assets. It contains PR #251, but not pending PRs #255, #256 or #258; it is an intermediate release, not the combined update to request from the owner.
- Identity-development gate and restart-durable evidence (PR #251) merged at `1a23382cd5b3dc09cdf4e3fd81831e4663ee0342`. Exact-head workflow run `46580856249` completed successfully: six JVM shards, aggregate JVM evidence, disposable Android instrumentation, debug APK, source/vision audit and APK promotion all passed.
- Arabic TTS provider routing is present on main at `b9d804a309aee7dff994d5c757b035337ac29137`. The historical PR #252 metadata has been inconsistent with the main-branch commit; rely on the source commit, not a claim that the PR metadata is closed.
- PR #253's original voice-diagnostics branch passed exact-head CI but was based on the older main. PR #254 was then closed because its diagnostics edit overlapped the corrected model-status projection in PR #256. The voice-readiness diagnostics will be reapplied on the latest main after #256 lands; the source and tests from #253 remain available as the implementation reference.
- PR #255 adds an immediate Builder-queue wake after explicit ChatGPT background consent and successful reconnection when consent remains enabled. Its branch also carries this progress record; current head and exact-head CI are rechecked from GitHub on each run.
- PR #259 adds live isolated-inference availability checks to the anchor, bootstrap, Builder and inspection paths. It prevents a cached main-process handle from being mistaken for a usable model after the inference service dies. Current head and exact-head CI are rechecked from GitHub on each run.
- PR #257 adds Builder readiness and a safe queue trigger through the existing MCP dispatcher, without adding another top-level tool. Current head and exact-head CI are rechecked from GitHub on each run.
- Main validation after PR #251: workflow `46645945681` was running at the time of this record.

## Fresh phone evidence

The Friday direct bridge and MCP server both reported ready; tunnel transport was connected. The live snapshot was fresh (approximately 12 seconds old) and reported:

- Installed app: `1.0.892`, source revision `a987530245215e2122ff894cfe752ff955fca8b3`.
- Legacy `model_runtime` field: unavailable, but this value was derived from the active HTTP provider health flow, not the process-isolated resident llama.cpp backend. It is **not authoritative evidence** that the in-app resident model is absent.
- Voice runtime and speech recognition: unknown in the installed app's older diagnostic schema.
- Available memory: 2,009,792,512 bytes; available storage: 16,929,955,840 bytes.
- 99 recorded failures; process-exit counts included 49 low-memory exits, 11 crashes, one native crash, one excessive-resource exit and 12 package-update exits.
- The snapshot explicitly excluded conversations, transcripts/audio, credentials, personal files/memory and screen/notification content.

This is a point-in-time snapshot, not proof of the phone's current model-install eligibility or voice quality. The phone is still on 1.0.892; no device installation or data-clearing action was performed.

## Direct engineering-command evidence

A fresh phone bridge/snapshot was queried, then the existing backwards-compatible typed command transport was used for read-only `objectives.status`, `tasks.list`, `models.status`, `runtime.status`, `diagnostics.status`, `system.graph` and `diagnostics.failures`. All commands completed against installed source revision `a987530245215e2122ff894cfe752ff955fca8b3`.

- The canonical ledger contains 7 objectives, 9 phases and 16 queued work packets. Execution state is `ALL_OBJECTIVES_DECOMPOSED_AWAITING_EXECUTOR`.
- All 16 packets report `executor=NOT_ASSIGNED`; dependencies remain `NOT_EXTRACTED_FROM_CANONICAL_PLAN`. Objective G has a prior `STALE_PLAN_CHANGED` assessment packet and a replacement queued packet.
- The local Task Inbox contains two prior ChatGPT-originated proposals: one FAILED and one COMPLETED. These are separate from the canonical objective ledger.
- The active provider is LLAMA_CPP and its provider health reports unhealthy/model-loaded=false. Available provider labels are LLAMA_CPP, OLLAMA, REMOTE_FRIDAY and HEURISTIC. This does not prove the process-isolated resident tier's state.
- Runtime status reports the configured LOCAL connection disconnected and zero available runtimes.
- Diagnostics report 10 crash records, 11 phone-action trace events, 50 recent failures (truncated), turn tracing enabled and zero turn-trace records. The newest failure sample is dominated by model-load retries and voice-process bind retries.
- The current direct command path works without adding MCP tools: the existing `friday_submit_task` transport accepts the typed command envelope when `task_key=engineering-command-v1`. A read-only `objectives.status` command completed. One attempted idempotency key collided with an existing command and was safely rejected; a fresh stable key succeeded.

PR #258 adds `builder.status` and `builder.kick` to that existing typed command dispatcher. The new status reports only consent/connection/credential/model readiness booleans and WorkManager states. The kick schedules the existing constrained objective worker only when an authorized local or cloud execution model is available; it does not bypass consent, GitHub credentials, battery/storage constraints or worker policy.

## Fresh engineering inventory (same installed phone revision)

A second live read refreshed Friday's bounded engineering inventory. It reports `engine_readiness=ready`, tunnel `ready`, engineering control `enabled`, and `capability_stage=1`. The installed app reports:

- In-app GGUF backend, process-isolated inference path and resource-aware model admission are present.
- `offline_model_installed_and_loaded=false`.
- `cloud_reasoning_provider_configured=false`.
- `permanent_production_signing_configured=false`.
- `arbitrary_android_source_rebuild=false` and `autonomous_native_apk_replacement=false`.
- Developmental learning acceptance and Egyptian Arabic voice-quality device verification are both false.
- The organ inventory contains `friday_individual`, memory, continuity, model, capability and research organs. The system graph still contains `planned.fabricator` with no implementation class.

This resolves the immediate Builder stall: **the current installed phone has neither a loaded local resident model nor a configured ChatGPT cloud reasoning provider.** Engineering-control authorization is enabled, but that is not the same as the separate ChatGPT Plan sign-in/background-use consent. Do not silently enable that consent or invent a local model. The next Builder readiness command will make the separate gates visible; an actual execution model must be made available before the 16 queued packets can be assigned and run.

The installed app's inventory reports `permanent_production_signing_configured=false`, but the signed-release workflow proved permanent CI signing is configured and published a signature-verified production APK. Treat the app-side flag as stale or scoped to on-device signing, not as evidence that CI signing is absent. No signing credential or key was touched.

Main signed-release workflow `46647840570` completed successfully from exact main commit `1a23382cd5b3dc09cdf4e3fd81831e4663ee0342`. It verified all permanent signing secrets, decoded the permanent release keystore, built the production APK, verified its signature and published `friday-v1.0.895`. The run's six JVM shards, aggregate JVM evidence, disposable Android instrumentation, debug APK and source/vision audit also passed.

## Current engineering interpretation

1. **Continuity:** identity-adjacent persona and relationship trust proposals now pass through the shared continuity law. SLOW identity evidence is persisted across process restart; ordinary per-turn claims remain ephemeral. This is an important developmental foundation, not proof yet that experience changes later cognition in replay-blocked, held-out situations.
2. **Voice:** Arabic TTS default routing now selects the Arabic-capable provider rather than inheriting the English Piper default. Real Egyptian Arabic quality, ASR quality, turn-taking, interruption and owner listening evaluation remain unproven. The new diagnostics work exposes actual supervisor/recognizer readiness without exporting transcripts or audio.
3. **Local inference:** the phone snapshot does not yet provide an authoritative resident-model result. The current status projection consults the active HTTP provider rather than the isolated `:inference` backend. PR #256 adds a live backend-availability check, repairs stale cached-handle readiness across service death, and corrects the snapshot source. The Android code has an in-app llama.cpp JNI route and a resource-admitted bootstrap ladder, but source presence is not runtime proof.
4. **Builder throughput:** the current objective worker has a six-hour periodic reconciliation cadence, plus event-triggered runs after GitHub credential save and resident-model readiness. The ChatGPT background-consent switch previously failed to wake the queue; PR #255 repairs that event gap. The current Builder can decompose tasks and create isolated candidate PRs under strict gates, but Objective 1 is not complete until Friday proves an app-managed, no-Termux, restart-durable development cycle.
5. **External intelligence:** background ChatGPT use remains explicitly owner-consented; GitHub repository write credentials are separate. No consent is enabled automatically and no private phone content is sent to the Builder.

## Risks and next tasks

1. Finish exact-head CI for PRs #254 and #255 and the post-merge main build; inspect every job, not only the aggregate conclusion.
2. Merge only verified changes. Publish a signed APK only from the verified main revision and verify signer, package identity, source revision, version code, digest and release assets.
3. Continue the installed phone's voice/runtime investigation using fresh snapshots after the owner installs an approved release; do not infer physical-phone results from emulator CI.
4. Trace resident-model bootstrap from host capability report through asset selection, NAE admission, download, GGUF integrity, JNI load and first real generation. Find the exact current blocker before changing resource budgets.
5. Complete Objective 1's actual app-managed Builder: authenticated worker pool, private workspace/toolchain, durable checkpoints, isolated candidate build/test, independent review, verified postconditions and process-death recovery without Termux.
6. Prove developmental change with restart, replay-blocked, mechanism-off and held-out later-situation tests on the real production composition.
7. Evaluate voice on the target phone, prioritizing Egyptian Arabic and mixed Arabic/English; do not claim naturalness from provider metadata alone.
8. Progress toward Friday selecting, combining and replacing capabilities through the five open contracts (Need, Affordance, Resource Field, Outcome, Continuity/protected floor), without giving a fixed scheduler permanent semantic authority.

**Evidence discipline:** source changes, CI, disposable-emulator tests, signed release assets and physical-phone behaviour are separate evidence classes. Never collapse them into a single "done" claim.
