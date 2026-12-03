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

## Runtime compatibility discovered during the same investigation

The pinned `jpr5/llm.asm` AArch64 revision does document direct stock-GGUF loading for both `qwen3` and `qwen35`, including Qwen3.5-2B Q4_K_M. Its model documentation describes a Qwen3.5-specific hybrid Gated DeltaNet/full-attention path and the GGUF Q4_K/Q5_K/Q6_K tensor handling. This is stronger evidence than merely seeing "Qwen3.5" in the Kotlin catalog.

There is still one exact-file compatibility question: that runtime revision documents a known Qwen3.5 chat-template fingerprint for an Unsloth Qwen3.5-2B GGUF. The imported HauhauCS file is a Qwen3.5-2B derivative and the publisher recommends llama.cpp, but its chat-template fingerprint has not yet been checked against the pinned worker. A physical load test must confirm the exact derivative is accepted; if it is rejected, capture the worker's classified error and either add a verified template fingerprint/adapter or select a compatible pinned GGUF. Do not bypass the template check.

The HauhauCS model card lists a separate 668 MB `mmproj` vision encoder. Friday's current catalog imports only the main text GGUF and the selected worker integration has no proven projector path. Therefore, successful text-model import/load must not be described as working vision or video support.

The selected AArch64 port's own model matrix and Qwen3.5 GGUF notes are in [jpr5/llm.asm at the pinned revision](https://github.com/jpr5/llm.asm/blob/2c81c44dcd4ad2577bd79664e56a875bb5fe3c27/docs/MODELS.md). The exact derivative file and publisher metadata are documented [here](https://huggingface.co/HauhauCS/Qwen3.5-2B-Uncensored-HauhauCS-Aggressive/blob/cafbddcb9940f38618e2b2ba84149584949379f9/Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf).

The remote inspection projection also previously read `installed_gguf_count` from the boot-time host-capacity report, which could be stale after a later import. The current branch changes this count to scan Friday's private model-vault verification markers at snapshot time. The inspection count is now live with respect to installed models, while import phase/progress itself remains a local UI state and is not exported.
