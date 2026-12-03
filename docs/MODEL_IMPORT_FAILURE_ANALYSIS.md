# Friday model import: failure analysis and recovery

**Investigation date:** 2026-12-03  
**Scope:** Android local GGUF selection, private-vault copy, integrity verification, model registration and runtime wake.

## Confirmed repository defects

### 1. Failure state still rendered as an active spinner

The Compose UI computed import activity as:

```kotlin
val active = importState.modelId == asset.id && !importState.complete
```

The storage layer writes an error state with the same model ID and `complete = false`. The UI therefore continued rendering the circular spinner after the import had already failed. This is a confirmed UI state-machine defect and directly explains an apparently endless spinner when an import exception occurs.

### 2. Progress represented the minimum accepted size, not the selected file

The catalog's Qwen3.5 2B threshold is 1.1 GiB, while the pinned GGUF is reported by its publisher as 1.27 GB. The old copy loop used the threshold as the progress denominator. The bar could reach 100% before EOF, hash verification and atomic installation.

### 3. Integrity verification was silent and non-cancellable

The old SHA-256 loop read the complete file in 1 MiB chunks but did not update the state flow and did not check coroutine cancellation. A large integrity scan could appear frozen even though it was doing work. The UI could not distinguish copying from verifying.

### 4. Every later model wake re-hashed the complete file

The old `isVerifiedInstalled` implementation re-read the entire model on every wake despite a private verification marker being created only after the import-time digest check and atomic promotion. This imposed unnecessary gigabyte-scale I/O on model startup. The verification marker is now treated as the durable result of the import transaction; the quick installed check still checks the pinned digest marker, minimum size and GGUF magic.

### 5. Resident bootstrap was scheduled for both catalog assets

The UI enqueued `ResidentModelBootstrapWorker` after importing either asset. That worker intentionally only considers the Qwen3 0.6B resident model. The Qwen3.5 2B model is an on-demand reasoning tier and is selected by the Nano-aware backend when cognition requests `OrganRole.REASONING`. Import completion and runtime load are separate states.

## Implemented recovery in this branch

- Explicit `IDLE/COPYING/VERIFYING/PROMOTING/COMPLETE/FAILED/CANCELLED` state.
- Provider-reported file size via `OpenableColumns.SIZE` where available.
- Separate copy and SHA-256 progress, with bytes shown when the provider cannot report a total.
- Cancellation checks during both copy and hash loops.
- Storage headroom checks during large copies.
- Exact-size validation when the provider reports a size.
- GGUF magic and pinned SHA-256 checks before promotion.
- Previous installed file is not replaced until the new partial file has passed validation.
- Failed and cancelled imports leave a terminal state, remove the partial copy and show the reason.
- UI activity is based on active phases, not merely `!complete`; failed imports no longer spin forever.
- Cancel action is exposed during active import.
- The resident bootstrap is queued only for the resident asset. Importing the reasoning asset no longer schedules a worker that cannot load it.
- Runtime readiness is reported separately from import completion.

## Exact model provenance checked

The pinned Qwen3.5 2B Q4_K_M file is listed as 1.27 GB at the pinned revision and its SHA-256 matches the app catalog:

`be3ccca13a9d1bc8b67165ea80bd103cd6151a37ad131183cc7ca388f78d9517`

Publisher record: https://huggingface.co/HauhauCS/Qwen3.5-2B-Uncensored-HauhauCS-Aggressive/blob/cafbddcb9940f38618e2b2ba84149584949379f9/Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf

The source record does not prove that the file currently on the user's phone is complete or correct. Local SHA-256 validation remains mandatory.

## What remains unproven

- The user's exact import attempt has not been inspected through a live device trace in this investigation. The code defects are confirmed; the precise stage of that particular attempt is not yet known.
- The patched branch has not yet passed CI or a physical-device import test.
- A successful import is not proof that the native inference worker can load the GGUF.
- A successful worker load is not proof of natural multi-turn conversation, offline operation or recovery after process death.
- The current worker lineage's Android process execution still needs physical ARM64 validation.

## Required physical-device diagnostic record

Record phase transitions with monotonic timestamps, bytes copied/hashed, declared file size, free storage, cancellation/error code, target and partial-file lengths, digest result, promotion result, bootstrap state, native worker READY/error, first-token latency and process exit reason. Do not record prompt content or private model/user data in the diagnostic event.
