# Friday-owned Android terminal environment

**Status:** first execution substrate candidate; not yet integrated with Builder or OmniRoute and not accepted on the physical phone.

## Why this exists

The embedded Node/OmniRoute Android profile currently replaces Node's `child_process` surface with fail-closed shims and disables desktop process managers, ACP children and container sandboxes. That profile cannot provide a general engineering terminal. Repeatedly changing model routing cannot repair a missing process-execution substrate.

## First implementation slice

`FridayTerminalEnvironment` provides a private Android shell workspace under Friday's `noBackupFilesDir`:

- Android `/system/bin/sh` and the device's Toybox utilities are the bootstrap command environment.
- `usr/bin`, `usr/lib`, `home`, `tmp` and `workspace` are reserved for Friday-owned tool packages and work.
- Working directories are canonicalized and symlink escapes outside the private workspace are rejected.
- The process receives a clean, bounded environment; callers cannot override PATH, HOME, TMPDIR or dynamic-loader variables.
- Each command runs in a dedicated `setsid` process group. Timeout, output overflow, normal completion and exceptional exit all terminate the process group so background children do not survive the task.
- Command duration, script length, environment size and captured output are bounded.
- This is ordinary app-UID execution. It is not root, does not bypass Android permissions, does not grant ADB access and is not a security boundary against malicious code running as Friday.

## Deliberate limits

This first slice is **not** a complete Termux replacement or a Linux distribution. It does not yet ship apt/dpkg, Git, Python, a full Node executable, compilers, PRoot or an interactive terminal UI. The Android system shell is the bootstrap host; packages must be added through a separate integrity-verified, license-reviewed installation path.

The next runtime step is to provide the minimum verified toolchain needed by Friday's engineering work and OmniRoute. The candidate must compare:
1. Android-native binaries in Friday's private prefix (lower overhead, Android/Bionic-compatible packages);
2. an optional PRoot userland (broader Linux compatibility, but ptrace overhead, no real root/namespaces/cgroups or systemd).

Do not bundle a full distro or a second Node runtime until the exact OmniRoute subprocess requirements and device storage/RAM costs are measured.

## Acceptance gates

1. JVM tests cover exit codes, timeout, process-group cleanup, output bounds, environment isolation and path/symlink confinement.
2. Android instrumentation proves `setsid` and negative-PGID signalling work on supported Android devices and no background child survives.
3. The Builder invokes the environment only from an authorized durable task, in an isolated workspace, with task deadlines, cancellation and evidence capture.
4. A verified package installer provides the required tools without executing unverified downloads.
5. OmniRoute runs under the terminal host with real subprocess support; its model/tool routes remain separate from Friday's local neural brain and from the tablet's independent OmniRoute instance.
6. Physical RMX3472 acceptance records the installed versionCode, source revision, storage/RAM/thermal cost, command results and force-stop/reboot recovery.

A green build or emulator test alone does not satisfy gates 3–6.
