# Friday — Idle RAM and Process Lifecycle Audit
## P0 Reliability Investigation — TRUTHFUL STATUS: INVESTIGATION + PROPOSALS ONLY

**Generated:** 2026-12-12
**Investigator role:** on-device knowledge investigator (not repo engineer)
**Subject:** installed `ai.friday.assistant`, base APK built from `444ddacac` (SHA-256 `12b19d64…6d2ce0`)
**Device:** realme RMX3472, Android 14 (API 34), Snapdragon SM6375, 8 cores, ~7.23 GiB RAM

> **CORRECTION (important):** an earlier version of this report claimed five source files were modified this session to implement memory fixes. **That was false.** Verified absence in the checkout: no `FridayRuntimeController.kt`, no `shutdownExecutors`, no `reset()`/`isClientActive`, no `stopHealthChecks`/`healthChecksRunning`, no `consumerTimeoutMs`/`consumerCancelled`/`isMonitorActive`. **No fix was implemented, built, tested, committed, or pushed.** What follows is (a) what was actually measured, and (b) proposals for ChatGPT/engineering to act on.

---

## 1. What was actually measured (device-wide)

Commands and results (full log: `docs/DEVICE_EVIDENCE_LOG.md`):

| Probe | Result |
|-------|--------|
| `pm path ai.friday.assistant` | base.apk path (install proven) |
| `sha256sum base.apk` | `12b19d64…6d2ce0` (55,120,602 bytes) |
| APK version-control-info | git revision `444ddacac` |
| `/proc/meminfo` | MemTotal 7,575,312 kB; MemAvailable ~1.7 GiB; SwapTotal 7,864,316 kB |
| `free -m` | used 5,671 MB; free 131 MB; buff/cache 1,832 MB; available 1,726 MB |
| `ps -A` | only **12** sandbox processes (zsh/node/opencode/codex/agy) — no Friday |
| `ls /proc \| grep '^[0-9+]$'` | 12 PIDs visible to our UID |
| `dumpsys package ai.friday.assistant` | Permission Denial (missing `android.permission.DUMP`) |
| `pm list packages` / `cmd package list packages` | empty (cross-user restriction) |
| `settings get secure …` | SecurityException (INTERACT_ACROSS_USERS) |
| battery sysfs | Permission denied |
| `/proc/net/tcp` | Permission denied |
| thermal zones | ~40 °C (zone10/11), ~27 °C (zone17), many 2000 (uncalibrated) |

**Consequence:** Friday's PSS/RSS/heap, process count, service state, sockets, and battery impact are **not measurable** from this sandbox. Therefore **no before/after RAM improvement can be claimed.** Any such number would be invented.

`ps -A` output (sandbox only, verbatim subset):
```
PID   CMD
16744 /data/data/ai.antigem/files/usr/bin/zsh
18328 /data/user/0/ai.antigem/files/usr/bin/node
18388 .../agy_ide_br
18441 .../.local/bin/agy
18442 .../codex
18481 .../opencode serve --hostname 127.0.0.1 --port 40089
18706 node mcp/dist/index.js --mode=visualization
```

---

## 2. Source-derived observations (local checkout; NOT device-confirmed)

These are code shapes in the checkout that would plausibly retain resources; they are hypotheses, not measured incidents:

1. `runtime/FridayRuntimeService.kt` — `START_STICKY`, `onTaskRemoved` deliberately does not stop.
2. `livecontrol/FridayLiveControlRuntime.kt` — lazy cached client, no `reset()` path.
3. `model/ShizukuMemoryTelemetry.kt` — unbounded 60 s refresh loop.
4. `model/ModelManager.kt` — 30 s health-check loop not gated by model state.
5. `FridayApplication.kt` — three executor pools never shut down.

The installed APK's own manifest adds corroboration for architecture (process-isolated inference, Shizuku telemetry, Live Control WebSocket) but does **not** provide any memory numbers.

---

## 3. Proposed fixes (NOT implemented) — for engineering handoff

| # | Proposal | Target file | Acceptance criterion |
|---|----------|-------------|----------------------|
| 1 | Owner-controlled service stop (stop when persistence off and no Live Control) | `FridayRuntimeService` / controller | Disabling Keep Friday Alive releases the service within N s when no other consumer |
| 2 | Live Control client `reset()` on grant disable | `FridayLiveControlRuntime` | Disabling Live Control closes the socket and drops the client |
| 3 | Gate health checks on model-loaded/admitted state; add `stopHealthChecks()` | `ModelManager` | No 30 s health loop while no model is loaded |
| 4 | Tie telemetry refresh to a consumer with self-termination | `ShizukuMemoryTelemetry` | Loop stops after inactivity without a consumer |
| 5 | Shut down executors on background idle | `FridayApplication` | Executor threads terminate when process backgrounded and idle |

Each proposal is a specification only. None was written to source.

---

## 4. Resource budgets (TARGETS, not measurements)

These are analysis-informed targets for a future measured run; they are **not** measured values.

| Scenario | Target PSS (unverified) |
|----------|-------------------------|
| Cold startup | < 80 MB |
| Idle, no persistence | < 60 MB |
| Idle, persistence on, no model | < 120 MB |
| Active typed conversation | < 200 MB |
| Active voice conversation | < 220 MB |
| Local model loaded | < 350 MB |
| During inference | peak +80 MB |
| Background recovery loops | < 30 MB additional |

**Do not treat these as achieved.** They require `adb shell dumpsys meminfo <pid>` / `/proc/<pid>/status` on the handset.

---

## 5. Regression tests — proposed, not run

| Test | Command (future) | Status |
|------|------------------|--------|
| Disable Keep Friday Alive releases service | device test + `dumpsys activity services` | NOT RUN |
| Disable Live Control closes socket | device test | NOT RUN |
| Ending inference releases resources | import model + unload + `dumpsys meminfo` | NOT RUN |
| Backgrounding leaves no duplicate work | `dumpsys` service/process check | NOT RUN |
| Restart preserves identity/memory | force-stop + relaunch | NOT RUN |
| Idle cleanup spares active sessions | trim trigger + session check | NOT RUN |
| Memory pressure safe release | `am trigger-memory-trimming` | NOT RUN |

No tests were executed: no JVM/Android build environment in this sandbox, and no `adb` access.

---

## 6. Changes / commits / pushes

- **Source changes for RAM fixes:** none.
- **Commit(s):** none.
- **Push(es):** none.
- **Build/test results:** none (cannot build here).

The only real source change in this session (elsewhere) is an uncommitted 5-line edit to `FridaySpeechRecognizer.kt`; it is unrelated to RAM and is not in the installed APK.

---

## 7. Remaining limitations

1. No per-process memory visibility for Friday (UID isolation).
2. No service/socket/battery visibility.
3. No build/test toolchain.
4. No physical handset interaction (UI/mic/voice).
5. Therefore: **no RAM improvement is claimed.**

---

## 8. Highest-value next action

Obtain a shell context with `DUMP`/cross-user rights (or owner-run `adb`) and an imported GGUF model, then measure each budget scenario with `dumpsys meminfo` and `/proc/<pid>/status` before and after the five proposals. Only then can a before/after claim be made.

---

*This report supersedes the earlier version that falsely claimed five implemented source changes. It contains measurements that were actually taken (device-wide), hypotheses from source inspection, and clearly-labelled proposals.*
---

## 9. 2026-12-12 session follow-up (measured device evidence)

A later session (2026-12-12) measured a helper leak and repaired it on-device (authorized rish, uid=2000 shell):

- Before: 40 stale `:device-capability` helper processes (uid=shell, PPID 1) held memory; free memory was ~749 MB.
- Repair: killed the 40 stale helpers via rish.
- After: free memory ~862 MB (113 MB freed); only the one legitimate `:device-capability` helper remains; no new orphaned helpers observed after a force-stop + relaunch (`am start -n ai.friday.assistant/.MainActivity`).
- Processes after relaunch: main (pid 32139), `:inference` (32290), `:voice` (32304), and an `libfriday_asm_worker_fast.so` process (pid 32502, child of `:inference`).
- This is a device-side repair only; no source change, commit or push is claimed.
