# Friday 1.0.1475 — physical acceptance record

**Date:** 2026-12-15  
**Device audit window:** 21:44:00–21:52:29 +0200 (Africa/Cairo)  
**Device:** realme RMX3472, Android 14 / API 34, arm64-v8a, 7.22 GiB RAM  
**Installed package:** `ai.friday.assistant`  
**Installed version:** 1.0.1475 / versionCode 2475  
**Method:** Owner-supplied AntiGem on-device inspection through Android automation and Shizuku shell. No app data modified, no downloads/imports, no forced model load.

## Verified identity

- Package and version gate passed.
- APK SHA-256: `cac3c8d3543f3440c31d1077ea4ea6b955a19203d0744941d145816af5b54cde`.
- Signing identity was only partially exposed: APK signing v2, signature digest prefix `92389f50`; full certificate chain not extracted.
- Source revision was not exposed by package inspection and is therefore unknown.
- Device baseline: total RAM 7.22 GB, available about 2.15 GB, internal storage free 9.93 GB, thermal status 0.

## Resident inference — FAIL / BLOCKED

The UI reported the pinned Qwen3 0.6B Resident Q4_K_M profile as installed and SHA-256 verified. The model was not loaded. At the owner-authorized Load action, Friday's resource governor rejected it:

> The model working set, native-worker allowance and Android reserve exceed available RAM.

At rejection, device MemAvailable was about 1,995,316 kB. Friday stayed on `HEURISTIC`; Model Manager reported no resident/reasoning/voice/vision model loaded and no neural response recorded. No neural prompt or generated token was observed.

Source reconciliation on current main:
- The parsed 396,704,416-byte Qwen3 0.6B working set is explicitly tested as denied at 1,860 MiB and 2,322 MiB available on a 7,397 MiB handset.
- Admission includes resident tensors, KV/context, a 512 MiB native-worker allowance and at least a 1,536 MiB Android reserve.
- The physical denial at approximately 1,995 MiB is consistent with the policy. It is not evidence of a corrupt model import or an unhandled worker crash.
- Do not bypass Nano or lower the reserve without measured evidence. The owner has reported severe device lag/freezing.
- The pinned `jpr5/llm.asm` worker reads/repackages dense matrices into resident allocations; its mmap path currently covers large tokenizer items, not dense matrices. Sparse expert paging in #324 is not a solution for this dense Qwen model.

**Follow-up:** [#501 — memory-safe dense resident inference on constrained 7–8 GiB Android devices](https://github.com/mhw77655-hue/Friday/issues/501). #421 remains open until genuine on-device neural generation, resource stability and persistence are proven.

## Resource stability and persistence

- App remained navigable during the limited UI and rejected-load test.
- No Friday crash, ANR or OOM was observed in the audit window.
- The process remained alive after governor denial.
- Normal force-stop/relaunch completed. After restart, Friday correctly reported no model loaded and HEURISTIC fallback active.
- Repeated neural generation, unload/reload, and persistence of a loaded model were not testable because no model had loaded.

## Voice — NOT PROVEN

The Presence screen entered LISTENING and returned to IDLE after STOP LISTENING. No spoken utterance was supplied to the device during this audit, no transcript appeared, and no cognition/reply/TTS turn occurred. Permissions were granted. This is an incomplete end-to-end test, not proof of a microphone implementation defect.

## Shizuku helper lifecycle — observed anomaly

The audit observed shell-owned process `ai.friday.assistant:device-capability` (PID 21959, PPID 1, RSS about 84,628 kB) surviving `am force-stop` after Friday's app processes exited.

Current source already:
- uses `.daemon(false)`,
- implements the Shizuku destroy transaction and exits its own process,
- explicitly unbinds when the app becomes idle (where no Live Control consumer remains),
- sweeps only exact same-UID/name/PPID-1 helper candidates at a fresh UserService identity check, revalidating each PID immediately before signalling.

The observed pattern matches [Shizuku issue #2603](https://github.com/RikkaApps/Shizuku/issues/2603). A fresh service must be spawned for the existing exact-process sweep to self-heal an orphan. [PR #502](https://github.com/mhw77655-hue/Friday/pull/502) adds a pre-bind peek, explicit removal of an existing tagged UserService record, verification that the record is gone, and fail-closed behaviour before starting a fresh helper. PR #502 is not yet merged or physically verified. The audit did not capture a post-relaunch service identity token, so it cannot distinguish reuse of the old service from an untracked orphan plus a new service.

## Integration completed on 2026-12-15

The following current-main PRs were merged after exact-head CI success:
- #498 forensic stack-frame parsing/deduplication: merge `af9bb8f8a16eb043a9ee068ca8a02db91cca2743`.
- #499 paired memory samples around production cognitive turns: merge `cc76f084fed4dcdc4bb28e9bc337f00e5ceeefb5`.
- #500 packaging hygiene without an APK size cap: merge `2f8d8879516f632735361e7529e861f68a29d3c4`.
- #497 experimental native POINT embeddings from an already-warm model, with single-slot serialization and forget/redaction handling: merge `6bf0a961e51109a26dc2bf060a590af0ed66f820`. This remains experimental pending physical inference and semantic-ranking acceptance.

## Overall verdict

**NOT ACCEPTED.** Version identity passed. The app stayed stable during limited non-inference checks. Real neural inference was denied by the current resource policy; neural stability/persistence were not tested; voice end-to-end was not tested with speech; and the Shizuku helper anomaly still needs the PR #502 repair plus physical re-verification.

No release publication, neural inference success, voice acceptance, or full Friday completion is claimed.
