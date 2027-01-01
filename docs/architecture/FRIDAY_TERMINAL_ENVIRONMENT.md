# Friday-owned Android terminal environment

**Status:** shell/process supervisor implemented in source; standalone Android Node CLI is an experimental addition under emulator verification. Not yet integrated into Builder execution or OmniRoute server launch, and not accepted on the physical phone/tablet.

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

The Android instrumentation probe exercises `spawnSync`, `execSync`, `execFileSync`, `spawn` and `fork` with a real child Node process. This is deliberately separate from OmniRoute's current JNI server launch: a passing standalone probe does not yet prove that OmniRoute's server is using the CLI or that its bundled subprocess-dependent modules work.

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

## Critical OmniRoute integration boundary

The current production OmniRoute service intentionally starts its main Node engine through the JNI `OmniRouteNodeRuntime` path. The standalone Node CLI is the separate executable for child processes. The Android packaging script still rewrites application `child_process` imports to `childProcessUnavailable.ts`, so OmniRoute has not yet been given the new subprocess path.

After the standalone Android probe passes:
1. pass the private terminal PATH and an explicit `FRIDAY_NODE_BIN` to the JNI-hosted Node engine;
2. remove the child-process/cluster shims only after an embedded-engine preflight proves `spawn`, `exec`, system commands and a child Node process work;
3. run OmniRoute's actual ACP/process-manager workflows on Android and verify child cancellation/reaping;
4. preserve a distinct tablet OmniRoute endpoint and credentials rather than silently routing tablet work through the phone instance.

Keep the JNI engine as the server authority unless evidence proves it must change; the standalone executable exists to provide a real process target, not to create a second OmniRoute server.

Termux reference sources:
- [Termux Node build recipe](https://github.com/termux/termux-packages/blob/master/packages/nodejs-lts/build.sh)
- [Termux Android libuv process patch](https://github.com/termux/termux-packages/blob/master/packages/nodejs-lts/deps-uv-src-unix-process.c.patch)
- [Termux Android libuv temp-directory patch](https://github.com/termux/termux-packages/blob/master/packages/nodejs-lts/deps-uv-src-unix-core.c.patch)
- [Android native-library executable packaging example](https://github.com/jackwener/DSH-Android/tree/main/native)

The terminal shell, standalone Node CLI and OmniRoute server integration are three separate acceptance stages. None should be reported as complete until its own evidence exists.
