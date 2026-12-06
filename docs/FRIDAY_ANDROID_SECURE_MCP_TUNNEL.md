# Retired: Android-hosted OpenAI Secure MCP Tunnel

Status: retired and removed from the active Android application build.

Friday's sole remote engineering transport is the dedicated Live Control Android client. The phone initiates one authenticated outbound WebSocket to the `/device` endpoint of the Live Control v2 service. The device proves possession of its existing Android Keystore identity; owner connection consent and the separate engineering-control grant are enforced locally.

The embedded OpenAI tunnel client, its Go/JNI bridge, Android credential/association/task/snapshot components, and the dedicated feasibility workflow have been removed from the replacement branch. The Android build and release workflows no longer build or package that bridge.

## Remaining acceptance gates

- Merge the complete replacement after its exact-head CI checks pass.
- Produce a production-signed APK with the existing pinned signing certificate and source-freshness checks.
- Install the update through Friday's existing update channel.
- Verify the enrolled physical handset reports `connected=true`.
- Retrieve its current capability manifest and successfully execute a read-only `runtime.status` command through this ChatGPT connection.
- Only after those checks pass, decommission the unused Railway `friday-openai-tunnel` service.

A successful debug build, JVM suite, or emulator test is not physical-device acceptance. Until the handset returns a real command result, this replacement must be described as implemented and CI-verified, not operationally connected.
