# External repositories, services and dependency boundary

## Confirmed reachable / connected

| Name | Role | Observed status | Constraint / decision |
|---|---|---|---|
| `mhw77655-hue/Friday` | Main Android product, scripts, CI and release | Public GitHub repo; 523 branches, 467 PRs, 89 releases. | Canonical product line is main; audit ledger lives on its dedicated audit branch. |
| `jpr5/llm.asm` | Selected CPU-only AArch64 inference worker | Public MIT repo, pinned commit `2c81c44dcd4ad2577bd79664e56a875bb5fe3c27`; actual `gg_q8_rows` source inspected. | Current selected worker; keep raw GGUF mapping disabled until layout equivalence is proven. |
| `Niko1221/Strata` | Large-model/sparse execution reference | Public MIT repo; Windows/Linux/macOS product. | Not an Android library; README requires GPU/large-memory hardware. Reference only, not a phone runtime. |
| `Edge0-AI/Edge0` | Alternative device-native sparse model research | Public Apache-2.0 repo; advertises Android and 35B phone configuration. | The 35B example discussed in issue #324 targets a 16 GB-class flagship and large storage; not suitable evidence for RMX3472 (7.4 GB). Do not displace the owner-approved Qwen3-0.6B first-response path. |
| `cheaper-inference/OmniRoute` | Embedded local gateway for optional external providers | Public MIT repo; Friday prepares a pinned v3.8.55 Android runtime. Upstream current default branch is v3.8.56. | Local gateway is packaged, but provider calls still leave the device. No provider configured on phone; do not use external inference under the current constraint. |
| AntiGem Android app / package `ai.antigem` | Local loopback diagnostics and explicit task handoff | Friday source has pairing UI, encrypted credential store and client at 127.0.0.1:1236. | Device pairing and report-to-Builder round-trip not verified. No AntiGem source was copied; upstream is GPL-3.0 per canonical plan. |
| Railway project “Friday Live Inspection” | Remote Live Control v2 service | One `friday-live-control-v2` service online; one mounted 500 MB state volume; `friday-omniroute-data` 500 MB volume unattached. | Existing vendor-hosted control-plane dependency; migrate only after an authenticated GitHub/local replacement is tested. Billing tier not exposed by connector. |
| Supabase project `friday-auth` | Auth for remote control service | ACTIVE_HEALTHY; one migration; no public/private tables and no Edge Functions. | Existing vendor account/API dependency. Do not use for brain/memory or new product features under current constraint. |
| GitHub Actions | CI, QEMU, Android build and signed candidate | Public-repo standard runners free/unlimited; standard Linux 4 vCPU, 16 GB RAM, 14 GB SSD; each job gets a fresh VM. | Useful for deterministic build/test, not persistent Builder. Larger GPU runners are billed. (GitHub Actions documentation: standard public-repository runners are free/unlimited; 4 vCPU, 16 GB RAM, 14 GB SSD; each job gets a fresh VM; larger GPU runners are billed.) |

## Other external code paths

- Google ML Kit face detection is a direct Gradle dependency used by `CameraPresenceController`; it is a vendor SDK, not an open-source local dependency.
- Jev/TypeSafe decision client is an optional credential-gated HTTPS path constructed in `FridayEngine`; it is not the brain and is not open-source/on-device.
- Offline model download catalog still contains Hugging Face URLs. Canonical plan §48.25.43 says move the selected model asset to a provenance-verified GitHub-hosted asset or bundled APK asset under the owner's current network boundary.
- `BuildConfig.HF_TOKEN` is generated from local properties. If populated, it is compiled into the APK and is extractable; no value was inspected. Remove the field if unused rather than embedding a token.
- Cloud provider adapters and OmniRoute are source/package capabilities; the current phone reports no configured cloud reasoning provider and no active provider runtime connections.
- Friday's repository has no LICENSE file and GitHub reports no license metadata. Full transitive dependency license/SBOM audit remains uncompleted.

## Explicitly not examined / inaccessible

- Private repositories or Spaces not named in the tracked source or available GitHub connection.
- Raw contents of generic ZIP archives and private owner conversation archives; only names, sizes, upload commits and issue #76 history were reviewed.
- Railway/Supabase billing plan and account-level usage; connector did not expose it.
- AntiGem installed-package/pairing state on the physical phone; not returned by the privacy-bounded snapshot.
- Complete transitive npm/Gradle dependency graph and license report; dependency-structure capture was skipped in the latest main build.
- Full Git history object reachability, LFS and submodule audit.
