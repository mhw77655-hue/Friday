# Main Friday GGUF inference migration — b12971

Date: 2026-12-23
Target: `mobile/`, existing isolated `:inference` process.

## Source inspection and important correction

The supplied PR #565 is useful proof-of-concept evidence, but its checked-in source is not the exact implementation requested here:

- Its `CMakeLists.txt` pins **b6000**, not b12971.
- Its `friday.cpp` frees the current global model before attempting to load the replacement. That violates the required keep-old-until-new-loads invariant.
- Its prompt builder hardcodes ChatML/Qwen-style tokens and a `<think>` block; it does not read/apply each GGUF's own embedded chat template.
- Its JNI loader returns only a boolean, so it hides the real llama.cpp load error.
- The JNI model pointer is a process-global raw pointer without a model-lifetime lock; concurrent load/generate/unload would be unsafe.
- It has no context-window adaptation tied to the production model lifecycle, and its simple generation loop does not provide the main app's streaming/structured failure contract.
- The supplied test app is a separate application ID and does not prove the production `:inference` process is wired.

Therefore PR #565 proves that llama.cpp can generate on the owner's RMX3472 for the Qwen3-0.6B test case, but it does not prove that its current source can be copied into production unchanged or that Qwen3.5-2B works with the requested b12971 pin.

## b12971 API facts verified from the pinned header

The b12971 `include/llama.h` defines:
- `llama_model_params.load_mode` with `LLAMA_LOAD_MODE_MMAP` (the old `use_mmap` boolean is not the correct b12971 parameter).
- `llama_model_load_from_file(path, params)`.
- `llama_model_chat_template(model, nullptr)` for the model's default embedded template.
- `llama_chat_apply_template(template, messages, count, add_ass, buffer, size)`.
- `llama_tokenize(vocab, text, text_len, tokens, max_tokens, add_special, parse_special)`.
- `llama_init_from_model(model, context_params)`.

The JNI implementation must compile against this exact tag and not copy API calls from b6000 or current master.

## Production migration requirements

1. Build llama.cpp from exact tag `b12971` as a native dependency of the existing app, with only required CPU/Android targets enabled. Do not download models or call a network inference service.
2. Load GGUF weights with `load_mode = LLAMA_LOAD_MODE_MMAP`. Do not convert Q4_K_M weights to Q8_0 or allocate a duplicate resident matrix arena.
3. Keep the existing app-private verified model vault, imported model registry, SHA-256 integrity checks and `:inference` process isolation.
4. Stage a candidate model handle independently. Publish/swap it only after model and context initialization succeed. On failure, preserve the old active handle and report the native error code/message plus selected model identity.
5. Use the GGUF's embedded chat template via b12971's `llama_model_chat_template` and `llama_chat_apply_template`. If missing or unsupported, report that explicitly; never silently apply a Qwen template to a different architecture.
6. Maintain one long-lived context per active handle (or an explicitly bounded context pool), with cancellation, bounded context/output tokens, thread limits and streaming events. Do not create and destroy the context for every turn.
7. Preserve existing backend contracts and truthful model identity in every generated reply/trace. No HEURISTIC reply may be labelled as model output.
8. Keep inference inside `:inference`; do not change voice, microphone, VAD, ASR or TTS paths.
9. Preserve Android low-memory/LMK and severe kernel-pressure checks. Count all mapped tensor bytes, auxiliary memory and context scratch; retain the full Android headroom reserve (including the 1,536 MiB minimum and device-scaled/threshold reserves) and the 512 MiB native-runtime allowance until physical measurements justify a change. Do not charge a second Q8 conversion arena when llama.cpp maps original GGUF tensors. Do not remove unrelated voice or host-observation protections.
10. Retire the old `llm.asm` runtime only after the llama.cpp backend is wired, passes backend contract tests and real-device acceptance. Do not remove the working fallback before a new model is loaded successfully.

## Algorithms worth adopting (and what not to import)

Adopt where they are relevant and measurable:
- OS demand paging via mmap; let Android page in model tensors instead of copying every matrix into an eager heap arena.
- Incremental chat-template rendering from the model metadata, so conversation serialization is model-specific.
- Token-by-token decode with bounded KV/context state and cancellation.
- Adaptive context selection based on actual Android memory pressure and NAE's workload plan, while retaining conservative OS headroom until real-device measurements justify reducing it.
- Transactional model replacement: candidate-load → validate → atomic activation → retire previous model.
- Explicit error provenance: file/metadata/architecture/template/context/decode failures remain distinct.
- Performance counters (load latency, prompt tokens/s, decode tokens/s, peak PSS, page faults where available) to tune thread count/context rather than guess.
- Regression tests with real GGUF fixtures where licensing/storage permit, plus deterministic mock-backend contract tests.

Do not add speculative algorithms merely because they sound advanced:
- No Q8 conversion, quantization rewrite, speculative decoding, multi-agent inference, MoE routing or custom memory manager until a compatible model/runtime path and measured bottleneck justify it.
- No blanket "use every algorithm" approach. Each addition must improve answer quality, load success, latency, memory, battery or reliability on the actual phone without breaking another invariant.

## Current implementation in this PR

This candidate adds the b12971 native build/JNI foundation and a dedicated mmap admission contract. The admission uses the full GGUF file size as a conservative upper bound for mapped tensor pages, adds auxiliary memory and context scratch, and retains the 512 MiB native-runtime allowance plus the existing Android reserve. It deliberately does not treat the old worker's convertedWeightBytes (a Q8 copy estimate) as mmap residency or charge a second Q8 conversion arena. An incomplete working-set profile fails closed. This conservative gate may still deny a model load on a phone without sufficient measured headroom. The new JNI runtime is **not yet wired into the production backend**; the old backend remains active until streaming, embeddings, transactional lifecycle and integration tests are complete. A policy method or compiled library that the app does not construct must never be described as fixing model loading.

## Production wiring audit

The current production composition is in `InferenceService.onCreate`: it constructs `NanoAwareAarch64AsmBackend`, which constructs `Aarch64AsmModelBackend` around the selected AArch64 worker. The new `LlamaCppNative` class is not referenced by that production construction path. The b12971 shared library can therefore be present in the APK without serving a production inference request.

The current JNI surface exposes load, complete-string generate and unload. It does not yet expose true token streaming/cancellation or POINT embeddings, and its generation call does not yet preserve the complete typed message/sampler contract of the existing backend. These are blockers to replacing the production backend.

There is also a separate `InAppLlamaModelBackend` / `LocalInferenceEngine` path that calls `System.loadLibrary("friday_llama_jni")`. The repository tree and current CMake target list do not contain a packaged or built `friday_llama_jni` library. Do not select that path as a shortcut or call it working without proving the library is present and the path is constructed by the production composition.

## Acceptance gates still required

- b12971 native build succeeds for arm64-v8a and x86_64 CI emulator.
- JVM tests prove mmap admission counts mapped tensor and auxiliary bytes, retains the Android reserve and native-runtime allowance, rejects insufficient headroom, fails closed on incomplete profiles, and rejects Android LOW_MEMORY/severe pressure.
- Backend tests prove failed candidate load preserves old model; successful candidate swaps identity; old handle unloads only after activation.
- Model metadata tests prove Qwen3 and Qwen3.5 use their own embedded templates.
- Native errors reach UI/diagnostics with model ID and underlying llama.cpp error.
- CI debug APK builds.
- Physical RMX3472: Qwen3-0.6B produces model-attributed replies (not HEURISTIC), earlier-turn recall works after app interaction/restart as specified, and Qwen3.5-2B loads and replies.
- Voice path unchanged and verified by existing tests.
- No signing, data vault, or app identity changes.

Until the production backend and physical acceptance gates pass, this PR is an incomplete migration foundation, not a delivered fix.
