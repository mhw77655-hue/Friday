# Resident Model Reclaim Pressure Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans. Steps use checkbox syntax for tracking.

**Goal:** Keep a safely admitted resident model loaded when only policy-adjusted admission headroom is low but raw Android memory and kernel-pressure signals show the device is healthy.

**Architecture:** Expose raw host-available RAM separately from reserve-adjusted admission headroom in `ResourceSnapshot`. Have Nano's resource snapshot report both values, and make resident reclaim use raw Android/kernel pressure signals while leaving model-admission policy unchanged.

**Tech Stack:** Kotlin, Android ActivityManager, Friday's ResourceSnapshot / NanoSymbioticController / ModelManager.

**Spec:** `.ralph/FRIDAY_DELIVERY_PLAN.md` §48.25.7 P1, §48.25.9 resident-model acceptance, and §10 evidence/status language.

## Global Constraints

- Never bypass the resource governor, Android low-memory protection, severe kernel-pressure signals, or OOM recovery.
- Preserve the distinct raw-memory and reserve-adjusted-headroom measurements.
- Never treat HEURISTIC output as neural-model generation.
- Owner-directed acceptance is on the physical phone only; do not run automated test suites or emulator jobs.
- No network dependency for human Friday's ordinary runtime.

## Review Focus

- Raw RAM is low while reserve-adjusted headroom is high or vice versa; reclaim must follow raw host pressure.
- Android reports LOW_MEMORY even when a stale Shizuku sample looks healthy; Android's live flag must still reclaim.
- Shizuku PSI is unavailable or stale; stale kernel data must not be treated as healthy evidence.
- Severe PSI or recent OOM kills must still reclaim the resident model.
- A successfully loaded resident model must remain available beyond the existing 20-second pressure-reclaim grace when only adaptive reserves make effective headroom low.

---

### Task 1: Separate raw RAM from admission headroom in resident reclamation

**Files:**
- Modify: `mobile/app/src/main/java/ai/friday/assistant/model/ResourceSnapshot.kt`
- Modify: `mobile/app/src/main/java/ai/friday/assistant/symbiosis/NanoSymbioticController.kt`
- Modify: `mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt`

**Interfaces:**
- Consumes: `ResourceSnapshot.availableMemoryMb` as reserve-adjusted admission headroom in the production Nano composition.
- Produces: `ResourceSnapshot.rawAvailableMemoryMb`, defaulting to `availableMemoryMb` for existing implementations and overridden by Nano with the unadjusted host reading.

- [x] **Step 1: Capture the phone-only RED reproduction.** On 1.0.1286, Qwen3 0.6B activation returned `loaded=true`, `requested_tier=RESIDENT`; a later status/snapshot showed all in-app tiers unloaded and `inference_active_model_count=0`. At the unload observation, Android available RAM was about 1.6 GiB, effective admission headroom was 191 MiB, Android low-memory was false, PSI pressure was 0, and recent OOM kills were 0.
- [x] **Step 2: Add `rawAvailableMemoryMb` to `ResourceSnapshot`.** Default it to `availableMemoryMb` so existing implementations remain source-compatible.
- [x] **Step 3: Override `rawAvailableMemoryMb` in Nano's resource snapshot** with `raw.availableMemoryMb`; leave `availableMemoryMb` reserve-adjusted.
- [x] **Step 4: Change `ModelManager.runCooldownSweep()`** so the resident tier is reclaimed only for actual Android low-memory state, raw host RAM below the reclaim floor, severe Shizuku pressure, or recent OOM kills. Do not use reserve-adjusted admission headroom as the raw-pressure signal. Keep on-demand cooldown behavior unchanged.
- [x] **Step 5: Build and lint the exact branch head.** PR run `48621599803` on exact head `a777022471759cba4270c35b87326907956dd668` passed debug APK compilation, ARMv8.0 AArch64 worker compilation, Android Lint and launcher-icon packaging. Automated test suites, emulator jobs and the disposable-key release build were skipped per owner direction. The production-signed release workflow runs only after merge to main.
- [ ] **Step 6: Verify on the physical phone.** Install the signed candidate; load Qwen3 0.6B into RESIDENT; wait beyond the 20-second reclaim grace; confirm resident tier and inference backend remain available; exercise a real offline response; confirm no recent OOM kills. Also confirm genuine Android LOW_MEMORY / severe PSI still causes safe reclamation when those conditions can be observed without manufacturing pressure.
- [x] **Step 7: Record evidence and synchronize the canonical and bundled delivery plans.** The root cause, repair and build evidence are recorded in both plan copies. Do not mark P1 complete until the owner observes real voice/conversation acceptance.



**Self-review:** Manual review (no subagent tool available) found no Critical or Important issue in the three-file code change. The source-compatible default preserves existing implementations; Nano's provenance wrapper delegates the new raw-memory property; admission continues to use reserve-adjusted headroom; reclaim uses raw host RAM and independent OS/kernel pressure signals. Physical-phone verification remains the decisive gate.