# Friday continuation log — 2026-12-22

Dedicated audit branch: `audit/2026-12-22-storage-brain-continuation`

This is an evidence log, not a claim that the app is fixed. All observations below are from live GitHub/phone connector reads during this session unless marked otherwise.

## Step 1 — Re-establish repository state

- Repository: `mhw77655-hue/Friday`
- Main commit observed: `0b79f77d0b89bbcbe1c7abcf989bd692e6ca180d`
- PR #540: open, draft, mergeable at time of inspection.
- PR #540 head: `aa68f34a65e21731d6203c788e0c4355516c8d6d`
- No merge performed.

## Step 2 — Recheck CI for PR #540

- Workflow run: [50919502041](https://github.com/mhw77655-hue/Friday/actions/runs/50919502041)
- Head SHA: `aa68f34a65e21731d6203c788e0c4355516c8d6d`
- Result: completed successfully.
- All nine verification/JVM test jobs succeeded.
- Debug APK job succeeded.
- Signing-enforcement job was skipped, as expected for a pull-request event; this is not a signed release.
- The run produced a verified debug-test APK artifact (~256.2 MB) and an OmniRoute Android runtime artifact (~351.8 MB).

## Step 3 — Recheck connected phone

- Phone connected; live inspection snapshot fresh at capture.
- Installed app: `1.0.1586`, versionCode `2586`.
- Snapshot source revision: `1ebd2dad98c6048010a3131dd045d860634641d5`; this is older than the current main commit.
- Available storage reported by snapshot: 4,224,942,080 bytes.
- Installed GGUF count: 3 (one catalog file, two imported private-vault files).
- Model runtime remains degraded; inference service ready but no model loaded.

## Step 4 — Recheck live model status

- Only provider available: `HEURISTIC`; this is a deterministic fallback, not neural generation.
- Resident Qwen3 0.6B file: 396,704,416 bytes, catalog path and size verified.
- Imported Qwen3 0.6B Instruct file: 396,704,416 bytes, matching size and SHA-256 prefix `b0638f08417a`; full digest identity has not been established by this read.
- Imported Qwen3.5 2B file: 1,270,808,032 bytes; present and size-matched, but not checksum-verified by the status operation.
- Model admission reports resident working set 428 MB, required memory 2,507 MB, and effective admission headroom 82 MB.
- Qwen3.5 reports estimated resident working set 1,447 MB and required memory 3,526 MB.
- Phone also reported 10% battery, not charging, and thermal level 2. No model-load attempt was made.

## Step 5 — Review storage accounting and privacy

- PR #540 adds aggregate-only storage inspection and projects it into the remote inspection snapshot.
- It measures filesDir, model vault, imported GGUFs, partial imports, voice, diagnostics, development, databases, shared preferences, noBackupFilesDir, OmniRoute runtime/data/home/staging/state, cache, OmniRoute temp/V8 cache, and external app files.
- It explicitly marks category totals as overlapping/non-additive.
- Directory traversal is bounded (50,000 entries, depth 16) and excludes symlinks.
- The live-control snapshot is executed by the IO-scoped live-control runtime, not directly on the UI thread.
- No storage measurement from this new code exists on the connected phone yet because the phone is still running versionCode 2586 from the older source revision.

## Step 6 — Verify size evidence from CI

- CI artifact `friday-verified-debug-test-apk`: ~256.2 MB (artifact archive size, not an independently measured installed APK size).
- CI artifact `friday-omniroute-android-runtime`: ~351.8 MB (outer preparation archive, not the uncompressed extracted runtime size).
- Runtime build log: outer preparation archive 352 MB; embedded Android asset `omniroute-runtime.zip` 125 MB.
- The outer archive includes JNI libraries for both ABIs, Node headers, and the 125 MB embedded runtime ZIP. The exact uncompressed staged runtime size was not printed by the previous build and remains unmeasured.
- The same runtime build log shows `assembleStandalone` co-locating 35 packages while its later optional-SLM check reports LLMLingua fail-open. The 35-package log may include the transformers dependency closure; it is not proof that 35 LLMLingua packages are actually shipped or dead weight.
- The APK artifact size is not the same as installed app data. Do not add artifact archive sizes to phone storage totals.

## Step 7 — Current blockers / not yet examined

- PR #540 remains draft; full code review and any follow-up fixes are pending.
- No signed release or phone installation has occurred.
- No on-device storage_usage JSON from PR #540 has been captured.
- Existing duplicate-looking 396.7 MB imported GGUF has not been deleted; same size and SHA prefix are not proof of full SHA-256 equality.
- The 1.27 GB imported model has not been deleted or modified.
- No model admission reserve has been changed; the live phone also reports low battery and thermal pressure.
- OmniRoute optional dependency reachability and APK internal file composition remain to be proven.
- Full brain, Arabic voice, Shizuku, Builder, crash and phone-control objectives remain outside this storage-specific verification slice.

## Evidence policy

- Observed = directly returned by the GitHub or Friday phone tools in this session.
- Inferred = interpretation or hypothesis based on observed evidence.
- No tokens, credentials, emails, private filenames or user content are recorded here.

## Step 8 — Audit the model memory admission gate before changing it

- Main source `NanoSymbioticPolicy.kt` sets a minimum OS reserve of 1,536 MB, and computes the effective reserve as the maximum of the Android floor, 20% of physical RAM, Android low-memory threshold + 512 MB, and learned/adaptive reserves.
- The source comments record why a 512–768 MB reserve was raised: on the 7.23 GiB test handset, system apps were killed with MemFree around 170 MiB while MemAvailable was around 1.86 GiB.
- The same code charges a separate 512 MB native worker allowance.
- This is a deliberate safety policy, not an unexplained constant. I did not lower it. The current handset has only 2,136 MB raw available RAM, so it cannot fit the 428 MB model + worker + OS reserve at the current snapshot.
- The current live snapshot also reports thermal level 2 and 10% battery while not charging; the model admission path explicitly refuses model loads at thermal level >= 2. No load attempt was made.

## Step 9 — Verify signed-release pipeline and version identity

- Latest signed release tag observed: `friday-v1.0.1178` (published 2026-12-07).
- Release workflow run [50793451257](https://github.com/mhw77655-hue/Friday/actions/runs/50793451257) completed successfully for source `1ebd2dad98c6048010a3131dd045d860634641d5`.
- Its logs show a production-signed candidate with versionCode `2586`; the preserved artifact is `friday-signed-release-1586` (~184.4 MB artifact archive).
- The candidate was intentionally not published: the one-time auto-publish path was restricted to the exact approved Live Control recovery source, and the run reported that Android product source had changed after that approved source. This was a policy hold, not a signing/build failure.
- The release workflow has permanent signing secrets configured (values remain redacted); it supports owner-dispatched publication. The installed phone reports versionCode 2586 and source revision matching that candidate.

## Step 10 — Hardening the storage scanner

- Updated PR #540 to enumerate directories through `Files.newDirectoryStream` instead of allocating full `File.listFiles()` arrays before applying the 50,000-entry bound.
- The scanner now classifies entries with `NOFOLLOW_LINKS` file/directory checks, keeps symlink exclusion, and reports incomplete scans rather than pretending to have complete totals.
- Bounded stale-partial cleanup now also uses streaming directory enumeration and a 50,000-entry cap.
- New PR head after these changes: `1fe84ba931b2cf3719bdc46a5ae1de94766836c6`.
- Fresh CI was queued for commit `530e087c5f981800301858506edcc23cc8c64885`; the final cleanup commit `1fe84ba...` still needs its own fresh CI evidence.

## Step 11 — Remaining verification

- PR #540 remains draft and unmerged.
- The earlier successful CI run applies only to `aa68f34a...`, not the later scanner hardening commits.
- Await fresh CI for the latest head before declaring this stage verified.
- On-device storage totals from the new scanner still require a signed build install and a fresh phone snapshot.
- Exact duplicate cleanup remains unperformed; the imported 396.7 MB candidate must pass full SHA-256 verification and must not be selected or loaded before any removal.

## Step 12 — Corrected runtime-size interpretation

- Correction: the 351.8 MB CI artifact is an outer preparation ZIP containing native libraries for both ABIs, Node headers, and the 125 MB compressed `omniroute-runtime.zip` asset. It is not a measured extracted-runtime size.
- Added CI-only size reporting to `scripts/prepare_omniroute_android.sh`: staged runtime total, node_modules total, top-level directory sizes, largest staged files, and ABI/native-header sizes.
- The measurement change is on PR #540's branch and requires a fresh successful runtime-preparation job before reporting actual uncompressed sizes.

## Step 13 — Reassess Builder and objective execution from the phone

- Live `builder.status`: planning is `WAITING_FOR_CLOUD_RESOURCE`; zero eligible no-additional-payment Builder resources are registered.
- `cloud_execution_authorized=false`, `local_execution_authorized=false`, worker inactive (scheduled only), blocker `no_cloud_builder_resource_available`.
- The objective ledger reports seven objectives: A–E `UNASSESSED`; F–G `REASSESSMENT_REQUIRED`. Ledger state is `OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION`.
- This is an observed Builder infrastructure/configuration blocker, not proof that Friday's code-generation logic itself is defective. No paid service or new vendor was introduced.
- Live diagnostics report one classified ModelManager load failure (`RESOURCE_EXHAUSTION`) and five native crashes: four `ai.friday.assistant:omniroute`, one `ai.friday.assistant:voice`. Android exit classification says `NATIVE_CRASH`, not low-memory kill.
- Voice telemetry still has 13 STT failures, eight empty recognition results, five final transcripts, four accepted turns, and four delivered replies.
- Latest phone snapshot remains app `1.0.1586` / versionCode `2586`, source `1ebd2dad98c6048010a3131dd045d860634641d5`; inference service ready but zero active models.
- Latest snapshot free storage: 4,107,575,296 bytes; previous snapshot: 4,224,942,080 bytes. These are snapshots at different times, not proof of a specific folder consuming the difference.

## Step 14 — Repair the exact PR #523 compiler failures (without merging)

- Rechecked actual PR #523 head: `42cfd452aba840d99093894b35237de34ad9af3e`; exact-head run #50447622042 failed.
- Captured two compiler errors from JVM shard logs:
  - `GgufToAsmbinConverter.kt:85:41`: Int passed where Long was required (`writeZeroes(output, HEADER_BYTES)`).
  - `GgufToAsmbinConverter.kt:388:50`: two-argument `ByteArray.indexOf` does not exist.
- Fixed header length conversion to Long; replaced the unsupported search with a bounded byte scan; added a test for extra tokenizer-merge separators.
- Fix commits: `09c138edafb19be0efffbf37ef996717ab4ad830`, `e123e0fc480b3d52adc4d5ba0e95141aecf820f7`.
- Updated PR #523 body to disclose the exact failure and fixes. The new head has no observed Actions run yet; source fixes are not CI-verified.
- PR #523 remains draft and unmerged. Current branch is 254 commits ahead / 116 behind main; no merge attempted.

## Step 15 — Latest PR #540 CI progress

- Current PR #540 head: `510d135fa94f16eaee1b5366f04d6d46eb603fb2`.
- Exact-head run [50926628680](https://github.com/mhw77655-hue/Friday/actions/runs/50926628680) is in progress.
- All six JVM shards and aggregate JVM evidence have passed.
- Whole-repository source audit and OmniRoute runtime-preparation jobs remain in progress at last check.
- No debug APK, disposable phone twin, signed release, or physical installation is yet verified for this head.

## Step 16 — Verify live Claude MCP traffic and find the logging defect

- Railway project/environment/service were inspected read-only. Latest production deployment `32df71fe-dd53-46c1-9c67-c93bc8dc81b7` is `SUCCESS`, commit `0b79f77d...`; environment status reports one replica online, zero deployment failures and zero health warnings in the inspected 24-hour window.
- Before the diagnostic deployment, Railway HTTP logs show 102 POST responses with HTTP 401 for `/claude/mcp` between 20:00Z and 21:10:13Z.
- After deployment, the same endpoint shows 22 HTTP 200, 2 HTTP 202, 5 HTTP 400 and 3 HTTP 401 responses. The protected-resource metadata endpoint returned HTTP 200 once in the post-deploy window.
- The server emits `claude_mcp_request` audit events only after `ownerOnly` succeeds. Railway recorded 29 such events after deployment. Thus the owner OAuth check is being passed for 29 Claude MCP requests. The edge logs do not include MCP JSON-RPC method bodies, so the exact per-request initialize/tools/list/tool-call split cannot be inferred from HTTP status alone.
- Repository integration test `claude-mcp-streamable-http.test.js` asserts initialize, initialized notification, tools/list, and the exact seven expected tool names. This test is now included in main, but the earlier PR #530 CI run predates its addition.
- Found the rejection diagnostic log formatting defect: `console.warn(message, object)` caused Railway to retain the message but drop the object fields. No reason code/audience/issuer/client-id-presence values were visible in the queried log rows.

## Step 17 — Fix and test the diagnostic log format

- Created PR #541, draft, with no Android changes: [PR #541](https://github.com/mhw77655-hue/Friday/pull/541).
- Added `formatOwnerRejectionLog` to serialize the existing privacy-safe projection as one JSON string; server now logs only that single string.
- Added a test proving the JSON line includes event, reason code, aud, iss and client-id presence while excluding client ID value, email, subject and token material.
- Service workflow run [#50928557160](https://github.com/mhw77655-hue/Friday/actions/runs/50928557160) passed; log confirms test 60 passed and 64 total tests passed, zero failures.
- Full repository build run #50928557091 remains in progress at last check. PR #541 is not merged and no Railway deployment of the log-format fix has happened yet.

## Step 18 — Measure the real staged OmniRoute runtime

- Exact-head runtime-preparation job from run [#50928680651](https://github.com/mhw77655-hue/Friday/actions/runs/50928680651) completed successfully.
- Uncompressed staged runtime: **471 MiB**.
  - Next `.build`: **272 MiB**.
  - `node_modules`: **186 MiB**.
  - Other staged files: approximately 13 MiB.
- Native libraries: ARM64 **114 MiB**, x86_64 **112 MiB**; Node headers **1.7 MiB**. The production APK is ARM64-only, so the x86_64 library is not installed on the user's production phone.
- Compressed embedded asset `omniroute-runtime.zip`: **125 MiB**.
- Outer CI preparation archive: **352 MiB**, which includes both ABI libraries, headers and the 125 MiB asset. It is not the extracted runtime size.
- Largest staged files: 16.2 MB Next server chunk, 9.7 MB ARM64 networking addon, 9.1 MB TypeScript, 8.5 MB OmniGlyph, sql.js debug assets, tiktoken WASM, gpt-tokenizer data, Playwright bundles and Monaco assets.
- These are measured size contributors, not proven removable dependencies. The Android app uses the embedded OmniRoute dashboard/provider screen, so replacing it with a backend-only build would break an existing app workflow unless a native replacement is built and tested.
- The first measurement run failed only because `sort | head` caused SIGPIPE with `pipefail`; changed to `sort | sed -n '1,30p'`. The fresh runtime-preparation job passed.

## Step 19 — PR #540 latest exact-head status

- Current head: `e7ffaab54d50a33a69b11ac3f9dbf7b3cce4bef6`.
- Run [#50928680651](https://github.com/mhw77655-hue/Friday/actions/runs/50928680651): source audit, runtime preparation and all six JVM shards passed.
- Disposable Android phone-twin instrumentation is still running; debug APK job is queued. No final CI conclusion, signed candidate, physical phone install or device-side storage report yet.

## Step 20 — Rebase the brain candidate without overwriting Claude work

- The original PR #523 branch diverged from current main by 254 commits ahead / 116 behind and had three overlapping files.
- Compared current-main changes since PR #523's merge base against the PR's 45-file diff. Only three files overlapped: the canonical delivery plan, its APK-bundled mirror, and `FridayEngineeringCommandBridge.kt`.
- Applied the PR's exact hunks to the current-main versions of those three files; copied the 42 non-overlapping PR blobs unchanged. Verified the merged bridge retains Claude and model operations.
- Created new branch `work/brain-demand-paged-dense-weights-rebased` directly on current main and opened draft PR #542. The new branch is one commit ahead, zero behind, with 45 changed files.
- PR #542 exact-head run [#50929794689](https://github.com/mhw77655-hue/Friday/actions/runs/50929794689) is in progress; all six JVM shards have passed, while whole-repo source audit and AArch64/OmniRoute runtime preparation remain in progress.
- Original PR #523 remains draft and unmerged; its body now states the exact compile failure, source repair and branch divergence.

## Step 21 — Confirm the native conversion gap in the production path

- `GgufToAsmbinConverter` is bounded-memory: it writes one Q8_0 row at a time, writes F32 norm vectors and tokenizer data, hashes the finished file, then atomically promotes it.
- Native worker patch permits mmap only when `ME_FMT=MF_ASMBIN`, `ME_TYPE=Q8_0`, no repack/group mask, contiguous segment layout and exact byte equality. Raw GGUF Q8_0 is explicitly rejected for mmap; Q4_K stays anonymous until conversion.
- The converter's native header is version 2, 128 bytes, 64-byte aligned, and includes tensor offsets/strides, tokenizer offsets and total file size.
- Critical gap: `ResidentModelBootstrapWorker` still verifies the raw GGUF and calls `ModelManager.request` without a native artifact path. `NanoAwareAarch64AsmBackend` still inspects and passes the raw GGUF to the worker; it explicitly documents the install-time converter and SHA-256-verified artifact path are not shipped.
- Thus the native mmap code and converter are not reachable from the real production model-load path. No file-backed memory credit is granted (the current `ModelWorkingSetEstimate` constructor requires zero file-backed bytes), which is fail-closed but yields no demand-paging memory benefit.
- The branch pins Qwen3 0.6B Q8_0 at 639,446,688 bytes; the current phone has Q4_K_M at 396,704,416 bytes. Installing the Q8_0 source and retaining its converted artifact would add about 1.28 GB; this storage trade-off must be resolved before phone installation.
- No model load was attempted. The phone's latest preflight reports 2,190 MB available against 2,507 MB required; shortfall 317 MB. Battery 12% charging, thermal normal.

## Step 22 — Verify latest exact-head CI and update candidate evidence

- Re-read live main: `0b79f77d0b89bbcbe1c7abcf989bd692e6ca180d`. PRs #540, #541 and #542 remain open/draft; PR #523 remains open/draft.
- PR #542 exact-head run [#50929794689](https://github.com/mhw77655-hue/Friday/actions/runs/50929794689) completed SUCCESS. All six JVM shards, aggregate JVM evidence, whole-repository source audit and OmniRoute runtime preparation passed.
- PR #542 disposable emulator job [#157226259989](https://github.com/mhw77655-hue/Friday/actions/runs/50929794689) completed 128 instrumentation tests: 1 skipped, 0 failed. This is emulator evidence only, not physical RMX3472 acceptance.
- In that run, `test_actual_model_q8_tensors_match_native_rows_and_dequantization` was skipped because the pinned Qwen3 GGUF was not configured. `Aarch64AsmWorkerLaunchInstrumentedTest` was also skipped. These are open verification gates, not passes.
- The debug APK build and package verification passed, but the release-signing gate was skipped. The candidate is debug-signed and cannot update the existing production app in place. No production-signed APK or physical install exists.
- Rechecked production source: `ResidentModelBootstrapWorker` verifies the GGUF then calls `manager.request` without conversion. `NanoAwareAarch64AsmBackend` still selects and passes the raw GGUF. `GgufRuntimeMemoryProfile` requires `fileBackedWeightBytes == 0`. Therefore native `.asmbin` mmap remains unreachable from the real model-load path; no demand-paging memory benefit is proven.
- Updated PR #542 description to record exact CI, skipped real-model/worker tests and the no-merge gate.
- PR #540 exact-head run [#50928680651](https://github.com/mhw77655-hue/Friday/actions/runs/50928680651) also completed SUCCESS. Its six JVM shards, source audit, runtime preparation, emulator instrumentation and debug APK packaging passed. It remains draft because the physical phone has not received the signed update and no after-change storage measurement exists.
- PR #541 full repository run [#50928557091](https://github.com/mhw77655-hue/Friday/actions/runs/50928557091) and service run [#50928557160](https://github.com/mhw77655-hue/Friday/actions/runs/50928557160) both completed SUCCESS. It remains draft pending a subsequent Railway deployment and verification that the safe rejection JSON is visible in production logs.
- Updated PR descriptions #540, #541 and #542 with these verified states. No PR was merged, no production service was deployed, no model was downloaded, and no phone state was changed.

## Step 23 — Current critical path

1. Implement a verified native-artifact store and connect conversion/selection to the production model-load path; keep raw GGUF file-backed credit at zero.
2. Add tests for digest-marker tampering, interrupted conversion, atomic promotion, source mutation, stale artifact invalidation, no raw-Q8 mmap fallback, and accurate memory accounting.
3. Make CI run the pinned real-model golden test rather than silently skipping it; prove ARM64 worker launch on an ARM64-capable test target.
4. Re-run exact-head CI and inspect test evidence before any merge decision.
5. Only after the brain path is verified, resume physical signed-release/storage checks. No debug APK is suitable for an in-place phone update.

## Step 24 — Fresh connected-phone inspection and safe model admission probe

- Live phone connection is fresh and enrolled. App reports version `1.0.1586`, versionCode `2586`, source revision `1ebd2dad98c6048010a3131dd045d860634641d5`; main is `0b79f77d...`. The phone has not installed any of the current PR candidates.
- Fresh privacy-minimised snapshot: model runtime `degraded`; inference service `SERVICE_READY`; zero active models and zero active generations; active provider is HEURISTIC fallback, not neural generation. Model bootstrap state is `WAITING_FOR_HOST_CAPACITY`.
- Device reports 3 GGUF files: 1 catalog asset and 2 imported. Catalog Qwen3 0.6B Q4_K_M is present, verified and 396,704,416 bytes. Imported files are 1,270,808,032 bytes and 396,704,416 bytes; their reported hashes are prefixes only, not full digest proof.
- `models.status` confirms only HEURISTIC is available as an active provider. Resident/reasoning tiers are not loaded. External provider runtime status is empty; that endpoint explicitly does not describe in-app inference.
- Imported 2B Qwen3.5 model preflight is blocked: 1,447 MB estimated resident weights, 3,526 MB required including worker allowance and Android reserve, host 2,931 MB. No load attempted for that model.
- Imported 0.6B file (same byte length and SHA prefix as catalog asset) preflight was admitted at 1,536 tokens with 2,569 MB required and host 2,925 MB. It is only size-matched / prefix-matched in this report; full digest equality is not established and no duplicate was deleted.
- Fresh `models.load_model` request for catalog `qwen3-0.6b` was submitted through the existing policy-enforced command. It was safely rejected by the resource governor: resident estimate 428 MB (205 direct + 218 Q8-converted + 6 auxiliary), minimum-context request still required **2,507 MB**, while host availability at the load check was **2,365 MB** — a **142 MB shortfall**. No model loaded; no reserve or worker allowance was weakened.
- The fresh snapshot's earlier ActivityManager sample showed 3,085,680,640 bytes available; memory fell before the load admission sample. This is why a previous snapshot alone is not a reliable admission guarantee.
- Other phone evidence: system available storage 4,012,969,984 bytes; effective admission headroom 875 MB; Android reserve remains 1,536 MB and worker allowance 512 MB; battery 11% and charging; thermal normal; CPU metric unreadable; PSI unavailable; no OOM kills in the reported 15-minute window.
- Failure/event history: 1 classified retryable ModelManager resource-exhaustion failure; 5 recorded native crashes (4 OmniRoute, 1 voice); speech recognizer reports 13 failures and 8 empty recognition results, with 4 reply-delivered voice turns. Voice is not expanded during the current brain stage unless it blocks the integrated turn.
- This admission attempt proves the present Q4_K_M model cannot safely load at the observed memory point even at the policy's minimum 512-token context. The next brain work must reduce anonymous resident weight through the verified native artifact path, not reduce the 1,536 MB reserve or 512 MB worker allowance.

## Step 25 — Correct the real-model golden evidence

- Deeper inspection of the separate `debug-apk` job [#157226259940](https://github.com/mhw77655-hue/Friday/actions/runs/50929794689) shows `FRIDAY_LLAMA_CPP_GOLDEN=true`; the prior log entry that said the real model golden was skipped was incorrect and is superseded by this correction.
- The pinned 639,446,688-byte Qwen3 0.6B Q8_0 model was fetched at revision `23749fefcc72300e3a2ad315e1317431b06b590a` and SHA-256 verified.
- Actual Q8_0 tensor first/last row checks passed; dequantization and byte-layout comparisons were exact; raw GGUF mmap was rejected.
- QEMU AArch64 real-model first-token logits: llama.cpp top-1 = worker top-1 = 151667; max absolute error 0.66467762; reference spread 48.9047432; relative-spread error **0.013591271** versus 0.05 limit; clear lead true.
- Python reference converter produced `.asmbin` size **643,469,504 bytes**, SHA-256 `6b81346b82853014e449d5947fab92eec3d526b3176708b4ed4954aab3f7bf41`. The same real-model golden passed on that native artifact with the same top-1 and relative error.
- Scope limitation: the QEMU golden used the Python reference converter, not Android's Kotlin `GgufToAsmbinConverter`. Kotlin converter has synthetic-model unit coverage only. Byte-for-byte parity and real-model output from the Kotlin converter remain unverified. Android ARM64 worker launch instrumentation was skipped; QEMU is not a physical Android sandbox.
- PR #542 description updated to reflect this exact evidence and to require Kotlin/Python artifact parity before merge.

## Step 26 — Add the missing real-model Kotlin converter parity gate

- The real QEMU golden proved the native worker and Python reference converter, but did not execute Android's production Kotlin converter. This was a genuine test-coverage gap.
- Added `GgufToAsmbinConverterGoldenTest`: when supplied with the pinned GGUF and Python reference .asmbin, it runs the Kotlin streaming converter, verifies the pinned source length/architecture, then requires exact output length and SHA-256 equality with the Python reference. Hashing is streaming; no 643 MB model-sized byte array is created.
- Wired the test into `scripts/build_friday_asm_worker.sh` immediately after the Python reference .asmbin is generated, in the existing `FRIDAY_LLAMA_CPP_GOLDEN=true` job. It sets a required flag so missing inputs fail rather than silently skip.
- Ordinary JVM shards skip the optional model-bound test when no large model is provisioned; the dedicated real-model job explicitly requires it.
- Commits on PR #542 branch: test file `b144f41d...`, worker-script invocation `68992ad8...`, SHA byte-format normalization `b378ca81...`.
- New exact-head run [#50937350521](https://github.com/mhw77655-hue/Friday/actions/runs/50937350521) is queued/in progress on the latest branch head. Its result is not yet known; do not claim Kotlin/Python parity until the job executes and passes.
- Updated PR #542 description and this audit log. No merge or device change.


## Step 27 — Diagnose and repair the latest Kotlin golden-test compilation failure

- Inspected exact PR #542 head and run [#50937392395](https://github.com/mhw77655-hue/Friday/actions/runs/50937392395), including all workflow jobs and raw logs.
- All six JVM shards failed before executing their assigned tests because the shared test source did not compile. The exact compiler diagnostic was: `GgufToAsmbinConverterGoldenTest.kt:57:47 Expression 'length' of type 'Int' cannot be invoked as a function`.
- Root cause observed in source: `converted.sha256.length()` called Kotlin's `String.length` property as a function. This is a source compile error, not six independent test failures.
- Also confirmed the focused Builder, voice, AntiGem, memory and cognition regression steps failed downstream at the same `:compileDebugUnitTestKotlin` task; these are not independent evidence of product regressions.
- First GitHub Contents update attempt returned HTTP 409 because the branch advanced between the file read and write. No blind retry: re-fetched the exact branch version and its current blob SHA, confirmed the failing expression was still present, then applied the one-token property-call correction.
- Fix commit: `fc8df4a93c108bd8f31929b2545d0209bdafd619`. PR #542 now points to this exact head and remains draft.
- CI run #50937392395 is still evidence of failure on the preceding head; the corrected commit has no associated workflow run yet at time of this log update. The repair is source-committed but not CI-verified.
- The run's AArch64 worker-build step also reported failure in the job summary. Its underlying error has not yet been isolated from the available log excerpt; mark that subfinding NOT EXAMINED rather than attributing it to the Kotlin compile error.
- No merge, release, model download, or physical-phone modification performed.


## Step 27 — Diagnose and repair the Kotlin golden-test compile blocker

- Rechecked PR #542 head and its exact failed run [#50937392395](https://github.com/mhw77655-hue/Friday/actions/runs/50937392395), including job logs rather than relying on the workflow summary.
- Observed root cause in all six JVM shards and repeated focused Gradle invocations: `GgufToAsmbinConverterGoldenTest.kt:57:47` called `sourceFile.length()`. Kotlin `File.length` is a property, so the compiler reported: `Expression 'length' of type 'Int' cannot be invoked as a function`. This is a compile-time test defect, not a converter parity failure.
- Applied the narrow fix on the existing PR #542 branch: `sourceFile.length()` → `sourceFile.length`. No production code, memory accounting, reserve, or security policy changed.
- Fix commit: `d8f5997029bf2a5ddbc1351a7d25a3e2ad487f04`.
- New exact-commit Actions run [#50940631900](https://github.com/mhw77655-hue/Friday/actions/runs/50940631900) was observed `in_progress` at the time of this log update. Compilation, Kotlin/Python real-model parity, worker build, and full verification remain unverified until that run completes.
- The prior run also showed the actual AArch64 worker golden command reached the real pinned Qwen3 test and reported matching llama.cpp top-1 with relative-spread error 0.013591271. That does not clear the Kotlin compile failure or establish app production integration.
- PR #542 remains draft. PR #523 remains draft and unmerged. No APK release, model download, or phone install was performed.


## Step 28 — Confirm the production bootstrap still does not consume .asmbin

- Inspected the full current PR #542 `ResidentModelBootstrapWorker.doWork()`, `ModelPathResolver`, `OfflineModelLibrary`, and AArch64 backend source at branch `work/brain-demand-paged-dense-weights-rebased`.
- Observed: bootstrap verifies the installed resident GGUF, calls `GgufInspector.inspect(modelFile)`, estimates the GGUF working set, then calls `manager.request(... modelId = "friday-resident:latest")`. It does not invoke `GgufToAsmbinConverter.convertQwen3Q8_0`, does not verify/select an .asmbin artifact, and does not pass a converted artifact path to the worker.
- Observed: `ModelPathResolver` maps resident aliases to `Qwen3-0.6B-Q8_0.gguf`; no native artifact selection is visible in that resolver.
- Consequence: QEMU worker golden and Kotlin/Python conversion parity alone cannot make the production Android path use converted weights. This is a separate integration blocker.
- No speculative production wiring was committed in this step: the inspected API boundary does not yet establish the complete native artifact metadata/loader contract, and wiring it without that contract risks an unusable model path or incorrect memory accounting.
- PR #542's repaired-head workflow [#50940649681](https://github.com/mhw77655-hue/Friday/actions/runs/50940649681) was still in progress when checked: source audit, six JVM shards, instrumented emulator and debug APK jobs had not completed. Runtime preparation had passed. No final CI conclusion is claimed.
- The earlier attempted workflow run [#50940631900](https://github.com/mhw77655-hue/Friday/actions/runs/50940631900) was cancelled; it is not evidence of a pass or fail.
- No merge, signed release, APK install, model deletion, or phone-side change was performed.


## Step 29 — Continue Claude Companion / business workspace work and repair instrumentation regressions

- Re-read the live PR #543 and its completed CI run [#50954088942](https://github.com/mhw77655-hue/Friday/actions/runs/50954088942). Observed: six JVM shards passed, source audit passed, debug APK built; disposable Android instrumentation failed with two test failures. The workflow itself was not the direct cause of those test failures.
- Downloaded and inspected the run's `friday-failure-to-source-traces` artifact. It identifies two failed instrumentation tests and one expected voice crash fixture; the voice crash at `VoiceService.kt:424` is explicitly classified as expected test behavior, not a production crash.
- Observed watchdog failure: `FailureSurface.recover()` calls `recomputePublished()` (which clears `currentFailures`) before it appends to `recentRecoveryEvents`. The test previously stopped waiting as soon as `currentFailures` cleared, then immediately asserted the recovery event existed. This is a real assertion/publication ordering race supported by the implementation order.
- Observed Keep Friday Alive failure: the timeout occurred at the second toggle's wait-for-OFF assertion (test line 327). The second tap sequence called `performScrollTo()` and injected touch without the viewport visibility wait already used by the first tap. No production lifecycle defect is established from this log alone.
- Created PR #545, draft, with test-only changes:
  - Watchdog test waits for both incident closure and the successful recovery event.
  - Runtime toggle test waits for the second switch to be visible and still ON before injecting the second touch.
- PR #545 head: `5dce527152789e5c6f3af71207690f5c8f4cd338`. Its CI run [#50959606752](https://github.com/mhw77655-hue/Friday/actions/runs/50959606752) was queued when checked; no test pass is claimed.
- Reconfirmed issue #544 acceptance criteria and source evidence. `ClaudeSkillLibrary` is app-private and persistent for imported SKILL.md only; its importer explicitly reports SKILL.md-only scope, with 24 KiB per file and 10 skills per import. It does not retain skill scripts/references/assets. Claude's GitHub write grant already has a separate `github_workflow_write` consent bit and policy gate for workflow changes; however, the new Actions patch-dispatch operation is not yet wired into Claude Companion's operation router/MCP tool definitions.
- No CRM/Room business workspace implementation was found in the repository inventory; issue #544 remains the tracked acceptance specification, not an implementation.
- PR #543 CI run #50954088942 failed because of the two Android instrumentation tests above; its debug APK job passed but the artifact is unverified and is not a release. PR #543 remains draft and unmerged.
- No physical phone changes, signing, release, or business-data migrations were performed.


## Step 30 — Harden the bounded patch workflow and trace its actual Claude integration gap

- Re-read PR #543 workflow source after the failed CI. Observed: the six JVM shards, source inventory/audit and debug APK build succeeded; Android instrumentation failed separately. The workflow-dispatch job itself has not been manually executed.
- Found a correctness defect in the patch workflow input contract: it described `base_ref` as a branch or tag, but the final `gh pr create --base` operation requires a branch. Narrowed the input description to an existing remote branch and added an explicit `git ls-remote --heads` existence check before checkout. Commit: `cb620e382693f3c1c7600b1f9dba6efeed4a82bc`.
- Reconfirmed GitHub's documented behavior that `workflow_dispatch` requires the workflow definition to exist on the default branch; therefore PR #543 must be reviewed/merged before the new workflow can be dispatched from the default branch. Source: [GitHub Actions workflow events](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows).
- Traced the Companion integration through `server.js`, `engineering-command.js`, `ClaudeCompanionPolicy`, `ClaudeGitHubOperations`, and `FridayEngineeringCommandBridge`. Observed: there is a generic `friday_engineering_command` MCP tool and a dedicated `github_workflow_write` consent flag, but no allowlisted `claude.github.actions.apply_patch` operation, no Actions dispatch implementation on Android, and no argument contract for the patch payload. PR #543 alone therefore does not yet grant Claude large-file patch ability.
- Confirmed the GitHub API client already has authenticated POST primitives and a fixed repository boundary, but the dispatch path still needs a new bounded method, Android policy/router allowlist, server operation/argument contract, and tests. No such operation has been fabricated or claimed.
- Rechecked PR #545 run [#50959606752](https://github.com/mhw77655-hue/Friday/actions/runs/50959606752): queued/in-progress at last check; no final result yet.
- PR #545 commits: `11ba28cc92af2ff33e67d6e6eee36fef9434c085` (watchdog recovery publication race test) and `5dce527152789e5c6f3af71207690f5c8f4cd338` (second runtime-toggle viewport synchronization). PR remains draft and unmerged.
- Business workspace issue #544 remains open. Room is not currently a dependency in `mobile/app/build.gradle.kts`; existing Android persistence code uses `android.database.sqlite` directly. No database migration or customer data schema was introduced in this stage.
- No deployment, phone install, signing, merge, or external business data transfer occurred.


## Step 31 — Revalidate green CI and harden the owner patch workflow

- Rechecked live GitHub state. PR #543 remains open/draft, head `cb620e382693f3c1c7600b1f9dba6efeed4a82bc` at initial check; PR #545 remains open/draft, head `5dce527152789e5c6f3af71207690f5c8f4cd338`.
- Observed: CI run [#50959764047](https://github.com/mhw77655-hue/Friday/actions/runs/50959764047) completed successfully for PR #543 (all six JVM shards, source audit, Android instrumentation, debug APK). CI run [#50959606752](https://github.com/mhw77655-hue/Friday/actions/runs/50959606752) completed successfully for PR #545 (all six JVM shards, Android instrumentation, debug APK). The previous two instrumentation failures are therefore repaired at the disposable emulator/CI level, not yet physically verified.
- Further security review of `.github/workflows/apply-owner-patch.yml` found its path validation blocked sensitive filenames and workflow edits without consent but did not constrain ordinary changed paths to the approved source/test/docs areas, and did not reject symlink/submodule entries. Hardened the workflow to allow only the same bounded Android/service source, test, Friday assets, docs and .ralph paths; .github/workflows remains conditional on the explicit boolean owner input. Added staged-index mode validation to allow only regular files (100644/100755), rejecting symlinks and submodules.
- During that edit, inspection caught an escaping defect in the Python snippet: NUL/tab delimiters were initially represented as escaped backslash text rather than Python escape sequences. Corrected them and re-read the stored workflow to verify source now contains `split("\\0")` and `split("\\t", 1)` as Python source literals.
- New workflow commits: `a5c81d93f65ef5c5f20085bf735b171686c3351a` (path/mode hardening), `8efd9a84c2883ec55119f2f8555ea5c3e4ba3711` (NUL/tab parsing correction).
- Fresh CI runs [#50967438203](https://github.com/mhw77655-hue/Friday/actions/runs/50967438203) and [#50967464211](https://github.com/mhw77655-hue/Friday/actions/runs/50967464211) were queued for those commits at last check. No result is claimed.
- Public GitHub documentation confirms workflow_dispatch cannot be triggered until its workflow file is on the default branch. Thus a real dispatch test remains blocked until PR #543 is reviewed and merged; this requirement is not bypassed.
- No PR merged, no phone install, no signing, and no external business data transfer.


## Step 32 — Integrate the verified Android instrumentation regression tests

- Inspected the complete two-file PR #545 patch. It changes only Android instrumentation test synchronization; no production runtime, permissions, service lifecycle or signing code is changed.
- Verified PR #545's exact head `5dce527152789e5c6f3af71207690f5c8f4cd338` completed CI run [#50959606752](https://github.com/mhw77655-hue/Friday/actions/runs/50959606752) successfully: all six JVM shards, whole-repository source audit, embedded runtime preparation, disposable Android instrumentation and debug APK packaging passed.
- Marked PR #545 ready for review after the diff review and merged with squash. Merge commit: `59e96b609255d27d54fd0849f6f0772ee28e0c04`.
- PR #545 is now integrated into main. This is a test-only integration; it is not a phone application release and does not change installed app behavior.
- PR #543 remains draft. Its earlier head passed CI run #50959764047. The latest workflow hardening at head `8efd9a84c2883ec55119f2f8555ea5c3e4ba3711` is still being verified by run [#50967464211](https://github.com/mhw77655-hue/Friday/actions/runs/50967464211); the earlier run #50967438203 was cancelled when the newer commit run superseded it. No pass is claimed for the latest head.
- No patch workflow dispatch test has been attempted because the workflow is not yet on default branch. GitHub documents that workflow_dispatch requires the workflow definition on the default branch.
- No production APK was installed and no physical phone verification was performed.


## Step 33 — Align patch workflow payload size with the real Android command envelope

- Traced the existing Android engineering-command transport and observed `MAX_REQUEST_BYTES = 48 * 1024` in `FridayEngineeringCommandBridge.kt`. The original patch workflow accepted 44 KiB decoded patches, which require roughly 58.7 KiB of base64 before JSON/command envelope overhead. Therefore the full advertised 44 KiB patch could not pass through the current phone-to-cloud command transport.
- Corrected the workflow's documented and enforced maximum decoded patch size from 44 KiB to 32 KiB. A 32 KiB decoded patch requires about 43.7 KiB base64, leaving a small but real margin for JSON fields. This does not change the Android command limit or bypass its resource guard.
- Commit: `7214c1d7557045213750bdc4fa525573670efa0a`.
- Latest path/mode hardening run [#50967464211](https://github.com/mhw77655-hue/Friday/actions/runs/50967464211) was still in progress at the last check; the new size-alignment commit should trigger a fresh PR run. No result claimed yet.
- The Claude operation router still needs an explicit patch-dispatch path, using the existing workflow-write consent. The workflow being present in a PR is not equivalent to Claude being able to call it.


## Step 34 — Close Claude's patch-workflow and skill-bundle gaps (verification in progress)

### Owner-reviewed patch workflow access (PR #543)

- Extended the existing `claude.github.candidate.create` typed contract with a bounded patch-dispatch mode, preserving the original bounded candidate/PR mode.
- The Android client dispatches only the fixed `apply-owner-patch.yml` workflow through GitHub's Actions dispatch endpoint. It sends a base64 unified patch, a non-main base branch, a constrained `claude-patch/<slug>` target and an explicit workflow-file flag. The patch is treated as data; Android does not execute it or write repository files directly.
- Added independent Android enforcement: patch dispatch requires GitHub read + write + the separate workflow-write consent. The optional workflow-file edit flag is only honored with that grant. Service validation independently enforces the same branch and decoded 32 KiB patch limits.
- Added tests for the 32 KiB bound, base64 canonicality, main-branch rejection, branch naming, unexpected arguments, 204 dispatch handling and the distinct permission grant.
- PR #543 current head: `937f7318bde196737bb1a64d47bf625244af0515`. Service CI [#50969985520](https://github.com/mhw77655-hue/Friday/actions/runs/50969985520) passed; Android CI [#50969985549](https://github.com/mhw77655-hue/Friday/actions/runs/50969985549) was still in progress at this log update.
- The real dispatch smoke test remains blocked until the workflow definition is on `main`; the PR remains draft and no dispatch or deployment has occurred.

### Complete persistent skill folders (PR #546)

- Replaced the prior SKILL.md-only limitation for folder/repository imports with a separate complete-bundle importer. Existing single-file SKILL.md imports remain available.
- Imported scripts, references and assets are stored as inert data only. No script, hook, binary or MCP server is executed or registered.
- Limits: 10 skills/import, 64 files/skill, 32 KiB/file, 256 KiB/bundle, 512 KiB/import, 50 installed bundles and 4 MiB total persisted bundle storage.
- Import accepts regular Git blobs only (100644/100755); symlinks/submodules, hidden/unsafe paths and sensitive filename patterns are skipped. File bytes are SHA-256 recorded and verified on read.
- Version updates are staged in a private directory and activated through an atomic current-version pointer; failed downloads cannot expose a partial active bundle. Old versions are cleaned only after the pointer switches.
- Added typed MCP operations: `claude.skills.bundle.import`, `claude.skills.bundle.list_files`, `claude.skills.bundle.read_file`, and paginated `claude.skills.bundle.export` (one file per page to remain within response limits). Existing `claude.skills.list` now includes bundles.
- Updated the Companion UI to import folder bundles by default while retaining SKILL.md-only import for explicit `/blob/` links.
- Updated the V4/V5 manifest hashes to V4 `663441ad0c7635523dadcc41ec64404e8ee0c9fc3e73c3ea21f19e5c3ecef1c0` and V5 `96de78213a1a9e2c108a617973010917f85aa5c56ea80c199dec9cdadf8da88f`.
- Added Android instrumentation cases for restart persistence, duplicate import, version update, partial download failure, path traversal, symlink/hidden-file skipping, oversize rejection and paged export. The V5 manifest JUnit tests were also moved inside their test class; previously those methods were outside the class and were not JUnit test methods.
- PR #546 current head: `431df18de8f7d82ce940eeb9f22caf19168265e3`. Service CI [#50970973730](https://github.com/mhw77655-hue/Friday/actions/runs/50970973730) passed; Android CI [#50970973743](https://github.com/mhw77655-hue/Friday/actions/runs/50970973743) was still in progress at this log update.
- Both PRs remain draft. No Railway deployment, APK install or physical-phone verification is claimed.


## Step 35 — Implement the local-first Business Workspace MVP (CI pending)

- Created branch `feat/business-workspace-local-ledger-20261222` and draft PR #547.
- Added a private SQLite ledger for leads, sites, share/notification inbox, message drafts, payments, follow-ups and site-content drafts. Database foreign keys are enabled; follow-up create/complete updates are transactional; EGP values are stored in integer minor units.
- Added a dedicated `Friday Business Inbox` Android Sharesheet activity for explicit `ACTION_SEND` text and raster-image shares. It does not intercept ordinary Friday chat shares and does not scrape WhatsApp private storage. Image intake is bounded (25 MiB/file, 10 images/share, 200 MiB library, 64 MiB free-space reserve), SHA-256 verified/deduplicated, and stored in app-private `business-media`.
- Added backup exclusions for the business SQLite database, WAL/SHM files and media in both cloud backup and device-transfer rules.
- Added opt-in notification capture to the existing listener: globally disabled by default, and requires an explicit per-package allowlist. It stores only notification title/body from allowed apps as `NEEDS_REVIEW` evidence. Payment-like alerts are never converted to confirmed payments automatically; the owner must create a pending payment and explicitly confirm it.
- Added a local message queue that opens a WhatsApp `wa.me` draft for manual review. Friday marks only `OPENED_IN_EXTERNAL_APP`; it never claims the message was sent.
- Added 12-hour WorkManager follow-up scans. Scheduling is inexact under Android battery policy and notifications are skipped when permission/notifications are disabled.
- Added Business Workspace UI tabs for leads, inbox, queue, payments, sites, follow-ups, capture settings and a limited workshop panel. The workshop only opens Termux if installed and the Android Accessibility settings; third-party app automation and a persistent Linux environment are not implemented yet. Site publishing remains a manual CMS step; Friday only prepares site-content drafts.
- Added Android instrumentation tests for DB restart persistence, relational operations, payment review, explicit text-share intake/deduplication, notification consent and notification event deduplication.
- Current branch head: `eb4a2968585185495e3d938da568959501c1ceee`. Latest CI [#50972326853](https://github.com/mhw77655-hue/Friday/actions/runs/50972326853) was queued at this log update. Older run #50972242616 was testing a prior head and is not accepted as verification.
- PR #547 remains draft. No phone installation, real WhatsApp send, Vodafone Cash capture, CMS publish or physical-device verification is claimed.


## Step 36 — Expand Claude's safe patch coverage to native/configuration and project knowledge files

- Reviewed the patch workflow's path allowlist against the actual repository root inventory. The earlier list omitted native source, Android resources, project runtime/manifest code and several engineering documentation areas.
- Expanded the approved scope to Android Java/Kotlin, resources, C++/JNI source, tests, Gradle/buildSrc, service code, scripts/tools, runtime, manifest, formal/governance/research/standards, builder requests, skills, docs, .ralph and root Markdown/text documentation.
- Kept the Obsidian `vault/`, local Maven repository, prebuilt JNI libraries, binary archives and third-party vendor tree outside the patch surface. Imported Obsidian access remains through its dedicated tools.
- Retained explicit workflow-file consent; no workflow can be changed unless the owner workflow-write grant is enabled and `allow_workflow_files=true` is passed.
- Hardened staged-file validation: maximum 50 files, maximum 1 MiB per file, 5 MiB aggregate, regular Git blobs only, no NUL-containing binary blobs, no symlinks/submodules, no traversal/backslashes, and blocks for environment files, credentials, signing material and secret/credential path segments.
- PR #543 current head: `c4fc65e2e62fa355b097e4500c03802955f41234`. Service test [#50972801605](https://github.com/mhw77655-hue/Friday/actions/runs/50972801605) passed; Android CI [#50972801601](https://github.com/mhw77655-hue/Friday/actions/runs/50972801601) was in progress.
- PR #546 (skill bundles) Android CI [#50970973743](https://github.com/mhw77655-hue/Friday/actions/runs/50970973743) was still in progress after source audit and all six JVM shards passed.
- PR #547 (Business Workspace) current head: `f5b3b330109552558d29c59c4721dab39ca72986`; latest CI [#50972674110](https://github.com/mhw77655-hue/Friday/actions/runs/50972674110) was in progress. No PR merged, no service deployment and no physical-phone installation is claimed.


## Step 37 — Diagnose and repair first Business Workspace compile failure

- Observed failure in PR #547 run [#50972674110](https://github.com/mhw77655-hue/Friday/actions/runs/50972674110), JVM shard 1, step "Run deterministic JVM test shard".
- Exact compiler output: `BusinessLedgerDatabase.kt` had unresolved reference `File` at lines 228, 229 and 548; the resulting overload/type-inference errors also appeared at lines 212, 250, 550 and 553. The root cause was the missing `java.io.File` import after adding private media-path and SHA-256 validation.
- Added `import java.io.File` in commit `ba334c3b722a577bb86a02215708d0c446112e5a`. This is a source correction, not yet a verified fix; a fresh CI run for that exact head is pending.
- No retry of the failed run is being treated as verification. The failed run is retained as evidence and the new commit will be evaluated independently.


## Step 38 — Complete privacy controls and follow-up notification lifecycle

- Added owner-controlled deletion for Business Inbox items. Deleting an image removes its private file only when its canonical parent is the app's `business-media` directory; dependent site-content drafts cascade away and linked payment evidence is detached by the database foreign key.
- Added an explicit inbox refresh action so newly captured notifications become visible without restarting Friday.
- Added a regression assertion that deleting an image removes the private file and its dependent site-content draft.
- Fixed follow-up notification lifecycle: when no reminders are due, the WorkManager task now cancels the previous persistent summary notification rather than leaving stale information visible.
- Current Business Workspace head: `9a7e9708906e9b21f071e3c881b3d1d3fa525098`. The previous run #50973195775 is for its parent head `2db7d53a37c05228b5ff142597a60945053a5330`; it is not accepted as verification of these final changes. A fresh run for the latest head is pending.


## Step 39 — Verify the existing Railway production deployment path (read-only)

- Observed Railway project `Friday Live Inspection`, production environment, service `friday-live-control-v2`.
- Service source is `mhw77655-hue/Friday` branch `main`, root directory `/services/friday-live-control-v2`, with watch pattern `services/friday-live-control-v2/**`; it uses `npm start`, healthcheck `/health`, and the existing production domain `friday-inspection-production.up.railway.app`.
- Observed no staged Railway changes. Latest successful deployment before these PRs: `32df71fe-dd53-46c1-9c67-c93bc8dc81b7` (2026-12-21 21:10 UTC).
- Therefore merging a verified service PR into `main` will trigger the already-configured Railway source deployment. No separate service or paid vendor is needed. I will poll the resulting deployment and run a verifier after merge; no production deployment has been triggered by this read-only inspection.


## Step 40 — Recover the current production-signed APK candidate (install still pending)

- Observed main at `59e96b609255d27d54fd0849f6f0772ee28e0c04`; release workflow [#50972260721](https://github.com/mhw77655-hue/Friday/actions/runs/50972260721) completed successfully.
- Downloaded workflow artifact `friday-signed-release-1587` (artifact ID `17511324431`) and inspected its metadata/checksum.
- Candidate identity: package `ai.friday.assistant`, versionName `1.0.1587`, versionCode `2587`, source commit `59e96b609255d27d54fd0849f6f0772ee28e0c04`.
- CI's Android `apksigner verify` passed APK Signature Scheme v2 with one RSA-4096 signer. Certificate SHA-256: `FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8`, matching the pinned production certificate. APK SHA-256: `ebf358fae2ab5d695da2c35d65e3ca4ca928ed8897ca4d54f1f167c529f30dcb`. APK size: 201,724,673 bytes.
- Release workflow deliberately withheld publication because this source is not the specifically approved Live Control recovery commit; `PUBLISH_RELEASE=false`. I did not bypass that release guard or create a manual release.
- Copied the verified APK, metadata and matching checksum into the current working container as `/mnt/data/Friday-1.0.1587.apk`, `/mnt/data/Friday-1.0.1587-metadata.json`, and `/mnt/data/Friday-1.0.1587.sha256`; rechecked the APK SHA-256 after copying.
- Fresh phone inspection before this candidate showed installed `1.0.1586`, versionCode `2586`, source `1ebd2dad`. Thus the candidate is a higher same-signature in-place update, but no install is claimed.
- The connected Friday MCP tool surface has no package-install action, and the GitHub connector exposes no workflow-dispatch action. I cannot truthfully report a remote install or publish through the protected workflow. The signed APK is available for direct owner installation; post-install verification must then confirm versionCode 2587 and source identity.


### Step 40a — Verify why automatic publication was correctly withheld

- Read the exact signed-release job log. The one-time publication gate did not fail signature verification; it refused automatic publication because product/build inputs changed after approved recovery commit `b6645516120ec98d1562189546abaec57d320add`.
- The gate listed `mobile/app/build.gradle.kts` and multiple Android instrumentation files as post-recovery changes. The workflow's comparison scope includes all `mobile/` paths, so this refusal is consistent with its conservative policy.
- The workflow's manual `workflow_dispatch` input `publish_release` is owner-only and defaults false for physical-device acceptance. No workflow-dispatch action is exposed in the connected GitHub tools, so I did not bypass the guard by creating a release directly.
- The APK remains a verified signed candidate for direct owner installation; it is not a published GitHub Release and does not yet contain the pending Claude/business PRs.


## Step 41 — Freeze pending feature branches until baseline phone acceptance

- Fresh live phone status still reports installed app `1.0.1586`, versionCode `2586`, source `1ebd2dad`; the signed baseline candidate is `1.0.1587`/2587. The connected Friday tool surface has no install command, so no remote install is claimed.
- PR #546 skill bundles: six JVM shards, source audit, runtime preparation and debug APK all passed in run #50970973743; disposable Android instrumentation is still running.
- PR #543 GitHub patch workflow: six JVM shards, source audit and runtime preparation passed; service tests passed in run #50972871479; debug APK and disposable Android instrumentation are still running in #50972871481.
- PR #547 Business Workspace: all six JVM shards passed in run #50973406002; source audit and runtime preparation are still running; Android instrumentation has not started yet.
- All three PRs remain open and draft. None is merged. No Railway deployment has occurred.
- To preserve the requested order (signed baseline update and phone acceptance before the business-side rollout), no further changes or merges are being made to these feature branches until the baseline candidate is installed and verified.


## Step 42 — Physical-device acceptance of the signed baseline and merge of verified features

- Fresh live-control status now observes the enrolled phone on app `1.0.1587`, versionCode `2587`, source `59e96b609255d27d54fd0849f6f0772ee28e0c04`; snapshot was fresh (about 5 seconds old). This verifies the earlier signed baseline candidate was installed. This is the first confirmed phone acceptance in this continuation.
- Device snapshot: Android API 34; network, battery, Shizuku, microphone permission, speech recognition and voice runtime report ready. Model runtime is unavailable; active model count is 0 and inference backend is service-ready without a loaded model. Installed GGUF count is 3 (1 catalog entry + 2 imported files). The neural brain remains a separate blocker.
- PR #546 (complete skill-bundle persistence) passed all six JVM shards, source audit, runtime preparation, debug APK and disposable Android instrumentation in run #50970973743; marked ready and squash-merged as commit `1f240662d00e42d34ad534cff7512c43fff1dee0`.
- PR #547 (local-first Business Workspace) passed all six JVM shards, source audit, runtime preparation, debug APK and disposable Android instrumentation in run #50973406002; marked ready and squash-merged as commit `1af744f7a8d78e57e0fa2fc1586e59d821be9300`.
- Both merges are on main. Mainline build run #50978916094 and related Arabic textbook extraction run #50978916391 were still in progress at the time of inspection; no release build is claimed from these merges.
- Original PR #543 became dirty after #546 changed shared Claude files. Rather than force-merge it, I created a fresh integration branch from the updated main, manually carried forward its nine-file patch-workflow diff, preserving the merged complete-skill description and policy. New PR #548 is open as draft.
- PR #548's dedicated Friday Live Control v2 service workflow passed (#50979163864). Android build workflow #50979163750 was queued at last check; the result from old PR #543 is not counted for this integrated head.
- The original PR #543 remains open pending supersession cleanup. No automatic patch dispatch test has been run; the new workflow definition must be on main before GitHub allows dispatch, and the existing device GitHub credential must have Actions write permission. No production patch execution is claimed.


## Step 43 — Verify production service deployment and current Claude connector traffic

- Railway production service `friday-live-control-v2` reports latest deployment `0525e069-1e71-4891-af77-d3359101bf04` SUCCESS for commit `1f240662d00e42d34ad534cff7512c43fff1dee0` (the skill-bundle merge). The subsequent Business Workspace merge `1af744f7a8d78e57e0fa2fc1586e59d821be9300` was SKIPPED by Railway's source watch path because it did not change the service subtree. Production has no staged changes or pending deployment work.
- Railway HTTP query for 5xx responses on this service during 04:17–05:18 UTC returned zero rows.
- The same time-window query for `path:claude` found one POST to `/claude/mcp` at 04:33:15 UTC, status 400, on the old deployment `32df71fe-dd53-46c1-9c67-c93bc8dc81b7`. No `/claude/mcp` request was observed after the new deployment at 05:12 UTC. The request's response_details field was empty and no matching app log line was found, so its cause is unknown; do not infer it is an auth or tool-manifest failure.
- The old deployment emitted SIGTERM/npm shutdown lines while being replaced; those are from the removed deployment, not evidence of a current production crash.
- Live phone engineering manifest still reports source revision `59e96b609255d27d54fd0849f6f0772ee28e0c04`, with runtime_availability_verified=false. It advertises bundle operation IDs from the server-side manifest, but this does not prove the installed app's implementation supports them. The phone capability description still says the installed importer is SKILL.md-only. Therefore the merged Android bundle implementation is not yet accepted on the phone.
- External `/health` fetch through the web viewer was inaccessible; Railway's authoritative deployment status is SUCCESS. No direct post-deploy MCP initialize/tools/list handshake was possible through the available read-only tools.


## Step 44 — Repair misleading patch-workflow task metadata

- During code review of the new integrated PR #548, found that the Android operation validated task ID/title/body but only forwarded base branch, target branch, patch and workflow-file consent to GitHub. It then returned `body_recorded=true` even though the workflow created a generic PR and did not persist the supplied body. This was a real behavior/reporting defect.
- Updated the fixed workflow inputs to carry task ID, pull-request title and body; validates their lengths/shape before patch application; uses them when opening the PR.
- Updated `GitHubDevelopmentRepositoryClient.dispatchOwnerReviewedPatch` to validate and forward those fields, updated the Android operation callsite, and expanded the MockWebServer test to assert the exact metadata in the workflow-dispatch payload.
- Removed the inaccurate `body_recorded=true` result marker.
- Updated PR #548's description to state the actual security boundary: credential/signing file paths, symlinks, submodules, binaries and oversized content are rejected, but this is not a comprehensive scan for secrets embedded in ordinary source text. Code review remains mandatory.
- Latest integrated head: `2b18bb9c759c0ee004b9d702aef809c0f8f99c9d`. Service workflow run #50979550136 passed; fresh Android build run #50979550282 was in progress at last check. Earlier run #50979163750 and parent-head run #50979481226 are not accepted as verification of the latest head.


## Step 45 — Correct the patch workflow's GitHub permission boundary

- Checked GitHub's current REST documentation: `POST /repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches` requires fine-grained token repository permission `Actions: write`. GitHub's GITHUB_TOKEN permission model does not include a Workflows scope; GitHub's guidance/community documentation confirms a workflow-run GITHUB_TOKEN cannot push workflow-file changes, which require a user/app credential with Workflows permission. Sources: GitHub REST workflows docs and fine-grained permission matrix.
- Found the initial patch workflow allowed `.github/workflows/**` when a boolean input was true, but its runner pushes with `GITHUB_TOKEN`. This could fail at the push boundary for workflow-file edits even though the user token could dispatch the workflow.
- Narrowed the patch workflow to reject `.github/workflows/**` unconditionally. Direct workflow-file edits remain on the existing GitHub API candidate-write path, gated by the separate owner grant and the token's Workflows permission.
- Removed the unsupported `allow_workflow_files` input from workflow YAML, Android client/operation, argument contracts and tests. Kept the high-impact workflow-level grant for patch dispatch and direct workflow edits.
- Updated Claude Companion's token setup instructions: Actions: write is required for patch workflow dispatch; Workflows: write is required only for direct workflow-file edits. Updated the UI permission switch label to reflect both functions.
- This avoids adding a new token secret to Railway or the workflow runner, preserving the existing encrypted-on-phone GitHub credential model.
- Latest branch head after this correction: `d7eceef9a167dfda28aa7e8b4f7da6df8931cc44`. Fresh CI is required; previous head results are not accepted.


## Step 46 — Fix service contract regression after removing workflow-file patch mode

- Observed service CI failure in run #50980165814, job `test`, subtest `Claude owner-reviewed patch dispatch mode is bounded and never read-only`, exact error `engineering_command_arguments_invalid` at `engineering-command.js:426`, called by `claude-companion-command.test.js:170`.
- Cause confirmed from the test fixture: it still sent `allow_workflow_files: false` after the patch contract intentionally stopped accepting that field. This was a stale test input, not a runtime implementation failure.
- Removed the stale field from the valid fixture and added `allow_workflow_files: true` to the invalid-input cases, asserting the narrowed patch workflow rejects workflow-file edits.
- Fresh runs for commit `14d3cf8dcf0dffd36ff976aec454971a606dc7fc`: service workflow #50980308583 and Android build #50980308517 queued at last check. The failing run and its exact diagnostic remain recorded; no blind retry was counted.


### Step 46a — Make token verification honest about unobservable Actions permission

- The existing Friday UI's repository verification checks repository metadata/push access; it cannot prove the fine-grained token has Actions:write.
- Updated the result message to explicitly state that limitation and the exact extra permissions needed: Actions:write for workflow dispatch; Workflows:write for direct workflow-file edits.
- This avoids presenting a successful repository push check as proof that workflow dispatch will work.


## Step 47 — Add secret-safe MCP stage/status diagnostics for Claude

- Railway evidence showed one old-deployment POST to `/claude/mcp` returning HTTP 400, but its response_details was empty and no matching app log was retained. The source maps pre-transport JSON parse errors to 400, while Streamable HTTP may also return protocol-level 4xx. The existing evidence cannot distinguish these cases.
- Added diagnostics in PR #548 only: after owner authorization and JSON parsing, the server records HTTP method, an allowlisted JSON-RPC stage (`initialize`, `notifications/initialized`, `tools/list`, `tools/call`, or `other`) and final HTTP status. Pre-transport failures record only method, stage, status and a closed reason code (`invalid_json`, `request_too_large`, `internal_error`).
- No bearer token, request body, OAuth claims, email, client ID, resource identifier or tool arguments are logged. Existing ownerOnly rejection diagnostics remain separate.
- This does not claim to explain the historical 400; it makes the next Claude reconnect observable without exposing secrets.
- The diagnostic change is part of the latest PR #548 head and requires fresh service + Android CI before merge.


## Step 48 — Reject unsafe patch paths before touching the checkout

- Reviewed the patch workflow's order of operations and found it originally ran `git apply` before the post-apply staged-path allowlist. That meant a patch targeting repository metadata such as `.git/config` could potentially alter the temporary runner checkout before the later rejection.
- Added a preflight parser over UTF-8 unified diff headers before `git apply`: every file path must be unambiguous, relative, contain no dot/dot-dot path segments or backslashes, must not target the `.git` directory, and must not target `.github/workflows/**`.
- The existing post-apply staged-file validation remains as a second independent check for allowed prefixes, sensitive file names/extensions, regular-file modes, binary content, per-file size and aggregate size.
- Latest branch head after this hardening: `31575ef8e54ff8dc4ae054a3b60d7079d72adc29`; fresh CI is required.


## Step 49 — Re-examine Claude OAuth and fix diagnostics that Railway was dropping

- Read the live Supabase SQL definition of `public.friday_mcp_access_token_hook`. For OAuth/authorization-code/token-refresh events with a client_id, it identifies the Claude client by exact `client_name = 'Claude'` and exact redirect URI `https://claude.ai/api/mcp/auth_callback`, then sets `claims.aud` to the exact resource `https://friday-inspection-production.up.railway.app/claude/mcp`. All other OAuth clients receive the ChatGPT resource `https://friday-inspection-production.up.railway.app/mcp`.
- Supabase auth logs contain Claude-client authorization_code and refresh_token events, and the custom token hook reports successful execution. The audience is written as a string, not an array; `validateOwnerClaims` explicitly wraps a string into a one-element array and exact-matches it, so this representation is accepted.
- Therefore the current hook does put the Claude requested resource into `aud`; ChatGPT remains routed to `/mcp`. This is observed from the live function definition and auth log events.
- Railway contains four historical `[ownerOnly] OAuth request rejected` entries on the old deployment. However, the second structured argument was discarded by Railway's log capture: the retained message ends at the opening brace, so the rejection reason and audience are not recoverable from those events.
- Found and fixed the instrumentation defect in PR #548: owner rejection diagnostics and new Claude MCP stage/status diagnostics are now serialized into the first log argument as JSON. This preserves only reason code, bounded aud/iss, client_id presence, HTTP method, allowlisted RPC method and status; no token, email, subject, client ID value, request body or tool arguments.
- Railway shows `FRIDAY_OWNER_EMAIL` is configured, but the connected Railway OAuth tool redacts variable values. I cannot compare its exact value with the consent email from this connection. Do not claim this equality is confirmed. It must be verified by an ownerOnly success/rejection diagnostic after the next Claude request, or by an owner-side check without exposing the email.
- The historical 400 on `/claude/mcp` still has no response_details or matching request-stage logs, so its exact cause remains unproven. New logging will distinguish authorization rejection, invalid JSON, request size, and MCP JSON-RPC method/status after deployment.
- Latest PR #548 head after the logging fix: `f08414312cda3329220220a8e87815d9c31bc5a8`; fresh service and Android CI required.


### Step 49a — Quantify real Claude MCP traffic (last 24 hours)

- Railway HTTP rows for `POST /claude/mcp` with user agent `Claude-User` show both successful and rejected requests on the old deployment. A 24-hour aggregate counted HTTP 200: 38, HTTP 202: 6, HTTP 400: 13, HTTP 401: 105, HTTP 403: 0.
- Five GET requests to `/.well-known/oauth-protected-resource/claude/mcp` returned 200. Supabase auth logs show OAuth authorization-code/refresh activity for the Claude OAuth clients and successful custom token-hook execution.
- Thus the connector is not simply disconnected: some authenticated MCP requests completed (200/202), while repeated 401s and 400s also occurred. The 401 reason cannot be reconstructed from old logs because the diagnostic JSON was dropped; the latest 400 cannot be an ownerOnly rejection because ownerOnly returns 401/403. The route maps pre-transport JSON SyntaxError to 400, while the MCP transport can also return protocol-level 400; exact source remains unknown.
- No 200 response proves that `tools/list` specifically succeeded because the old deployment did not log JSON-RPC stage. The new stage logger in PR #548 is intended to settle that on the next request.


## Step 50 — Remove unnecessary non-main-base restriction from patch workflow

- Code review found the initial patch workflow required an existing non-main base branch, which forced Claude to create a separate preliminary branch before it could create the actual patch PR.
- This restriction was unnecessary: the workflow never pushes to `base_ref`; it checks out that base, creates a new `claude-patch/*` branch, applies the patch there, pushes only that new branch and opens a PR against the selected base.
- Updated Android validation, server-side argument validation, workflow validation and tests to allow `main` as the PR base while preserving the isolated target branch and the no-direct-main-push invariant.
- Added positive tests for `base_ref=main` and kept traversal rejection (`../main`) as a negative case.
- Latest PR #548 head after this correction: `a4bd250998f19d9bbac8a11e160e95194d753f91`; fresh CI required.


## Step 51 — Repair the remaining main-base guard found by CI

- Latest service CI #50981910220 failed exactly one test: `Claude owner-reviewed patch dispatch mode is bounded and never read-only`, with `engineering_command_arguments_invalid` at `engineering-command.js:588`, called from the new positive assertion for `base_ref="main"`.
- Inspection found a second server-side `main/master` rejection in the patch-mode validation branch that the earlier replacement had not removed. The Android client and workflow already allowed main; this stale validator line was the remaining blocker.
- Removed only that redundant rejection. Path syntax, branch-existence check in the workflow, target branch prefix and traversal protections remain.
- New head: `246f33573fe76f0137aa97aaf019a3a56303db14`. Fresh CI required; the failing run is not counted as verification.


### Step 49b — Confirm the OAuth discovery and owner gate from live request traces

- Railway recorded five successful GETs to `/.well-known/oauth-protected-resource/claude/mcp` (HTTP 200).
- Supabase auth logs recorded GETs to `/.well-known/oauth-authorization-server` (HTTP 200), dynamic registration POSTs to `/oauth/clients/register` (HTTP 201), authorization requests (HTTP 302), consent completion (HTTP 200), token exchanges/refreshes (HTTP 200), and successful custom access-token hook executions.
- Supabase documentation specifies the OAuth 2.1 authorization request requires `code_challenge` and `code_challenge_method=S256`; the current project logs show successful authorization-code exchanges. The actual discovery JSON body was not retrievable through the available web viewer, so the exact advertised metadata fields were not directly read from this project. Sources: Supabase OAuth 2.1 server docs and auth OpenAPI registration/token/authorize definitions.
- The 38 HTTP 200 and 6 HTTP 202 Claude requests to `/claude/mcp` necessarily passed `ownerOnly` because the route checks owner authorization before handing requests to the MCP transport. Since `ownerOnly` compares the token email to `FRIDAY_OWNER_EMAIL`, this proves the owner-email check matched for those successful sessions. Railway redacts the configured variable value, so the address itself remains undisclosed/unreadable here.
- The historical 401s still lack reason codes because Railway dropped the second console argument; the new JSON single-argument logger in PR #548 is needed to distinguish invalid audience, issuer, role/client_id, expiry or owner mismatch for future rejected requests.


## Step 52 — Identify the remaining Business Workspace ↔ Claude integration gap

- Inspected the merged `BusinessLedgerDatabase` public API and the live Claude operation allowlist/dispatch. The local database supports leads, sites, inbox items, message drafts, payments, follow-ups and site-content drafts.
- The current `claude.*` operation allowlist contains no `claude.business.*` operations. Therefore PR #547 delivers the local Business Workspace UI/database, but Claude cannot yet read or modify that ledger through its MCP engineering command.
- This is a real integration gap, not a failing test. Do not claim the Business Workspace is already accessible to Claude.
- Next objective after PR #548 and the signed Android release: add explicit business-read and business-write grants, expose bounded/sanitized read operations (never raw private media paths), and add owner-gated record/draft operations. Actual WhatsApp sending, payment movement and website publishing remain out of scope without separate explicit action gates.


### Step 51a — Verification update

- The stale main-base guard fix was committed as `246f33573fe76f0137aa97aaf019a3a56303db14`.
- Service CI run #50982144373 completed SUCCESS for that exact head, including the previously failing owner-reviewed patch dispatch contract test.
- Android build run #50982144366 is still in progress: six JVM shards, whole-repository source audit and embedded runtime preparation were running with no failures reported at last poll.
- The separate mainline build for merged PRs #546/#547, run #50978916094, has all six JVM shards, source audit, runtime preparation, aggregate JVM evidence and debug APK complete successfully; disposable Android emulator boot/instrumentation remains in progress.


### Step 49c — Host rejection check

- Railway HTTP query for status 421 on `friday-live-control-v2` over the same 24-hour window returned zero rows. No evidence of `host_not_allowed` in that period.
- Since requests did reach `/claude/mcp` and the protected-resource metadata path, this was not a complete host-routing outage.


### Step 49d — Separate Claude 401 traffic from diagnostic probes

- Grouping the 105 HTTP 401 responses by user agent shows: Claude-User 100, node 3, python-httpx 2. Therefore the large 401 count is predominantly genuine Claude connector traffic, not only our own probes.
- The route maps `owner_access_denied` (email mismatch) to HTTP 403; the 24-hour query has zero 403 responses. Along with 38 HTTP 200 and 6 HTTP 202 responses, there is no evidence that `FRIDAY_OWNER_EMAIL` mismatch is the cause. At least some Claude tokens passed all owner checks.
- The 401 responses map to missing/invalid bearer token or other token-claim failures (issuer, audience, role/client_id, expiry); the exact reason cannot be recovered from old truncated logs. Some may be expected unauthenticated discovery/initialize probes, but the high count means this must be confirmed by the new reason-code log, not assumed.


## Step 53 — Add a production-route OAuth challenge regression test

- The existing MCP integration test exercised `createMcpServer({ actor: "CLAUDE" })` and Streamable HTTP initialize/notifications/tools-list, but it bypassed the production HTTP route and `ownerOnly`.
- Added a second service integration test that starts the real `server.js` with a local test host and no Supabase credential, then sends an unauthenticated JSON-RPC initialize request to `/claude/mcp`.
- The test asserts HTTP 401, the exact Claude `resource_metadata` URL in `WWW-Authenticate`, a successful matching protected-resource metadata GET with the Supabase auth-server URL, and HTTP 421 for a mismatched Host header.
- This is a local production-route test; it does not make an external OAuth request or weaken owner checks. The existing real MCP server test continues to assert initialize, notifications/initialized and the seven tool names.
- New test commit: `47e0833e038fcd815fc3bc0052d45ea84372ebc7`; fresh service and Android CI required.


## Step 54 — Correct and sanity-check patch preflight Python escapes

- A direct source inspection of the newly added workflow preflight found over-escaped Python literals in the diff-header regex, line continuation, backslash check and NUL check. This could make the workflow's preflight invalid or reject ordinary filenames.
- Corrected the source literals: raw regex now excludes actual spaces/tabs, the conditional uses one Python line-continuation backslash, the backslash check tests for one literal backslash, and the body check tests NUL.
- Ran a local Python sanity check against ordinary source paths, `.git/config`, traversal paths and `.github/workflows/**`; ordinary paths passed and unsafe paths were rejected.
- Commit `66ffd71530415365660f8111c91b50e06f1c7738` has fresh service CI #50983224567 in progress and Android build #50983224590 queued. No workflow dispatch has yet been attempted.


## Step 55 — Repair the 421 integration test's Host-header injection

- Service CI #50983224567 ran the new production-route test. The unauthenticated initialize challenge and protected-resource metadata assertions passed; the final wrong-host assertion expected 421 but received 200.
- Inspection confirmed production `hostAllowed` compares the actual `request.headers.host` to `PUBLIC_HOST`. Node's Fetch API did not transmit the attempted override of the forbidden Host header, so the test had not actually sent a mismatched host. This was a test-harness defect, not a server host-allowlist failure.
- Replaced the wrong-host request with Node's `http.request`, which explicitly sends the Host header, preserving the 421 assertion.
- New test head: `b36ec4ab774effea2eec36c895d67dc0a672b28c`; fresh service CI required.


## Step 56 — Repair the flaky GitHub credential UI instrumentation gate

- Downloaded and inspected the mainline emulator evidence artifact from run #50978916094. The emulator booted successfully; the instrumentation suite ran 137 tests in 246 seconds and failed exactly one test: `SettingsScreenInteractionInstrumentedTest.settingsGitHubCredentialEntryEncryptsAndPersistsWithoutEchoingToken`.
- Exact failure: `ComposeTimeoutException` after 5,000 ms at line 454, waiting for the conjunction `store.read() == fixtureToken && wakeInvoked.get()`. The same test passed in the earlier full emulator run for PR #546 (#50970973743), and it is unchanged by PR #546/#547, indicating a timing-sensitive test gate rather than a demonstrated production regression.
- Split the combined wait into two independently diagnosable conditions (encrypted credential persistence, then Builder wake callback) and raised each bounded wait to 15 seconds. This preserves both assertions while distinguishing a storage failure from a callback failure.
- Added the test-only reliability correction to PR #548 because GitHub credential persistence is part of the Claude GitHub integration. New head: `15d18b3893541d516c82fcc82bd4c03947a7617f`; fresh emulator CI required.
- The mainline run's emulator boot step is reported as failed because instrumentation returned one failure; it is not a VM boot failure. The run's artifact confirms 135 tests passed, 1 failed, 1 skipped (AArch64 worker launch is skipped on x86 emulator). No production APK from this run is accepted.


### Step 56a — CI after instrumentation wait repair

- PR #548 head `15d18b3893541d516c82fcc82bd4c03947a7617f`: dedicated service workflow #50984051252 completed SUCCESS.
- Fresh Android build #50984051235 is in progress; it will rerun the complete emulator suite with separate 15-second persistence and callback waits.


### Step 56b — Explain the skipped signed-release workflow

- The signed-release workflow run #50979034415 was skipped because its triggering mainline build #50978916094 ultimately concluded FAILURE after the emulator instrumentation timeout above. The build's API status remained `in_progress` briefly while post-job cleanup completed; the release workflow's `workflow_run.conclusion == success` gate correctly withheld signing/publication.
- This is not a separate release-workflow defect. The next successful mainline build should trigger the existing signed-candidate workflow automatically.


## Step 57 — Verify the MCP layer and production OAuth route tests in CI

- PR #548 service workflow #50984051252 completed SUCCESS on head `15d18b3893541d516c82fcc82bd4c03947a7617f`: 66 tests passed, zero failed.
- Specifically observed passing tests:
  - `real CLAUDE MCP server initializes and lists tools over Streamable HTTP`
  - `production Claude MCP route challenges unauthenticated initialize and serves matching resource metadata`
- The production-route test covers the 401 challenge, exact resource metadata URL, metadata JSON response and 421 host mismatch. The separate MCP transport test covers initialize and tools/list with the real CLAUDE actor. This verifies the MCP layer locally in CI, not the external Claude client session.
- Android build #50984051235 remains in progress; its full emulator result is still the next gate.


### Step 57a — Extend patch preflight to nested Git metadata directories

- Tightened the preflight path check from rejecting only a top-level `.git` component to rejecting `.git` as any path component. This prevents a patch from introducing nested repository metadata inside otherwise allowed `skills/` or `docs/` trees.
- New PR #548 head: `e2924db6567cf82c6fee1a6d74efd5703bce63e4`; fresh CI required.


### Step 49e — Identify the actual 401 response class from byte-level HTTP evidence

- Re-queried all 105 `POST /claude/mcp` HTTP 401 rows and grouped by user agent plus `tx_bytes`:
  - Claude-User: 78 responses with `tx_bytes=32`, 22 with `tx_bytes=26`.
  - node: 3 with `tx_bytes=26`.
  - python-httpx: 2 with `tx_bytes=26`.
- In the live route code, `sendJson(401, {error:"invalid_access_token"})` produces a 32-byte JSON body; `sendJson(401, {error:"oauth_required"})` produces a 26-byte JSON body. Railway `tx_bytes` matches those body lengths exactly.
- Therefore 78 Claude requests carried a bearer token that was rejected as `invalid_access_token` (either Supabase `getClaims` verification failed or one of the preserved issuer/audience/role/client_id/expiry/owner-claim validations failed); 22 Claude requests were unauthenticated OAuth challenge probes. This is observed from exact byte counts + source response bodies, not a guess.
- There were zero HTTP 403 responses, so no observed `owner_access_denied` email mismatch. 38 HTTP 200 and 6 HTTP 202 requests still show that some Claude tokens passed owner authorization.
- The exact sub-check for the 78 invalid tokens remains unknown because the old Railway logger discarded the diagnostic object. The new single-string JSON rejection logger in PR #548 is the necessary next evidence point.
- The 13 HTTP 400 responses had `tx_bytes=198`, not the 26-byte pre-transport invalid-request body, which is consistent with an MCP transport-level error response; exact RPC method/stage remains unknown until the new request-stage log is deployed.


### Step 49f — Correlate invalid-token responses with OAuth refresh activity

- Supabase auth logs for the active Claude OAuth clients show 34 `refresh_token` login events during 20:38–21:15 UTC on 2026-12-21, plus two `authorization_code` events. Two client registrations accounted for 17 refresh events each; one cluster contains repeated refreshes seconds apart.
- This is correlated with the burst of 401 `invalid_access_token` responses, but the logs do not expose the token claims or a request-to-client mapping. It may be a refresh/retry loop or repeated client reconnects; neither is proven.
- Do not alter token expiry, refresh-token rotation, or audience policy based on this correlation. The new Railway reason-code log must first show whether failures are Supabase token verification, audience, issuer, role/client_id, expiry, or another preserved claim check.


### Step 57b — CI after nested Git-path hardening

- Latest PR #548 head `e2924db6567cf82c6fee1a6d74efd5703bce63e4`.
- Friday Live Control v2 service workflow #50984531292 completed SUCCESS for this exact head.
- Android build #50984531291 remains in progress; its JVM/source/runtime/emulator gates are still pending.


### Step 49g — Last-hour log check (2026-12-22 04:50–05:50 UTC)

- Railway `/claude/mcp`: zero HTTP rows.
- Railway Claude protected-resource `well-known` requests: zero rows.
- Railway HTTP 421 host rejections: zero rows.
- Supabase auth logs: zero events for the three active Claude OAuth clients. Two token-refresh events at 05:11:45 and 05:11:57 belonged to other OAuth clients, not Claude.
- Therefore there was no new Claude connector traffic in the last hour. The previous 24-hour traffic and its 401/400 distribution remain the last observed Claude activity. PR #548 is not deployed yet, so its new diagnostics have not had a chance to capture a fresh Claude request.


### Step 57c — Android CI progress

- On latest PR #548 head `e2924db6567cf82c6fee1a6d74efd5703bce63e4`, Android build #50984531291 has all six JVM shards and aggregate JVM evidence SUCCESS.
- Whole-repository source inventory/Kotlin audit and embedded OmniRoute runtime preparation remain in progress. Disposable emulator instrumentation has not started yet.


### Step 49h — Verify the Supabase Claude-client discriminator actually matches stored values

- Read the live token-hook function and checked the `auth.oauth_clients.redirect_uris` column type/value. It is `text`, and all three active Claude client records store the exact string `https://claude.ai/api/mcp/auth_callback`; the hook's exact equality comparison returns true for all three.
- Therefore the hook's client-name + redirect-URI discriminator is not failing because of a JSON-array/text mismatch. It correctly recognizes the active Claude client registrations.
- The hook also requires a non-empty string `claims.client_id`; the 38 successful MCP responses prove that condition was met for at least some issued tokens. The 78 invalid-token responses still require the new per-reason log to identify which claim/verification check fails.
