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
- CI artifact `friday-omniroute-android-runtime`: ~351.8 MB (artifact archive size).
- Runtime build log: outer runtime archive 352 MB; embedded Android asset `omniroute-runtime.zip` 125 MB.
- The same runtime build log shows `assembleStandalone` co-locating 35 LLMLingua optional SLM packages. Another later build step says the root optional SLM dependencies are absent and LLMLingua stays fail-open. This is a lead for package-scope investigation, not yet proof that the 35 packages are dead weight.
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
