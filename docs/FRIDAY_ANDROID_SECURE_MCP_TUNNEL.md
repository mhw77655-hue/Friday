# Friday Android-hosted OpenAI Secure MCP Tunnel feasibility

Status: feasibility spike in PR; not a production transport and not physically accepted.

## Why this exists

The current Friday MCP service is hosted on Railway and uses Supabase-backed owner authentication. It is useful as a working transport, but it does not satisfy the long-term goal of making the Friday Android app itself host the MCP server and removing the third-party Railway/Supabase broker.

OpenAI Secure MCP Tunnel provides a first-party alternative: an MCP server can remain private while a tunnel client inside the same trust boundary opens an outbound HTTPS connection to OpenAI. ChatGPT connects to the OpenAI-hosted tunnel endpoint. This removes public inbound phone networking and third-party Railway/Supabase from the runtime path.

This is not literally zero-intermediary transport: OpenAI's tunnel control plane remains the network rendezvous. A cloud ChatGPT instance cannot call an Android process behind carrier NAT without some reachable endpoint or rendezvous. This path uses OpenAI's own transport rather than a third-party relay.

## Official contracts reviewed

- OpenAI Secure MCP Tunnel guide: https://developers.openai.com/api/docs/guides/secure-mcp-tunnels
- ChatGPT custom MCP server guide: https://developers.openai.com/api/docs/guides/custom-mcp-server
- OpenAI tunnel-client source: https://github.com/openai/tunnel-client
- Android/Termux DNS issue #92: https://github.com/openai/tunnel-client/issues/92

The official guide says `tunnel-client` runs inside the network that can reach the private MCP server and maintains an outbound HTTPS connection to OpenAI. ChatGPT custom MCP setup supports selecting **Connection: Tunnel**. The tunnel client requires a Platform runtime API key and a tunnel ID.

## Android support caveat

The official tunnel-client documentation does not establish Android as a supported deployment target. Upstream issue #92 documents DNS failure for a CGO-disabled Linux/ARM64 runtime in Android 16/Termux because the stock resolver tries `[::1]:53` while Termux's resolver configuration lives under `$PREFIX/etc`; upstream's response added diagnostics but explicitly did not establish Android support.

This spike therefore tests a different build: a CGO-enabled Android/arm64 shared library linked with the Android NDK/Bionic resolver. Successful cross-compilation is only a build feasibility result, not proof that Android runtime DNS, TLS, process lifecycle, background execution or tunnel polling work.

## Prototype architecture

- The Android app will own the MCP server and all Friday task/capability policy.
- The OpenAI Go SDK uses an in-memory MCP transport pair; no public phone port or local HTTP server is required by the tunnel SDK.
- The prototype exports JNI-callable start/status/stop functions from `libfridaytunnel.so`, with a C JNI shim and a kept Kotlin `TunnelNative` class. The build verifies the exact exported JNI symbols.
- The current proof tool is only `friday_bridge_health`. It reports the exact packaged source revision. It does not yet expose private Friday data or task mutation.
- The next integration step is a bounded local JNI/loopback bridge from Go tool handlers to Friday's Kotlin task inbox, capability manifest and read-only diagnostics.
- Start/stop must be owned by Friday's existing lifecycle-supervised foreground service; no unbounded background process is acceptable.
- The Platform API key must be entered once through a secure owner flow and held in Android Keystore-backed storage. It must never be embedded in the APK, Git, logs or process arguments.

## First build evidence

The first CGO-enabled Android/arm64 c-shared build passed in workflow run #46255059310 using NDK r27d (27.3.13750724), Go 1.27.4 and Android API 26. The artifact was a 22.3 MB stripped AArch64 ELF shared object and declared only Android system dependencies (`liblog.so`, `libdl.so`, `libc.so`). The ZIP artifact was 7.9 MB. This proves cross-compilation and symbol export, not that Android can load the library or that DNS/TLS/tunnel polling works at runtime. The current branch adds an explicit JNI C shim and Kotlin wrapper; its exact-head rebuild is still required.

## Exact-head build evidence

The exact-head workflow #46256432491 passed host Go unit tests, CGO-enabled Android/arm64 and Android/amd64 (x86_64) c-shared cross-builds, and checks for all four exported JNI entry points. The C shim is restricted to Android builds, so the host Go tests do not need Android JNI headers. The workflow is now packaging both ABIs into a disposable debug APK and will run the JNI load/status/stop smoke test on an x86_64 emulator. The emulator result is not yet available; no Android runtime load pass is claimed.

## Acceptance gates

1. Exact pinned upstream dependency build succeeds with Go 1.27.4.
2. Android/arm64 CGO-enabled `c-shared` build succeeds using the repo's pinned NDK 27.3.13750724 and minSdk 26.
3. Inspect binary size, exported JNI symbols, ABI and Android linker compatibility.
4. Instrument an emulator: load library, start/stop repeatedly, verify no leaks/deadlocks, and test DNS/TLS to OpenAI.
5. Physical device: test Wi-Fi and mobile data, VPN/Private DNS, background/foreground lifecycle, battery saver and thermal conditions.
6. Create an OpenAI Platform tunnel and connect a ChatGPT custom MCP app with Connection: Tunnel; prove tool discovery and a safe health call.
7. Port Friday's actual capability/task/status tools into the Android-hosted MCP server, with local authorization and durable inbox semantics.
8. Only after those gates, migrate the ChatGPT plugin from Railway/Supabase and decommission the old service. Keep a rollback until the new path is proven.

## Current limitation

This PR is a native build feasibility spike. It does not change Friday's installed APK, configure a Platform tunnel, replace the existing Railway service, or claim a direct live connection. The phone is currently disconnected, so physical acceptance cannot be performed yet.


## Direct inspection integration in progress (2026-11-29)

The Android tunnel prototype has advanced beyond JNI feasibility on this branch:

- The Go MCP server now exposes `friday_inspection_snapshot` alongside `friday_bridge_health`.
- The snapshot tool reads only the app-private file written by `FridayTunnelSnapshotStore`; it validates schema, exact packaged source revision, all privacy-exclusion flags, timestamp and a 64 KiB bound before returning data.
- The direct-tunnel envelope keeps the existing Railway relay's `friday-live-inspection-v1` schema unchanged and adds a separate strict updater summary: closed status, staged version code, progress percentage when available, and a classified failure code (for example `package_manager_timeout`). Raw updater messages and exception text never cross the tunnel.
- It labels snapshot freshness (fresh/stale) and age. It rejects mismatched builds, malformed payloads, privacy-contract violations and future timestamps.
- Friday refreshes the strict existing `FridayInspectionSnapshotProvider` projection every 15 seconds while the owner-enabled tunnel is running. The snapshot file is under app-private internal storage and is atomically replaced.
- The Platform runtime API key and tunnel ID are stored together as AES-GCM ciphertext under a non-exportable Android Keystore key. The direct tunnel has a separate explicit owner enable switch and is OFF by default.
- The tunnel is started/stopped with Friday's foreground runtime and app foreground lifecycle. It does not start merely because credentials are saved or because the APK is installed.
- The signed release workflow is being updated to build and bundle the Android native bridge for arm64 and x86_64. The default debug build remains without the large native library unless `-PfridayTunnelBridge=true` is supplied.

### One-time OpenAI account setup still required

OpenAI's current Secure MCP Tunnel guide requires a Platform `tunnel_id` and a runtime API key with Tunnels Read + Use. A tunnel manager creates/associates the tunnel with the Platform organization and ChatGPT workspace. In ChatGPT, the custom MCP app must be created with **Connection: Tunnel**, the same tunnel selected, and the app installed/refreshed so its frozen tool catalogue includes the Android-hosted tools.

Official setup: https://developers.openai.com/api/docs/guides/secure-mcp-tunnels

The runtime key is not the ChatGPT plan OAuth credential. Friday cannot manufacture this Platform credential from the ChatGPT plan seat. The owner must provision the Platform tunnel and runtime key once, then enter them into Friday's secure settings fields. Do not paste the key into GitHub, issue comments, chat, build arguments or logs.

### Still not accepted

- Exact-head CI for this integration branch.
- Signed production release containing the bridge.
- Physical Android arm64 tunnel connection and reconnect/background tests.
- Owner's Platform tunnel/key setup and ChatGPT custom app connection.
- A successful `friday_inspection_snapshot` call from this ChatGPT session.

Until all gates pass, this is an implementation candidate, not a live direct connection. The existing Railway/Supabase relay remains unchanged as a separate optional transport and rollback path.

## Friday-owned connection path — implementation update (2026-11-30)

The intended production path is now explicitly Android-owned:

- Friday's Android app stores the Platform tunnel ID and restricted runtime key in its own settings flow. The key is encrypted with a non-exportable Android Keystore key. It must not be stored in Railway variables, GitHub, source code, chat, or an APK.
- The Android app bundles the Go tunnel client as native libraries for arm64-v8a and x86_64 and starts it through JNI from Friday's lifecycle-supervised runtime.
- The Go MCP server and the Android task bridge run inside Friday's app process boundary. The tunnel client forwards to that in-process MCP server; no Railway or Supabase service is part of this direct transport.
- The existing Railway/Supabase inspection relay is a separate legacy/rollback path. It is not required by the Android-hosted tunnel and must not be described as the new architecture.
- The owner enables the direct tunnel from Friday's own settings. Background reachability requires the existing user-enabled foreground runtime; Android force-stop, OEM task killers, battery policy and permission revocation remain authoritative.

### ChatGPT authentication mode

The Android-hosted MCP server currently does not publish OAuth protected-resource or authorization-server metadata. Therefore the matching ChatGPT custom MCP connection must use **No authentication**, not OAuth. The OAuth discovery error is expected when OAuth is selected against this server; it is not evidence that the tunnel transport is broken.

Access is bounded by the Platform tunnel's organization/workspace association, the ChatGPT workspace's app permissions, Friday's owner-controlled tunnel enable switch, and the small allowlisted MCP tool surface. Do not associate the tunnel with a shared workspace unless its members are intended to invoke those tools. Do not add unrestricted device-control tools under this no-auth mode.

### Task-inbox and privacy boundary

The currently exposed write-shaped tool is proposal intake only. Every proposal enters Friday's canonical local inbox as WAITING_APPROVAL. The remote caller cannot approve, execute, read proposal text back, or retrieve private conversation/memory/files. Task status is a closed, privacy-minimised projection.

### Current acceptance status

- Native Android client, JNI bridge, credential storage, settings UI, snapshot projection and proposal handoff are implemented on the integration branch.
- A prior exact-head Android instrumentation run exposed two failures caused by comparing Android's canonical app-private path with its aliased absolute path. The implementation and instrumentation setup now construct paths from `filesDir.canonicalFile`; the native client receives the canonical snapshot path as well.
- Exact-head build, Android instrumentation, native bridge validation and physical-device acceptance must pass before merge/release.
- The enrolled phone is currently disconnected. No live ChatGPT-to-phone exchange is claimed until the phone reports connected and a real tool call succeeds.
- Friday 1.0.880 remains the user's installed baseline. The embedded client is not in that installed APK until a signed release containing the integration is installed.

This update supersedes the earlier feasibility-only wording above where it conflicts with the current implementation status. The historical build evidence remains historical and must not be treated as current acceptance.


## ChatGPT engineering observability surface (PR #241)

The direct Android MCP bridge is being extended so a connected engineering assistant can inspect the phone's privacy-allowlisted operational state without asking the owner to transcribe diagnostics.

The proposed MCP surface adds:

- `friday_capabilities`: a manifest of the installed revision, actual tool names, read-only capabilities, proposal-only write boundary and prohibited data/actions.
- `friday_inspection_snapshot`: returns the versioned, validated snapshot as JSON text in the MCP content plus string metadata fields (`schema`, `snapshot_freshness`, `source_revision`, `captured_at_epoch_ms`, `bridge_snapshot_age_ms`, and `snapshot_json`). The JSON payload preserves the original typed booleans, numbers, arrays and objects; clients must parse `snapshot_json` to inspect its nested data.
- `friday_bridge_health`: explicitly reports the responding MCP bridge, tunnel client and source revision. A successful call through the OpenAI tunnel is the end-to-end transport evidence; a local settings label alone is not.

The snapshot remains the existing strict Android-produced allowlist. It is bounded, timestamped, revision-bound and validated before export. No conversation text, transcripts/audio, screen or notification contents, private files, memories, credentials, tokens, raw exception text, arbitrary filesystem access, shell execution, generic RPC or unrestricted Android controls are added.

Engineering workflow:
- ChatGPT can independently inspect the repository through the connected GitHub integration.
- ChatGPT can call Friday's read-only health, capability and diagnostic tools.
- ChatGPT can submit a bounded engineering proposal to Friday's local inbox. Friday records it as `WAITING_APPROVAL`; the owner must approve it locally. Remote approval or execution is not exposed.
- The current connected runtime still returns only the older health and freshness fields until a build containing this change is installed and the custom MCP app refreshes its tool catalogue.

PR: https://github.com/mhw77655-hue/Friday/pull/241


## Friday engineering inventory (control-plane expansion)

The Android-hosted MCP surface now has a versioned `friday_engineering_inventory` read tool, backed by an app-private file refreshed alongside the direct inspection snapshot. It reports:

- Exact packaged app version and source revision.
- Engine lifecycle readiness and the current source-wired capability flags.
- Presence/absence of Friday's major runtime organs (model, cognitive, memory, continuity, identity, research, task, and device-control subsystems).
- Aggregate memory graph row count, without exporting memory records.
- Aggregate local task counts by state.
- Direct tunnel enabled/readiness state.

The Go bridge validates the inventory schema, exact source revision, bounded timestamp, closed field allowlist, numeric ranges and explicit privacy declaration before returning it. Unknown fields, malformed records, a mismatched build identity, and inventories older than five minutes are rejected. The tool never reads arbitrary paths.

This is an observability expansion, not yet full engineering control. It gives ChatGPT a much better map of the actual running Friday instance, while source inspection remains available through the connected GitHub repository. It does not yet expose memory contents, arbitrary configuration values, filesystem access, shell execution, or remote Android actions. The existing proposal intake remains non-executable and owner-reviewed. The next control-plane stage must add narrow typed operations with owner-granted scopes, audit, expiry, idempotency and rollback rather than a generic remote command surface.


## Owner-authorized engineering command plane

The direct MCP server now has a second, distinct path for typed Friday-only operations:

- `friday_engineering_command`
- `friday_engineering_command_status`

The owner must enable **Allow ChatGPT engineering control** in Friday's direct-tunnel settings. This is a separate switch from enabling diagnostic inspection and is reset when tunnel credentials are replaced or removed.

The initial closed operation set is:

| Operation | Effect |
|---|---|
| `memory.query` | Read current memory facts matching a required subject or predicate filter; maximum 50 records |
| `memory.history` | Read the bounded history for one exact subject/predicate pair |
| `memory.add_fact` | Add a fact to Friday's graph with a command-specific source marker; existing facts are superseded, not overwritten |
| `tasks.list` | Inspect up to 50 local task records with bounded metadata |
| `models.status` | Read active/available providers, health and loading state |
| `models.set_active_provider` | Switch to a provider already configured locally |
| `models.load_model` / `models.unload_model` | Load or release a model through Friday's resource governor |
| `models.refresh_health` | Request a provider health sweep |
| `runtime.status` | Inspect the active runtime connection and discovered Friday runtimes; endpoint output is origin-only and strips paths/query data |\n| `diagnostics.status` | Read aggregate failure, action-trace, turn-trace and crash-record counts without exporting conversation text |\n| `diagnostics.failures` | Read up to 50 privacy-filtered failure classifications and recovery metadata; raw messages and free-text metadata are omitted |
| `system.graph` | Read Friday's bounded architecture graph and fixed invariants |
| `runtime.refresh_inventory` | Refresh the bounded engineering inventory |

Each request is bound to the installed source revision, has a two-minute expiry, stable idempotency key, strict operation and argument allowlists, bounded request/response sizes, and an audit record. The Android app—not the Go tunnel bridge—performs the operation against its in-process Friday engine and memory store. Diagnostic failure records expose closed classifications and bounded subsystem/operation labels only; raw messages, user-facing text, arbitrary metadata, resource snapshots and turn-trace content remain local. Results are returned through a private completed-response directory.

This is the first real read/write execution path, not merely a proposal review. It remains intentionally narrower than unrestricted control: no shell, arbitrary file access, unrelated Android apps, credentials, conversation transcripts, audio, notifications, generic RPC, or arbitrary device actions. The owner can revoke the standing engineering scope immediately in Friday settings. More operation families should be added only as typed capabilities with explicit tests and audit semantics.

The legacy `friday_submit_task` proposal path remains separate. Its UI action **Accept for consideration** does not execute a task and must not be described as execution approval. Engineering commands use the dedicated owner-granted switch and their own closed operation set.

### Backwards-compatible command transport for a frozen ChatGPT tool catalogue

Some ChatGPT custom-app connections retain a snapshot of the MCP tool list. Until the new `friday_engineering_command` tool is discoverable, the existing `friday_submit_task` tool can carry the same typed command without changing its input schema:

- Set `task_key` exactly to `engineering-command-v1`.
- Set `goal` to one allowlisted operation name, such as `memory.query`.
- Set `instructions` to a JSON object containing that operation's arguments.
- Set `acceptance_criteria` to an empty list.
- Set `task_id` to the stable `chatgpt-<32 lowercase hex>` idempotency key and `source_revision` to the installed build revision.

In this explicit compatibility mode, `friday_submit_task` routes through the exact same owner-authorized command queue, operation allowlist, source binding, expiry, idempotency and audit checks. `friday_task_status` with the same task ID retrieves the command result. Every other `task_key` remains a review-only proposal and still requires owner approval. This is a typed compatibility adapter, not arbitrary RPC or shell access.
