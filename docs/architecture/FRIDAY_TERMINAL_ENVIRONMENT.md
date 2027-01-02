# Friday-owned Android terminal environment

**Status:** shell/process supervisor and Android-native Node CLI are integrated into the phone OmniRoute server launch path and passed the current disposable Android emulator suite. Builder task execution and physical phone/tablet acceptance remain unverified.

## Why this exists

Friday needs one owner-controlled Android execution environment that can host tools without importing a second scheduler, brain or execution authority. The embedded OmniRoute Android profile currently rewrites application `child_process` imports to a fail-closed shim. Repeatedly changing model routing cannot repair a missing process-execution path.

## First implementation slice

`FridayTerminalEnvironment` provides a private Android shell workspace under Friday's `noBackupFilesDir`:

- Android `/system/bin/sh` and the device's Toybox utilities are the bootstrap command environment.
- `usr/bin`, `usr/lib`, `home`, `tmp` and `workspace` are reserved for Friday-owned tool packages and work.
- Working directories are canonicalized and symlink escapes outside the private workspace are rejected.
- The process receives a clean, bounded environment; callers cannot override PATH, HOME, TMPDIR or dynamic-loader variables.
- Each command runs in a dedicated `setsid` process group. Timeout, output overflow, normal completion and exceptional exit all terminate the process group so background children do not survive the task.
- Command duration, script length, environment size and captured output are bounded.
- This is ordinary app-UID execution. It is not root, does not bypass Android permissions, does not grant ADB access and is not a security boundary against malicious code running as Friday.

### Standalone Node CLI experiment

The pinned Android Node SDK already supplies `libnode.so` and public headers. The new experiment builds a minimal `node::Start(argc, argv)` launcher against that exact library for ARM64 and x86_64.

Android does not treat an arbitrary ELF copied into writable app data as a safe executable location. Friday therefore packages the launcher as `libfridaynode.so` in the APK's `jniLibs`; Android extracts it into `nativeLibraryDir`. Friday creates a private `usr/bin/node` symlink to that extracted executable. The ELF has a PIE interpreter and `$ORIGIN` runpath so it can resolve `libnode.so` and `libc++_shared.so` beside itself. The terminal also adds `nativeLibraryDir` to its private `LD_LIBRARY_PATH`.

The Android instrumentation probe exercises `spawnSync`, `execSync`, `execFileSync`, `spawn` and `fork` with a real child Node process. The production `OmniRouteRuntimeService` now launches the actual bundled `server.js` through this CLI using `FridayTerminalEnvironment.startManaged()` and a dedicated process group. The emulator test checks the server health route, confirms the runtime state identifies the CLI launch, runs the child-process probe, and verifies unauthenticated model-list and inference requests are rejected. This is emulator evidence only; the physical phone remains unaccepted.

## Deliberate limits

This is **not** a complete Termux replacement or a Linux distribution. It does not yet ship apt/dpkg, Git, Python, npm, compilers, PRoot or an interactive terminal UI. The Android system shell is the bootstrap host; packages must be added through a separate integrity-verified, license-reviewed installation path.

Friday does not copy Termux package binaries into its app prefix: Termux packages are built for Termux's package-specific prefix and dependency closure. Termux's Android Node build recipe remains a fallback/reference if the existing pinned `libnode.so` fails the real subprocess probe. Do not bundle a full distro or a second Node runtime until the exact OmniRoute subprocess requirements and device storage/RAM costs are measured.

## Acceptance gates

1. JVM tests cover exit codes, timeout, process-group cleanup, output bounds, environment isolation and path/symlink confinement.
2. Android instrumentation proves `setsid`, negative-PGID signalling and the packaged Node CLI's spawn/exec/fork behavior on supported Android devices.
3. The Builder invokes the environment only from an authorized durable task, in an isolated workspace, with task deadlines, cancellation and evidence capture.
4. A verified package installer provides the required tools without executing unverified downloads.
5. OmniRoute's JNI-hosted Node engine can use the terminal's standalone Node launcher for child processes, with real spawn/exec/stdio MCP/ACP behavior; its model/tool routes remain separate from Friday's local neural brain and from the tablet's independent OmniRoute instance.
6. Physical RMX3472 and Galaxy Tab A7 acceptance records installed versionCode, source revision, storage/RAM/thermal cost, command results and force-stop/reboot recovery.

A green build or emulator test alone does not satisfy gates 3–6.

## Current OmniRoute integration boundary

The phone's production OmniRoute server is now launched directly by the Android-native Node CLI linked against Friday's pinned `libnode.so`. `OmniRouteRuntimeService` starts `server.js` through `FridayTerminalEnvironment.startManaged()`; the terminal owns process-group creation, bounded log capture with continued pipe draining, cancellation and reaping. The Android packaging patch explicitly fails if legacy `childProcessUnavailable` references reappear, and leaves Node's native `node:child_process` imports intact.

The emulator acceptance covers Node `spawnSync`, `execSync`, `execFileSync`, `spawn` and `fork`, then verifies the actual OmniRoute health route and its authentication boundary. It does **not** establish that every upstream feature works on Android.

The following remain intentionally disabled and must not be described as working merely because Node child processes work:
- OmniRoute's external CLIProxyAPI/process-manager integration;
- ACP agent process launch;
- container-based skill sandboxes;
- the free relay and other external sidecars.

These require separate packaging, permission, isolation and end-to-end acceptance. Do not weaken those gates to make a feature appear available.

The tablet is a separate device-local OmniRoute instance with its own endpoint, credentials, provider/model configuration, quota and lifecycle. The phone's embedded server must not be silently substituted for it. The tablet connection PR currently covers owner-approved ADB loopback forwarding, tablet-only credential storage and authenticated model-list verification; it does not yet register a tablet generation provider or Builder task route.

Next gates:
1. Physical phone acceptance of the phone OmniRoute server: startup, health, authenticated model list, one real model inference, child-process smoke, stop/restart, force-stop and reboot recovery.
2. Verify the phone's runtime storage/RAM/thermal impact and capture the installed APK versionCode and source revision.
3. Physical Tab A7 acceptance of its independent OmniRoute service, with its own key, model list and at least one real inference.
4. Only then register a tablet-specific provider/task route in Friday's capability and Builder systems, with explicit device selection and independent quota accounting.
5. Add physical acceptance evidence to the objective ledger; CI/emulator success is not a substitute.

Termux reference sources:
- [Termux Node build recipe](https://github.com/termux/termux-packages/blob/master/packages/nodejs-lts/build.sh)
- [Termux Android libuv process patch](https://github.com/termux/termux-packages/blob/master/packages/nodejs-lts/deps-uv-src-unix-process.c.patch)
- [Termux Android libuv temp-directory patch](https://github.com/termux/termux-packages/blob/master/packages/nodejs-lts/deps-uv-src-unix-core.c.patch)
- [Android native-library executable packaging example](https://github.com/jackwener/DSH-Android/tree/main/native)

The terminal shell, standalone Node CLI and OmniRoute server integration are three separate acceptance stages. None should be reported as complete until its own evidence exists.
