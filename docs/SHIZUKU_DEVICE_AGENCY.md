# Friday Shizuku device agency

## Purpose

Shizuku is not a connection badge. It is one privileged execution substrate in Friday's device capability fabric. Friday's app process must never assume that a running Shizuku server means an operation was executed.

## Verified execution contract

1. Shizuku Binder is reachable.
2. Friday's per-app Shizuku permission is granted.
3. Friday binds its dedicated UserService.
4. The UserService reports its own Linux UID over Binder.
5. Friday accepts only UID 2000 (Android shell) or UID 0 (root).
6. Each requested operation uses a typed Binder method with bounded arguments.
7. The operation returns evidence from the device; the router reports success only when that evidence meets the operation's verification contract.

A Binder connection without the expected execution identity is not a usable privileged capability.

## Current typed Shizuku capabilities

- `identity`: prove the remote UserService UID and PID.
- `diagnosticsSnapshot`: return bounded system, storage, battery and build diagnostics.
- `captureScreenSummary`: capture the foreground UI hierarchy and extract visible text.
- `setDozeWhitelist`: add or remove only Friday's own package from Device Idle whitelist and verify by reading the whitelist back.
- `isDozeWhitelisted`: read-only, verified query of Friday's current Device Idle whitelist state so acceptance tests can restore the owner's original choice.
- `launchApp`: launch an installed package through Android's launcher intent and verify that the package owns the resumed/top-resumed activity.
- `listInstalledPackages`: bounded package-identifier inventory. Third-party packages are the default; system packages require an explicit request. The result remains inside Friday and is excluded from cloud inspection and diagnostic exports.
- `probeSystemServices`: fixed allowlist inventory of Android system-service Binder reachability (package, activity, user, appops, device-idle, power, window, audio, connectivity, battery stats, thermal and display). It reports only `reachable`, `missing`, `unavailable` or `probe_error`; it does not claim that any particular transaction is permitted.
- `queryInstalledPackageMetadata`: read-only `IPackageManager.getInstalledPackages` call through the framework Binder. Runtime method resolution supports the `int` and `long` flags signatures, returns bounded package/version/system/enabled metadata, and reports permission denial separately. The compile-only hidden API stub is never packaged; the real framework interface is resolved in the UserService process.

The app-launch operation accepts a package name, not a command. Package names are validated before use. The service uses an argument-vector ProcessBuilder with fixed executable and argument structure; it does not expose arbitrary shell, scripts, paths or command strings.

## Device Agency Fabric — target architecture

Friday should reason over capabilities, not memorize one implementation per user request.

A capability descriptor should declare:
- semantic operation and outcome;
- backend(s) that can perform it (Android API, Intent, MediaSession, Accessibility, Shizuku, optional ADB bridge);
- required permission and Shizuku identity;
- argument schema and resource bounds;
- risk tier and confirmation policy;
- expected side effects and reversibility;
- verification probe and success evidence;
- fallback and compensation strategy.

At runtime:
1. Observe the requested outcome and relevant device state.
2. Discover currently usable capabilities, including actual Shizuku service identity.
3. Build a small action plan with preconditions and expected postconditions.
4. Prefer the narrowest ordinary Android API; use Shizuku when it adds a necessary capability.
5. Ask for confirmation when the risk policy requires it.
6. Execute one bounded operation at a time.
7. Verify the postcondition from a fresh device read, not from command exit text alone.
8. Record an action receipt: intent, chosen backend, privilege identity, operation, before/after evidence, duration, result and failure reason.
9. Learn from the receipt so future plans choose more reliable methods on this device.

## Non-negotiable boundaries

- Never expose an arbitrary shell tool to the language model.
- Never treat a successful process start or Binder bind as proof that the user's goal happened.
- Never claim an action succeeded without a fresh postcondition check.
- Keep read-only inspection separate from mutation.
- Require confirmation for disruptive or privacy-sensitive actions.
- Prefer reversible operations and implement rollback where possible.
- Make every capability individually revocable and observable.
- Do not bypass Android's permission model, force-stop semantics, foreground-service rules or OEM power policies.
- If Shizuku is unavailable, Friday continues through ordinary Android APIs and reports the missing capability honestly.

## Physical-device acceptance runner

Friday Settings now exposes a one-tap Shizuku acceptance sequence. It:
1. waits for a verified shell/root UserService identity;
2. requests a bounded diagnostics snapshot and checks that its UID matches the identity probe;
3. reads a local package inventory and verifies Friday is present without exporting package identifiers;
4. probes the fixed system-service Binder allowlist and verifies the package-manager Binder is reachable under the same UID (reachability is not permission proof);
5. calls typed `IPackageManager.getInstalledPackages`, verifies Friday appears, and records the actual operation-level permission outcome without exporting package identifiers;
6. reads the existing Friday Doze-whitelist state;
7. tests add and remove with read-back verification, then restores the original state even if an intermediate check fails;
8. launches Android Settings and verifies the resumed activity.

Each result is recorded as a privacy-filtered action event so the owner can upload it through the GitHub device-report channel. The runner does not execute arbitrary shell commands and does not change the owner's final Doze setting.

## Current limitations

The Shizuku backend is not yet a universal device controller. The production router currently has MediaSession and Shizuku backends; the Shizuku backend supports screen capture and app launch. Diagnostics and Doze-whitelist changes are invoked through the Settings surface. Other action types still require explicit typed operations and verification contracts.

CI can verify compilation and unit tests, but only a physical handset with Shizuku started and Friday explicitly authorized can prove real shell/root execution. The device acceptance test must record the remote UID, launch a harmless known app, verify its resumed activity, read diagnostics, and test Doze whitelist add/remove with read-back verification.


## Background self-update backend — implementation candidate (2026-11-23)

PR #121 adds a typed Shizuku installer path to Friday's existing release updater:

- The app re-verifies the staged APK's package identity, checksum, version and permanent signer before privileged transfer.
- The client streams the APK to the UserService in sequential 128 KiB Binder chunks. The service enforces a 200 MiB bound, sequential offsets and a second full-file SHA-256 check.
- The service invokes only the fixed `pm install -r` operation for Friday's own update flow; it exposes no arbitrary shell command, executable, package name or destination path.
- The connected UserService UID must be verified as shell (2000) or root (0). UserService version is bumped so an old daemon cannot be mistaken for the expanded Binder contract.
- Scheduled update work attempts background installation automatically when Shizuku is live and Friday's permission is granted. Otherwise the verified update remains staged and the existing native PackageInstaller path is available.
- The expected release identity is persisted before installation. The next app process verifies version code, version name, source revision and signer; staged bytes are removed only after a successful health check.

The Binder marshalling contract has an Android instrumentation test. This proves the typed IPC contract on an emulator, not that Shizuku actually grants package-install capability on every Android/OEM build. Physical-host installation, service UID, package-manager result, process replacement and post-update verification remain unproven until Friday executes the flow on the target handset.

- The transfer client propagates WorkManager cancellation rather than converting it into a false install failure; its cleanup path cancels and deletes any incomplete shell-side transfer. The Shizuku UserService version is bumped when its Binder contract changes so stale daemon instances are replaced.


## Direct system-service Binder expansion — first probe increment

The Shizuku UserService now performs a read-only `ServiceManager.getService` lookup over a fixed service-name allowlist. This is intentionally a discovery probe, not yet a typed `IPackageManager` / `IActivityManager` implementation. The result distinguishes a reachable Binder from a missing service, a non-live Binder, or a probe error, and carries the remote UID and SDK.

The evidence scope is always `binder_reachability_only`. A reachable service does not prove that shell UID 2000 or root UID 0 may call a particular method. Each future adapter must still invoke a typed, read-only operation, classify permission/transaction failures, bound its output, and verify the returned data. The first typed Package Manager query is now implemented using a compile-only `IPackageManager` stub and runtime framework interface inside the UserService. It resolves the installed-package query signature at runtime (`int` or `long` flags) and classifies permission denial separately. The existing fixed-command inventory remains an explicit compatibility fallback. Further work must add equivalent typed adapters for Activity Manager, User Manager, AppOps, Power and Device Idle, each with its own permission and postcondition evidence.
