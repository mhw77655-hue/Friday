# Friday Native Expert Fabric

Friday's own demand-paged storage and expert-cache subsystem. It is not a wrapper around Strata, Ollama or llama.cpp.

The engine keeps the full expert pool on NVMe, uses file-backed mmap so the OS faults in pages on demand, copies selected expert payloads into a bounded host cache, pins shared experts, evicts by recency/frequency/predicted reuse/reload cost, and asynchronously prefetches predicted next-layer experts.

A RoutePredictor learns adjacent-layer co-occurrence from observed router outputs. Its predictions are prefetch hints only. The model's trained router remains authoritative; load_routed_experts loads exactly the IDs supplied by the model.

The current deliverable is a verified host-side paging/cache engine. A CUDA transfer adapter, model-specific tensor decoder, optimized llm.asm kernels and complete transformer execution loop are separate integration stages. Do not describe this component alone as a complete inference runtime.

Manifest format: friday-expert-manifest-v1. Each expert entry declares layer, expert, relative path, byte size, optional file offset, optional SHA-256 and optional shared=true pinning. Absolute paths and parent traversal are rejected.

Run tests: python3 -m unittest tools/friday-builder/test_friday_expert_fabric.py -v

## Host data plane

A small standard-library HTTP service exposes the fabric on loopback:

- GET /v1/status identifies the service and explicitly reports that this component is not itself a chat inference server.
- GET /v1/experts/{layer}/{expert} returns the selected expert bytes.
- POST /v1/prefetch accepts a list of expert keys for asynchronous warming.
- GET /v1/metrics returns cache and I/O counters.

Run with PYTHONPATH=runtime and FRIDAY_MODEL_ROOT, FRIDAY_EXPERT_MANIFEST and
FRIDAY_FABRIC_TOKEN set, then execute python3 -m friday_fabric.server.
It binds to 127.0.0.1:8096 by default. Non-loopback binding requires the explicit
FRIDAY_FABRIC_ALLOW_REMOTE=1 switch and a TLS reverse proxy. The status endpoint
is intentionally non-sensitive; data and metrics endpoints require bearer auth.

## Native quantized compute kernels

The companion runtime/native module adds row-major Q8 signed-weight GEMV and
2-bit ternary GEMV primitives. The ternary encoding maps 00 to -1, 01 to 0,
10 to +1 and rejects 11. Both have scalar reference implementations and
runtime-dispatched AVX2/FMA implementations when the host CPU supports them.
These are low-level execution primitives, not a complete transformer or a
claim that a specific model format is already supported.

Build and run the native tests with CMake from runtime/native, or let the
Friday builder Python harness compile and execute the same C++ tests.

The expert manifest may also declare encoding, rows, columns and per-row scales.
The native MoE layer loader builds its compute metadata directly from those
manifest fields, fetches exactly the routed experts from the fabric, executes
Q8 or ternary2 GEMV kernels, and combines outputs using the model router's
supplied gate weights.

## Optional CUDA execution adapter

When a CUDA compiler is present, CMake also builds friday_cuda_transfer. It
provides device discovery, free/total VRAM measurements, pinned host buffers,
device buffers, asynchronous transfer streams, and Q8/ternary2 GPU GEMV kernels.
The Python CudaKernels adapter implements the same GEMV interface as
NativeKernels and can be supplied to FridayMoeLayer.

This path is optional and has not been validated on a real GPU in this change.
The Python adapter currently uses a conservative upload/execute/download
baseline for each expert call; overlapped multi-layer transfers remain required for production throughput.

## Reference transformer decoder core

`transformer.py` adds a correctness-oriented, single-token decoder path with:

- RMSNorm and configurable RoPE
- grouped-query attention (GQA)
- per-layer bounded sliding-window KV caches
- quantized Q8/ternary2 projection dispatch through the native or CUDA GEMV interface
- SwiGLU feed-forward projection composition
- a model-router-preserving adapter for the existing sparse MoE layer
- stacked decoder blocks with independent KV state per layer

This is the execution-order and numerical reference used to validate optimized
kernels. It is not yet a complete model-serving system: checkpoint/weight
manifest loading into named transformer projections, tokenizer and embedding
tables, output logits/sampling, batching, continuous decode scheduling and
real-model end-to-end tests are still required. The Python attention path is a
reference implementation, not the production performance target.

### Persistent CUDA expert residency

The CUDA adapter now retains frequently used expert weight and scale tensors in
a bounded device-memory LRU cache. The default cache budget is 65% of currently
available VRAM, refreshed before each expert admission (capped at 90% by
validation); callers may set an explicit byte ceiling. Refreshing adds Friday's
own resident expert bytes back to the driver's free-memory reading before
computing the budget, so the cache does not shrink itself recursively. External
GPU pressure reduces the budget and evicts least-recently-used experts; when
pressure clears, the budget can grow again. Cache keys include encoding, tensor
dimensions, weight bytes and scale bytes. Activations use pinned host staging
and a reusable non-blocking CUDA stream. Temporary input/output allocations are
released after each synchronized call; expert tensors remain resident until
LRU eviction or explicit adapter shutdown.

This reduces repeated expert uploads, but it is not yet a fully overlapped
multi-layer pipeline: each GEMV currently synchronizes before returning, and
the activation/output staging allocations are per call. GPU cache behavior is
covered by fake-CUDA unit tests. Real-device correctness, bandwidth and latency
still require testing on an actual supported NVIDIA GPU.

### Prefetch metric semantics

A prefetch is counted as useful only after its asynchronous read succeeds,
the expert enters the bounded host cache, and a later demand consumes that
prefetched entry. Failed reads/checksum validation, oversized payloads and
demand-started in-flight reads do not inflate the useful-prefetch numerator.
