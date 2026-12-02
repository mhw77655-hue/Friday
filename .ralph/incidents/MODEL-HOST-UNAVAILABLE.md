# INCIDENT: Inference host unavailability must not kill Friday

## Historical context

This incident records the original launch failure from the retired on-device inference path. On launch, the old local model server was unavailable and its model-load exception escaped the engine's boot path, terminating the main and voice processes.

The old Ollama-backed and llama.cpp-backed implementations have since been removed from the application source and native build. They are not supported runtimes or fallbacks.

## Architectural lesson

An inference host is an external dependency and may be absent. Host unavailability must be represented as typed state, not an uncaught exception, and must never prevent Friday's identity, memory, local capabilities, or app shell from remaining available.

## Current Strata implementation

- StrataModelBackend verifies the configured Strata server identity before declaring a model handle available.
- An absent or unverified host produces an unavailable handle, not a false success.
- ModelManager does not cache unavailable handles, so the same manager can retry after the host returns.
- ModelManager records one failure per down-episode and closes it when a later host verification succeeds.
- The user receives an explicit Strata-unavailable message rather than a fabricated answer.
- StrataCloudProvider rejects public cleartext endpoints and sends user context only after the server identifies itself as Strata.
- Regression tests exercise host-down behaviour, recovery on the same manager, failure deduplication, and real HTTP identity/completion handling.

## Required regression contract

1. A missing host does not crash Friday or mark an unavailable model as ready.
2. Repeated retries during one outage produce one failure episode.
3. A verified Strata host restores availability without restarting Friday.
4. A non-Strata OpenAI-compatible endpoint is rejected before user context is sent.
5. No fallback to an on-device llama.cpp or Ollama runtime is permitted.
