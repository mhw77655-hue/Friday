# Friday Strata cloud-host runbook

Status: deployment design only. No paid GPU host has been provisioned and no live Strata endpoint has been verified.

## Runtime contract

Friday connects to the upstream Strata engine through its authenticated OpenAI-compatible API. The Android provider verifies `GET /v1/status` identifies `service: "strata"`, then sends requests to `POST /v1/chat/completions`. It uses `GET /v1/models` to identify the configured model. Configure Friday with the HTTPS base URL ending in `/v1`, the exact model ID, and the Strata API key.

Use the upstream Strata engine, not a llama.cpp or Ollama fallback. The upstream Dockerfile describes its image as the Terminal plus a signed C++ engine package and explicitly does not bundle llama.cpp. The desktop host's optional supervised llama.cpp fallback is not part of this deployment.

## Version and installation source

The [upstream repository](https://github.com/Niko1221/Strata) published [Strata v0.2.24](https://github.com/Niko1221/Strata/releases/tag/v0.2.24) on 2026-12-02; its Linux x86_64 control and CUDA 13 engine packages are included in that release. The API contract is implemented in [the upstream serving worker](https://github.com/Niko1221/Strata/blob/main/terminal/serve/server.py). The v0.2.24 `install.sh` asset has SHA-256:

```text
d67f9fb21904dad2f19909452e67b79ba7f0fc93454b9447c3a02b91fc0002e4
```

On an x86_64 Linux GPU host with an NVIDIA driver compatible with the CUDA 13 engine (upstream's current Docker guide specifies driver 580+ for RTX-class cards), fetch the installer from the pinned release and verify it before running:

```bash
curl -fL --retry 3 \
  https://github.com/Niko1221/Strata/releases/download/v0.2.24/install.sh \
  -o install.sh

echo 'd67f9fb21904dad2f19909452e67b79ba7f0fc93454b9447c3a02b91fc0002e4  install.sh' \
  | sha256sum -c -

sh install.sh
```

The installer selects the matching signed engine package. Do not substitute an unverified image tag: upstream's Docker-image workflow is manually dispatched, and the current Docker guide's examples still reference 0.2.20 even though the current application/engine release is 0.2.24. If a 0.2.24 CUDA 13 image is later published, pin and verify its digest before using it.

## Host requirements and placement

- Linux x86_64 with an NVIDIA GPU supported by the upstream CUDA 13 engine and a compatible driver.
- Persistent NVMe storage for model files, Strata's prepared pack, runtime state and logs. Keep the model/data directory on the persistent volume, not an ephemeral container layer.
- Sufficient system RAM for the selected expert-residency mode and enough free VRAM for the model, KV cache and runtime headroom. Choose the model only after inspecting the actual GPU/RAM/storage allocation.
- Keep Friday's identity, memory, emotional/cognitive state, authorization and action policy in Friday's core. Strata is a replaceable inference resource, not Friday's identity or continuity store.

The first model candidate is Qwen3.8-Flash-Next `IQ3_S`: upstream lists 54.8 GB combined RAM+VRAM for the model, about 50 GB of experts in the RAM-resident shard, and a 29 GB lookup table on SSD; its model table rates this as the best-quality original pack. Upstream says 64 GB system RAM fits it with little else open. A 96 GB RTX Pro 6000-class GPU with 188 GB system RAM gives substantial headroom for the model, KV cache and other services. Start with `IQ3_S`; compare `IQ3_XXS` only if real measurements show that latency or memory headroom needs improvement. Reserve roughly 150 GB of persistent NVMe as an initial planning allowance for model files, the SSD lookup table, prepared pack, logs and an upgrade margin; confirm actual downloaded sizes before choosing the final volume.

An 80 GB A100/H100-class GPU is another viable test target. Final selection must be based on Strata's model fit report and measured throughput/latency on the provisioned instance, not the GPU name alone.

## Launch and network security

Generate a high-entropy API key and keep it in a root-readable environment file (mode 0600), not in shell history, source control or a process command line. Launch the installed Strata CLI in non-interactive LAN mode using the key through an environment-variable reference. The upstream container entrypoint demonstrates the supported launch contract:

```bash
strata launch --no-tui --access lan --port 8080 \
  --data-dir /srv/strata-data \
  --family qwen --model <model-id> \
  --api-key-env STRATA_LAUNCH_KEY
```

Set `STRATA_LAUNCH_KEY` in the service environment. Select the family/model from the current Strata catalog after checking the instance's actual memory. Persist `/srv/strata-data` across restarts.

Do not expose the raw Strata port to the public internet. Bind it to loopback where possible, or firewall port 8080 from external ingress, and place a TLS reverse proxy in front of it. Expose only HTTPS on port 443; permit SSH only from the operator's trusted address. Friday rejects non-HTTPS public endpoints and sends the API key as a Bearer token.

## Acceptance checks

1. The service starts with the intended Strata C++ engine and reports a healthy loaded model.
2. Authenticated `GET https://HOST/v1/status` returns JSON with `service == "strata"`.
3. Authenticated `GET https://HOST/v1/models` returns the expected model ID.
4. Authenticated `POST https://HOST/v1/chat/completions` completes a real prompt; a health/status response alone is not proof of inference.
5. Record GPU model/VRAM, RAM, NVMe size, Strata version/engine version, model pack, context, KV format, cold-start time, prompt throughput, decode throughput, latency and failure/restart behavior.
6. Configure Friday's Strata settings with `https://HOST/v1`, the exact model ID and the API key; verify the Android client passes identity validation and a real generation request.
7. Restart the host and verify the model data, API key, settings and service recover without losing Friday's identity or conversation continuity.

Until all seven checks pass, the host is not considered operational. A configured endpoint, a running process, or a successful `/v1/status` request alone is insufficient.
