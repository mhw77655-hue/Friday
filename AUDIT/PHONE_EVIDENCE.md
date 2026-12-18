# Physical phone evidence — 2026-12-18

Read-only, privacy-minimised evidence. No private conversation or raw memory contents were queried.

## Device and app
- realme RMX3472; Android 14 / API 34; arm64-v8a; 7,397 MiB total RAM.
- Installed Friday 1.0.1516 / versionCode 2516 / package `ai.friday.assistant`.
- Installed source revision: `8d4d127ff443ea2ead08c17008d1226f9a953bfb`.
- Current main: `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`, five commits ahead. The compare shows only `.ralph/FRIDAY_DELIVERY_PLAN.md`, `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md`, the bundled plan asset, and release workflow changes; no Android production source file differs. Canonical and bundled plan files on main are byte-identical.
- App-process PSS 39 MiB; no worker-specific RssAnon/RssFile/PSS/VmHWM reading in the snapshot.
- Latest snapshot: available memory about 2,078 MiB; battery 68%, not charging; CPU aggregate busy about 71%; thermal level 2; OOM kills 0; PSI unavailable.

## Model/inference
- Model runtime service READY is not proof of neural weights or a generated token.
- `models.status`: active provider HEURISTIC (deterministic fallback), reasoning tier not loaded, zero active generations.
- Generic `resident_loaded=true` describes an available backend handle; active model is still heuristic. The Qwen3-0.6B GGUF file (396,704,416 bytes) is present and catalog-hash verified, but resident weights are not loaded.
- Qwen3-0.6B preflight: 2,507 MiB required vs 1,675 MiB host, 832 MiB deficit. System available at that sample 1,847 MiB; reserve 1,536 + worker allowance 512 = 2,048 MiB, already 201 MiB above that sample before model weights.
- Qwen3.5-2B preflight: 3,526 MiB required vs 1,832 MiB host, 1,694 MiB deficit. Imported models are size-matched at status time, not checksum-verified at status time.
- Installed GGUF count 3; catalog GGUF count 1. Model import state IDLE. No real neural generation or semantic embedding.
- `inference_active_point_embedding_count=0`; lexical retrieval remains the fallback.
- Latest diagnostic failure: one recoverable ModelManager dependency failure classified as `offline-model-artifact`; no root cause inferred.

## Voice
- 26 voice session starts; 8 empty recognition results; 5 final transcripts; 4 accepted turns; 4 replies delivered; 7 TTS completions; 13 STT failures; 28 cancellations.
- Silero VAD FAILED; English Moonshine asset present; Arabic Moonshine asset absent; Kokoro asset absent. Default VoiceOutputPath uses Android System TTS.
- Latest model-status locale support reports CHECK_ERROR for en-US/ar-EG while snapshot reports CHECK_PENDING; no reliable locale acceptance.
- One historical `:voice` native process-exit record. No audio or transcript content was accessed.

## Processes, diagnostics and Shizuku
- 10 crash-journal records; 5 native process-exit records: four `:omniroute`, one `:voice`, classified NATIVE_CRASH. This does not prove five unique user-visible crashes or establish causes.
- Recent OOM kill count 0. No PSI.
- Shizuku READY; helper process count 1; stale Shizuku candidates 0 in the latest snapshot. This is connection/readiness evidence, not proof of broad package-management actions.
- Accessibility/UI action and second-screen physical acceptance are not verified by this snapshot.

## Builder and objective ledger
- Builder BLOCKED: no eligible no-additional-payment cloud resources; local execution disabled; local source synthesis disabled; worker inactive. GitHub credential is configured, but it is not a Builder execution resource.
- 7 objectives, 9 milestones, 67 tasks. A–E UNASSESSED; F/G REASSESSMENT_REQUIRED; milestones 0–8 require reassessment and have zero evidence references. Several tasks STALE_PLAN_CHANGED; six parent tasks queued; no eligible children after six decomposition retries.
- System graph: 50 nodes, 87 edges; every node is DECLARED_IN_SYSTEM_GRAPH and NOT_MEASURED at runtime.
- Raw private memory, conversation contents and full raw crash logs were not queried.
